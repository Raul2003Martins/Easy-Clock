package com.easyclock.app.activities;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.HistoricoPontoAdapter;
import com.easyclock.app.dao.BancoHorasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.HistoricoBancoHorasDAO;
import com.easyclock.app.dao.PontoDAO;
import com.easyclock.app.service.AutenticacaoService;
import com.easyclock.app.service.JornadaFechamentoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

public class EspelhoPontoFuncionarioActivity extends AppCompatActivity {

    private static final String TAG = "EspelhoPontoRh";

    private TextView tvSaldoHorasValorRh;
    private RecyclerView rvHistoricoPontoRh;
    private HistoricoPontoAdapter historicoPontoAdapter;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private BancoHorasDAO bancoHorasDAO;
    private HistoricoBancoHorasDAO historicoBancoHorasDAO;
    private PontoDAO pontoDAO;

    private String rhUid;
    private String rhEmpresaId;
    private String funcionarioUid;
    private String funcionarioNome;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_espelho_ponto_funcionario);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        bancoHorasDAO = new BancoHorasDAO();
        historicoBancoHorasDAO = new HistoricoBancoHorasDAO();
        pontoDAO = new PontoDAO();

        if (getIntent() != null) {
            funcionarioUid = getIntent().getStringExtra("funcionarioUid");
            funcionarioNome = getIntent().getStringExtra("funcionarioNome");
        }

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarEspelhoPontoRh = findViewById(R.id.toolbarEspelhoPontoRh);
        if (toolbarEspelhoPontoRh != null) {
            toolbarEspelhoPontoRh.setNavigationOnClickListener(v -> finish());

            if (funcionarioNome != null && !funcionarioNome.trim().isEmpty()) {
                toolbarEspelhoPontoRh.setTitle("Espelho de Ponto - " + funcionarioNome);
            }
        }

        tvSaldoHorasValorRh = findViewById(R.id.tvSaldoHorasValorRh);
        rvHistoricoPontoRh = findViewById(R.id.rvHistoricoPontoRh);

        if (rvHistoricoPontoRh != null) {
            rvHistoricoPontoRh.setLayoutManager(new LinearLayoutManager(this));
            historicoPontoAdapter = new HistoricoPontoAdapter();
            rvHistoricoPontoRh.setAdapter(historicoPontoAdapter);
        }

        MaterialButton btnVerFerias = findViewById(R.id.btnVerFerias);
        if (btnVerFerias != null) {
            btnVerFerias.setOnClickListener(v -> {
                Intent intent = new Intent(EspelhoPontoFuncionarioActivity.this, SolicitacoesFuncionarioActivity.class);
                if (funcionarioUid != null) intent.putExtra("funcionarioUid", funcionarioUid);
                if (funcionarioNome != null) intent.putExtra("funcionarioNome", funcionarioNome);
                intent.putExtra("tipoFiltro", "FERIAS");
                startActivity(intent);
            });
        }

        MaterialButton btnVerAjustesPonto = findViewById(R.id.btnVerAjustesPonto);
        if (btnVerAjustesPonto != null) {
            btnVerAjustesPonto.setOnClickListener(v -> {
                Intent intent = new Intent(EspelhoPontoFuncionarioActivity.this, SolicitacoesFuncionarioActivity.class);
                if (funcionarioUid != null) intent.putExtra("funcionarioUid", funcionarioUid);
                if (funcionarioNome != null) intent.putExtra("funcionarioNome", funcionarioNome);
                intent.putExtra("tipoFiltro", "AJUSTE");
                startActivity(intent);
            });
        }

        MaterialButton btnVisualizarJustificativas = findViewById(R.id.btnVisualizarJustificativas);
        if (btnVisualizarJustificativas != null) {
            btnVisualizarJustificativas.setOnClickListener(v -> {
                Intent intent = new Intent(EspelhoPontoFuncionarioActivity.this, JustificativasFuncionarioActivity.class);
                if (funcionarioUid != null) intent.putExtra("funcionarioUid", funcionarioUid);
                if (funcionarioNome != null) intent.putExtra("funcionarioNome", funcionarioNome);
                startActivity(intent);
            });
        }

        MaterialButton btnEditarBancoHoras = findViewById(R.id.btnEditarBancoHoras);
        if (btnEditarBancoHoras != null) {
            btnEditarBancoHoras.setOnClickListener(v -> {
                Intent intent = new Intent(EspelhoPontoFuncionarioActivity.this, BancoHorasRhActivity.class);
                if (funcionarioUid != null) intent.putExtra("funcionarioUid", funcionarioUid);
                startActivity(intent);
            });
        }

        MaterialButton btnGerarHolerite = findViewById(R.id.btnGerarHolerite);
        if (btnGerarHolerite != null) {
            btnGerarHolerite.setOnClickListener(v -> {
                Intent intent = new Intent(EspelhoPontoFuncionarioActivity.this, HoleriteRhActivity.class);
                if (funcionarioUid != null) intent.putExtra("funcionarioUid", funcionarioUid);
                startActivity(intent);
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

        funcionarioDAO.buscarPorUid(rhUid)
                .addOnSuccessListener(func -> {
                    if (func == null || !"RH".equalsIgnoreCase(func.getPerfil()) || !"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode acessar esta tela.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    rhEmpresaId = func.getEmpresaId();
                    carregarDadosEspelhoPonto();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Erro ao validar permissões de RH.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarDadosEspelhoPonto() {
        if (funcionarioUid == null || funcionarioUid.trim().isEmpty() || rhEmpresaId == null || rhEmpresaId.trim().isEmpty()) {
            if (tvSaldoHorasValorRh != null) tvSaldoHorasValorRh.setText("Saldo indisponível");
            return;
        }

        if (historicoPontoAdapter != null) historicoPontoAdapter.setPontos(null);

        JornadaFechamentoService fechamentoService = new JornadaFechamentoService();
        fechamentoService.processarJornadasPendentes(rhEmpresaId, funcionarioUid)
                .addOnCompleteListener(taskFechamento -> {
                    atualizarSaldoConsolidado();

                    pontoDAO.listarPontosPorEmpresaEFuncionario(rhEmpresaId, funcionarioUid)
                            .addOnSuccessListener(listaPontos -> {
                                historicoBancoHorasDAO.listarPorEmpresaEFuncionario(rhEmpresaId, funcionarioUid)
                                        .addOnSuccessListener(listaHistorico -> {
                                            Log.d(TAG, "Histórico do funcionário carregado via RH: " +
                                                    (listaPontos != null ? listaPontos.size() : 0) + " pontos, " +
                                                    (listaHistorico != null ? listaHistorico.size() : 0) + " históricos.");
                                            if (historicoPontoAdapter != null) {
                                                historicoPontoAdapter.setDados(listaPontos, listaHistorico);
                                            }
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e(TAG, "Erro ao carregar historicoBancoHoras do funcionário via RH: ", e);
                                            Toast.makeText(EspelhoPontoFuncionarioActivity.this, "Erro ao carregar histórico de ponto do funcionário.", Toast.LENGTH_SHORT).show();
                                        });
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Erro ao carregar marcações de ponto do funcionário via RH: ", e);
                                Toast.makeText(EspelhoPontoFuncionarioActivity.this, "Erro ao consultar marcações de ponto.", Toast.LENGTH_SHORT).show();
                            });
                });
    }

    private void atualizarSaldoConsolidado() {
        bancoHorasDAO.buscarPorFuncionario(funcionarioUid)
                .addOnSuccessListener(bh -> {
                    if (tvSaldoHorasValorRh == null) return;

                    if (bh == null) {
                        tvSaldoHorasValorRh.setText("00:00");
                        tvSaldoHorasValorRh.setTextColor(Color.parseColor("#333333"));
                    } else {
                        long saldoMinutos = bh.getSaldoTotalMinutos();
                        tvSaldoHorasValorRh.setText(EspelhoPontoActivity.formatarSaldoMinutos(saldoMinutos));

                        if (saldoMinutos > 0) {
                            tvSaldoHorasValorRh.setTextColor(Color.parseColor("#2E7D32"));
                        } else if (saldoMinutos < 0) {
                            tvSaldoHorasValorRh.setTextColor(Color.parseColor("#D32F2F"));
                        } else {
                            tvSaldoHorasValorRh.setTextColor(Color.parseColor("#333333"));
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Erro ao carregar saldo de banco de horas real do colaborador: ", e);
                    if (tvSaldoHorasValorRh != null) {
                        tvSaldoHorasValorRh.setText("Saldo indisponível");
                        tvSaldoHorasValorRh.setTextColor(Color.parseColor("#D32F2F"));
                    }
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (rhEmpresaId != null) {
            carregarDadosEspelhoPonto();
        }
    }
}
