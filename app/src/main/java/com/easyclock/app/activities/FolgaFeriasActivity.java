package com.easyclock.app.activities;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.easyclock.app.R;
import com.easyclock.app.dao.FeriasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.model.Ferias;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class FolgaFeriasActivity extends AppCompatActivity {

    private ProgressBar progressBarFerias;
    private TextInputEditText etDataInicioFerias;
    private TextInputEditText etDataFimFerias;
    private TextView tvQuantidadeDiasFerias;
    private TextInputEditText etObservacoesFerias;
    private MaterialButton btnSolicitarFolgaFerias;
    private MaterialButton btnSolicitarVendaFerias;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private FeriasDAO feriasDAO;

    private String uidFuncionario;
    private String empresaIdFuncionario;
    private String nomeFuncionario;

    private String dataInicioTecnica = ""; // YYYY-MM-DD
    private String dataInicioExibicao = ""; // dd/MM/yyyy
    private String dataFimTecnica = "";    // YYYY-MM-DD
    private String dataFimExibicao = "";    // dd/MM/yyyy
    private int quantidadeDiasCalculada = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_folga_ferias);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        feriasDAO = new FeriasDAO();

        inicializarComponentes();
        carregarDadosUsuario();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarFolgaFerias = findViewById(R.id.toolbarFolgaFerias);
        if (toolbarFolgaFerias != null) {
            toolbarFolgaFerias.setNavigationOnClickListener(v -> finish());
        }

        progressBarFerias = findViewById(R.id.progressBarFerias);
        etDataInicioFerias = findViewById(R.id.etDataInicioFerias);
        etDataFimFerias = findViewById(R.id.etDataFimFerias);
        tvQuantidadeDiasFerias = findViewById(R.id.tvQuantidadeDiasFerias);
        etObservacoesFerias = findViewById(R.id.etObservacoesFerias);
        btnSolicitarFolgaFerias = findViewById(R.id.btnSolicitarFolgaFerias);
        btnSolicitarVendaFerias = findViewById(R.id.btnSolicitarVendaFerias);

        configurarListeners();
    }

    private void configurarListeners() {
        if (etDataInicioFerias != null) {
            etDataInicioFerias.setOnClickListener(v -> exibirDatePicker(true));
        }

        if (etDataFimFerias != null) {
            etDataFimFerias.setOnClickListener(v -> exibirDatePicker(false));
        }

        if (btnSolicitarFolgaFerias != null) {
            btnSolicitarFolgaFerias.setOnClickListener(v -> validarEEnviarSolicitacaoFerias());
        }

        if (btnSolicitarVendaFerias != null) {
            btnSolicitarVendaFerias.setOnClickListener(v -> abrirDialogoSolicitarVendaFerias());
        }
    }

    private void abrirDialogoSolicitarVendaFerias() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_venda_ferias, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        com.google.android.material.textfield.TextInputEditText etPeriodo = dialogView.findViewById(R.id.etPeriodoAquisitivo);
        com.google.android.material.textfield.TextInputEditText etDias = dialogView.findViewById(R.id.etQuantidadeDiasVenda);
        com.google.android.material.textfield.TextInputEditText etObs = dialogView.findViewById(R.id.etObservacoesVenda);
        com.google.android.material.button.MaterialButton btnConfirmar = dialogView.findViewById(R.id.btnConfirmarVendaFerias);
        com.google.android.material.button.MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarVendaFerias);

        int anoAtual = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        if (etPeriodo != null) {
            etPeriodo.setText(String.format(Locale.getDefault(), "%d/%d", anoAtual - 1, anoAtual));
        }

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirmar != null) {
            btnConfirmar.setOnClickListener(v -> {
                String periodoStr = etPeriodo != null && etPeriodo.getText() != null ? etPeriodo.getText().toString().trim() : "";
                String diasStr = etDias != null && etDias.getText() != null ? etDias.getText().toString().trim() : "";
                String obsStr = etObs != null && etObs.getText() != null ? etObs.getText().toString().trim() : "";

                if (periodoStr.isEmpty()) {
                    Toast.makeText(this, "Informe o período aquisitivo de referência.", Toast.LENGTH_SHORT).show();
                    return;
                }

                int dias = 10;
                try {
                    dias = Integer.parseInt(diasStr);
                } catch (Exception e) {
                    Toast.makeText(this, "Quantidade de dias inválida. Informe um valor de 1 a 10.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (dias <= 0 || dias > 10) {
                    Toast.makeText(this, "A quantidade de dias a converter em abono deve ser entre 1 e 10 dias.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (obsStr.isEmpty()) {
                    obsStr = "Solicitação de abono pecuniário (" + dias + " dias) referente ao período " + periodoStr + ".";
                }

                String dataAtualTecnica = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(new java.util.Date());

                Ferias ferias = new Ferias();
                ferias.setFuncionarioId(uidFuncionario);
                ferias.setEmpresaId(empresaIdFuncionario);
                ferias.setNomeFuncionario(nomeFuncionario);
                ferias.setTipoSolicitacao("ABONO_PECUNIARIO");
                ferias.setPeriodoAquisitivo(periodoStr);
                ferias.setDataInicio(dataAtualTecnica);
                ferias.setDataFim(dataAtualTecnica);
                ferias.setDataInicioExibicao(periodoStr);
                ferias.setDataFimExibicao(dias + " dias (Abono)");
                ferias.setQuantidadeDias(dias);
                ferias.setObservacoes(obsStr);

                dialog.dismiss();

                if (progressBarFerias != null) progressBarFerias.setVisibility(View.VISIBLE);

                feriasDAO.verificarExisteSolicitacaoAbonoPendente(uidFuncionario, periodoStr)
                        .addOnSuccessListener(existe -> {
                            if (Boolean.TRUE.equals(existe)) {
                                if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                                Toast.makeText(this, "Já existe uma solicitação de venda de férias pendente para este período aquisitivo (" + periodoStr + ").", Toast.LENGTH_LONG).show();
                                return;
                            }

                            feriasDAO.criarSolicitacao(ferias)
                                    .addOnSuccessListener(id -> {
                                        if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                                        Toast.makeText(this, "Solicitação de venda de férias enviada com sucesso ao RH!", Toast.LENGTH_LONG).show();
                                        finish();
                                    })
                                    .addOnFailureListener(e -> {
                                        if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                                        Toast.makeText(this, "Falha ao enviar solicitação de abono: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                    });
                        })
                        .addOnFailureListener(e -> {
                            if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                            Toast.makeText(this, "Erro ao verificar solicitações anteriores: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                        });
            });
        }

        dialog.show();
    }

    private void carregarDadosUsuario() {
        uidFuncionario = autenticacaoService.getUidAtual();
        if (uidFuncionario == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (progressBarFerias != null) progressBarFerias.setVisibility(View.VISIBLE);

        funcionarioDAO.buscarPorUid(uidFuncionario)
                .addOnSuccessListener(func -> {
                    if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);

                    if (func == null || !"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        Toast.makeText(this, "Apenas funcionários ativos podem solicitar férias.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    nomeFuncionario = func.getNome();
                    empresaIdFuncionario = func.getEmpresaId();
                })
                .addOnFailureListener(e -> {
                    if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                    Toast.makeText(this, "Erro ao carregar dados do usuário.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void exibirDatePicker(boolean isDataInicio) {
        Calendar calendar = Calendar.getInstance();
        int ano = calendar.get(Calendar.YEAR);
        int mes = calendar.get(Calendar.MONTH);
        int dia = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                (view, year, monthOfYear, dayOfMonth) -> {
                    Calendar sel = Calendar.getInstance();
                    sel.set(year, monthOfYear, dayOfMonth, 0, 0, 0);

                    SimpleDateFormat sdfExib = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                    SimpleDateFormat sdfTec = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

                    String exibStr = sdfExib.format(sel.getTime());
                    String tecStr = sdfTec.format(sel.getTime());

                    if (isDataInicio) {
                        dataInicioExibicao = exibStr;
                        dataInicioTecnica = tecStr;
                        if (etDataInicioFerias != null) {
                            etDataInicioFerias.setText(exibStr);
                            etDataInicioFerias.setError(null);
                        }
                    } else {
                        dataFimExibicao = exibStr;
                        dataFimTecnica = tecStr;
                        if (etDataFimFerias != null) {
                            etDataFimFerias.setText(exibStr);
                            etDataFimFerias.setError(null);
                        }
                    }

                    calcularQuantidadeDias();
                }, ano, mes, dia);

        datePickerDialog.show();
    }

    private void calcularQuantidadeDias() {
        if (dataInicioTecnica.isEmpty() || dataFimTecnica.isEmpty()) {
            quantidadeDiasCalculada = 0;
            if (tvQuantidadeDiasFerias != null) tvQuantidadeDiasFerias.setText("Duração Total: -- dias");
            return;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            Date d1 = sdf.parse(dataInicioTecnica);
            Date d2 = sdf.parse(dataFimTecnica);

            if (d1 != null && d2 != null) {
                long diffMs = d2.getTime() - d1.getTime();
                long diffDays = (diffMs / (1000 * 60 * 60 * 24)) + 1; // Inclusive

                if (diffDays <= 0) {
                    quantidadeDiasCalculada = 0;
                    if (tvQuantidadeDiasFerias != null) {
                        tvQuantidadeDiasFerias.setText("Erro: Data final anterior à data inicial.");
                    }
                } else {
                    quantidadeDiasCalculada = (int) diffDays;
                    if (tvQuantidadeDiasFerias != null) {
                        tvQuantidadeDiasFerias.setText(String.format(Locale.getDefault(), "Duração Total: %d dias", quantidadeDiasCalculada));
                    }
                }
            }
        } catch (Exception e) {
            quantidadeDiasCalculada = 0;
            if (tvQuantidadeDiasFerias != null) tvQuantidadeDiasFerias.setText("Duração Total: -- dias");
        }
    }

    private void validarEEnviarSolicitacaoFerias() {
        if (etDataInicioFerias == null || etDataFimFerias == null || etObservacoesFerias == null) return;

        String obs = etObservacoesFerias.getText() != null ? etObservacoesFerias.getText().toString().trim() : "";

        if (dataInicioTecnica.isEmpty()) {
            etDataInicioFerias.setError("Selecione a data de início das férias.");
            etDataInicioFerias.requestFocus();
            return;
        }

        if (dataFimTecnica.isEmpty()) {
            etDataFimFerias.setError("Selecione a data de término das férias.");
            etDataFimFerias.requestFocus();
            return;
        }

        if (quantidadeDiasCalculada <= 0) {
            etDataFimFerias.setError("A data final deve ser posterior ou igual à data de início.");
            etDataFimFerias.requestFocus();
            return;
        }

        if (btnSolicitarFolgaFerias != null) btnSolicitarFolgaFerias.setEnabled(false);
        if (progressBarFerias != null) progressBarFerias.setVisibility(View.VISIBLE);

        feriasDAO.verificarExisteSolicitacaoPendente(uidFuncionario, dataInicioTecnica, dataFimTecnica)
                .addOnSuccessListener(jaExiste -> {
                    if (jaExiste) {
                        if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                        if (btnSolicitarFolgaFerias != null) btnSolicitarFolgaFerias.setEnabled(true);

                        new AlertDialog.Builder(this)
                                .setTitle("Solicitação Duplicada")
                                .setMessage("Você já possui uma solicitação de férias pendente para este período. Aguarde a análise do RH.")
                                .setPositiveButton("OK", null)
                                .show();
                        return;
                    }

                    Ferias ferias = new Ferias();
                    ferias.setFuncionarioId(uidFuncionario);
                    ferias.setEmpresaId(empresaIdFuncionario);
                    ferias.setNomeFuncionario(nomeFuncionario);
                    ferias.setDataInicio(dataInicioTecnica);
                    ferias.setDataFim(dataFimTecnica);
                    ferias.setDataInicioExibicao(dataInicioExibicao);
                    ferias.setDataFimExibicao(dataFimExibicao);
                    ferias.setQuantidadeDias(quantidadeDiasCalculada);
                    ferias.setObservacoes(obs);

                    feriasDAO.criarSolicitacao(ferias)
                            .addOnSuccessListener(id -> {
                                if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                                new AlertDialog.Builder(this)
                                        .setTitle("Solicitação de Férias Enviada")
                                        .setMessage("Sua solicitação de férias para " + dataInicioExibicao + " a " + dataFimExibicao +
                                                " (" + quantidadeDiasCalculada + " dias) foi enviada com sucesso ao RH!")
                                        .setPositiveButton("OK", (dialog, which) -> finish())
                                        .setCancelable(false)
                                        .show();
                            })
                            .addOnFailureListener(e -> {
                                if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                                if (btnSolicitarFolgaFerias != null) btnSolicitarFolgaFerias.setEnabled(true);
                                Toast.makeText(this, "Falha ao enviar solicitação: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    if (progressBarFerias != null) progressBarFerias.setVisibility(View.GONE);
                    if (btnSolicitarFolgaFerias != null) btnSolicitarFolgaFerias.setEnabled(true);
                    Toast.makeText(this, "Erro de conexão: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                });
    }
}
