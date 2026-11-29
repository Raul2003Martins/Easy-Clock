package com.easyclock.app.dao;

import com.easyclock.app.model.Ferias;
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

public class FeriasDAO {

    private static final String COLECAO = "solicitacoesFerias";
    private final FirebaseFirestore db;

    public FeriasDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public Task<String> criarSolicitacao(Ferias ferias) {
        if (ferias == null ||
                ferias.getFuncionarioId() == null || ferias.getFuncionarioId().trim().isEmpty() ||
                ferias.getEmpresaId() == null || ferias.getEmpresaId().trim().isEmpty() ||
                ferias.getDataInicio() == null || ferias.getDataInicio().trim().isEmpty() ||
                ferias.getDataFim() == null || ferias.getDataFim().trim().isEmpty()) {

            return Tasks.forException(new IllegalArgumentException("Dados de solicitação de férias inválidos."));
        }

        DocumentReference docRef = db.collection(COLECAO).document();
        ferias.setId(docRef.getId());
        ferias.setStatus("PENDENTE");

        return docRef.set(ferias).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            return docRef.getId();
        });
    }

    public Task<Boolean> verificarExisteSolicitacaoPendente(String funcionarioId, String dataInicio, String dataFim) {
        if (funcionarioId == null || dataInicio == null || dataFim == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .whereEqualTo("dataInicio", dataInicio.trim())
                .whereEqualTo("dataFim", dataFim.trim())
                .whereEqualTo("status", "PENDENTE")
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    return !task.getResult().isEmpty();
                });
    }

    public Task<Boolean> verificarExisteSolicitacaoAbonoPendente(String funcionarioId, String periodoAquisitivo) {
        if (funcionarioId == null || periodoAquisitivo == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .whereEqualTo("periodoAquisitivo", periodoAquisitivo.trim())
                .whereEqualTo("status", "PENDENTE")
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    return !task.getResult().isEmpty();
                });
    }

    public Task<List<Ferias>> listarPorFuncionario(String funcionarioId) {
        if (funcionarioId == null || funcionarioId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("funcionarioId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<Ferias> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Ferias f = doc.toObject(Ferias.class);
                        if (f != null) {
                            f.setId(doc.getId());
                            lista.add(f);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<Ferias>> listarPorFuncionarioEEmpresa(String funcionarioId, String empresaId) {
        if (funcionarioId == null || empresaId == null) {
            return Tasks.forException(new IllegalArgumentException("funcionarioId ou empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<Ferias> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Ferias f = doc.toObject(Ferias.class);
                        if (f != null) {
                            f.setId(doc.getId());
                            lista.add(f);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<Ferias>> listarPorEmpresa(String empresaId) {
        if (empresaId == null || empresaId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<Ferias> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Ferias f = doc.toObject(Ferias.class);
                        if (f != null) {
                            f.setId(doc.getId());
                            lista.add(f);
                        }
                    }
                    return lista;
                });
    }

    public Task<Ferias> buscarPorId(String solicitacaoId) {
        if (solicitacaoId == null || solicitacaoId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("solicitacaoId inválido."));
        }

        return db.collection(COLECAO).document(solicitacaoId.trim()).get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    DocumentSnapshot doc = task.getResult();
                    if (!doc.exists()) return null;
                    Ferias f = doc.toObject(Ferias.class);
                    if (f != null) f.setId(doc.getId());
                    return f;
                });
    }

    public Task<Void> responderSolicitacao(String solicitacaoId, String rhUid, String novoStatus, String respostaRh) {
        if (solicitacaoId == null || rhUid == null || novoStatus == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos."));
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", novoStatus.trim());
        updates.put("rhUid", rhUid.trim());
        updates.put("respostaRh", respostaRh != null ? respostaRh.trim() : "");
        updates.put("dataResposta", FieldValue.serverTimestamp());

        return db.collection(COLECAO).document(solicitacaoId.trim()).update(updates);
    }
}
