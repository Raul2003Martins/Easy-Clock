package com.easyclock.app.activities;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.easyclock.app.R;
import com.easyclock.app.dao.AjustePontoDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.PontoDAO;
import com.easyclock.app.model.AjustePonto;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

public class SolicitacaoAjusteDetalheActivity extends AppCompatActivity {

    private TextView tvTituloDetalheAjuste;
    private TextView tvDataAjuste;
    private TextView tvHorarioAjuste;
    private TextView tvJustificativaAjuste;
    private MaterialButton btnConfirmarAjuste;
    private MaterialButton btnNaoConcederAjuste;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private AjustePontoDAO ajustePontoDAO;
    private PontoDAO pontoDAO;

    private String solicitacaoId;
    private String rhUid;
    private AjustePonto ajusteAtual;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_solicitacao_ajuste_detalhe);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        ajustePontoDAO = new AjustePontoDAO();
        pontoDAO = new PontoDAO();

        solicitacaoId = getIntent().getStringExtra("solicitacaoId");

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarSolicitacaoAjuste = findViewById(R.id.toolbarSolicitacaoAjuste);
        if (toolbarSolicitacaoAjuste != null) {
            toolbarSolicitacaoAjuste.setNavigationOnClickListener(v -> finish());
        }

        tvTituloDetalheAjuste = findViewById(R.id.tvTituloDetalheAjuste);
        tvDataAjuste = findViewById(R.id.tvDataAjuste);
        tvHorarioAjuste = findViewById(R.id.tvHorarioAjuste);
        tvJustificativaAjuste = findViewById(R.id.tvJustificativaAjuste);
        btnConfirmarAjuste = findViewById(R.id.btnConfirmarAjuste);
        btnNaoConcederAjuste = findViewById(R.id.btnNaoConcederAjuste);

        if (btnConfirmarAjuste != null) {
            btnConfirmarAjuste.setOnClickListener(v -> responderAjuste("APROVADO"));
        }

        if (btnNaoConcederAjuste != null) {
            btnNaoConcederAjuste.setOnClickListener(v -> responderAjuste("RECUSADO"));
        }
    }

    private void carregarEValidarRh() {
        rhUid = autenticacaoService.getUidAtual();
        if (rhUid == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        funcionarioDAO.buscarPorUid(rhUid)
                .addOnSuccessListener(func -> {
                    if (func == null || !"RH".equalsIgnoreCase(func.getPerfil()) || !"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode gerenciar solicitações.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    if (solicitacaoId != null) {
                        carregarSolicitacao();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Erro ao validar permissões de RH.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarSolicitacao() {
        ajustePontoDAO.buscarPorId(solicitacaoId)
                .addOnSuccessListener(a -> {
                    if (a == null) {
                        Toast.makeText(this, "Solicitação não encontrada.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    ajusteAtual = a;

                    if (tvTituloDetalheAjuste != null && a.getNomeFuncionario() != null) {
                        tvTituloDetalheAjuste.setText("Ajuste de Ponto - " + a.getNomeFuncionario());
                    }

                    if (tvDataAjuste != null) {
                        tvDataAjuste.setText(a.getDataExibicao() != null ? a.getDataExibicao() : a.getDataReferencia());
                    }

                    if (tvHorarioAjuste != null) {
                        String tipoStr = a.getTipoPonto() != null ? a.getTipoPonto() : "PONTO";
                        tvHorarioAjuste.setText(tipoStr + " às " + (a.getHorarioAjustado() != null ? a.getHorarioAjustado() : "--"));
                    }

                    if (tvJustificativaAjuste != null) {
                        tvJustificativaAjuste.setText(a.getMotivo() != null ? a.getMotivo() : "Sem motivo fornecido.");
                    }

                    if ("APROVADO".equalsIgnoreCase(a.getStatus()) || "RECUSADO".equalsIgnoreCase(a.getStatus())) {
                        if (btnConfirmarAjuste != null) btnConfirmarAjuste.setEnabled(false);
                        if (btnNaoConcederAjuste != null) btnNaoConcederAjuste.setEnabled(false);
                    } else if (rhUid != null && rhUid.equalsIgnoreCase(a.getFuncionarioId())) {
                        if (btnConfirmarAjuste != null) btnConfirmarAjuste.setEnabled(false);
                        if (btnNaoConcederAjuste != null) btnNaoConcederAjuste.setEnabled(false);
                        Toast.makeText(this, "A solicitação do próprio RH necessita da análise de outro RH autorizado da empresa.", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Erro ao carregar detalhes da solicitação.", Toast.LENGTH_SHORT).show());
    }

    private void responderAjuste(String novoStatus) {
        if (solicitacaoId == null || rhUid == null || ajusteAtual == null) return;

        String acaoStr = "APROVADO".equalsIgnoreCase(novoStatus) ? "aprovar" : "recusar";

        final EditText etObs = new EditText(this);
        etObs.setHint("Observações / Justificativa do RH");
        etObs.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        new AlertDialog.Builder(this)
                .setTitle("Confirmar " + acaoStr.substring(0, 1).toUpperCase() + acaoStr.substring(1))
                .setMessage("Digite uma observação para a decisão de " + acaoStr + " esta solicitação de ajuste:")
                .setView(etObs)
                .setPositiveButton("Confirmar", (dialog, which) -> {
                    String obsRh = etObs.getText() != null ? etObs.getText().toString().trim() : "";
                    String justificativaFinal = obsRh.isEmpty() ? "Decisão registrada pelo RH." : obsRh;

                    if (btnConfirmarAjuste != null) btnConfirmarAjuste.setEnabled(false);
                    if (btnNaoConcederAjuste != null) btnNaoConcederAjuste.setEnabled(false);

                    if ("APROVADO".equalsIgnoreCase(novoStatus)) {
                        pontoDAO.salvarAjustePontoAprovado(ajusteAtual, rhUid, justificativaFinal)
                                .addOnSuccessListener(unused -> {
                                    Toast.makeText(this, "Solicitação aprovada e registro de ponto efetivado com sucesso!", Toast.LENGTH_SHORT).show();
                                    setResult(RESULT_OK);
                                    finish();
                                })
                                .addOnFailureListener(e -> {
                                    if (btnConfirmarAjuste != null) btnConfirmarAjuste.setEnabled(true);
                                    if (btnNaoConcederAjuste != null) btnNaoConcederAjuste.setEnabled(true);
                                    Toast.makeText(this, "Falha ao efetivar ajuste no ponto: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                });
                    } else {
                        ajustePontoDAO.responderSolicitacao(solicitacaoId, rhUid, novoStatus, justificativaFinal)
                                .addOnSuccessListener(unused -> {
                                    Toast.makeText(this, "Solicitação de ajuste recusada com sucesso!", Toast.LENGTH_SHORT).show();
                                    setResult(RESULT_OK);
                                    finish();
                                })
                                .addOnFailureListener(e -> {
                                    if (btnConfirmarAjuste != null) btnConfirmarAjuste.setEnabled(true);
                                    if (btnNaoConcederAjuste != null) btnNaoConcederAjuste.setEnabled(true);
                                    Toast.makeText(this, "Falha ao registrar recusa: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                });
                    }
                })
                .setNegativeButton("Cancelar", null)
                .setCancelable(false)
                .show();
    }
}
