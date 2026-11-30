package com.easyclock.app.activities;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.HistoricoPontoAdapter;
import com.easyclock.app.dao.BancoHorasDAO;
import com.easyclock.app.dao.PontoDAO;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.Locale;

public class EspelhoPontoActivity extends AppCompatActivity {

    private static final String TAG = "EspelhoPontoActivity";

    private TextView tvSaldoHorasValor;
    private RecyclerView rvHistoricoPonto;
    private HistoricoPontoAdapter historicoPontoAdapter;

    private AutenticacaoService autenticacaoService;
    private BancoHorasDAO bancoHorasDAO;
    private PontoDAO pontoDAO;
    private String uidFuncionario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_espelho_ponto);

        autenticacaoService = new AutenticacaoService();
        bancoHorasDAO = new BancoHorasDAO();
        pontoDAO = new PontoDAO();

        inicializarComponentes();
        carregarSaldoEHistoricoReal();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarEspelhoPonto = findViewById(R.id.toolbarEspelhoPonto);
        if (toolbarEspelhoPonto != null) {
            toolbarEspelhoPonto.setNavigationOnClickListener(v -> finish());
        }

        tvSaldoHorasValor = findViewById(R.id.tvSaldoHorasValor);

        rvHistoricoPonto = findViewById(R.id.rvHistoricoPonto);
        if (rvHistoricoPonto != null) {
            rvHistoricoPonto.setLayoutManager(new LinearLayoutManager(this));
            historicoPontoAdapter = new HistoricoPontoAdapter();
            rvHistoricoPonto.setAdapter(historicoPontoAdapter);
        }

        MaterialButton btnSolicitarAjuste = findViewById(R.id.btnSolicitarAjuste);
        if (btnSolicitarAjuste != null) {
            btnSolicitarAjuste.setOnClickListener(v ->
                    startActivity(new Intent(EspelhoPontoActivity.this, AjustePontoActivity.class))
            );
        }

        MaterialButton btnEnviarJustificativaFalta = findViewById(R.id.btnEnviarJustificativaFalta);
        if (btnEnviarJustificativaFalta != null) {
            btnEnviarJustificativaFalta.setOnClickListener(v ->
                    startActivity(new Intent(EspelhoPontoActivity.this, JustificativasActivity.class))
            );
        }

        MaterialButton btnSolicitarFolga = findViewById(R.id.btnSolicitarFolga);
        if (btnSolicitarFolga != null) {
            btnSolicitarFolga.setOnClickListener(v ->
                    startActivity(new Intent(EspelhoPontoActivity.this, FolgaFeriasActivity.class))
            );
        }
    }

    private void carregarSaldoEHistoricoReal() {
        uidFuncionario = autenticacaoService.getUidAtual();
        if (uidFuncionario == null || uidFuncionario.trim().isEmpty()) {
            if (tvSaldoHorasValor != null) tvSaldoHorasValor.setText("Saldo indisponível");
            return;
        }

        if (historicoPontoAdapter != null) historicoPontoAdapter.setPontos(null);

        bancoHorasDAO.buscarPorFuncionario(uidFuncionario)
                .addOnSuccessListener(bh -> {
                    if (tvSaldoHorasValor == null) return;

                    if (bh == null) {
                        tvSaldoHorasValor.setText("00:00");
                        tvSaldoHorasValor.setTextColor(Color.parseColor("#333333"));
                    } else {
                        long saldoMinutos = bh.getSaldoTotalMinutos();
                        tvSaldoHorasValor.setText(formatarSaldoMinutos(saldoMinutos));

                        if (saldoMinutos > 0) {
                            tvSaldoHorasValor.setTextColor(Color.parseColor("#2E7D32"));
                        } else if (saldoMinutos < 0) {
                            tvSaldoHorasValor.setTextColor(Color.parseColor("#D32F2F"));
                        } else {
                            tvSaldoHorasValor.setTextColor(Color.parseColor("#333333"));
                        }
                    }

                    carregarHistoricoPontoReal();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Erro ao carregar saldo de banco de horas real", e);
                    if (tvSaldoHorasValor != null) {
                        tvSaldoHorasValor.setText("Saldo indisponível");
                        tvSaldoHorasValor.setTextColor(Color.parseColor("#D32F2F"));
                    }
                    carregarHistoricoPontoReal();
                });
    }

    private void carregarHistoricoPontoReal() {
        if (uidFuncionario == null || uidFuncionario.trim().isEmpty()) return;

        com.easyclock.app.service.JornadaFechamentoService fechamentoService = new com.easyclock.app.service.JornadaFechamentoService();
        fechamentoService.processarJornadasPendentes(null, uidFuncionario)
                .addOnCompleteListener(t -> {
                    pontoDAO.listarPontosPorFuncionario(uidFuncionario)
                            .addOnSuccessListener(pontos -> {
                                com.easyclock.app.dao.HistoricoBancoHorasDAO histDAO = new com.easyclock.app.dao.HistoricoBancoHorasDAO();
                                histDAO.listarPorFuncionario(uidFuncionario)
                                        .addOnSuccessListener(historico -> {
                                            if (historicoPontoAdapter != null) {
                                                historicoPontoAdapter.setDados(pontos, historico);
                                            }
                                        })
                                        .addOnFailureListener(e -> {
                                            if (historicoPontoAdapter != null) {
                                                historicoPontoAdapter.setPontos(pontos);
                                            }
                                        });
                            })
                            .addOnFailureListener(e -> Log.e(TAG, "Erro ao carregar histórico de ponto do funcionário", e));
                });
    }

    public static String formatarSaldoMinutos(long totalMinutos) {
        long absMinutos = Math.abs(totalMinutos);
        long horas = absMinutos / 60;
        long mins = absMinutos % 60;

        String tempoFormatado = String.format(Locale.getDefault(), "%02d:%02d", horas, mins);

        if (totalMinutos > 0) {
            return "+" + tempoFormatado;
        } else if (totalMinutos < 0) {
            return "-" + tempoFormatado;
        } else {
            return "00:00";
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        carregarSaldoEHistoricoReal();
    }
}
