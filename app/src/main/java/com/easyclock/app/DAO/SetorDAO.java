package com.easyclock.app.dao;

import com.easyclock.app.model.Setor;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SetorDAO {

    private static final String COLECAO = "setores";
    private final FirebaseFirestore db;

    public SetorDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public Task<String> criarSetor(String empresaId, String nomeSetor, String rhUid) {
        if (empresaId == null || empresaId.trim().isEmpty() || nomeSetor == null || nomeSetor.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Nome do setor ou empresaId inválido."));
        }

        String nomeClean = nomeSetor.trim();
        String nomeNorm = nomeClean.toLowerCase();

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .whereEqualTo("nomeNormalizado", nomeNorm)
                .get()
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    if (!task.getResult().isEmpty()) {
                        com.google.firebase.firestore.DocumentSnapshot doc = task.getResult().getDocuments().get(0);
                        Boolean ativo = doc.getBoolean("ativo");
                        if (Boolean.FALSE.equals(ativo)) {
                            throw new Exception("Existe um setor inativo com este nome. Deseja reativá-lo na lista?");
                        } else {
                            throw new Exception("Já existe um setor ativo com o nome '" + nomeClean + "' nesta empresa.");
                        }
                    }

                    DocumentReference docRef = db.collection(COLECAO).document();
                    String setorId = docRef.getId();

                    Map<String, Object> setorData = new HashMap<>();
                    setorData.put("id", setorId);
                    setorData.put("empresaId", empresaId.trim());
                    setorData.put("nome", nomeClean);
                    setorData.put("nomeNormalizado", nomeNorm);
                    setorData.put("ativo", true);
                    setorData.put("criadoPor", rhUid != null ? rhUid.trim() : "");
                    setorData.put("criadoEm", FieldValue.serverTimestamp());
                    setorData.put("atualizadoEm", FieldValue.serverTimestamp());

                    return docRef.set(setorData).continueWith(t -> {
                        if (!t.isSuccessful()) throw t.getException();
                        return setorId;
                    });
                });
    }

    public Task<List<Setor>> listarPorEmpresa(String empresaId) {
        if (empresaId == null || empresaId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    List<Setor> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Setor s = doc.toObject(Setor.class);
                        if (s != null) {
                            s.setId(doc.getId());
                            lista.add(s);
                        }
                    }
                    return lista;
                });
    }

    public Task<List<Setor>> listarAtivosPorEmpresa(String empresaId) {
        if (empresaId == null || empresaId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .whereEqualTo("ativo", true)
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    List<Setor> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        Setor s = doc.toObject(Setor.class);
                        if (s != null) {
                            s.setId(doc.getId());
                            lista.add(s);
                        }
                    }
                    return lista;
                });
    }

    public Task<Void> atualizarNomeSetor(String setorId, String empresaId, String novoNome) {
        if (setorId == null || novoNome == null || novoNome.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Nome do setor inválido."));
        }

        String nomeClean = novoNome.trim();
        String nomeNorm = nomeClean.toLowerCase();

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .whereEqualTo("nomeNormalizado", nomeNorm)
                .get()
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) throw task.getException();

                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        if (!doc.getId().equals(setorId.trim())) {
                            throw new Exception("Já existe outro setor com o nome '" + nomeClean + "' nesta empresa.");
                        }
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("nome", nomeClean);
                    updates.put("nomeNormalizado", nomeNorm);
                    updates.put("atualizadoEm", FieldValue.serverTimestamp());

                    return db.collection(COLECAO).document(setorId.trim()).update(updates);
                });
    }

    public Task<Void> alternarStatusSetor(String setorId, String empresaId, boolean novoStatus) {
        if (setorId == null || empresaId == null) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos."));
        }

        if (!novoStatus) {
            return db.collection("funcionario")
                    .whereEqualTo("empresaId", empresaId.trim())
                    .whereEqualTo("setorId", setorId.trim())
                    .get()
                    .continueWithTask(task -> {
                        if (!task.isSuccessful()) throw task.getException();

                        int countAtivos = 0;
                        for (QueryDocumentSnapshot doc : task.getResult()) {
                            String st = doc.getString("status");
                            if ("ATIVO".equalsIgnoreCase(st)) {
                                countAtivos++;
                            }
                        }

                        if (countAtivos > 0) {
                            throw new Exception("Este setor possui " + countAtivos + " colaborador(es) ativo(s) vinculado(s). Transfira os colaboradores para outro setor antes de desativá-lo.");
                        }

                        Map<String, Object> updates = new HashMap<>();
                        updates.put("ativo", false);
                        updates.put("atualizadoEm", FieldValue.serverTimestamp());

                        return db.collection(COLECAO).document(setorId.trim()).update(updates);
                    });
        } else {
            Map<String, Object> updates = new HashMap<>();
            updates.put("ativo", true);
            updates.put("atualizadoEm", FieldValue.serverTimestamp());

            return db.collection(COLECAO).document(setorId.trim()).update(updates);
        }
    }
}
