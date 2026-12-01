package com.easyclock.app.activities;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.AjustePontoAdapter;
import com.easyclock.app.dao.AjustePontoDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.model.AjustePonto;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AjustePontoActivity extends AppCompatActivity {

    private MaterialToolbar toolbarAjustePonto;
    private ProgressBar progressBarAjuste;
    private TextView tvEmptyStateAjustePonto;
    private RecyclerView rvHistoricoAjustePonto;
    private MaterialButton btnAbrirModalSolicitarAjuste;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private AjustePontoDAO ajustePontoDAO;

    private AjustePontoAdapter ajustePontoAdapter;

    private String uidFuncionario;
    private String empresaIdFuncionario;
    private String nomeFuncionario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ajuste_ponto);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        ajustePontoDAO = new AjustePontoDAO();

        inicializarComponentes();
        carregarEValidarUsuario();
    }

    private void inicializarComponentes() {
        toolbarAjustePonto = findViewById(R.id.toolbarAjustePonto);
        if (toolbarAjustePonto != null) {
            toolbarAjustePonto.setNavigationOnClickListener(v -> finish());
        }

        progressBarAjuste = findViewById(R.id.progressBarAjuste);
        tvEmptyStateAjustePonto = findViewById(R.id.tvEmptyStateAjustePonto);
        rvHistoricoAjustePonto = findViewById(R.id.rvHistoricoAjustePonto);
        btnAbrirModalSolicitarAjuste = findViewById(R.id.btnAbrirModalSolicitarAjuste);

        ajustePontoAdapter = new AjustePontoAdapter(this::exibirDetalhesSolicitacao);

        if (rvHistoricoAjustePonto != null) {
            rvHistoricoAjustePonto.setLayoutManager(new LinearLayoutManager(this));
            rvHistoricoAjustePonto.setAdapter(ajustePontoAdapter);
        }

        if (btnAbrirModalSolicitarAjuste != null) {
            btnAbrirModalSolicitarAjuste.setOnClickListener(v -> abrirModalSolicitarAjuste());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (uidFuncionario != null && empresaIdFuncionario != null) {
            carregarHistoricoSolicitacoesPessoais();
        }
    }

    private void carregarEValidarUsuario() {
        uidFuncionario = autenticacaoService.getUidAtual();
        if (uidFuncionario == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        exibirLoading(true);

        funcionarioDAO.buscarPorUid(uidFuncionario)
                .addOnSuccessListener(func -> {
                    if (func == null) {
                        exibirLoading(false);
                        finish();
                        return;
                    }

                    if ("DESLIGADO".equalsIgnoreCase(func.getStatus())) {
                        exibirLoading(false);
                        Toast.makeText(this, "Seu vínculo com a empresa foi encerrado. Entre em contato com o RH.", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    if (!"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        exibirLoading(false);
                        Toast.makeText(this, "Apenas funcionários ativos podem solicitar ajustes.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    nomeFuncionario = func.getNome();
                    empresaIdFuncionario = func.getEmpresaId();

                    carregarHistoricoSolicitacoesPessoais();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao validar usuário: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarHistoricoSolicitacoesPessoais() {
        if (uidFuncionario == null || empresaIdFuncionario == null) return;

        exibirLoading(true);

        ajustePontoDAO.listarPorFuncionarioEEmpresa(uidFuncionario, empresaIdFuncionario)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    List<AjustePonto> minhasSolicitacoes = lista != null ? lista : java.util.Collections.emptyList();
                    if (ajustePontoAdapter != null) {
                        ajustePontoAdapter.setLista(minhasSolicitacoes);
                    }

                    atualizarEmptyState(minhasSolicitacoes.isEmpty());
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar histórico de solicitações: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void abrirModalSolicitarAjuste() {
        if (uidFuncionario == null || empresaIdFuncionario == null) {
            Toast.makeText(this, "Aguarde o carregamento do perfil.", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_solicitar_ajuste_ponto, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etDataModal = dialogView.findViewById(R.id.etDataAjustePontoModal);
        AutoCompleteTextView actvTipoModal = dialogView.findViewById(R.id.actvTipoPontoAjusteModal);
        TextInputEditText etHorarioModal = dialogView.findViewById(R.id.etHorarioAjustePontoModal);
        TextInputEditText etMotivoModal = dialogView.findViewById(R.id.etMotivoAjustePontoModal);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarModalAjuste);
        MaterialButton btnEnviar = dialogView.findViewById(R.id.btnEnviarModalAjuste);

        final String[] dataReferenciaTecnica = {""};
        final String[] dataExibicao = {""};
        final String[] tipoPontoCodigo = {""};

        // Dropdown de Tipo de Marcação
        String[] opcoes = new String[]{"ENTRADA", "SAÍDA ALMOÇO", "RETORNO ALMOÇO", "SAÍDA FINAL"};
        ArrayAdapter<String> dropdownAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, opcoes);
        if (actvTipoModal != null) {
            actvTipoModal.setAdapter(dropdownAdapter);
            actvTipoModal.setOnItemClickListener((parent, view, position, id) -> {
                switch (position) {
                    case 0:
                        tipoPontoCodigo[0] = "ENTRADA";
                        break;
                    case 1:
                        tipoPontoCodigo[0] = "SAIDA_ALMOCO";
                        break;
                    case 2:
                        tipoPontoCodigo[0] = "RETORNO_ALMOCO";
                        break;
                    case 3:
                        tipoPontoCodigo[0] = "SAIDA";
                        break;
                    default:
                        tipoPontoCodigo[0] = "";
                        break;
                }
            });
        }

        // Date Picker
        if (etDataModal != null) {
            etDataModal.setOnClickListener(v -> {
                Calendar calendar = Calendar.getInstance();
                DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                        (view, year, monthOfYear, dayOfMonth) -> {
                            Calendar sel = Calendar.getInstance();
                            sel.set(year, monthOfYear, dayOfMonth, 0, 0, 0);

                            SimpleDateFormat sdfExib = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                            SimpleDateFormat sdfTec = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

                            dataExibicao[0] = sdfExib.format(sel.getTime());
                            dataReferenciaTecnica[0] = sdfTec.format(sel.getTime());

                            etDataModal.setText(dataExibicao[0]);
                            etDataModal.setError(null);
                        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));

                datePickerDialog.getDatePicker().setMaxDate(System.currentTimeMillis());
                datePickerDialog.show();
            });
        }

        // Time Picker
        if (etHorarioModal != null) {
            etHorarioModal.setOnClickListener(v -> {
                Calendar calendar = Calendar.getInstance();
                TimePickerDialog timePickerDialog = new TimePickerDialog(this,
                        (view, hourOfDay, minuteOfHour) -> {
                            String horarioFormatado = String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minuteOfHour);
                            etHorarioModal.setText(horarioFormatado);
                            etHorarioModal.setError(null);
                        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true);
                timePickerDialog.show();
            });
        }

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnEnviar != null) {
            btnEnviar.setOnClickListener(v -> {
                String dExib = etDataModal != null && etDataModal.getText() != null ? etDataModal.getText().toString().trim() : "";
                String horStr = etHorarioModal != null && etHorarioModal.getText() != null ? etHorarioModal.getText().toString().trim() : "";
                String motivoStr = etMotivoModal != null && etMotivoModal.getText() != null ? etMotivoModal.getText().toString().trim() : "";
                String tCodigo = tipoPontoCodigo[0];
                String dTec = dataReferenciaTecnica[0];

                if (dExib.isEmpty() || dTec.isEmpty()) {
                    if (etDataModal != null) etDataModal.setError("Selecione a data do ponto.");
                    return;
                }

                if (tCodigo.isEmpty()) {
                    if (actvTipoModal != null) actvTipoModal.setError("Selecione o tipo de marcação.");
                    return;
                }

                if (horStr.isEmpty() || !horStr.matches("^([01][0-9]|2[0-3]):[0-5][0-9]$")) {
                    if (etHorarioModal != null) etHorarioModal.setError("Horário inválido. Use HH:mm.");
                    return;
                }

                if (motivoStr.isEmpty() || motivoStr.length() < 10) {
                    if (etMotivoModal != null) etMotivoModal.setError("Informe uma justificativa com pelo menos 10 caracteres.");
                    return;
                }

                // Modal de Confirmação antes do Envio
                String tipoExib;
                if ("ENTRADA".equalsIgnoreCase(tCodigo)) tipoExib = "Entrada";
                else if ("SAIDA_ALMOCO".equalsIgnoreCase(tCodigo)) tipoExib = "Saída Almoço";
                else if ("RETORNO_ALMOCO".equalsIgnoreCase(tCodigo)) tipoExib = "Retorno Almoço";
                else tipoExib = "Saída Final";

                String confirmMsg = String.format(Locale.getDefault(),
                        "Resumo da Solicitação:\n• Data: %s\n• Tipo: %s\n• Horário: %s\n• Motivo: %s\n\nTem certeza de que deseja enviar esta solicitação de ajuste de ponto?",
                        dExib, tipoExib, horStr, motivoStr);

                new AlertDialog.Builder(this)
                        .setTitle("Confirmar solicitação")
                        .setMessage(confirmMsg)
                        .setPositiveButton("CONFIRMAR ENVIO", (cDialog, which) -> {
                            btnEnviar.setEnabled(false);
                            exibirLoading(true);

                            ajustePontoDAO.verificarExisteSolicitacaoPendente(uidFuncionario, dTec, tCodigo)
                                    .addOnSuccessListener(jaExiste -> {
                                        if (jaExiste) {
                                            exibirLoading(false);
                                            btnEnviar.setEnabled(true);
                                            new AlertDialog.Builder(this)
                                                    .setTitle("Solicitação Duplicada")
                                                    .setMessage("Você já possui uma solicitação de ajuste pendente para esta marcação nesta data. Aguarde a análise do RH.")
                                                    .setPositiveButton("OK", null)
                                                    .show();
                                            return;
                                        }

                                        AjustePonto ajuste = new AjustePonto();
                                        ajuste.setFuncionarioId(uidFuncionario);
                                        ajuste.setEmpresaId(empresaIdFuncionario);
                                        ajuste.setNomeFuncionario(nomeFuncionario != null ? nomeFuncionario : uidFuncionario);
                                        ajuste.setDataReferencia(dTec);
                                        ajuste.setDataExibicao(dExib);
                                        ajuste.setTipoPonto(tCodigo);
                                        ajuste.setHorarioAjustado(horStr);
                                        ajuste.setMotivo(motivoStr);

                                        ajustePontoDAO.criarSolicitacao(ajuste)
                                                .addOnSuccessListener(id -> {
                                                    exibirLoading(false);
                                                    dialog.dismiss();
                                                    Toast.makeText(this, "Solicitação de ajuste de ponto enviada com sucesso.", Toast.LENGTH_SHORT).show();
                                                    carregarHistoricoSolicitacoesPessoais();
                                                })
                                                .addOnFailureListener(e -> {
                                                    exibirLoading(false);
                                                    btnEnviar.setEnabled(true);
                                                    Toast.makeText(this, "Falha ao enviar solicitação: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                                });
                                    })
                                    .addOnFailureListener(e -> {
                                        exibirLoading(false);
                                        btnEnviar.setEnabled(true);
                                        Toast.makeText(this, "Erro de conexão: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                    });
                        })
                        .setNegativeButton("CANCELAR", null)
                        .show();
            });
        }

        dialog.show();
    }

    private void exibirDetalhesSolicitacao(AjustePonto a) {
        if (a == null) return;

        String dt = a.getDataExibicao() != null ? a.getDataExibicao() : a.getDataReferencia();
        String st = a.getStatus() != null ? a.getStatus().toUpperCase() : "PENDENTE";
        String hor = a.getHorarioAjustado() != null ? a.getHorarioAjustado() : "--:--";
        String mot = a.getMotivo() != null ? a.getMotivo() : "Sem justificativa.";

        String msg = String.format(Locale.getDefault(),
                "Status: %s\nData do Ponto: %s\nHorário Solicitado: %s\n\nJustificativa:\n%s",
                st, dt != null ? dt : "--", hor, mot);

        if ("RECUSADO".equalsIgnoreCase(st) && a.getRespostaRh() != null && !a.getRespostaRh().trim().isEmpty()) {
            msg += "\n\nMotivo da Recusa (RH):\n" + a.getRespostaRh().trim();
        }

        new AlertDialog.Builder(this)
                .setTitle("Detalhes do Ajuste de Ponto")
                .setMessage(msg)
                .setPositiveButton("FECHAR", null)
                .show();
    }

    private void exibirLoading(boolean carregando) {
        if (progressBarAjuste != null) {
            progressBarAjuste.setVisibility(carregando ? View.VISIBLE : View.GONE);
        }
        if (rvHistoricoAjustePonto != null) {
            rvHistoricoAjustePonto.setVisibility(carregando ? View.GONE : View.VISIBLE);
        }
        if (carregando && tvEmptyStateAjustePonto != null) {
            tvEmptyStateAjustePonto.setVisibility(View.GONE);
        }
    }

    private void atualizarEmptyState(boolean vazia) {
        if (tvEmptyStateAjustePonto != null) {
            tvEmptyStateAjustePonto.setText("Nenhuma solicitação de ajuste de ponto encontrada.");
            tvEmptyStateAjustePonto.setVisibility(vazia ? View.VISIBLE : View.GONE);
        }
    }
}
