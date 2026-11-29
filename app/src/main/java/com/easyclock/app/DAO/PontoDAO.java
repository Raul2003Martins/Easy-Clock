package com.easyclock.app.dao;

import com.easyclock.app.model.AjustePonto;
import com.easyclock.app.model.HistoricoBancoHoras;
import com.easyclock.app.model.Ponto;
import com.easyclock.app.service.BancoHorasService;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class PontoDAO {

    private static final String COLECAO = "ponto";
    private final FirebaseFirestore db;

    public PontoDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public static com.google.firebase.Timestamp converterDataEHorarioParaTimestamp(String dataRef, String horarioStr) {
        if (dataRef == null || horarioStr == null) return null;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", new Locale("pt", "BR"));
            sdf.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
            Date date = sdf.parse(dataRef.trim() + " " + horarioStr.trim());
            if (date != null) {
                return new com.google.firebase.Timestamp(date);
            }
        } catch (Exception e) {
            android.util.Log.e("PontoDAO", "Erro ao converter data e horario para Timestamp: " + e.getMessage());
        }
        return null;
    }

    public static Date obterDataHoraEfetiva(Ponto p, String dataRef) {
        if (p == null) return null;
        if (p.getHorarioAjustado() != null && !p.getHorarioAjustado().trim().isEmpty()) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", new Locale("pt", "BR"));
                sdf.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));
                return sdf.parse(dataRef.trim() + " " + p.getHorarioAjustado().trim());
            } catch (Exception e) {
                // fallback
            }
        }
        if (p.getDataHora() != null) {
            return p.getDataHora().toDate();
        }
        return null;
    }

    public Task<Void> salvarAjustePontoAprovado(AjustePonto ajuste, String rhUid, String respostaRh) {
        if (ajuste == null || ajuste.getId() == null || ajuste.getFuncionarioId() == null ||
                ajuste.getDataReferencia() == null || ajuste.getTipoPonto() == null) {
            return Tasks.forException(new IllegalArgumentException("Dados de solicitação de ajuste inválidos."));
        }

        String uid = ajuste.getFuncionarioId().trim();
        String dataRef = ajuste.getDataReferencia().trim();
        String tipoPonto = ajuste.getTipoPonto().trim();
        String pontoDocId = uid + "_" + dataRef + "_" + tipoPonto;
        String expedienteId = uid + "_" + dataRef;
        String bancoDocId = expedienteId + "_BANCO";

        com.google.firebase.Timestamp tsAjustado = converterDataEHorarioParaTimestamp(dataRef, ajuste.getHorarioAjustado());

        DocumentReference refEntrada = db.collection(COLECAO).document(uid + "_" + dataRef + "_ENTRADA");
        DocumentReference refSaidaAlmoco = db.collection(COLECAO).document(uid + "_" + dataRef + "_SAIDA_ALMOCO");
        DocumentReference refRetornoAlmoco = db.collection(COLECAO).document(uid + "_" + dataRef + "_RETORNO_ALMOCO");
        DocumentReference refSaida = db.collection(COLECAO).document(uid + "_" + dataRef + "_SAIDA");

        Task<DocumentSnapshot> t1 = refEntrada.get();
        Task<DocumentSnapshot> t2 = refSaidaAlmoco.get();
        Task<DocumentSnapshot> t3 = refRetornoAlmoco.get();
        Task<DocumentSnapshot> t4 = refSaida.get();

        return Tasks.whenAllSuccess(t1, t2, t3, t4).continueWithTask(taskDocs -> {
            List<Object> docs = taskDocs.getResult();
            Map<String, Date> mapaHorarios = new HashMap<>();

            for (Object objDoc : docs) {
                if (objDoc instanceof DocumentSnapshot) {
                    DocumentSnapshot doc = (DocumentSnapshot) objDoc;
                    if (doc.exists()) {
                        Ponto p = doc.toObject(Ponto.class);
                        if (p != null && p.getTipoPonto() != null) {
                            Date d = obterDataHoraEfetiva(p, dataRef);
                            if (d != null) {
                                mapaHorarios.put(p.getTipoPonto().toUpperCase(), d);
                            }
                        }
                    }
                }
            }

            // Sobrescrever com o ponto ajustado aprovado nesta operação
            if (tsAjustado != null) {
                mapaHorarios.put(tipoPonto.toUpperCase(), tsAjustado.toDate());
            }

            Date dE = mapaHorarios.get("ENTRADA");
            Date dSA = mapaHorarios.get("SAIDA_ALMOCO");
            Date dRA = mapaHorarios.get("RETORNO_ALMOCO");
            Date dS = mapaHorarios.get("SAIDA");

            long minutosTrabalhadosNovo = BancoHorasService.calcularMinutosTrabalhados(dE, dSA, dRA, dS);
            long cargaPrevistaMinutos = 480; // 8h
            long novoSaldoDoDia = minutosTrabalhadosNovo - cargaPrevistaMinutos;

            android.util.Log.d("BANCO_HORAS_DEBUG", "--------------------------------------------------");
            android.util.Log.d("BANCO_HORAS_DEBUG", "Aprovação de ajuste de ponto para funcionário=" + uid + ", data=" + dataRef);
            android.util.Log.d("BANCO_HORAS_DEBUG", "Ponto ajustado: " + tipoPonto + " -> " + ajuste.getHorarioAjustado());
            android.util.Log.d("BANCO_HORAS_DEBUG", "ENTRADA=" + (dE != null ? dE.toString() : "null"));
            android.util.Log.d("BANCO_HORAS_DEBUG", "SAIDA_ALMOCO=" + (dSA != null ? dSA.toString() : "null"));
            android.util.Log.d("BANCO_HORAS_DEBUG", "RETORNO_ALMOCO=" + (dRA != null ? dRA.toString() : "null"));
            android.util.Log.d("BANCO_HORAS_DEBUG", "SAIDA=" + (dS != null ? dS.toString() : "null"));
            android.util.Log.d("BANCO_HORAS_DEBUG", "Minutos Trabalhados Recalculados: " + minutosTrabalhadosNovo + " min (" + BancoHorasService.formatarMinutosParaHoraString(minutosTrabalhadosNovo) + ")");
            android.util.Log.d("BANCO_HORAS_DEBUG", "Carga Prevista: " + cargaPrevistaMinutos + " min. Novo Saldo do Dia: " + novoSaldoDoDia + " min (" + BancoHorasService.formatarMinutosParaHoraString(novoSaldoDoDia) + ")");

            return db.collection("historicoBancoHoras").document(bancoDocId).get()
                    .continueWithTask(taskHist -> {
                        long saldoAnteriorDoDia = -480; // Caso padrão quando não havia lançamento manual prévio
                        if (taskHist.isSuccessful() && taskHist.getResult() != null && taskHist.getResult().exists()) {
                            Long val = taskHist.getResult().getLong("minutosSaldo");
                            if (val != null) {
                                saldoAnteriorDoDia = val;
                            }
                        }

                        long diferencaSaldo = novoSaldoDoDia - saldoAnteriorDoDia;

                        android.util.Log.d("BANCO_HORAS_DEBUG", "Saldo Diário Anterior no Histórico: " + saldoAnteriorDoDia + " min");
                        android.util.Log.d("BANCO_HORAS_DEBUG", "Diferença (Delta) a aplicar ao Saldo Consolidado: " + diferencaSaldo + " min (" + BancoHorasService.formatarMinutosParaHoraString(diferencaSaldo) + ")");

                        return db.collection("bancoHoras").document(uid).get()
                                .continueWithTask(taskBancoConsolidado -> {
                                    long saldoConsolidadoAnterior = 0;
                                    if (taskBancoConsolidado.isSuccessful() && taskBancoConsolidado.getResult() != null && taskBancoConsolidado.getResult().exists()) {
                                        Long valB = taskBancoConsolidado.getResult().getLong("saldoTotalMinutos");
                                        if (valB != null) {
                                            saldoConsolidadoAnterior = valB;
                                        }
                                    }

                                    long saldoConsolidadoEsperado = saldoConsolidadoAnterior + diferencaSaldo;
                                    android.util.Log.d("BANCO_HORAS_DEBUG", "Saldo Consolidado Anterior: " + saldoConsolidadoAnterior + " min");
                                    android.util.Log.d("BANCO_HORAS_DEBUG", "Saldo Consolidado Esperado Pós-Aprovação: " + saldoConsolidadoEsperado + " min (" + BancoHorasService.formatarMinutosParaHoraString(saldoConsolidadoEsperado) + ")");
                                    android.util.Log.d("BANCO_HORAS_DEBUG", "--------------------------------------------------");

                                    WriteBatch batch = db.batch();

                                    // 1. Atualizar status da solicitação para APROVADO
                                    DocumentReference docAjuste = db.collection("solicitacoesAjuste").document(ajuste.getId());
                                    Map<String, Object> updateAjuste = new HashMap<>();
                                    updateAjuste.put("status", "APROVADO");
                                    updateAjuste.put("rhUid", rhUid);
                                    updateAjuste.put("respostaRh", respostaRh != null ? respostaRh : "Aprovado via painel do RH.");
                                    updateAjuste.put("dataResposta", FieldValue.serverTimestamp());
                                    batch.update(docAjuste, updateAjuste);

                                    // 2. Atualizar ou criar o registro no ponto
                                    DocumentReference docPonto = db.collection(COLECAO).document(pontoDocId);
                                    Map<String, Object> pontoData = new HashMap<>();
                                    pontoData.put("id", pontoDocId);
                                    pontoData.put("funcionarioId", uid);
                                    pontoData.put("empresaId", ajuste.getEmpresaId());
                                    pontoData.put("dataReferencia", dataRef);
                                    pontoData.put("tipoPonto", tipoPonto);
                                    pontoData.put("horarioAjustado", ajuste.getHorarioAjustado());
                                    if (tsAjustado != null) {
                                        pontoData.put("dataHora", tsAjustado);
                                    }
                                    pontoData.put("status", "VALIDO");
                                    pontoData.put("ajustadoPorRh", true);
                                    pontoData.put("rhUid", rhUid);
                                    pontoData.put("motivoAjuste", ajuste.getMotivo());
                                    pontoData.put("atualizadoEm", FieldValue.serverTimestamp());
                                    batch.set(docPonto, pontoData, SetOptions.merge());

                                    // 3. Atualizar o lançamento diário no histórico de banco de horas
                                    DocumentReference docHist = db.collection("historicoBancoHoras").document(bancoDocId);
                                    Map<String, Object> histData = new HashMap<>();
                                    histData.put("id", bancoDocId);
                                    histData.put("funcionarioId", uid);
                                    histData.put("empresaId", ajuste.getEmpresaId());
                                    histData.put("expedienteId", expedienteId);
                                    histData.put("dataReferencia", dataRef);
                                    histData.put("minutosTrabalhados", minutosTrabalhadosNovo);
                                    histData.put("cargaPrevistaMinutos", cargaPrevistaMinutos);
                                    histData.put("minutosSaldo", novoSaldoDoDia);
                                    histData.put("tipo", "AJUSTE_PONTO");
                                    histData.put("justificativa", "Ajuste de ponto aprovado pelo RH (" + tipoPonto + " -> " + ajuste.getHorarioAjustado() + ")");
                                    histData.put("atualizadoEm", FieldValue.serverTimestamp());
                                    batch.set(docHist, histData, SetOptions.merge());

                                    // 4. Aplicar a diferença exata (diferencaSaldo) no saldo acumulado do funcionário
                                    DocumentReference docBanco = db.collection("bancoHoras").document(uid);
                                    Map<String, Object> sumarioUpdate = new HashMap<>();
                                    sumarioUpdate.put("funcionarioId", uid);
                                    sumarioUpdate.put("empresaId", ajuste.getEmpresaId());
                                    sumarioUpdate.put("expedienteId", expedienteId);
                                    sumarioUpdate.put("dataReferencia", dataRef);
                                    sumarioUpdate.put("saldoTotalMinutos", FieldValue.increment(diferencaSaldo));
                                    if (diferencaSaldo > 0) {
                                        sumarioUpdate.put("totalPositivasMinutos", FieldValue.increment(diferencaSaldo));
                                    } else if (diferencaSaldo < 0) {
                                        sumarioUpdate.put("totalNegativasMinutos", FieldValue.increment(Math.abs(diferencaSaldo)));
                                    }
                                    sumarioUpdate.put("atualizadoEm", FieldValue.serverTimestamp());
                                    batch.set(docBanco, sumarioUpdate, SetOptions.merge());

                                    // 5. Gravar log de auditoria
                                    DocumentReference docAudit = db.collection("auditoriaAprovacoes").document();
                                    Map<String, Object> auditData = new HashMap<>();
                                    auditData.put("id", docAudit.getId());
                                    auditData.put("rhUid", rhUid);
                                    auditData.put("funcionarioId", uid);
                                    auditData.put("empresaId", ajuste.getEmpresaId());
                                    auditData.put("solicitacaoId", ajuste.getId());
                                    auditData.put("tipoSolicitacao", "AJUSTE_PONTO");
                                    auditData.put("decisao", "APROVADO");
                                    auditData.put("horarioAnterior", ajuste.getHorarioAnterior() != null ? ajuste.getHorarioAnterior() : "--:--");
                                    auditData.put("horarioAprovado", ajuste.getHorarioAjustado());
                                    auditData.put("diferencaMinutosAplicada", diferencaSaldo);
                                    auditData.put("dataDecisao", FieldValue.serverTimestamp());
                                    batch.set(docAudit, auditData);

                                    return batch.commit();
                                });
                    });
        });
    }

    public Task<Void> recalcularBancoHorasDoDia(String uid, String dataRef, String rhUid) {
        if (uid == null || dataRef == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros de recálculo inválidos."));
        }

        AjustePonto pseudoAjuste = new AjustePonto();
        pseudoAjuste.setId("recalculo_" + System.currentTimeMillis());
        pseudoAjuste.setFuncionarioId(uid);
        pseudoAjuste.setDataReferencia(dataRef);
        pseudoAjuste.setTipoPonto("ENTRADA");
        pseudoAjuste.setHorarioAjustado("");

        // Tenta recalcular buscando as marcações existentes sem alterar a ENTRADA
        DocumentReference refEntrada = db.collection(COLECAO).document(uid + "_" + dataRef + "_ENTRADA");
        return refEntrada.get().continueWithTask(snap -> {
            if (snap.isSuccessful() && snap.getResult() != null && snap.getResult().exists()) {
                Ponto p = snap.getResult().toObject(Ponto.class);
                if (p != null) {
                    pseudoAjuste.setEmpresaId(p.getEmpresaId());
                    String hor = p.getHorarioAjustado() != null && !p.getHorarioAjustado().isEmpty() ? p.getHorarioAjustado() :
                            (p.getDataHora() != null ? new SimpleDateFormat("HH:mm", new Locale("pt", "BR")).format(p.getDataHora().toDate()) : "08:00");
                    pseudoAjuste.setHorarioAjustado(hor);
                }
            }
            if (pseudoAjuste.getEmpresaId() == null) {
                pseudoAjuste.setEmpresaId("");
            }
            if (pseudoAjuste.getHorarioAjustado().isEmpty()) {
                pseudoAjuste.setHorarioAjustado("08:00");
            }
            return salvarAjustePontoAprovado(pseudoAjuste, rhUid, "Recálculo histórico de banco de horas.");
        });
    }

    public Task<Void> registrarPontoComExpediente(Ponto ponto, Map<String, Object> jornadaSnapshot, String proximaMarcacao) {
        return registrarPontoComExpedienteEBancoHoras(ponto, jornadaSnapshot, proximaMarcacao, 0, 0, 0);
    }

    public Task<Void> registrarPontoComExpedienteEBancoHoras(Ponto ponto, Map<String, Object> jornadaSnapshot, String proximaMarcacao,
                                                            long minutosTrabalhados, long cargaPrevistaMinutos, long minutosSaldo) {
        if (ponto == null ||
                ponto.getFuncionarioId() == null || ponto.getFuncionarioId().trim().isEmpty() ||
                ponto.getDataReferencia() == null || ponto.getDataReferencia().trim().isEmpty() ||
                ponto.getTipoPonto() == null || ponto.getTipoPonto().trim().isEmpty()) {

            return Tasks.forException(new IllegalArgumentException("Dados de ponto inválidos."));
        }

        String uid = ponto.getFuncionarioId().trim();
        String dataRef = ponto.getDataReferencia().trim();
        String tipoPonto = ponto.getTipoPonto().trim();

        String expedienteDocId = uid + "_" + dataRef;
        String pontoDocId = uid + "_" + dataRef + "_" + tipoPonto;

        ponto.setId(pontoDocId);

        WriteBatch batch = db.batch();

        Map<String, Object> controleData = new HashMap<>();
        controleData.put("funcionarioId", uid);
        controleData.put("empresaId", ponto.getEmpresaId());
        controleData.put("expedienteId", expedienteDocId);
        controleData.put("dataReferencia", dataRef);

        if ("ENTRADA".equalsIgnoreCase(tipoPonto)) {
            Map<String, Object> expedienteData = new HashMap<>();
            expedienteData.put("empresaId", ponto.getEmpresaId());
            expedienteData.put("funcionarioId", uid);
            expedienteData.put("jornadaId", ponto.getJornadaId());
            expedienteData.put("dataReferencia", dataRef);
            expedienteData.put("jornadaSnapshot", jornadaSnapshot);
            expedienteData.put("proximaMarcacao", "SAIDA_ALMOCO");
            expedienteData.put("concluido", false);
            expedienteData.put("criadoEm", FieldValue.serverTimestamp());
            expedienteData.put("atualizadoEm", FieldValue.serverTimestamp());

            batch.set(db.collection("expedientes").document(expedienteDocId), expedienteData);

            controleData.put("estado", "ABERTO");
            controleData.put("atualizadoEm", FieldValue.serverTimestamp());
            batch.set(db.collection("controleExpedienteAtivo").document(uid), controleData);
        } else {
            Map<String, Object> updateExp = new HashMap<>();
            updateExp.put("proximaMarcacao", proximaMarcacao);
            if ("SAIDA".equalsIgnoreCase(tipoPonto)) {
                updateExp.put("concluido", true);
                controleData.put("estado", "CONCLUIDO");
                controleData.put("atualizadoEm", FieldValue.serverTimestamp());
                batch.set(db.collection("controleExpedienteAtivo").document(uid), controleData);

                // Lançamento no Banco de Horas
                DocumentReference docHist = db.collection("historicoBancoHoras").document(expedienteDocId + "_BANCO");
                HistoricoBancoHoras h = new HistoricoBancoHoras();
                h.setId(docHist.getId());
                h.setFuncionarioId(uid);
                h.setEmpresaId(ponto.getEmpresaId());
                h.setExpedienteId(expedienteDocId);
                h.setDataReferencia(dataRef);
                h.setMinutosTrabalhados(minutosTrabalhados);
                h.setCargaPrevistaMinutos(cargaPrevistaMinutos);
                h.setMinutosSaldo(minutosSaldo);
                h.setTipo("AUTOMATICO_EXPEDIENTE");
                h.setJustificativa("Fechamento automático do expediente " + dataRef);

                batch.set(docHist, h);

                Map<String, Object> sumarioUpdate = new HashMap<>();
                sumarioUpdate.put("funcionarioId", uid);
                sumarioUpdate.put("empresaId", ponto.getEmpresaId());
                sumarioUpdate.put("expedienteId", expedienteDocId);
                sumarioUpdate.put("dataReferencia", dataRef);
                sumarioUpdate.put("saldoTotalMinutos", FieldValue.increment(minutosSaldo));
                if (minutosSaldo > 0) {
                    sumarioUpdate.put("totalPositivasMinutos", FieldValue.increment(minutosSaldo));
                } else if (minutosSaldo < 0) {
                    sumarioUpdate.put("totalNegativasMinutos", FieldValue.increment(Math.abs(minutosSaldo)));
                }
                sumarioUpdate.put("atualizadoEm", FieldValue.serverTimestamp());

                batch.set(db.collection("bancoHoras").document(uid), sumarioUpdate, SetOptions.merge());
            } else {
                updateExp.put("concluido", false);
                controleData.put("estado", "ABERTO");
                controleData.put("atualizadoEm", FieldValue.serverTimestamp());
                batch.set(db.collection("controleExpedienteAtivo").document(uid), controleData);
            }
            updateExp.put("atualizadoEm", FieldValue.serverTimestamp());

            batch.update(db.collection("expedientes").document(expedienteDocId), updateExp);
        }

        batch.set(db.collection(COLECAO).document(pontoDocId), ponto);

        return batch.commit();
    }

    public Task<DocumentSnapshot> buscarControleExpedienteAtivo(String uid) {
        if (uid == null || uid.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("UID inválido."));
        }
        return db.collection("controleExpedienteAtivo").document(uid.trim()).get();
    }

    public Task<DocumentSnapshot> buscarExpedientePorId(String expedienteId) {
        if (expedienteId == null || expedienteId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("expedienteId inválido."));
        }
        return db.collection("expedientes").document(expedienteId.trim()).get();
    }

    public Task<DocumentSnapshot> buscarExpedienteDoDia(String uid, String dataReferencia) {
        if (uid == null || dataReferencia == null) {
            return Tasks.forException(new IllegalArgumentException("UID ou dataReferencia inválidos."));
        }

        String expedienteDocId = uid.trim() + "_" + dataReferencia.trim();
        return db.collection("expedientes").document(expedienteDocId).get();
    }

    public Task<List<Ponto>> listarPontosDoDia(String uid, String dataReferencia) {
        if (uid == null || dataReferencia == null) {
            return Tasks.forException(new IllegalArgumentException("UID ou dataReferencia inválidos."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", uid.trim())
                .whereEqualTo("dataReferencia", dataReferencia.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    List<Ponto> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Ponto p = doc.toObject(Ponto.class);
                        if (p != null) {
                            p.setId(doc.getId());
                            lista.add(p);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<Ponto>> listarPontosPorFuncionario(String uid) {
        if (uid == null || uid.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("UID do funcionário inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", uid.trim())
                .orderBy("dataHora", Query.Direction.DESCENDING)
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    List<Ponto> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Ponto p = doc.toObject(Ponto.class);
                        if (p != null) {
                            p.setId(doc.getId());
                            lista.add(p);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<Ponto>> listarPontosPorEmpresaEFuncionario(String empresaId, String funcionarioUid) {
        if (empresaId == null || funcionarioUid == null) {
            return Tasks.forException(new IllegalArgumentException("empresaId ou funcionarioUid inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .whereEqualTo("funcionarioId", funcionarioUid.trim())
                .orderBy("dataHora", Query.Direction.DESCENDING)
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    List<Ponto> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Ponto p = doc.toObject(Ponto.class);
                        if (p != null) {
                            p.setId(doc.getId());
                            lista.add(p);
                        }
                    }
                    return lista;
                });
    }
}
