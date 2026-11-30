package com.easyclock.app.activities;

import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.HistoricoBancoHorasAdapter;
import com.easyclock.app.dao.BancoHorasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.HistoricoBancoHorasDAO;
import com.easyclock.app.model.Funcionario;
import com.easyclock.app.model.HistoricoBancoHoras;
import com.easyclock.app.service.AutenticacaoService;
import com.easyclock.app.service.BancoHorasService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BancoHorasRhActivity extends AppCompatActivity {

    private ProgressBar progressBarBancoHorasRh;
    private TextView tvNomeFuncionarioBancoRh;
    private TextView tvSaldoAtualRh;
    private MaterialButton btnAjustarSaldoRh;
    private RecyclerView rvHistoricoBancoRh;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private BancoHorasDAO bancoHorasDAO;
    private HistoricoBancoHorasDAO historicoBancoHorasDAO;

    private String rhUid;
    private String empresaIdRh;
    private String targetFuncionarioUid;

    private Funcionario funcionarioSelecionado;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_banco_horas_rh);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        bancoHorasDAO = new BancoHorasDAO();
        historicoBancoHorasDAO = new HistoricoBancoHorasDAO();

        if (getIntent() != null && getIntent().hasExtra("funcionarioUid")) {
            targetFuncionarioUid = getIntent().getStringExtra("funcionarioUid");
        }

        if (targetFuncionarioUid == null || targetFuncionarioUid.trim().isEmpty()) {
            Toast.makeText(this, "Funcionário não especificado para a gestão do banco de horas.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarBancoHorasRh = findViewById(R.id.toolbarBancoHorasRh);
        if (toolbarBancoHorasRh != null) {
            toolbarBancoHorasRh.setNavigationOnClickListener(v -> finish());
        }

        progressBarBancoHorasRh = findViewById(R.id.progressBarBancoHorasRh);
        tvNomeFuncionarioBancoRh = findViewById(R.id.tvNomeFuncionarioBancoRh);
        tvSaldoAtualRh = findViewById(R.id.tvSaldoAtualRh);
        btnAjustarSaldoRh = findViewById(R.id.btnAjustarSaldoRh);
        rvHistoricoBancoRh = findViewById(R.id.rvHistoricoBancoRh);

        if (rvHistoricoBancoRh != null) {
            rvHistoricoBancoRh.setLayoutManager(new LinearLayoutManager(this));
        }

        if (btnAjustarSaldoRh != null) {
            btnAjustarSaldoRh.setOnClickListener(v -> exibirDialogoAjusteManual());
            btnAjustarSaldoRh.setOnLongClickListener(v -> {
                verificarERecuperarSaldoInconsistente();
                return true;
            });
        }
    }

    private void carregarEValidarRh() {
        rhUid = autenticacaoService.getUidAtual();
        if (rhUid == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.VISIBLE);

        funcionarioDAO.buscarPorUid(rhUid)
                .addOnSuccessListener(funcRh -> {
                    if (funcRh == null || !"RH".equalsIgnoreCase(funcRh.getPerfil()) || !"ATIVO".equalsIgnoreCase(funcRh.getStatus())) {
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode gerenciar banco de horas.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    empresaIdRh = funcRh.getEmpresaId();
                    carregarFuncionarioAlvo();
                })
                .addOnFailureListener(e -> {
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                    Toast.makeText(this, "Erro ao validar permissões.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarFuncionarioAlvo() {
        funcionarioDAO.buscarPorUid(targetFuncionarioUid)
                .addOnSuccessListener(f -> {
                    if (f == null || !"ATIVO".equalsIgnoreCase(f.getStatus()) || !empresaIdRh.equalsIgnoreCase(f.getEmpresaId())) {
                        if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                        Toast.makeText(this, "Funcionário não encontrado ou não pertence a esta empresa.", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    funcionarioSelecionado = f;

                    if (tvNomeFuncionarioBancoRh != null) {
                        tvNomeFuncionarioBancoRh.setText("Colaborador: " + (f.getNome() != null ? f.getNome() : f.getUid()));
                    }

                    if (rhUid != null && rhUid.equalsIgnoreCase(targetFuncionarioUid)) {
                        if (btnAjustarSaldoRh != null) btnAjustarSaldoRh.setEnabled(false);
                    } else {
                        if (btnAjustarSaldoRh != null) btnAjustarSaldoRh.setEnabled(true);
                    }

                    carregarDadosBancoDoFuncionario();
                })
                .addOnFailureListener(e -> {
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                    Toast.makeText(this, "Erro ao carregar colaborador.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarDadosBancoDoFuncionario() {
        if (funcionarioSelecionado == null) return;

        String fUid = funcionarioSelecionado.getUid();
        if (tvSaldoAtualRh != null) tvSaldoAtualRh.setText("--:--");
        if (rvHistoricoBancoRh != null) rvHistoricoBancoRh.setAdapter(null);
        if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.VISIBLE);

        bancoHorasDAO.buscarPorFuncionario(fUid)
                .addOnSuccessListener(bh -> {
                    if (tvSaldoAtualRh != null) {
                        if (bh == null) {
                            tvSaldoAtualRh.setText("00:00");
                            tvSaldoAtualRh.setTextColor(getResources().getColor(R.color.text_secondary));
                        } else {
                            long saldo = bh.getSaldoTotalMinutos();
                            tvSaldoAtualRh.setText(BancoHorasService.formatarMinutosParaHoraString(saldo));
                            if (saldo > 0) {
                                tvSaldoAtualRh.setTextColor(getResources().getColor(R.color.primary));
                            } else if (saldo < 0) {
                                tvSaldoAtualRh.setTextColor(getResources().getColor(R.color.button_danger));
                            } else {
                                tvSaldoAtualRh.setTextColor(getResources().getColor(R.color.text_secondary));
                            }
                        }
                    }

                    carregarHistoricoDoFuncionario(fUid);
                })
                .addOnFailureListener(e -> {
                    Log.e("BancoHorasRhActivity", "Erro ao consultar saldo para UID " + fUid, e);
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                    Toast.makeText(this, "Erro ao consultar saldo.", Toast.LENGTH_SHORT).show();
                });
    }

    private void carregarHistoricoDoFuncionario(String fUid) {
        historicoBancoHorasDAO.listarPorEmpresaEFuncionario(empresaIdRh, fUid)
                .addOnSuccessListener(lista -> {
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);

                    if (rvHistoricoBancoRh != null) {
                        HistoricoBancoHorasAdapter adapter = new HistoricoBancoHorasAdapter(lista);
                        rvHistoricoBancoRh.setAdapter(adapter);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("BancoHorasRhActivity", "Erro ao carregar lançamentos para empresa " + empresaIdRh + " e UID " + fUid, e);
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                    Toast.makeText(this, "Erro ao carregar lançamentos do colaborador.", Toast.LENGTH_SHORT).show();
                });
    }

    private void verificarERecuperarSaldoInconsistente() {
        if (funcionarioSelecionado == null || targetFuncionarioUid == null || empresaIdRh == null || rhUid == null) return;

        final String capturedTargetUid = targetFuncionarioUid;
        final String capturedEmpresaIdRh = empresaIdRh;
        final String capturedRhUid = rhUid;
        final String capturedNome = funcionarioSelecionado.getNome() != null ? funcionarioSelecionado.getNome() : targetFuncionarioUid;

        if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.VISIBLE);

        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("bancoHoras")
                .document(capturedTargetUid)
                .get(com.google.firebase.firestore.Source.SERVER)
                .addOnSuccessListener(bhSnap -> {
                    long saldoAtualConsolidado = 0;
                    long versaoAnteriorEsperada = 0;

                    if (bhSnap.exists()) {
                        Long sVal = bhSnap.getLong("saldoTotalMinutos");
                        if (sVal != null) saldoAtualConsolidado = sVal;
                        Long vVal = bhSnap.getLong("versaoFinanceira");
                        if (vVal != null) versaoAnteriorEsperada = vVal;
                    }

                    final long finalSaldoAtual = saldoAtualConsolidado;
                    final long finalVersaoEsperada = versaoAnteriorEsperada;

                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection("historicoBancoHoras")
                            .whereEqualTo("empresaId", capturedEmpresaIdRh)
                            .whereEqualTo("funcionarioId", capturedTargetUid)
                            .get(com.google.firebase.firestore.Source.SERVER)
                            .addOnSuccessListener(histQuery -> {
                                if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);

                                long somaRealHistorico = 0;
                                if (histQuery != null && !histQuery.isEmpty()) {
                                    for (com.google.firebase.firestore.QueryDocumentSnapshot doc : histQuery) {
                                        HistoricoBancoHoras h = doc.toObject(HistoricoBancoHoras.class);
                                        if (h != null) {
                                            somaRealHistorico += h.getMinutosSaldo();
                                        }
                                    }
                                }

                                final long finalSoma = somaRealHistorico;
                                long diferenca = finalSoma - finalSaldoAtual;

                                if (diferenca == 0) {
                                    new AlertDialog.Builder(this)
                                            .setTitle("Diagnóstico de Saldo")
                                            .setMessage("O saldo consolidado de " + capturedNome + " (" +
                                                    BancoHorasService.formatarMinutosParaHoraString(finalSaldoAtual) +
                                                    ") já está 100% consistente com a soma de seu histórico.")
                                            .setPositiveButton("OK", null)
                                            .show();
                                } else {
                                    String msg = String.format(java.util.Locale.getDefault(), "Diagnóstico Financeiro do Servidor:\nColaborador: %s\n\n" +
                                                    "• Saldo Consolidado Atual: %s\n" +
                                                    "• Saldo Correto pelo Histórico: %s\n" +
                                                    "• Ajuste Delta de Recuperação: %s\n" +
                                                    "• Versão Financeira do Servidor: v%d\n\n" +
                                                    "Deseja aplicar a recuperação atômica transacional?",
                                            capturedNome,
                                            BancoHorasService.formatarMinutosParaHoraString(finalSaldoAtual),
                                            BancoHorasService.formatarMinutosParaHoraString(finalSoma),
                                            BancoHorasService.formatarMinutosParaHoraString(diferenca),
                                            finalVersaoEsperada);

                                    new AlertDialog.Builder(this)
                                            .setTitle("Recuperação Administrativa de Saldo")
                                            .setMessage(msg)
                                            .setPositiveButton("EXECUTAR RECUPERAÇÃO", (dialog, which) -> {
                                                if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.VISIBLE);
                                                bancoHorasDAO.executarRecuperacaoSaldosInconsistentesRh(capturedRhUid, capturedEmpresaIdRh, capturedTargetUid, finalVersaoEsperada)
                                                        .addOnSuccessListener(v -> {
                                                            Toast.makeText(this, "Saldo recuperado com sucesso!", Toast.LENGTH_SHORT).show();
                                                            carregarDadosBancoDoFuncionario();
                                                        })
                                                        .addOnFailureListener(e -> {
                                                            if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                                                            Toast.makeText(this, "Falha na recuperação: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                                        });
                                            })
                                            .setNegativeButton("CANCELAR", null)
                                            .show();
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                                Toast.makeText(this, "Erro ao consultar histórico do servidor.", Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                    Toast.makeText(this, "Erro ao consultar saldo consolidado do servidor.", Toast.LENGTH_SHORT).show();
                });
    }

    public static long converterAjusteStringParaMinutos(String input) throws IllegalArgumentException {
        if (input == null || input.trim().isEmpty()) {
            throw new IllegalArgumentException("Informe a quantidade de horas e minutos do ajuste.");
        }
        String str = input.trim();
        Pattern p = Pattern.compile("^([+-])([0-9]{2,3})[hH]([0-5][0-9])$");
        Matcher m = p.matcher(str);

        if (!m.matches() || m.group(1) == null || m.group(2) == null || m.group(3) == null) {
            throw new IllegalArgumentException("Formato inválido. Use o padrão obrigatório +HHhMM ou -HHhMM (ex: +08h00 ou -02h30).");
        }

        String sinalStr = m.group(1);
        int horas = Integer.parseInt(m.group(2));
        int minutos = Integer.parseInt(m.group(3));

        long totalMins = (horas * 60L) + minutos;
        if ("-".equals(sinalStr)) {
            totalMins = -totalMins;
        }

        if (totalMins == 0) {
            throw new IllegalArgumentException("O ajuste deve ser diferente de zero (+00h00).");
        }

        return totalMins;
    }

    private void exibirDialogoAjusteManual() {
        if (funcionarioSelecionado == null) {
            Toast.makeText(this, "Nenhum colaborador selecionado.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (rhUid != null && rhUid.equalsIgnoreCase(funcionarioSelecionado.getUid())) {
            Toast.makeText(this, "O RH não tem permissão para alterar seu próprio banco de horas.", Toast.LENGTH_LONG).show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 16);

        EditText etAjusteFormatado = new EditText(this);
        etAjusteFormatado.setHint("Ajuste (+08h00 ou -02h30)");
        etAjusteFormatado.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(etAjusteFormatado);

        EditText etJustificativa = new EditText(this);
        etJustificativa.setHint("Justificativa obrigatória do RH");
        etJustificativa.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        layout.addView(etJustificativa);

        new AlertDialog.Builder(this)
                .setTitle("Ajustar Saldo de " + funcionarioSelecionado.getNome())
                .setMessage("Informe o ajuste no formato +HHhMM ou -HHhMM (ex: +08h00 ou -02h30) e o motivo:")
                .setView(layout)
                .setPositiveButton("CONFIRMAR AJUSTE", (dialog, which) -> {
                    String ajusteStr = etAjusteFormatado.getText().toString().trim();
                    String motivo = etJustificativa.getText().toString().trim();

                    long mins = 0;
                    try {
                        mins = converterAjusteStringParaMinutos(ajusteStr);
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                        return;
                    }

                    if (motivo.isEmpty() || motivo.length() < 5) {
                        Toast.makeText(this, "Informe uma justificativa válida com pelo menos 5 caracteres.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (btnAjustarSaldoRh != null) btnAjustarSaldoRh.setEnabled(false);
                    if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.VISIBLE);

                    final long finalMins = mins;
                    historicoBancoHorasDAO.registrarAjusteManualRh(funcionarioSelecionado.getUid(), empresaIdRh, rhUid, finalMins, motivo)
                            .addOnSuccessListener(unused -> {
                                if (btnAjustarSaldoRh != null) btnAjustarSaldoRh.setEnabled(true);
                                Toast.makeText(this, "Ajuste de banco de horas registrado com sucesso!", Toast.LENGTH_SHORT).show();
                                carregarDadosBancoDoFuncionario();
                            })
                            .addOnFailureListener(e -> {
                                if (btnAjustarSaldoRh != null) btnAjustarSaldoRh.setEnabled(true);
                                if (progressBarBancoHorasRh != null) progressBarBancoHorasRh.setVisibility(View.GONE);
                                Toast.makeText(this, "Falha ao registrar ajuste: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .setNegativeButton("CANCELAR", null)
                .show();
    }
}
