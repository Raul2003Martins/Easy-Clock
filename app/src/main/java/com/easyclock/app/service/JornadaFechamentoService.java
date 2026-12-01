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
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class JornadaFechamentoService {

    private static final String TAG = "JORNADA_DEBUG";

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
                    if (!taskFunc.isSuccessful()) {
                        Log.e(TAG, "Falha ao consultar funcionário: " + taskFunc.getException());
                        return Tasks.forException(taskFunc.getException() != null ? taskFunc.getException() : new IllegalStateException("Falha ao consultar funcionário."));
                    }
                    Funcionario func = taskFunc.getResult();
                    if (func == null || !"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        return Tasks.forResult(null);
                    }

                    String empId = (empresaId != null && !empresaId.trim().isEmpty()) ? empresaId.trim() : func.getEmpresaId();
                    if (empId == null || empId.trim().isEmpty()) {
                        empId = func.getEmpresaId();
                    }

                    String jornadaId = func.getJornadaId();
                    Task<JornadaTrabalho> taskJornada = (jornadaId != null && !jornadaId.trim().isEmpty())
                            ? jornadaDAO.buscarPorId(jornadaId)
                            : Tasks.forResult(null);

                    String finalEmpId = empId;
                    return taskJornada.continueWithTask(tJor -> {
                        if (!tJor.isSuccessful()) {
                            Log.e(TAG, "Falha ao consultar jornada: " + tJor.getException());
                            return Tasks.forException(tJor.getException() != null ? tJor.getException() : new IllegalStateException("Falha ao consultar jornada."));
                        }
                        JornadaTrabalho jornada = tJor.getResult();

                        return db.collection("historicoBancoHoras")
                                .whereEqualTo("empresaId", finalEmpId)
                                .whereEqualTo("funcionarioId", uid)
                                .get()
                                .continueWithTask(tHist -> {
                                    if (!tHist.isSuccessful()) {
                                        Log.e(TAG, "Falha na consulta do historicoBancoHoras. Abortando fechamento para evitar leitura incompleta: " + tHist.getException());
                                        return Tasks.forException(tHist.getException() != null ? tHist.getException() : new IllegalStateException("Falha ao consultar histórico de banco de horas."));
                                    }

                                    Set<String> datasFechadasDiarias = new HashSet<>();
                                    Map<String, HistoricoBancoHoras> mapaFechamentosDiarios = new HashMap<>();

                                    if (tHist.getResult() != null) {
                                        for (QueryDocumentSnapshot doc : tHist.getResult()) {
                                            HistoricoBancoHoras h = doc.toObject(HistoricoBancoHoras.class);
                                            if (h != null) {
                                                String tipo = h.getTipo();
                                                String dRef = h.getDataReferencia();
                                                if (dRef != null && !dRef.trim().isEmpty() && !"AJUSTE_MANUAL_RH".equalsIgnoreCase(tipo)) {
                                                    datasFechadasDiarias.add(dRef.trim());
                                                    mapaFechamentosDiarios.put(dRef.trim(), h);
                                                }
                                            }
                                        }
                                    }

                                    return db.collection("ponto")
                                            .whereEqualTo("empresaId", finalEmpId)
                                            .whereEqualTo("funcionarioId", uid)
                                            .get()
                                            .continueWithTask(tPontos -> {
                                                if (!tPontos.isSuccessful()) {
                                                    Log.e(TAG, "Falha na consulta de pontos. Abortando fechamento: " + tPontos.getException());
                                                    return Tasks.forException(tPontos.getException() != null ? tPontos.getException() : new IllegalStateException("Falha ao consultar pontos."));
                                                }

                                                Map<String, List<Ponto>> pontosPorDataMap = new HashMap<>();
                                                if (tPontos.getResult() != null) {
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
                                                        .whereEqualTo("empresaId", finalEmpId)
                                                        .whereEqualTo("funcionarioId", uid)
                                                        .whereEqualTo("status", "APROVADO")
                                                        .get()
                                                        .continueWithTask(tFerias -> {
                                                            if (!tFerias.isSuccessful()) {
                                                                Log.e(TAG, "Falha na consulta de solicitações de férias. Abortando fechamento: " + tFerias.getException());
                                                                return Tasks.forException(tFerias.getException() != null ? tFerias.getException() : new IllegalStateException("Falha ao consultar férias."));
                                                            }

                                                            List<Map<String, String>> feriasAprovadas = new ArrayList<>();
                                                            if (tFerias.getResult() != null) {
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
                                                                    .whereEqualTo("empresaId", finalEmpId)
                                                                    .whereEqualTo("funcionarioId", uid)
                                                                    .whereEqualTo("status", "APROVADO")
                                                                    .get()
                                                                    .continueWithTask(tJust -> {
                                                                        if (!tJust.isSuccessful()) {
                                                                            Log.e(TAG, "Falha na consulta de justificativas de falta. Abortando fechamento: " + tJust.getException());
                                                                            return Tasks.forException(tJust.getException() != null ? tJust.getException() : new IllegalStateException("Falha ao consultar justificativas de falta."));
                                                                        }

                                                                        List<String> faltasJustificadas = new ArrayList<>();
                                                                        if (tJust.getResult() != null) {
                                                                            for (QueryDocumentSnapshot doc : tJust.getResult()) {
                                                                                String dFalta = doc.getString("dataFalta");
                                                                                if (dFalta != null) {
                                                                                    faltasJustificadas.add(dFalta.trim());
                                                                                }
                                                                            }
                                                                        }

                                                                        return executarProcessamentoDatas(
                                                                                finalEmpId, uid, func, jornada,
                                                                                datasFechadasDiarias,
                                                                                mapaFechamentosDiarios,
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
            Set<String> datasFechadasDiarias,
            Map<String, HistoricoBancoHoras> mapaFechamentosDiarios,
            Map<String, List<Ponto>> pontosMap,
            List<Map<String, String>> feriasAprovadas,
            List<String> faltasJustificadas) {

        SimpleDateFormat sdfDataRef = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        sdfDataRef.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));

        Date agora = new Date();

        Calendar calStart = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        if (func != null && func.getDataAdmissao() != null) {
            calStart.setTime(func.getDataAdmissao().toDate());
        } else if (func != null && func.getCriadoEm() != null) {
            calStart.setTime(func.getCriadoEm().toDate());
        } else {
            Log.w(TAG, "Sem data de admissão ou criação válida para UID=" + uid + ". Fechamento suspenso para evitar faltas arbitrárias.");
            return Tasks.forResult(null);
        }

        Calendar calHoje = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        calHoje.setTime(agora);
        calHoje.set(Calendar.HOUR_OF_DAY, 0);
        calHoje.set(Calendar.MINUTE, 0);
        calHoje.set(Calendar.SECOND, 0);
        calHoje.set(Calendar.MILLISECOND, 0);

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

        List<String> datasParaProcessar = new ArrayList<>();
        Map<String, Long> saldoCalculadoPorData = new HashMap<>();
        Map<String, String> situacaoPorData = new HashMap<>();
        Map<String, Long> minsTrabPorData = new HashMap<>();
        Map<String, Long> minsAbonPorData = new HashMap<>();
        Map<String, Long> minsPrevPorData = new HashMap<>();
        Map<String, Long> tolPorData = new HashMap<>();

        Map<String, Long> regularizacoesParaProcessar = new HashMap<>();

        Map<String, Long> correcoesIncompletasParaProcessar = new HashMap<>();
        Map<String, Long> novosSaldosIncompletos = new HashMap<>();
        Map<String, Long> novosMinsTrabIncompletos = new HashMap<>();
        Map<String, String> novasSituacoesIncompletas = new HashMap<>();

        Calendar calDesligado = null;
        if (func.getDesligadoEm() != null) {
            calDesligado = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
            calDesligado.setTime(func.getDesligadoEm().toDate());
            calDesligado.set(Calendar.HOUR_OF_DAY, 0);
            calDesligado.set(Calendar.MINUTE, 0);
            calDesligado.set(Calendar.SECOND, 0);
            calDesligado.set(Calendar.MILLISECOND, 0);
        }

        while (iter.before(calHoje)) {
            if (calDesligado != null && iter.after(calDesligado)) {
                break;
            }

            String dataRef = sdfDataRef.format(iter.getTime());

            Calendar calCutoff = (Calendar) iter.clone();
            calCutoff.add(Calendar.DAY_OF_YEAR, 1);
            calCutoff.set(Calendar.HOUR_OF_DAY, horCutoff);
            calCutoff.set(Calendar.MINUTE, minCutoff);
            calCutoff.set(Calendar.SECOND, 0);

            if (agora.before(calCutoff.getTime())) {
                iter.add(Calendar.DAY_OF_YEAR, 1);
                continue;
            }

            boolean diaPrevisto = BancoHorasService.isDiaTrabalhoPrevisto(jornada, iter);
            List<Ponto> pontosDoDia = pontosMap.get(dataRef);
            boolean temPontos = pontosDoDia != null && !pontosDoDia.isEmpty();

            if (datasFechadasDiarias != null && datasFechadasDiarias.contains(dataRef)) {
                HistoricoBancoHoras histExistente = mapaFechamentosDiarios.get(dataRef);
                if (histExistente != null) {
                    if (!diaPrevisto && !temPontos && "FALTA_INTEGRAL".equalsIgnoreCase(histExistente.getSituacao())) {
                        long saldoIncorreto = histExistente.getMinutosSaldo();
                        if (saldoIncorreto < 0) {
                            long diferencaCorrecao = Math.abs(saldoIncorreto);
                            regularizacoesParaProcessar.put(dataRef, diferencaCorrecao);
                        }
                    } else if (temPontos && "FALTA_INTEGRAL".equalsIgnoreCase(histExistente.getSituacao())) {
                        Timestamp tE = null, tSA = null, tRA = null, tS = null;
                        for (Ponto p : pontosDoDia) {
                            if ("ENTRADA".equalsIgnoreCase(p.getTipoPonto())) tE = p.getDataHora();
                            else if ("SAIDA_ALMOCO".equalsIgnoreCase(p.getTipoPonto())) tSA = p.getDataHora();
                            else if ("RETORNO_ALMOCO".equalsIgnoreCase(p.getTipoPonto())) tRA = p.getDataHora();
                            else if ("SAIDA".equalsIgnoreCase(p.getTipoPonto())) tS = p.getDataHora();
                        }

                        long minsTrabalhados = BancoHorasService.calcularMinutosTrabalhados(tE, tSA, tRA, tS);
                        long cargaPrevistaMinutos = BancoHorasService.obterMinutosPrevistosNoDia(jornada, iter);
                        long tolerancia = jornada != null ? jornada.getToleranciaMinutos() : 5;
                        long novoSaldo = BancoHorasService.calcularSaldoMinutos(minsTrabalhados, 0L, cargaPrevistaMinutos, tolerancia);

                        long saldoAnterior = histExistente.getMinutosSaldo();
                        long diferencaCorrecao = novoSaldo - saldoAnterior;

                        if (diferencaCorrecao != 0) {
                            correcoesIncompletasParaProcessar.put(dataRef, diferencaCorrecao);
                            novosSaldosIncompletos.put(dataRef, novoSaldo);
                            novosMinsTrabIncompletos.put(dataRef, minsTrabalhados);
                            novasSituacoesIncompletas.put(dataRef, (tE != null && tSA != null && tRA != null && tS != null) ? "CONCLUIDO" : "ENCERRADA_PENDENCIA");
                        }
                    }
                }

                iter.add(Calendar.DAY_OF_YEAR, 1);
                continue;
            }

            long cargaPrevistaMinutos = BancoHorasService.obterMinutosPrevistosNoDia(jornada, iter);

            boolean emFerias = isDataEmRange(dataRef, feriasAprovadas);
            boolean faltaJustificada = faltasJustificadas.contains(dataRef);

            if (!diaPrevisto && !temPontos) {
                iter.add(Calendar.DAY_OF_YEAR, 1);
                continue;
            }

            long minsTrabalhados = 0;
            long minsAbonados = 0;
            String situacao;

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

            datasParaProcessar.add(dataRef);
            saldoCalculadoPorData.put(dataRef, saldoDia);
            situacaoPorData.put(dataRef, situacao);
            minsTrabPorData.put(dataRef, minsTrabalhados);
            minsAbonPorData.put(dataRef, minsAbonados);
            minsPrevPorData.put(dataRef, cargaPrevistaMinutos);
            tolPorData.put(dataRef, tolerancia);

            iter.add(Calendar.DAY_OF_YEAR, 1);
        }

        if (datasParaProcessar.isEmpty() && regularizacoesParaProcessar.isEmpty() && correcoesIncompletasParaProcessar.isEmpty()) {
            return fecharControleExpedienteSeInativo(uid, horCutoff, minCutoff);
        }

        final int finalHorCutoff = horCutoff;
        final int finalMinCutoff = minCutoff;

        return db.runTransaction(transaction -> {
            DocumentReference bhRef = db.collection("bancoHoras").document(uid);
            DocumentSnapshot bhSnap = transaction.get(bhRef);

            Map<String, DocumentSnapshot> regSnaps = new HashMap<>();
            for (String dRefReg : regularizacoesParaProcessar.keySet()) {
                DocumentReference histRef = db.collection("historicoBancoHoras").document(uid + "_" + dRefReg + "_BANCO");
                regSnaps.put(dRefReg, transaction.get(histRef));
            }

            Map<String, DocumentSnapshot> incSnaps = new HashMap<>();
            for (String dRefInc : correcoesIncompletasParaProcessar.keySet()) {
                DocumentReference histRef = db.collection("historicoBancoHoras").document(uid + "_" + dRefInc + "_BANCO");
                incSnaps.put(dRefInc, transaction.get(histRef));
            }

            Map<String, DocumentSnapshot> newSnaps = new HashMap<>();
            for (String dRef : datasParaProcessar) {
                DocumentReference histRef = db.collection("historicoBancoHoras").document(uid + "_" + dRef + "_BANCO");
                newSnaps.put(dRef, transaction.get(histRef));
            }

            // TODAS AS LEITURAS FORAM CONCLUÍDAS! INICIANDO LÓGICA E GRAVAÇÕES:
            long saldoTotalAtual = 0;
            long totalPositivasAtual = 0;
            long totalNegativasAtual = 0;

            if (bhSnap.exists()) {
                Long s = bhSnap.getLong("saldoTotalMinutos");
                Long p = bhSnap.getLong("totalPositivasMinutos");
                Long n = bhSnap.getLong("totalNegativasMinutos");
                if (s != null) saldoTotalAtual = s;
                if (p != null) totalPositivasAtual = p;
                if (n != null) totalNegativasAtual = n;
            }

            long deltaSaldoTotal = 0;
            long deltaPositivas = 0;
            long deltaNegativas = 0;

            // 1. Processar regularizações atômicas de domingo/finais de semana sem expediente
            for (Map.Entry<String, Long> entry : regularizacoesParaProcessar.entrySet()) {
                String dRefReg = entry.getKey();
                long diferenca = entry.getValue();
                DocumentSnapshot histSnap = regSnaps.get(dRefReg);

                if (histSnap != null && histSnap.exists() && "FALTA_INTEGRAL".equalsIgnoreCase(histSnap.getString("situacao"))) {
                    DocumentReference histRef = db.collection("historicoBancoHoras").document(uid + "_" + dRefReg + "_BANCO");
                    Map<String, Object> regUp = new HashMap<>();
                    regUp.put("situacao", "REGULARIZADO_ESCALA");
                    regUp.put("minutosSaldo", 0L);
                    regUp.put("justificativa", "Regularização de falta indevida em dia sem expediente");
                    regUp.put("atualizadoEm", FieldValue.serverTimestamp());

                    transaction.update(histRef, regUp);
                    deltaSaldoTotal += diferenca;
                    if (totalNegativasAtual >= diferenca) {
                        deltaNegativas -= diferenca;
                    }
                }
            }

            // 2. Processar correções de jornadas incompletas com marcações reais
            for (Map.Entry<String, Long> entry : correcoesIncompletasParaProcessar.entrySet()) {
                String dRefInc = entry.getKey();
                long diferenca = entry.getValue();
                DocumentSnapshot histSnap = incSnaps.get(dRefInc);

                if (histSnap != null && histSnap.exists() && "FALTA_INTEGRAL".equalsIgnoreCase(histSnap.getString("situacao"))) {
                    DocumentReference histRef = db.collection("historicoBancoHoras").document(uid + "_" + dRefInc + "_BANCO");
                    Long nSaldo = novosSaldosIncompletos.get(dRefInc);
                    long novoSaldoVal = nSaldo != null ? nSaldo : 0L;
                    Long nMins = novosMinsTrabIncompletos.get(dRefInc);
                    long novoMinsTrabVal = nMins != null ? nMins : 0L;
                    String novaSit = novasSituacoesIncompletas.get(dRefInc);
                    if (novaSit == null) novaSit = "ENCERRADA_PENDENCIA";

                    Map<String, Object> incUp = new HashMap<>();
                    incUp.put("situacao", novaSit);
                    incUp.put("minutosTrabalhados", novoMinsTrabVal);
                    incUp.put("minutosSaldo", novoSaldoVal);
                    incUp.put("justificativa", "Encerramento automático de jornada (" + novaSit + ")");
                    incUp.put("atualizadoEm", FieldValue.serverTimestamp());

                    transaction.update(histRef, incUp);
                    deltaSaldoTotal += diferenca;
                    if (diferenca > 0 && totalNegativasAtual >= diferenca) {
                        deltaNegativas -= diferenca;
                    }
                }
            }

            // 3. Processar fechamentos diários atômicos para novas datas
            for (String dRef : datasParaProcessar) {
                DocumentSnapshot histSnap = newSnaps.get(dRef);
                if (histSnap == null || !histSnap.exists()) {
                    DocumentReference histRef = db.collection("historicoBancoHoras").document(uid + "_" + dRef + "_BANCO");
                    Long sDia = saldoCalculadoPorData.get(dRef);
                    long saldoDia = sDia != null ? sDia : 0L;
                    String situacao = situacaoPorData.get(dRef);
                    Long mTrab = minsTrabPorData.get(dRef);
                    long minsTrab = mTrab != null ? mTrab : 0L;
                    Long mAbon = minsAbonPorData.get(dRef);
                    long minsAbon = mAbon != null ? mAbon : 0L;
                    Long mPrev = minsPrevPorData.get(dRef);
                    long minsPrev = mPrev != null ? mPrev : 480L;
                    Long tTol = tolPorData.get(dRef);
                    long tol = tTol != null ? tTol : 5L;

                    Map<String, Object> histData = new HashMap<>();
                    histData.put("id", uid + "_" + dRef + "_BANCO");
                    histData.put("funcionarioId", uid);
                    histData.put("empresaId", empresaId);
                    histData.put("dataReferencia", dRef);
                    histData.put("minutosTrabalhados", minsTrab);
                    histData.put("minutosAbonados", minsAbon);
                    histData.put("minutosPrevistos", minsPrev);
                    histData.put("cargaPrevistaMinutos", minsPrev);
                    histData.put("toleranciaMinutos", tol);
                    histData.put("minutosSaldo", saldoDia);
                    histData.put("tipo", "FECHAMENTO_AUTOMATICO");
                    histData.put("situacao", situacao);
                    histData.put("justificativa", "Encerramento automático de jornada (" + situacao + ")");
                    histData.put("dataLancamento", FieldValue.serverTimestamp());
                    histData.put("criadoEm", FieldValue.serverTimestamp());

                    transaction.set(histRef, histData);

                    deltaSaldoTotal += saldoDia;
                    if (saldoDia > 0) {
                        deltaPositivas += saldoDia;
                    } else if (saldoDia < 0) {
                        deltaNegativas += Math.abs(saldoDia);
                    }
                }
            }

            if (deltaSaldoTotal != 0 || deltaPositivas != 0 || deltaNegativas != 0 || !bhSnap.exists()) {
                Map<String, Object> bhUp = new HashMap<>();
                bhUp.put("funcionarioId", uid);
                bhUp.put("empresaId", empresaId);
                bhUp.put("saldoTotalMinutos", saldoTotalAtual + deltaSaldoTotal);
                bhUp.put("totalPositivasMinutos", totalPositivasAtual + deltaPositivas);
                bhUp.put("totalNegativasMinutos", totalNegativasAtual + deltaNegativas);
                bhUp.put("versaoFinanceira", FieldValue.increment(1L));
                bhUp.put("atualizadoEm", FieldValue.serverTimestamp());

                transaction.set(bhRef, bhUp, SetOptions.merge());
            }

            return null;
        }).continueWithTask(tTrans -> {
            if (!tTrans.isSuccessful()) {
                Exception e = tTrans.getException();
                Log.e(TAG, "Falha na transação de fechamento de jornada: ", e);
                return Tasks.forException(e != null ? e : new IllegalStateException("Falha no fechamento transacional da jornada."));
            }
            return fecharControleExpedienteSeInativo(uid, finalHorCutoff, finalMinCutoff);
        });
    }

    private Task<Void> fecharControleExpedienteSeInativo(String uid, int horCutoff, int minCutoff) {
        DocumentReference ctrlRef = db.collection("controleExpedienteAtivo").document(uid);
        return ctrlRef.get().continueWithTask(tCtrl -> {
            if (tCtrl.isSuccessful() && tCtrl.getResult() != null && tCtrl.getResult().exists()) {
                DocumentSnapshot doc = tCtrl.getResult();
                String st = doc.getString("estado");
                String dRefCtrl = doc.getString("dataReferencia");

                if ("ABERTO".equalsIgnoreCase(st) && dRefCtrl != null) {
                    try {
                        SimpleDateFormat sdfDataRef = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                        sdfDataRef.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
                        Date dateCtrl = sdfDataRef.parse(dRefCtrl.trim());

                        if (dateCtrl != null) {
                            Calendar calCutoff = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
                            calCutoff.setTime(dateCtrl);
                            calCutoff.add(Calendar.DAY_OF_YEAR, 1);
                            calCutoff.set(Calendar.HOUR_OF_DAY, horCutoff);
                            calCutoff.set(Calendar.MINUTE, minCutoff);
                            calCutoff.set(Calendar.SECOND, 0);

                            Date agora = new Date();
                            if (agora.after(calCutoff.getTime())) {
                                Map<String, Object> ctrlUp = new HashMap<>();
                                ctrlUp.put("estado", "ENCERRADO_ADMINISTRATIVAMENTE");
                                ctrlUp.put("atualizadoEm", FieldValue.serverTimestamp());
                                return ctrlRef.update(ctrlUp);
                            }
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Erro ao validar cutoff do controleExpedienteAtivo: ", e);
                    }
                }
            }
            return Tasks.forResult(null);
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
