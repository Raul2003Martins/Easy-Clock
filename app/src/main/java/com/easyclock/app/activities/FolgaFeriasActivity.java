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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.SolicitacaoGenericaAdapter;
import com.easyclock.app.dao.FeriasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.model.Ferias;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FolgaFeriasActivity extends AppCompatActivity {

    private ProgressBar progressBarFerias;
    private TextView tvEmptyStateFerias;
    private RecyclerView rvHistoricoFerias;
    private MaterialButton btnSolicitarFolgaFerias;
    private MaterialButton btnSolicitarVendaFerias;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private FeriasDAO feriasDAO;

    private SolicitacaoGenericaAdapter feriasAdapter;

    private String uidFuncionario;
    private String empresaIdFuncionario;
    private String nomeFuncionario;

    private TextView tvResumoPeriodoAquisitivo;
    private TextView tvResumoDetalhesSaldoFerias;

    private int direitoTotalDias = 30;
    private int diasAprovadosVal = 0;
    private int diasVendidosVal = 0;
    private int diasReservadosVal = 0;
    private int diasDisponiveisVal = 30;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_folga_ferias);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        feriasDAO = new FeriasDAO();

        inicializarComponentes();
        carregarEValidarUsuario();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarFolgaFerias = findViewById(R.id.toolbarFolgaFerias);
        if (toolbarFolgaFerias != null) {
            toolbarFolgaFerias.setNavigationOnClickListener(v -> finish());
        }

        progressBarFerias = findViewById(R.id.progressBarFerias);
        tvEmptyStateFerias = findViewById(R.id.tvEmptyStateFerias);
        rvHistoricoFerias = findViewById(R.id.rvHistoricoFerias);
        btnSolicitarFolgaFerias = findViewById(R.id.btnSolicitarFolgaFerias);
        btnSolicitarVendaFerias = findViewById(R.id.btnSolicitarVendaFerias);

        tvResumoPeriodoAquisitivo = findViewById(R.id.tvResumoPeriodoAquisitivo);
        tvResumoDetalhesSaldoFerias = findViewById(R.id.tvResumoDetalhesSaldoFerias);

        feriasAdapter = new SolicitacaoGenericaAdapter(item -> {
            if (item instanceof Ferias) {
                exibirDetalhesFerias((Ferias) item);
            }
        });

        if (rvHistoricoFerias != null) {
            rvHistoricoFerias.setLayoutManager(new LinearLayoutManager(this));
            rvHistoricoFerias.setAdapter(feriasAdapter);
        }

        configurarListeners();
    }

    private void configurarListeners() {
        if (btnSolicitarFolgaFerias != null) {
            btnSolicitarFolgaFerias.setOnClickListener(v -> abrirModalSolicitarFerias());
        }

        if (btnSolicitarVendaFerias != null) {
            btnSolicitarVendaFerias.setOnClickListener(v -> abrirDialogoSolicitarVendaFerias());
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
                        Toast.makeText(this, "Apenas funcionários ativos podem solicitar férias.", Toast.LENGTH_SHORT).show();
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

        feriasDAO.listarPorFuncionarioEEmpresa(uidFuncionario, empresaIdFuncionario)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    List<Ferias> minhasSolicitacoes = lista != null ? lista : Collections.emptyList();
                    if (feriasAdapter != null) {
                        feriasAdapter.setLista(minhasSolicitacoes);
                    }

                    atualizarEmptyState(minhasSolicitacoes.isEmpty());
                    calcularEExibirResumoSaldoFerias(minhasSolicitacoes);
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar histórico de férias: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void calcularEExibirResumoSaldoFerias(List<Ferias> lista) {
        diasAprovadosVal = 0;
        diasVendidosVal = 0;
        diasReservadosVal = 0;

        if (lista != null) {
            for (Ferias f : lista) {
                if (f == null) continue;
                String st = f.getStatus() != null ? f.getStatus().toUpperCase() : "PENDENTE";
                int qtd = f.getQuantidadeDias() > 0 ? f.getQuantidadeDias() : 0;

                if ("APROVADO".equals(st)) {
                    if ("ABONO_PECUNIARIO".equalsIgnoreCase(f.getTipoSolicitacao())) {
                        diasVendidosVal += qtd;
                    } else {
                        diasAprovadosVal += qtd;
                    }
                } else if ("PENDENTE".equals(st)) {
                    diasReservadosVal += qtd;
                }
            }
        }

        diasDisponiveisVal = direitoTotalDias - (diasAprovadosVal + diasVendidosVal + diasReservadosVal);
        if (diasDisponiveisVal < 0) diasDisponiveisVal = 0;

        int anoAtual = Calendar.getInstance().get(Calendar.YEAR);
        String perStr = String.format(Locale.getDefault(), "01/01/%d a 31/12/%d", anoAtual, anoAtual);

        if (tvResumoPeriodoAquisitivo != null) {
            tvResumoPeriodoAquisitivo.setText("Período aquisitivo: " + perStr);
        }

        if (tvResumoDetalhesSaldoFerias != null) {
            String detStr = String.format(Locale.getDefault(),
                    "Direito: %dd | Aprovados: %dd | Vendidos: %dd | Reservados: %dd | Disponíveis: %dd",
                    direitoTotalDias, diasAprovadosVal, diasVendidosVal, diasReservadosVal, diasDisponiveisVal);
            tvResumoDetalhesSaldoFerias.setText(detStr);
        }
    }

    private void abrirModalSolicitarFerias() {
        if (uidFuncionario == null || empresaIdFuncionario == null) {
            Toast.makeText(this, "Aguarde o carregamento do perfil.", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_solicitar_ferias, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etDataInicioModal = dialogView.findViewById(R.id.etDataInicioFeriasModal);
        TextInputEditText etDataFimModal = dialogView.findViewById(R.id.etDataFimFeriasModal);
        TextView tvQtdDiasModal = dialogView.findViewById(R.id.tvQuantidadeDiasFeriasModal);
        TextInputEditText etObsModal = dialogView.findViewById(R.id.etObservacoesFeriasModal);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarModalFerias);
        MaterialButton btnEnviar = dialogView.findViewById(R.id.btnEnviarModalFerias);

        final String[] dataInicioTec = {""};
        final String[] dataInicioExib = {""};
        final String[] dataFimTec = {""};
        final String[] dataFimExib = {""};
        final int[] qtdDiasVal = {0};

        if (etDataInicioModal != null) {
            etDataInicioModal.setOnClickListener(v -> {
                Calendar cal = Calendar.getInstance();
                DatePickerDialog dpd = new DatePickerDialog(this, (view, year, month, day) -> {
                    Calendar sel = Calendar.getInstance();
                    sel.set(year, month, day, 0, 0, 0);

                    SimpleDateFormat sdfExib = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                    SimpleDateFormat sdfTec = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

                    dataInicioExib[0] = sdfExib.format(sel.getTime());
                    dataInicioTec[0] = sdfTec.format(sel.getTime());

                    etDataInicioModal.setText(dataInicioExib[0]);
                    etDataInicioModal.setError(null);

                    qtdDiasVal[0] = calcularDias(dataInicioTec[0], dataFimTec[0], tvQtdDiasModal);
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
                dpd.show();
            });
        }

        if (etDataFimModal != null) {
            etDataFimModal.setOnClickListener(v -> {
                Calendar cal = Calendar.getInstance();
                DatePickerDialog dpd = new DatePickerDialog(this, (view, year, month, day) -> {
                    Calendar sel = Calendar.getInstance();
                    sel.set(year, month, day, 0, 0, 0);

                    SimpleDateFormat sdfExib = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                    SimpleDateFormat sdfTec = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

                    dataFimExib[0] = sdfExib.format(sel.getTime());
                    dataFimTec[0] = sdfTec.format(sel.getTime());

                    etDataFimModal.setText(dataFimExib[0]);
                    etDataFimModal.setError(null);

                    qtdDiasVal[0] = calcularDias(dataInicioTec[0], dataFimTec[0], tvQtdDiasModal);
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
                dpd.show();
            });
        }

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnEnviar != null) {
            btnEnviar.setOnClickListener(v -> {
                String dIniTec = dataInicioTec[0];
                String dIniExib = dataInicioExib[0];
                String dFimTec = dataFimTec[0];
                String dFimExib = dataFimExib[0];
                int totalDias = qtdDiasVal[0];
                String obsStr = etObsModal != null && etObsModal.getText() != null ? etObsModal.getText().toString().trim() : "";

                if (dIniTec.isEmpty()) {
                    if (etDataInicioModal != null) etDataInicioModal.setError("Selecione a data de início.");
                    return;
                }

                if (dFimTec.isEmpty()) {
                    if (etDataFimModal != null) etDataFimModal.setError("Selecione a data de término.");
                    return;
                }

                if (totalDias <= 0) {
                    if (etDataFimModal != null) etDataFimModal.setError("A data final deve ser posterior ou igual à data de início.");
                    return;
                }

                if (totalDias > diasDisponiveisVal) {
                    Toast.makeText(this, "Você possui apenas " + diasDisponiveisVal + " dias de férias disponíveis para este período aquisitivo.", Toast.LENGTH_LONG).show();
                    return;
                }

                String confirmMsg = String.format(Locale.getDefault(),
                        "Resumo da Solicitação:\n• Período: %s a %s (%d dias)\n• Observações: %s\n\nTem certeza de que deseja enviar esta solicitação de férias?",
                        dIniExib, dFimExib, totalDias, obsStr.isEmpty() ? "Sem observações" : obsStr);

                new AlertDialog.Builder(this)
                        .setTitle("Confirmar solicitação")
                        .setMessage(confirmMsg)
                        .setPositiveButton("CONFIRMAR ENVIO", (cDialog, which) -> {
                            btnEnviar.setEnabled(false);
                            exibirLoading(true);

                            feriasDAO.verificarExisteSolicitacaoPendente(uidFuncionario, dIniTec, dFimTec)
                                    .addOnSuccessListener(jaExiste -> {
                                        if (jaExiste) {
                                            exibirLoading(false);
                                            btnEnviar.setEnabled(true);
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
                                        ferias.setNomeFuncionario(nomeFuncionario != null ? nomeFuncionario : uidFuncionario);
                                        ferias.setDataInicio(dIniTec);
                                        ferias.setDataFim(dFimTec);
                                        ferias.setDataInicioExibicao(dIniExib);
                                        ferias.setDataFimExibicao(dFimExib);
                                        ferias.setQuantidadeDias(totalDias);
                                        ferias.setObservacoes(obsStr);

                                        feriasDAO.criarSolicitacao(ferias)
                                                .addOnSuccessListener(id -> {
                                                    exibirLoading(false);
                                                    dialog.dismiss();
                                                    Toast.makeText(this, "Solicitação de férias enviada com sucesso.", Toast.LENGTH_SHORT).show();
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

    private void abrirDialogoSolicitarVendaFerias() {
        if (uidFuncionario == null || empresaIdFuncionario == null) {
            Toast.makeText(this, "Aguarde o carregamento do perfil.", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_venda_ferias, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etPeriodo = dialogView.findViewById(R.id.etPeriodoAquisitivo);
        TextInputEditText etDias = dialogView.findViewById(R.id.etQuantidadeDiasVenda);
        TextInputEditText etObs = dialogView.findViewById(R.id.etObservacoesVenda);
        MaterialButton btnConfirmar = dialogView.findViewById(R.id.btnConfirmarVendaFerias);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarVendaFerias);

        int anoAtual = Calendar.getInstance().get(Calendar.YEAR);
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

                int limiteVendaAbono = direitoTotalDias / 3;
                if ((diasVendidosVal + dias) > limiteVendaAbono) {
                    Toast.makeText(this, "Você já atingiu o limite de venda de férias para este período aquisitivo (máximo " + limiteVendaAbono + " dias).", Toast.LENGTH_LONG).show();
                    return;
                }

                if (dias > diasDisponiveisVal) {
                    Toast.makeText(this, "Saldo insuficiente. Você possui apenas " + diasDisponiveisVal + " dias de férias disponíveis.", Toast.LENGTH_LONG).show();
                    return;
                }

                if (obsStr.isEmpty()) {
                    obsStr = "Solicitação de abono pecuniário (" + dias + " dias) referente ao período " + periodoStr + ".";
                }

                final int finalDias = dias;
                final String finalObs = obsStr;
                final String finalPeriodo = periodoStr;

                String confirmMsg = String.format(Locale.getDefault(),
                        "Resumo da Solicitação:\n• Abono Pecuniário: %d dias\n• Período Aquisitivo: %s\n• Observações: %s\n\nTem certeza de que deseja enviar esta solicitação de venda de férias?",
                        finalDias, finalPeriodo, finalObs);

                new AlertDialog.Builder(this)
                        .setTitle("Confirmar solicitação")
                        .setMessage(confirmMsg)
                        .setPositiveButton("CONFIRMAR ENVIO", (cDialog, which) -> {
                            btnConfirmar.setEnabled(false);
                            exibirLoading(true);

                            String dataAtualTecnica = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());

                            Ferias ferias = new Ferias();
                            ferias.setFuncionarioId(uidFuncionario);
                            ferias.setEmpresaId(empresaIdFuncionario);
                            ferias.setNomeFuncionario(nomeFuncionario != null ? nomeFuncionario : uidFuncionario);
                            ferias.setTipoSolicitacao("ABONO_PECUNIARIO");
                            ferias.setPeriodoAquisitivo(finalPeriodo);
                            ferias.setDataInicio(dataAtualTecnica);
                            ferias.setDataFim(dataAtualTecnica);
                            ferias.setDataInicioExibicao(finalPeriodo);
                            ferias.setDataFimExibicao(finalDias + " dias (Abono)");
                            ferias.setQuantidadeDias(finalDias);
                            ferias.setObservacoes(finalObs);

                            feriasDAO.verificarExisteSolicitacaoAbonoPendente(uidFuncionario, finalPeriodo)
                                    .addOnSuccessListener(existe -> {
                                        if (Boolean.TRUE.equals(existe)) {
                                            exibirLoading(false);
                                            btnConfirmar.setEnabled(true);
                                            Toast.makeText(this, "Já existe uma solicitação de venda de férias pendente para este período aquisitivo (" + finalPeriodo + ").", Toast.LENGTH_LONG).show();
                                            return;
                                        }

                                        feriasDAO.criarSolicitacao(ferias)
                                                .addOnSuccessListener(id -> {
                                                    exibirLoading(false);
                                                    dialog.dismiss();
                                                    Toast.makeText(this, "Solicitação de venda de férias enviada com sucesso ao RH!", Toast.LENGTH_LONG).show();
                                                    carregarHistoricoSolicitacoesPessoais();
                                                })
                                                .addOnFailureListener(e -> {
                                                    exibirLoading(false);
                                                    btnConfirmar.setEnabled(true);
                                                    Toast.makeText(this, "Falha ao enviar solicitação de abono: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                                });
                                    })
                                    .addOnFailureListener(e -> {
                                        exibirLoading(false);
                                        btnConfirmar.setEnabled(true);
                                        Toast.makeText(this, "Erro ao verificar solicitações anteriores: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                                    });
                        })
                        .setNegativeButton("CANCELAR", null)
                        .show();
            });
        }

        dialog.show();
    }

    private int calcularDias(String dIniTec, String dFimTec, TextView tvDisplay) {
        if (dIniTec == null || dIniTec.isEmpty() || dFimTec == null || dFimTec.isEmpty()) {
            if (tvDisplay != null) tvDisplay.setText("Duração Total: -- dias");
            return 0;
        }

        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            Date d1 = sdf.parse(dIniTec);
            Date d2 = sdf.parse(dFimTec);

            if (d1 != null && d2 != null) {
                long diffMs = d2.getTime() - d1.getTime();
                long diffDays = (diffMs / (1000 * 60 * 60 * 24)) + 1;

                if (diffDays <= 0) {
                    if (tvDisplay != null) tvDisplay.setText("Erro: Data final anterior à data inicial.");
                    return 0;
                } else {
                    if (tvDisplay != null) tvDisplay.setText(String.format(Locale.getDefault(), "Duração Total: %d dias", diffDays));
                    return (int) diffDays;
                }
            }
        } catch (Exception ignored) {}

        if (tvDisplay != null) tvDisplay.setText("Duração Total: -- dias");
        return 0;
    }

    private void exibirDetalhesFerias(Ferias f) {
        if (f == null) return;

        String st = f.getStatus() != null ? f.getStatus().toUpperCase() : "PENDENTE";
        String obs = f.getObservacoes() != null ? f.getObservacoes() : "Sem observações.";
        String res = f.getRespostaRh() != null ? f.getRespostaRh().trim() : "";

        String msg;
        if ("ABONO_PECUNIARIO".equalsIgnoreCase(f.getTipoSolicitacao())) {
            msg = String.format(Locale.getDefault(),
                    "Status: %s\nTipo: Venda de Férias (Abono Pecuniário)\nPeríodo Aquisitivo: %s\nQuantidade: %d dias\n\nObservações:\n%s",
                    st, f.getPeriodoAquisitivo() != null ? f.getPeriodoAquisitivo() : "--", f.getQuantidadeDias(), obs);
        } else {
            String dIni = f.getDataInicioExibicao() != null ? f.getDataInicioExibicao() : f.getDataInicio();
            String dFim = f.getDataFimExibicao() != null ? f.getDataFimExibicao() : f.getDataFim();
            msg = String.format(Locale.getDefault(),
                    "Status: %s\nTipo: Solicitação de Férias\nPeríodo: %s a %s (%d dias)\n\nObservações:\n%s",
                    st, dIni != null ? dIni : "--", dFim != null ? dFim : "--", f.getQuantidadeDias(), obs);
        }

        if ("RECUSADO".equalsIgnoreCase(st) && !res.isEmpty()) {
            msg += "\n\nMotivo da Recusa (RH):\n" + res;
        }

        new AlertDialog.Builder(this)
                .setTitle("Detalhes da Solicitação de Férias")
                .setMessage(msg)
                .setPositiveButton("FECHAR", null)
                .show();
    }

    private void exibirLoading(boolean carregando) {
        if (progressBarFerias != null) {
            progressBarFerias.setVisibility(carregando ? View.VISIBLE : View.GONE);
        }
        if (rvHistoricoFerias != null) {
            rvHistoricoFerias.setVisibility(carregando ? View.GONE : View.VISIBLE);
        }
        if (carregando && tvEmptyStateFerias != null) {
            tvEmptyStateFerias.setVisibility(View.GONE);
        }
    }

    private void atualizarEmptyState(boolean vazia) {
        if (tvEmptyStateFerias != null) {
            tvEmptyStateFerias.setText("Nenhuma solicitação de férias encontrada.");
            tvEmptyStateFerias.setVisibility(vazia ? View.VISIBLE : View.GONE);
        }
    }
}
