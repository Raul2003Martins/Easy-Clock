package com.easyclock.app.dao;

import com.easyclock.app.model.Holerite;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HoleriteDAO {

    private static final String COLECAO = "holerites";
    private final FirebaseFirestore db;

    public HoleriteDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public Task<String> salvarHolerite(Holerite holerite) {
        if (holerite == null ||
                holerite.getFuncionarioId() == null || holerite.getFuncionarioId().trim().isEmpty() ||
                holerite.getEmpresaId() == null || holerite.getEmpresaId().trim().isEmpty() ||
                holerite.getMesReferencia() < 1 || holerite.getMesReferencia() > 12 ||
                holerite.getAnoReferencia() < 2000) {

            return Tasks.forException(new IllegalArgumentException("Dados de holerite inválidos."));
        }

        holerite.setStatus("ATIVO");
        String docId = holerite.getId() != null && !holerite.getId().trim().isEmpty() ?
                holerite.getId().trim() :
                (holerite.getFuncionarioId().trim() + "_" + holerite.getAnoReferencia() + "_" + holerite.getMesReferencia());
        DocumentReference docRef = db.collection(COLECAO).document(docId);
        holerite.setId(docId);

        return docRef.set(holerite).continueWith(task -> {
            if (!task.isSuccessful()) {
                throw task.getException();
            }
            return docId;
        });
    }

    public Task<Boolean> verificarExisteHolerite(String funcionarioId, int mes, int ano) {
        if (funcionarioId == null) {
            return Tasks.forException(new IllegalArgumentException("funcionarioId inválido."));
        }

        String docId = funcionarioId.trim() + "_" + ano + "_" + mes;
        return db.collection(COLECAO).document(docId).get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    DocumentSnapshot doc = task.getResult();
                    if (doc == null || !doc.exists()) return false;
                    String status = doc.getString("status");
                    return status == null || !"CANCELADO".equalsIgnoreCase(status);
                });
    }

    public Task<List<Holerite>> listarPorFuncionario(String funcionarioId) {
        if (funcionarioId == null || funcionarioId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("funcionarioId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("funcionarioId", funcionarioId.trim())
                .orderBy("anoReferencia", Query.Direction.DESCENDING)
                .orderBy("mesReferencia", Query.Direction.DESCENDING)
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<Holerite> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Holerite h = doc.toObject(Holerite.class);
                        if (h != null && !"CANCELADO".equalsIgnoreCase(h.getStatus())) {
                            h.setId(doc.getId());
                            lista.add(h);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<Holerite>> listarPorEmpresa(String empresaId) {
        if (empresaId == null || empresaId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<Holerite> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Holerite h = doc.toObject(Holerite.class);
                        if (h != null) {
                            h.setId(doc.getId());
                            lista.add(h);
                        }
                    }
                    return lista;
                });
    }

    public Task<Void> cancelarHolerite(String holeriteId, String rhUid, String motivo) {
        if (holeriteId == null || rhUid == null || motivo == null || motivo.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros de cancelamento inválidos."));
        }

        DocumentReference docRef = db.collection(COLECAO).document(holeriteId.trim());

        return docRef.get().continueWithTask(task -> {
            if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) {
                return Tasks.forException(new IllegalStateException("Holerite não encontrado."));
            }

            Holerite h = task.getResult().toObject(Holerite.class);
            if (h == null) {
                return Tasks.forException(new IllegalStateException("Holerite inválido."));
            }

            if ("CANCELADO".equalsIgnoreCase(h.getStatus())) {
                return Tasks.forException(new IllegalStateException("Este holerite já está cancelado."));
            }

            long criadoEmMs = h.getCriadoEm() != null ? h.getCriadoEm().toDate().getTime() : System.currentTimeMillis();
            long diffMs = System.currentTimeMillis() - criadoEmMs;
            long max48hMs = 48L * 60L * 60L * 1000L;

            if (diffMs > max48hMs) {
                return Tasks.forException(new IllegalStateException("O prazo de 48 horas para cancelamento deste holerite foi encerrado."));
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("status", "CANCELADO");
            updates.put("canceladoEm", FieldValue.serverTimestamp());
            updates.put("canceladoPorRh", rhUid.trim());
            updates.put("motivoCancelamento", motivo.trim());

            return docRef.update(updates);
        });
    }
}
