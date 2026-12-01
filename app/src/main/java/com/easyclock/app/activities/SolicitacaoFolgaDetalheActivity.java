package com.easyclock.app.activities;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.easyclock.app.R;
import com.easyclock.app.dao.FeriasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

public class SolicitacaoFolgaDetalheActivity extends AppCompatActivity {

    private TextView tvTituloDetalheFerias;
    private TextView tvPeriodoSolicitado;
    private TextView tvObservacoesFolga;
    private MaterialButton btnConcederFolga;
    private MaterialButton btnNaoConcederFolga;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private FeriasDAO feriasDAO;

    private String solicitacaoId;
    private String rhUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_solicitacao_folga_detalhe);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        feriasDAO = new FeriasDAO();

        solicitacaoId = getIntent().getStringExtra("solicitacaoId");

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarSolicitacaoFolga = findViewById(R.id.toolbarSolicitacaoFolga);
        if (toolbarSolicitacaoFolga != null) {
            toolbarSolicitacaoFolga.setNavigationOnClickListener(v -> finish());
        }

        tvTituloDetalheFerias = findViewById(R.id.tvTituloDetalheFerias);
        tvPeriodoSolicitado = findViewById(R.id.tvPeriodoSolicitado);
        tvObservacoesFolga = findViewById(R.id.tvObservacoesFolga);
        btnConcederFolga = findViewById(R.id.btnConcederFolga);
        btnNaoConcederFolga = findViewById(R.id.btnNaoConcederFolga);

        if (btnConcederFolga != null) {
            btnConcederFolga.setOnClickListener(v -> responderFerias("APROVADO"));
        }

        if (btnNaoConcederFolga != null) {
            btnNaoConcederFolga.setOnClickListener(v -> responderFerias("RECUSADO"));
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
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode gerenciar solicitações de férias.", Toast.LENGTH_SHORT).show();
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
        feriasDAO.buscarPorId(solicitacaoId)
                .addOnSuccessListener(f -> {
                    if (f == null) {
                        Toast.makeText(this, "Solicitação de férias não encontrada.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    if ("ABONO_PECUNIARIO".equalsIgnoreCase(f.getTipoSolicitacao())) {
                        if (tvTituloDetalheFerias != null) {
                            tvTituloDetalheFerias.setText("Venda de Férias (Abono) - " + (f.getNomeFuncionario() != null ? f.getNomeFuncionario() : "Colaborador"));
                        }
                        if (tvPeriodoSolicitado != null) {
                            String per = f.getPeriodoAquisitivo() != null ? f.getPeriodoAquisitivo() : f.getDataInicioExibicao();
                            tvPeriodoSolicitado.setText("Período Aquisitivo: " + (per != null ? per : "--") + " (" + f.getQuantidadeDias() + " dias a converter)");
                        }
                    } else {
                        if (tvTituloDetalheFerias != null && f.getNomeFuncionario() != null) {
                            tvTituloDetalheFerias.setText("Férias - " + f.getNomeFuncionario());
                        }
                        if (tvPeriodoSolicitado != null) {
                            String inicio = f.getDataInicioExibicao() != null ? f.getDataInicioExibicao() : f.getDataInicio();
                            String fim = f.getDataFimExibicao() != null ? f.getDataFimExibicao() : f.getDataFim();
                            tvPeriodoSolicitado.setText(inicio + " até " + fim + " (" + f.getQuantidadeDias() + " dias)");
                        }
                    }

                    if (tvObservacoesFolga != null) {
                        tvObservacoesFolga.setText(f.getObservacoes() != null && !f.getObservacoes().trim().isEmpty() ? f.getObservacoes() : "Sem observações fornecidas.");
                    }

                    if ("APROVADO".equalsIgnoreCase(f.getStatus()) || "RECUSADO".equalsIgnoreCase(f.getStatus())) {
                        if (btnConcederFolga != null) btnConcederFolga.setEnabled(false);
                        if (btnNaoConcederFolga != null) btnNaoConcederFolga.setEnabled(false);
                    } else if (rhUid != null && rhUid.equalsIgnoreCase(f.getFuncionarioId())) {
                        if (btnConcederFolga != null) btnConcederFolga.setEnabled(false);
                        if (btnNaoConcederFolga != null) btnNaoConcederFolga.setEnabled(false);
                        Toast.makeText(this, "A solicitação do próprio RH necessita da análise de outro RH autorizado da empresa.", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Erro ao carregar solicitação de férias.", Toast.LENGTH_SHORT).show());
    }

    private void responderFerias(String novoStatus) {
        if (solicitacaoId == null || rhUid == null) return;

        String acaoStr = "APROVADO".equalsIgnoreCase(novoStatus) ? "aprovar" : "recusar";

        final EditText etObs = new EditText(this);
        etObs.setHint("Observações / Justificativa do RH");
        etObs.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        new AlertDialog.Builder(this)
                .setTitle("Confirmar " + acaoStr.substring(0, 1).toUpperCase() + acaoStr.substring(1) + " Férias")
                .setMessage("Digite uma observação do RH para " + acaoStr + " esta solicitação de férias:")
                .setView(etObs)
                .setPositiveButton("Confirmar", (dialog, which) -> {
                    String obsRh = etObs.getText() != null ? etObs.getText().toString().trim() : "";

                    if (btnConcederFolga != null) btnConcederFolga.setEnabled(false);
                    if (btnNaoConcederFolga != null) btnNaoConcederFolga.setEnabled(false);

                    feriasDAO.responderSolicitacao(solicitacaoId, rhUid, novoStatus, obsRh.isEmpty() ? "Decisão de férias registrada pelo RH." : obsRh)
                            .addOnSuccessListener(unused -> {
                                String msg = "APROVADO".equalsIgnoreCase(novoStatus) ?
                                        "Solicitação de férias aprovada com sucesso!" : "Solicitação de férias recusada com sucesso!";
                                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                if (btnConcederFolga != null) btnConcederFolga.setEnabled(true);
                                if (btnNaoConcederFolga != null) btnNaoConcederFolga.setEnabled(true);
                                Toast.makeText(this, "Falha ao registrar resposta: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .setNegativeButton("Cancelar", null)
                .setCancelable(false)
                .show();
    }
}
