package com.easyclock.app.dao;

import com.easyclock.app.model.Holerite;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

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

        String docId = holerite.getFuncionarioId().trim() + "_" + holerite.getAnoReferencia() + "_" + holerite.getMesReferencia();
        DocumentReference docRef = db.collection(COLECAO).document(docId);
        holerite.setId(docId);

        android.util.Log.d("HOLERITE_DEBUG", String.format(
                "Iniciando gravacao no Firestore: holerites/%s | Funcionario: %s | Empresa: %s | RH: %s",
                docId, holerite.getFuncionarioId(), holerite.getEmpresaId(), holerite.getRhUid()
        ));

        return docRef.set(holerite).continueWith(task -> {
            if (!task.isSuccessful()) {
                Exception exc = task.getException();
                android.util.Log.e("HOLERITE_DEBUG", String.format(
                        "HOLERITE_DEBUG: Falha ao executar SET em holerites/%s: %s | Mensagem: %s",
                        docId, exc != null ? exc.getClass().getSimpleName() : "UnknownEx",
                        exc != null ? exc.getMessage() : "Sem mensagem"
                ), exc);
                throw task.getException();
            }
            android.util.Log.d("HOLERITE_DEBUG", "Sucesso ao gravar holerites/" + docId);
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
                    return doc != null && doc.exists();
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
                        if (h != null) {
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
}
