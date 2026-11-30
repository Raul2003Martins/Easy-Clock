package com.easyclock.app.dao;

import com.easyclock.app.model.BancoHoras;
import com.easyclock.app.model.HistoricoBancoHoras;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BancoHorasDAO {

    private static final String COLECAO = "bancoHoras";
    private final FirebaseFirestore db;

    public BancoHorasDAO() {
        db = FirebaseFirestore.getInstance();
    }

    public Task<BancoHoras> buscarPorFuncionario(String uid) {
        if (uid == null || uid.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("UID do funcionário inválido."));
        }

        return db.collection(COLECAO).document(uid.trim()).get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    DocumentSnapshot doc = task.getResult();
                    if (!doc.exists()) {
                        BancoHoras vazio = new BancoHoras();
                        vazio.setFuncionarioId(uid.trim());
                        vazio.setSaldoTotalMinutos(0);
                        vazio.setTotalPositivasMinutos(0);
                        vazio.setTotalNegativasMinutos(0);
                        return vazio;
                    }
                    BancoHoras bh = doc.toObject(BancoHoras.class);
                    if (bh != null) {
                        bh.setFuncionarioId(doc.getId());
                    }
                    return bh;
                });
    }

    public Task<List<BancoHoras>> listarPorEmpresa(String empresaId) {
        if (empresaId == null || empresaId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("empresaId inválido."));
        }

        return db.collection(COLECAO)
                .whereEqualTo("empresaId", empresaId.trim())
                .get()
                .continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<BancoHoras> lista = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        BancoHoras bh = doc.toObject(BancoHoras.class);
                        if (bh != null) {
                            bh.setFuncionarioId(doc.getId());
                            lista.add(bh);
                        }
                    }
                    return lista;
                });
    }

    /**
     * Executa a recuperação financeira pontual do saldo de um funcionário sob solicitação direta do RH.
     * Consulta obrigatoriamente diretamente no SERVIDOR (Source.SERVER), soma atômica e individualmente
     * todos os documentos de historicoBancoHoras da empresa para o funcionário,
     * e valida rigorosamente a versaoFinanceira na transação para evitar alterações concorrentes.
     */
    public Task<Void> executarRecuperacaoSaldosInconsistentesRh(
            String rhUid,
            String empresaId,
            String targetUid,
            long versaoAnteriorEsperada) {

        if (rhUid == null || empresaId == null || targetUid == null ||
                rhUid.trim().isEmpty() || empresaId.trim().isEmpty() || targetUid.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Parâmetros inválidos para recuperação financeira."));
        }

        String uid = targetUid.trim();
        String empId = empresaId.trim();

        if (rhUid.trim().equals(uid)) {
            return Tasks.forException(new IllegalArgumentException("O RH não tem permissão para recuperar seu próprio banco de horas."));
        }

        return db.collection("historicoBancoHoras")
                .whereEqualTo("empresaId", empId)
                .whereEqualTo("funcionarioId", uid)
                .get(Source.SERVER)
                .continueWithTask(tHist -> {
                    if (!tHist.isSuccessful()) {
                        return Tasks.forException(tHist.getException() != null
                                ? tHist.getException()
                                : new IllegalStateException("Falha ao consultar histórico do servidor."));
                    }

                    if (tHist.getResult() == null || tHist.getResult().isEmpty()) {
                        return Tasks.forException(new IllegalStateException("Histórico de banco de horas não encontrado no servidor. Recuperação cancelada para evitar perda de dados."));
                    }

                    long sumReal = 0;
                    long sumPos = 0;
                    long sumNeg = 0;

                    for (QueryDocumentSnapshot doc : tHist.getResult()) {
                        HistoricoBancoHoras h = doc.toObject(HistoricoBancoHoras.class);
                        long s = h.getMinutosSaldo();
                        sumReal += s;
                        if (s > 0) {
                            sumPos += s;
                        } else if (s < 0) {
                            sumNeg += Math.abs(s);
                        }
                    }

                    final long finalSomaReal = sumReal;
                    final long finalPositivas = sumPos;
                    final long finalNegativas = sumNeg;

                    return db.runTransaction(transaction -> {
                        DocumentReference bhRef = db.collection(COLECAO).document(uid);
                        DocumentSnapshot bhSnap = transaction.get(bhRef);

                        long saldoAtualConsolidado = 0;
                        long versaoAtualNaTransacao = 0;

                        if (bhSnap.exists()) {
                            Long sVal = bhSnap.getLong("saldoTotalMinutos");
                            if (sVal != null) saldoAtualConsolidado = sVal;

                            Long vVal = bhSnap.getLong("versaoFinanceira");
                            if (vVal != null) versaoAtualNaTransacao = vVal;
                        }

                        if (versaoAtualNaTransacao != versaoAnteriorEsperada) {
                            throw new IllegalStateException("O banco de horas do colaborador foi alterado por outra operação. Por favor, realize um novo diagnóstico.");
                        }

                        long deltaDiferenca = finalSomaReal - saldoAtualConsolidado;

                        if (deltaDiferenca != 0 || !bhSnap.exists()) {
                            Map<String, Object> bhUp = new HashMap<>();
                            bhUp.put("funcionarioId", uid);
                            bhUp.put("empresaId", empId);
                            bhUp.put("saldoTotalMinutos", finalSomaReal);
                            bhUp.put("totalPositivasMinutos", finalPositivas);
                            bhUp.put("totalNegativasMinutos", finalNegativas);
                            bhUp.put("versaoFinanceira", versaoAtualNaTransacao + 1L);
                            bhUp.put("atualizadoEm", FieldValue.serverTimestamp());

                            DocumentReference auditRef = db.collection("auditoriaAprovacoes").document();
                            Map<String, Object> auditData = new HashMap<>();
                            auditData.put("id", auditRef.getId());
                            auditData.put("rhUid", rhUid.trim());
                            auditData.put("empresaId", empId);
                            auditData.put("targetUid", uid);
                            auditData.put("tipo", "RECUPERACAO_SALDO_INCONSISTENTE");
                            auditData.put("saldoAnterior", saldoAtualConsolidado);
                            auditData.put("saldoCorrigido", finalSomaReal);
                            auditData.put("diferencaAplicada", deltaDiferenca);
                            auditData.put("versaoAnterior", versaoAtualNaTransacao);
                            auditData.put("novaVersao", versaoAtualNaTransacao + 1L);
                            auditData.put("dataCriacao", FieldValue.serverTimestamp());

                            transaction.set(auditRef, auditData);
                            transaction.set(bhRef, bhUp, SetOptions.merge());
                        }

                        return null;
                    });
                });
    }
}
