package com.easyclock.app.service;

import android.util.Log;

import com.easyclock.app.dao.BancoHorasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.HistoricoBancoHorasDAO;
import com.easyclock.app.dao.JornadaTrabalhoDAO;
import com.easyclock.app.dao.PontoDAO;
import com.easyclock.app.model.Funcionario;
import com.easyclock.app.model.HistoricoBancoHoras;
import com.easyclock.app.model.JornadaTrabalho;
import com.easyclock.app.model.Ponto;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class JornadaFechamentoService {

    private static final String TAG = "FECHAMENTO_JORNADA";

    private final FirebaseFirestore db;
    private final FuncionarioDAO funcionarioDAO;
    private final JornadaTrabalhoDAO jornadaDAO;
    private final PontoDAO pontoDAO;
    private final BancoHorasDAO bancoHorasDAO;
    private final HistoricoBancoHorasDAO historicoDAO;

    public JornadaFechamentoService() {
        this.db = FirebaseFirestore.getInstance();
        this.funcionarioDAO = new FuncionarioDAO();
        this.jornadaDAO = new JornadaTrabalhoDAO();
        this.pontoDAO = new PontoDAO();
        this.bancoHorasDAO = new BancoHorasDAO();
        this.historicoDAO = new HistoricoBancoHorasDAO();
    }

    /**
     * Processa todas as jornadas pendentes anteriores à data atual (até ontem) para o funcionário.
     * Encerra administrativamente dias incompletos ou não registrados (faltas integrais),
     * atualiza o banco de horas diário/acumulado e libera a nova jornada para entrada.
     */
    public Task<Void> processarJornadasPendentes(String empresaId, String funcionarioId) {
        if (funcionarioId == null || funcionarioId.trim().isEmpty()) {
            return Tasks.forResult(null);
        }

        String uid = funcionarioId.trim();

        return funcionarioDAO.buscarPorUid(uid)
                .continueWithTask(taskFunc -> {
                    if (!taskFunc.isSuccessful()) throw taskFunc.getException();
                    Funcionario func = taskFunc.getResult();
                    if (func == null || !"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        return Tasks.forResult(null);
                    }

                    String empId = (empresaId != null && !empresaId.trim().isEmpty()) ? empresaId.trim() : func.getEmpresaId();
                    String jornadaId = func.getJornadaId();

                    Task<JornadaTrabalho> taskJornada = (jornadaId != null && !jornadaId.trim().isEmpty())
                            ? jornadaDAO.buscarPorId(jornadaId)
                            : Tasks.forResult(null);

                    return taskJornada.continueWithTask(tJor -> {
                        JornadaTrabalho jornada = tJor.isSuccessful() ? tJor.getResult() : null;

                        return db.collection("historicoBancoHoras")
                                .whereEqualTo("empresaId", empId)
                                .whereEqualTo("funcionarioId", uid)
                                .get()
                                .continueWithTask(tHist -> {
                                    if (!tHist.isSuccessful()) {
                                        Log.e(TAG, "Falha na consulta do historicoBancoHoras. Abortando fechamento para evitar leitura incompleta: " + tHist.getException());
                                        return Tasks.forResult(null);
                                    }
                                    Map<String, HistoricoBancoHoras> historicoProcessadoMap = new HashMap<>();
                                    if (tHist.getResult() != null) {
                                        for (QueryDocumentSnapshot doc : tHist.getResult()) {
                                            HistoricoBancoHoras h = doc.toObject(HistoricoBancoHoras.class);
                                            if (h != null && h.getDataReferencia() != null) {
                                                historicoProcessadoMap.put(h.getDataReferencia().trim(), h);
                                            }
                                        }
                                    }

                                    return db.collection("ponto")
                                            .whereEqualTo("funcionarioId", uid)
                                            .get()
                                            .continueWithTask(tPontos -> {
                                                Map<String, List<Ponto>> pontosPorDataMap = new HashMap<>();
                                                if (tPontos.isSuccessful() && tPontos.getResult() != null) {
                                                    for (QueryDocumentSnapshot doc : tPontos.getResult()) {
                                                        Ponto p = doc.toObject(Ponto.class);
                                                        if (p != null && p.getDataReferencia() != null) {
                                                            String dRef = p.getDataReferencia().trim();
                                                            List<Ponto> pList = pontosPorDataMap.computeIfAbsent(dRef, k -> new ArrayList<>());
                                                            pList.add(p);
                                                        }
                                                    }
                                                }

                                                return db.collection("solicitacoesFerias")
                                                        .whereEqualTo("funcionarioId", uid)
                                                        .whereEqualTo("status", "APROVADO")
                                                        .get()
                                                        .continueWithTask(tFerias -> {
                                                            List<Map<String, String>> feriasAprovadas = new ArrayList<>();
                                                            if (tFerias.isSuccessful() && tFerias.getResult() != null) {
                                                                for (QueryDocumentSnapshot doc : tFerias.getResult()) {
                                                                    String dIni = doc.getString("dataInicio");
                                                                    String dFim = doc.getString("dataFim");
                                                                    if (dIni != null && dFim != null) {
                                                                        Map<String, String> fRange = new HashMap<>();
                                                                        fRange.put("inicio", dIni.trim());
                                                                        fRange.put("fim", dFim.trim());
                                                                        feriasAprovadas.add(fRange);
                                                                    }
                                                                }
                                                            }

                                                            return db.collection("justificativasFalta")
                                                                    .whereEqualTo("funcionarioId", uid)
                                                                    .whereEqualTo("status", "APROVADO")
                                                                    .get()
                                                                    .continueWithTask(tJust -> {
                                                                        List<String> faltasJustificadas = new ArrayList<>();
                                                                        if (tJust.isSuccessful() && tJust.getResult() != null) {
                                                                            for (QueryDocumentSnapshot doc : tJust.getResult()) {
                                                                                String dFalta = doc.getString("dataFalta");
                                                                                if (dFalta != null) {
                                                                                    faltasJustificadas.add(dFalta.trim());
                                                                                }
                                                                            }
                                                                        }

                                                                        return executarProcessamentoDatas(
                                                                                empId, uid, func, jornada,
                                                                                historicoProcessadoMap,
                                                                                pontosPorDataMap,
                                                                                feriasAprovadas,
                                                                                faltasJustificadas
                                                                        );
                                                                    });
                                                        });
                                            });
                                });
                    });
                });
    }

    private Task<Void> executarProcessamentoDatas(
            String empresaId, String uid, Funcionario func, JornadaTrabalho jornada,
            Map<String, HistoricoBancoHoras> historicoMap,
            Map<String, List<Ponto>> pontosMap,
            List<Map<String, String>> feriasAprovadas,
            List<String> faltasJustificadas) {

        SimpleDateFormat sdfUtc = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdfUtc.setTimeZone(TimeZone.getTimeZone("UTC"));

        SimpleDateFormat sdfSpTime = new SimpleDateFormat("HH:mm", Locale.US);
        sdfSpTime.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));

        Date agora = new Date();
        String hojeStr = sdfUtc.format(agora);

        Calendar calStart = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        if (func != null && func.getDataAdmissao() != null) {
            calStart.setTime(func.getDataAdmissao().toDate());
        } else if (func != null && func.getCriadoEm() != null) {
            calStart.setTime(func.getCriadoEm().toDate());
        } else {
            calStart.add(Calendar.DAY_OF_YEAR, -30);
        }

        Calendar calHoje = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        calHoje.setTime(agora);
        calHoje.set(Calendar.HOUR_OF_DAY, 0);
        calHoje.set(Calendar.MINUTE, 0);
        calHoje.set(Calendar.SECOND, 0);
        calHoje.set(Calendar.MILLISECOND, 0);

        WriteBatch batch = db.batch();
        final long[] incrementoSaldoTotalMinutos = new long[]{0};
        final long[] incrementoPositivas = new long[]{0};
        final long[] incrementoNegativas = new long[]{0};
        final boolean[] houveAlteracao = new boolean[]{false};

        String horaEntradaPrevista = (jornada != null && jornada.getEntrada() != null && !jornada.getEntrada().trim().isEmpty())
                ? jornada.getEntrada().trim() : "08:00";

        int horCutoff = 8;
        int minCutoff = 0;
        try {
            String[] parts = horaEntradaPrevista.split(":");
            if (parts.length >= 2) {
                horCutoff = Integer.parseInt(parts[0]);
                minCutoff = Integer.parseInt(parts[1]);
            }
        } catch (Exception ignored) {}

        Calendar iter = (Calendar) calStart.clone();
        iter.set(Calendar.HOUR_OF_DAY, 0);
        iter.set(Calendar.MINUTE, 0);
        iter.set(Calendar.SECOND, 0);
        iter.set(Calendar.MILLISECOND, 0);

        while (iter.before(calHoje)) {
            String dataRef = sdfUtc.format(iter.getTime());

            Calendar calCutoff = (Calendar) iter.clone();
            calCutoff.add(Calendar.DAY_OF_YEAR, 1);
            calCutoff.set(Calendar.HOUR_OF_DAY, horCutoff);
            calCutoff.set(Calendar.MINUTE, minCutoff);
            calCutoff.set(Calendar.SECOND, 0);

            if (agora.before(calCutoff.getTime())) {
                iter.add(Calendar.DAY_OF_YEAR, 1);
                continue;
            }

            if (historicoMap != null && historicoMap.containsKey(dataRef)) {
                HistoricoBancoHoras histExistente = historicoMap.get(dataRef);
                boolean diaPrevistoCheck = BancoHorasService.isDiaTrabalhoPrevisto(jornada, iter);
                List<Ponto> pontosDoDiaCheck = pontosMap.get(dataRef);
                boolean temPontosCheck = pontosDoDiaCheck != null && !pontosDoDiaCheck.isEmpty();

                if (!diaPrevistoCheck && !temPontosCheck && histExistente != null && "FALTA_INTEGRAL".equalsIgnoreCase(histExistente.getSituacao())) {
                    long saldoIncorreto = histExistente.getMinutosSaldo();
                    if (saldoIncorreto < 0) {
                        long diferencaCorrecao = Math.abs(saldoIncorreto);

                        String histId = uid + "_" + dataRef + "_BANCO";
                        Map<String, Object> histUp = new HashMap<>();
                        histUp.put("situacao", "REGULARIZADO_ESCALA");
                        histUp.put("minutosSaldo", 0L);
                        histUp.put("justificativa", "Regularização de falta indevida em dia sem expediente");
                        histUp.put("atualizadoEm", FieldValue.serverTimestamp());

                        batch.update(db.collection("historicoBancoHoras").document(histId), histUp);

                        incrementoSaldoTotalMinutos[0] += diferencaCorrecao;
                        incrementoNegativas[0] -= diferencaCorrecao;
                        if (incrementoNegativas[0] < 0) incrementoNegativas[0] = 0;
                        houveAlteracao[0] = true;

                        Log.d("JORNADA_DEBUG", "Regularização efetuada em " + dataRef + ": +" + diferencaCorrecao + " min (" + BancoHorasService.formatarMinutosParaHoraString(diferencaCorrecao) + ")");
                    }
                }

                iter.add(Calendar.DAY_OF_YEAR, 1);
                continue;
            }

            boolean diaPrevisto = BancoHorasService.isDiaTrabalhoPrevisto(jornada, iter);
            long cargaPrevistaMinutos = BancoHorasService.obterMinutosPrevistosNoDia(jornada, iter);

            boolean emFerias = isDataEmRange(dataRef, feriasAprovadas);
            boolean faltaJustificada = faltasJustificadas.contains(dataRef);

            List<Ponto> pontosDoDia = pontosMap.get(dataRef);
            boolean temPontos = pontosDoDia != null && !pontosDoDia.isEmpty();

            if (!diaPrevisto && !temPontos) {
                iter.add(Calendar.DAY_OF_YEAR, 1);
                continue;
            }

            long minsTrabalhados = 0;
            long minsAbonados = 0;
            String situacao;
            String tipoLancamento = "FECHAMENTO_AUTOMATICO";

            if (emFerias) {
                situacao = "FERIAS";
                minsAbonados = cargaPrevistaMinutos;
                minsTrabalhados = 0;
            } else if (faltaJustificada) {
                situacao = "JUSTIFICADO";
                minsAbonados = cargaPrevistaMinutos;
                minsTrabalhados = 0;
            } else if (!temPontos) {
                situacao = "FALTA_INTEGRAL";
                minsTrabalhados = 0;
            } else {
                Timestamp tE = null, tSA = null, tRA = null, tS = null;
                for (Ponto p : pontosDoDia) {
                    if ("ENTRADA".equalsIgnoreCase(p.getTipoPonto())) tE = p.getDataHora();
                    else if ("SAIDA_ALMOCO".equalsIgnoreCase(p.getTipoPonto())) tSA = p.getDataHora();
                    else if ("RETORNO_ALMOCO".equalsIgnoreCase(p.getTipoPonto())) tRA = p.getDataHora();
                    else if ("SAIDA".equalsIgnoreCase(p.getTipoPonto())) tS = p.getDataHora();
                }

                minsTrabalhados = BancoHorasService.calcularMinutosTrabalhados(tE, tSA, tRA, tS);
                if (tE != null && tSA != null && tRA != null && tS != null) {
                    situacao = "CONCLUIDO";
                } else {
                    situacao = "ENCERRADA_PENDENCIA";
                }
            }

            long tolerancia = jornada != null ? jornada.getToleranciaMinutos() : 5;
            long saldoDia = BancoHorasService.calcularSaldoMinutos(minsTrabalhados, minsAbonados, cargaPrevistaMinutos, tolerancia);

            String histId = uid + "_" + dataRef + "_BANCO";
            Map<String, Object> histData = new HashMap<>();
            histData.put("id", histId);
            histData.put("funcionarioId", uid);
            histData.put("empresaId", empresaId);
            histData.put("dataReferencia", dataRef);
            histData.put("minutosTrabalhados", minsTrabalhados);
            histData.put("minutosPrevistos", cargaPrevistaMinutos);
            histData.put("minutosSaldo", saldoDia);
            histData.put("tipo", tipoLancamento);
            histData.put("situacao", situacao);
            histData.put("justificativa", "Encerramento automático de jornada (" + situacao + ")");
            histData.put("dataLancamento", FieldValue.serverTimestamp());
            histData.put("criadoEm", FieldValue.serverTimestamp());

            batch.set(db.collection("historicoBancoHoras").document(histId), histData);
            incrementoSaldoTotalMinutos[0] += saldoDia;
            if (saldoDia > 0) {
                incrementoPositivas[0] += saldoDia;
            } else if (saldoDia < 0) {
                incrementoNegativas[0] += Math.abs(saldoDia);
            }
            houveAlteracao[0] = true;

            Log.d(TAG, "Jornada Fechada: " + dataRef + " | Situacao: " + situacao + " | MinsTrab: " + minsTrabalhados + " | Saldo: " + saldoDia);

            iter.add(Calendar.DAY_OF_YEAR, 1);
        }

        return db.collection("controleExpedienteAtivo").document(uid).get()
                .continueWithTask(tCtrl -> {
                    if (tCtrl.isSuccessful() && tCtrl.getResult() != null && tCtrl.getResult().exists()) {
                        String st = tCtrl.getResult().getString("estado");
                        String dRefCtrl = tCtrl.getResult().getString("dataReferencia");
                        if ("ABERTO".equalsIgnoreCase(st) && dRefCtrl != null && !hojeStr.equals(dRefCtrl.trim())) {
                            Map<String, Object> ctrlUp = new HashMap<>();
                            ctrlUp.put("estado", "FECHADO");
                            ctrlUp.put("atualizadoEm", FieldValue.serverTimestamp());
                            batch.update(db.collection("controleExpedienteAtivo").document(uid), ctrlUp);
                        }
                    }

                    return db.collection("bancoHoras").document(uid).get()
                            .continueWithTask(tBanco -> {
                                long saldoConsolidadoAtual = 0;
                                if (tBanco.isSuccessful() && tBanco.getResult() != null && tBanco.getResult().exists()) {
                                    Long val = tBanco.getResult().getLong("saldoTotalMinutos");
                                    if (val != null) saldoConsolidadoAtual = val;
                                }

                                long somaRealHistoricoMinutos = 0;
                                long somaPositivasHistorico = 0;
                                long somaNegativasHistorico = 0;

                                if (historicoMap != null) {
                                    for (HistoricoBancoHoras h : historicoMap.values()) {
                                        if (h != null) {
                                            long s = h.getMinutosSaldo();
                                            somaRealHistoricoMinutos += s;
                                            if (s > 0) somaPositivasHistorico += s;
                                            else if (s < 0) somaNegativasHistorico += Math.abs(s);
                                        }
                                    }
                                }

                                somaRealHistoricoMinutos += incrementoSaldoTotalMinutos[0];
                                if (incrementoPositivas[0] > 0) somaPositivasHistorico += incrementoPositivas[0];
                                if (incrementoNegativas[0] > 0) somaNegativasHistorico += incrementoNegativas[0];

                                long saldoEsperado = saldoConsolidadoAtual + incrementoSaldoTotalMinutos[0];
                                boolean divergenciaDetectada = (somaRealHistoricoMinutos != saldoEsperado) || (somaRealHistoricoMinutos != saldoConsolidadoAtual && !houveAlteracao[0]);

                                if (houveAlteracao[0] || divergenciaDetectada) {
                                    Map<String, Object> bhUp = new HashMap<>();
                                    bhUp.put("funcionarioId", uid);
                                    bhUp.put("empresaId", empresaId);
                                    bhUp.put("saldoTotalMinutos", somaRealHistoricoMinutos);
                                    bhUp.put("totalPositivasMinutos", somaPositivasHistorico);
                                    bhUp.put("totalNegativasMinutos", somaNegativasHistorico);
                                    bhUp.put("atualizadoEm", FieldValue.serverTimestamp());

                                    Log.d("IDEMPOTENCIA_DEBUG", "Reconciliação de saldo para UID=" + uid + ": Consolidado=" + saldoConsolidadoAtual + ", Soma Real Histórico=" + somaRealHistoricoMinutos + ", Divergência Corrigida=" + divergenciaDetectada);

                                    batch.set(db.collection("bancoHoras").document(uid), bhUp, com.google.firebase.firestore.SetOptions.merge());
                                    return batch.commit();
                                } else {
                                    return Tasks.forResult(null);
                                }
                            });
                });
    }

    private boolean isDataEmRange(String dataRef, List<Map<String, String>> ranges) {
        if (dataRef == null || ranges == null || ranges.isEmpty()) return false;
        for (Map<String, String> r : ranges) {
            String ini = r.get("inicio");
            String fim = r.get("fim");
            if (ini != null && fim != null) {
                if (dataRef.compareTo(ini) >= 0 && dataRef.compareTo(fim) <= 0) {
                    return true;
                }
            }
        }
        return false;
    }
}
