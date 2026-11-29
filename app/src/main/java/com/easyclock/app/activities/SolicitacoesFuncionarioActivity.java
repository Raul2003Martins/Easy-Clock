package com.easyclock.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.SolicitacaoGenericaAdapter;
import com.easyclock.app.dao.AjustePontoDAO;
import com.easyclock.app.dao.FeriasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.model.AjustePonto;
import com.easyclock.app.model.Ferias;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;

public class SolicitacoesFuncionarioActivity extends AppCompatActivity {

    private static final String TAG = "SolicitacoesFunc";

    private RecyclerView rvSolicitacoesFolga;
    private RecyclerView rvSolicitacoesAjuste;
    private TextView tvHeaderFolga;
    private TextView tvHeaderAjuste;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private FeriasDAO feriasDAO;
    private AjustePontoDAO ajustePontoDAO;

    private SolicitacaoGenericaAdapter feriasAdapter;
    private SolicitacaoGenericaAdapter ajusteAdapter;

    private String funcionarioUid;
    private String funcionarioNome;
    private String rhEmpresaId;
    private String tipoFiltro; // "FERIAS", "AJUSTE" ou null/vazio para ambos

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_solicitacoes_funcionario);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        feriasDAO = new FeriasDAO();
        ajustePontoDAO = new AjustePontoDAO();

        if (getIntent() != null) {
            funcionarioUid = getIntent().getStringExtra("funcionarioUid");
            funcionarioNome = getIntent().getStringExtra("funcionarioNome");
            tipoFiltro = getIntent().getStringExtra("tipoFiltro");
        }

        if (funcionarioUid == null || funcionarioUid.trim().isEmpty()) {
            funcionarioUid = autenticacaoService.getUidAtual();
        }

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarSolicitacoes = findViewById(R.id.toolbarSolicitacoes);
        if (toolbarSolicitacoes != null) {
            toolbarSolicitacoes.setNavigationOnClickListener(v -> finish());

            if ("FERIAS".equalsIgnoreCase(tipoFiltro)) {
                toolbarSolicitacoes.setTitle(funcionarioNome != null ? "Férias - " + funcionarioNome : "Solicitações de Férias");
            } else if ("AJUSTE".equalsIgnoreCase(tipoFiltro)) {
                toolbarSolicitacoes.setTitle(funcionarioNome != null ? "Ajustes - " + funcionarioNome : "Ajustes de Ponto");
            } else if (funcionarioNome != null && !funcionarioNome.trim().isEmpty()) {
                toolbarSolicitacoes.setTitle("Solicitações - " + funcionarioNome);
            }
        }

        rvSolicitacoesFolga = findViewById(R.id.rvSolicitacoesFolga);
        rvSolicitacoesAjuste = findViewById(R.id.rvSolicitacoesAjuste);

        tvHeaderFolga = findViewById(R.id.tvHeaderFolga);
        tvHeaderAjuste = findViewById(R.id.tvHeaderAjuste);

        if ("FERIAS".equalsIgnoreCase(tipoFiltro)) {
            if (rvSolicitacoesFolga != null) rvSolicitacoesFolga.setVisibility(View.VISIBLE);
            if (tvHeaderFolga != null) tvHeaderFolga.setVisibility(View.VISIBLE);
            if (rvSolicitacoesAjuste != null) rvSolicitacoesAjuste.setVisibility(View.GONE);
            if (tvHeaderAjuste != null) tvHeaderAjuste.setVisibility(View.GONE);
        } else if ("AJUSTE".equalsIgnoreCase(tipoFiltro)) {
            if (rvSolicitacoesFolga != null) rvSolicitacoesFolga.setVisibility(View.GONE);
            if (tvHeaderFolga != null) tvHeaderFolga.setVisibility(View.GONE);
            if (rvSolicitacoesAjuste != null) rvSolicitacoesAjuste.setVisibility(View.VISIBLE);
            if (tvHeaderAjuste != null) {
                tvHeaderAjuste.setVisibility(View.VISIBLE);
                // Remove a margem superior extra se for o único cabeçalho exibido
                android.view.ViewGroup.MarginLayoutParams params = (android.view.ViewGroup.MarginLayoutParams) tvHeaderAjuste.getLayoutParams();
                if (params != null) {
                    params.topMargin = 0;
                    tvHeaderAjuste.setLayoutParams(params);
                }
            }
        }

        feriasAdapter = new SolicitacaoGenericaAdapter(item -> {
            if (item instanceof Ferias) {
                Ferias f = (Ferias) item;
                Intent intent = new Intent(SolicitacoesFuncionarioActivity.this, SolicitacaoFolgaDetalheActivity.class);
                intent.putExtra("solicitacaoId", f.getId());
                startActivity(intent);
            }
        });

        ajusteAdapter = new SolicitacaoGenericaAdapter(item -> {
            if (item instanceof AjustePonto) {
                AjustePonto a = (AjustePonto) item;
                Intent intent = new Intent(SolicitacoesFuncionarioActivity.this, SolicitacaoAjusteDetalheActivity.class);
                intent.putExtra("solicitacaoId", a.getId());
                startActivity(intent);
            }
        });

        if (rvSolicitacoesFolga != null) {
            rvSolicitacoesFolga.setLayoutManager(new LinearLayoutManager(this));
            rvSolicitacoesFolga.setAdapter(feriasAdapter);
        }

        if (rvSolicitacoesAjuste != null) {
            rvSolicitacoesAjuste.setLayoutManager(new LinearLayoutManager(this));
            rvSolicitacoesAjuste.setAdapter(ajusteAdapter);
        }
    }

    private void carregarEValidarRh() {
        String uidAtual = autenticacaoService.getUidAtual();
        if (uidAtual == null) {
            carregarSolicitacoes();
            return;
        }

        funcionarioDAO.buscarPorUid(uidAtual)
                .addOnSuccessListener(func -> {
                    if (func != null && "RH".equalsIgnoreCase(func.getPerfil()) && "ATIVO".equalsIgnoreCase(func.getStatus())) {
                        rhEmpresaId = func.getEmpresaId();
                    }
                    carregarSolicitacoes();
                })
                .addOnFailureListener(e -> carregarSolicitacoes());
    }

    private void carregarSolicitacoes() {
        String uidAtual = autenticacaoService.getUidAtual();
        if (funcionarioUid == null || funcionarioUid.trim().isEmpty() || uidAtual == null) return;

        boolean isProprioFuncionario = funcionarioUid.trim().equals(uidAtual.trim());
        boolean isRh = rhEmpresaId != null && !rhEmpresaId.trim().isEmpty();

        Log.d("SOLICITACOES_DEBUG", "--------------------------------------------------");
        Log.d("SOLICITACOES_DEBUG", "carregarSolicitacoes - Auth UID: " + uidAtual + ", Target Funcionario UID: " + funcionarioUid + ", isProprioFuncionario: " + isProprioFuncionario + ", isRh: " + isRh + ", rhEmpresaId: " + rhEmpresaId);

        if (!isProprioFuncionario && !isRh) {
            Log.w("SOLICITACOES_DEBUG", "Acesso negado: Usuário comum tentou consultar solicitações de terceiro sem perfil RH.");
            return;
        }

        if ("FERIAS".equalsIgnoreCase(tipoFiltro) || tipoFiltro == null) {
            if (isRh) {
                Log.d("SOLICITACOES_DEBUG", "Executando feriasDAO.listarPorFuncionarioEEmpresa(funcionarioUid=" + funcionarioUid + ", empresaId=" + rhEmpresaId + ")");
                feriasDAO.listarPorFuncionarioEEmpresa(funcionarioUid, rhEmpresaId)
                        .addOnSuccessListener(lista -> {
                            Log.d("SOLICITACOES_DEBUG", "Férias via RH carregadas com sucesso: " + (lista != null ? lista.size() : 0) + " itens.");
                            if (feriasAdapter != null) feriasAdapter.setLista(lista);
                        })
                        .addOnFailureListener(e -> Log.e("SOLICITACOES_DEBUG", "Erro ao carregar férias via RH: " + e.getLocalizedMessage(), e));
            } else {
                Log.d("SOLICITACOES_DEBUG", "Executando feriasDAO.listarPorFuncionario(funcionarioUid=" + funcionarioUid + ")");
                feriasDAO.listarPorFuncionario(funcionarioUid)
                        .addOnSuccessListener(lista -> {
                            Log.d("SOLICITACOES_DEBUG", "Férias do próprio funcionário carregadas: " + (lista != null ? lista.size() : 0) + " itens.");
                            if (feriasAdapter != null) feriasAdapter.setLista(lista);
                        })
                        .addOnFailureListener(e -> Log.e("SOLICITACOES_DEBUG", "Erro ao carregar férias do próprio funcionário: " + e.getLocalizedMessage(), e));
            }
        }

        if ("AJUSTE".equalsIgnoreCase(tipoFiltro) || tipoFiltro == null) {
            if (isRh) {
                Log.d("SOLICITACOES_DEBUG", "Executando ajustePontoDAO.listarPorFuncionarioEEmpresa(funcionarioUid=" + funcionarioUid + ", empresaId=" + rhEmpresaId + ")");
                ajustePontoDAO.listarPorFuncionarioEEmpresa(funcionarioUid, rhEmpresaId)
                        .addOnSuccessListener(lista -> {
                            Log.d("SOLICITACOES_DEBUG", "Ajustes de ponto via RH carregados com sucesso: " + (lista != null ? lista.size() : 0) + " itens.");
                            if (ajusteAdapter != null) ajusteAdapter.setLista(lista);
                        })
                        .addOnFailureListener(e -> Log.e("SOLICITACOES_DEBUG", "Erro ao carregar ajustes via RH: " + e.getLocalizedMessage(), e));
            } else {
                Log.d("SOLICITACOES_DEBUG", "Executando ajustePontoDAO.listarPorFuncionario(funcionarioUid=" + funcionarioUid + ")");
                ajustePontoDAO.listarPorFuncionario(funcionarioUid)
                        .addOnSuccessListener(lista -> {
                            Log.d("SOLICITACOES_DEBUG", "Ajustes do próprio funcionário carregados: " + (lista != null ? lista.size() : 0) + " itens.");
                            if (ajusteAdapter != null) ajusteAdapter.setLista(lista);
                        })
                        .addOnFailureListener(e -> Log.e("SOLICITACOES_DEBUG", "Erro ao carregar ajustes do próprio funcionário: " + e.getLocalizedMessage(), e));
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        carregarEValidarRh();
    }
}
