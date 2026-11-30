package com.easyclock.app.dao;

import com.easyclock.app.model.JustificativaFalta;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JustificativaFaltaDAO {

    private static final String COLECAO = "justificativasFalta";
    private final FirebaseFirestore db;

    public JustificativaFaltaDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public Task<String> criarSolicitacao(JustificativaFalta justificativa) {
        if (justificativa == null ||
                justificativa.getFuncionarioId() == null || justificativa.getFuncionarioId().trim().isEmpty() ||
                justificativa.getEmpresaId() == null || justificativa.getEmpresaId().trim().isEmpty() ||
                justificativa.getDataFalta() == null || justificativa.getDataFalta().trim().isEmpty() ||
                justificativa.getDescricao() == null || justificativa.getDescricao().trim().isEmpty()) {

            return Tasks.forException(new IllegalArgumentException("Dados de justificativa de falta inválidos."));
        }

        DocumentReference docRef = db.collection(COLECAO).document();
        justificativa.setId(docRef.getId());
        justificativa.setStatus("PENDENTE");

        return docRef.set(justificativa).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            return docRef.getId();
        });
    }

    public Task<Boolean> verificarExisteSolicitacaoPendente(String funcionarioId, String dataFalta) {
        if (funcionarioId == null || dataFalta == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .whereEqualTo("dataFalta", dataFalta.trim())
                .whereEqualTo("status", "PENDENTE")
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    return !task.getResult().isEmpty();
                });
    }

    public Task<List<JustificativaFalta>> listarPorFuncionario(String funcionarioId) {
        if (funcionarioId == null || funcionarioId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("funcionarioId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<JustificativaFalta> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        JustificativaFalta j = doc.toObject(JustificativaFalta.class);
                        if (j != null) {
                            j.setId(doc.getId());
                            lista.add(j);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<JustificativaFalta>> listarPorFuncionarioEEmpresa(String funcionarioId, String empresaId) {
        if (funcionarioId == null || empresaId == null) {
            return Tasks.forException(new IllegalArgumentException("funcionarioId ou empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<JustificativaFalta> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        JustificativaFalta j = doc.toObject(JustificativaFalta.class);
                        if (j != null) {
                            j.setId(doc.getId());
                            lista.add(j);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<JustificativaFalta>> listarPorEmpresa(String empresaId) {
        if (empresaId == null || empresaId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<JustificativaFalta> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        JustificativaFalta j = doc.toObject(JustificativaFalta.class);
                        if (j != null) {
                            j.setId(doc.getId());
                            lista.add(j);
                        }
                    }
                    return lista;
                });
    }

    public Task<JustificativaFalta> buscarPorId(String solicitacaoId) {
        if (solicitacaoId == null || solicitacaoId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("solicitacaoId inválido."));
        }

        return db.collection(COLECAO).document(solicitacaoId.trim()).get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    DocumentSnapshot doc = task.getResult();
                    if (!doc.exists()) return null;
                    JustificativaFalta j = doc.toObject(JustificativaFalta.class);
                    if (j != null) j.setId(doc.getId());
                    return j;
                });
    }

    public Task<Void> responderSolicitacao(String solicitacaoId, String rhUid, String novoStatus, String respostaRh) {
        if (solicitacaoId == null || rhUid == null || novoStatus == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos."));
        }

        if ("APROVADO".equalsIgnoreCase(novoStatus.trim())) {
            return buscarPorId(solicitacaoId).continueWithTask(tJust -> {
                if (!tJust.isSuccessful() || tJust.getResult() == null) {
                    return Tasks.forException(new IllegalArgumentException("Justificativa de falta não encontrada."));
                }
                JustificativaFalta j = tJust.getResult();
                String uid = j.getFuncionarioId();
                String dataFalta = j.getDataFalta();
                String empresaId = j.getEmpresaId();

                String histId = uid + "_" + dataFalta + "_BANCO";
                return db.collection("historicoBancoHoras").document(histId).get()
                        .continueWithTask(tHist -> {
                            long saldoAnterior = -480;
                            if (tHist.isSuccessful() && tHist.getResult() != null && tHist.getResult().exists()) {
                                Long sVal = tHist.getResult().getLong("minutosSaldo");
                                if (sVal != null) saldoAnterior = sVal;
                            }

                            long novoSaldo = 0;
                            long diferencaSaldo = novoSaldo - saldoAnterior;

                            com.google.firebase.firestore.WriteBatch batch = db.batch();

                            DocumentReference docJust = db.collection(COLECAO).document(solicitacaoId.trim());
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", "APROVADO");
                            updates.put("rhUid", rhUid.trim());
                            updates.put("respostaRh", respostaRh != null ? respostaRh.trim() : "Aprovado pelo RH.");
                            updates.put("dataResposta", FieldValue.serverTimestamp());
                            batch.update(docJust, updates);

                            DocumentReference docHist = db.collection("historicoBancoHoras").document(histId);
                            Map<String, Object> histUp = new HashMap<>();
                            histUp.put("id", histId);
                            histUp.put("funcionarioId", uid);
                            histUp.put("empresaId", empresaId);
                            histUp.put("dataReferencia", dataFalta);
                            histUp.put("minutosSaldo", novoSaldo);
                            histUp.put("situacao", "JUSTIFICADO");
                            histUp.put("justificativa", "Falta justificada e abonada pelo RH");
                            histUp.put("atualizadoEm", FieldValue.serverTimestamp());
                            batch.set(docHist, histUp, com.google.firebase.firestore.SetOptions.merge());

                            if (diferencaSaldo != 0) {
                                DocumentReference docBanco = db.collection("bancoHoras").document(uid);
                                Map<String, Object> bhUp = new HashMap<>();
                                bhUp.put("funcionarioId", uid);
                                bhUp.put("empresaId", empresaId);
                                bhUp.put("saldoTotalMinutos", FieldValue.increment(diferencaSaldo));
                                bhUp.put("atualizadoEm", FieldValue.serverTimestamp());
                                batch.set(docBanco, bhUp, com.google.firebase.firestore.SetOptions.merge());
                            }

                            return batch.commit();
                        });
            });
        } else {
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", novoStatus.trim());
            updates.put("rhUid", rhUid.trim());
            updates.put("respostaRh", respostaRh != null ? respostaRh.trim() : "");
            updates.put("dataResposta", FieldValue.serverTimestamp());

            return db.collection(COLECAO).document(solicitacaoId.trim()).update(updates);
        }
    }
}
