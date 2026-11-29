package com.easyclock.app.activities;

import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.AnexoAdapter;
import com.easyclock.app.adapters.JustificativaAdapter;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.JustificativaFaltaDAO;
import com.easyclock.app.model.AnexoItem;
import com.easyclock.app.model.JustificativaFalta;
import com.easyclock.app.service.AnexoHelper;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

public class JustificativasFuncionarioActivity extends AppCompatActivity {

    private static final String TAG = "JustificativasRh";

    private RecyclerView rvJustificativasFuncionario;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private JustificativaFaltaDAO justificativaFaltaDAO;
    private JustificativaAdapter justificativaAdapter;

    private String funcionarioUid;
    private String funcionarioNome;
    private String rhUid;
    private String rhEmpresaId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_justificativas_funcionario);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        justificativaFaltaDAO = new JustificativaFaltaDAO();

        if (getIntent() != null) {
            funcionarioUid = getIntent().getStringExtra("funcionarioUid");
            funcionarioNome = getIntent().getStringExtra("funcionarioNome");
        }

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarJustificativasRh = findViewById(R.id.toolbarJustificativasRh);
        if (toolbarJustificativasRh != null) {
            toolbarJustificativasRh.setNavigationOnClickListener(v -> finish());
            if (funcionarioNome != null && !funcionarioNome.trim().isEmpty()) {
                toolbarJustificativasRh.setTitle("Justificativas - " + funcionarioNome);
            } else {
                toolbarJustificativasRh.setTitle("Justificativas da Empresa");
            }
        }

        rvJustificativasFuncionario = findViewById(R.id.rvJustificativasFuncionario);

        justificativaAdapter = new JustificativaAdapter(this::exibirDetalhesJustificativa);

        if (rvJustificativasFuncionario != null) {
            rvJustificativasFuncionario.setLayoutManager(new LinearLayoutManager(this));
            rvJustificativasFuncionario.setAdapter(justificativaAdapter);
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
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode gerenciar justificativas.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    rhEmpresaId = func.getEmpresaId();
                    carregarJustificativasDoFuncionario();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Erro ao validar permissões de RH.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarJustificativasDoFuncionario() {
        if (funcionarioUid != null && !funcionarioUid.trim().isEmpty() && rhEmpresaId != null && !rhEmpresaId.trim().isEmpty()) {
            justificativaFaltaDAO.listarPorFuncionarioEEmpresa(funcionarioUid, rhEmpresaId)
                    .addOnSuccessListener(lista -> {
                        if (justificativaAdapter != null) {
                            justificativaAdapter.setLista(lista);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erro ao carregar justificativas do colaborador: " + e.getLocalizedMessage(), e);
                        Toast.makeText(this, "Erro ao carregar justificativas: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                    });
        } else if (rhEmpresaId != null && !rhEmpresaId.trim().isEmpty()) {
            justificativaFaltaDAO.listarPorEmpresa(rhEmpresaId)
                    .addOnSuccessListener(lista -> {
                        if (justificativaAdapter != null) {
                            justificativaAdapter.setLista(lista);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erro ao carregar justificativas da empresa: " + e.getLocalizedMessage(), e);
                        Toast.makeText(this, "Erro ao carregar justificativas da empresa: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                    });
        }
    }

    private void exibirDetalhesJustificativa(JustificativaFalta item) {
        if (item == null) return;

        String dt = item.getDataFaltaExibicao() != null ? item.getDataFaltaExibicao() : item.getDataFalta();
        String desc = item.getDescricao() != null ? item.getDescricao() : "Sem descrição.";
        String st = item.getStatus() != null ? item.getStatus().toUpperCase() : "PENDENTE";
        String nomeFunc = item.getNomeFuncionario() != null ? item.getNomeFuncionario() : "Funcionário";

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Justificativa de Falta - " + nomeFunc + " (" + (dt != null ? dt : "--") + ")")
                .setMessage("Status Atual: " + st + "\n\nDescrição do Funcionário:\n" + desc);

        List<AnexoItem> anexos = item.getAnexos();
        if (anexos != null && !anexos.isEmpty()) {
            RecyclerView rvAnexos = new RecyclerView(this);
            rvAnexos.setLayoutManager(new LinearLayoutManager(this));
            AnexoAdapter adapter = new AnexoAdapter(new AnexoAdapter.OnAnexoClickListener() {
                @Override
                public void onAbrir(AnexoItem anexo) {
                    AnexoHelper.abrirAnexo(JustificativasFuncionarioActivity.this, anexo);
                }

                @Override
                public void onRemover(AnexoItem anexo) {
                }
            }, false);
            adapter.setAnexos(anexos);
            rvAnexos.setAdapter(adapter);
            builder.setView(rvAnexos);
        }

        builder.setPositiveButton("APROVAR", (dialog, which) -> aprovarJustificativaSemTexto(item))
                .setNegativeButton("RECUSAR", (dialog, which) -> recusarJustificativaComMotivo(item))
                .setNeutralButton("FECHAR", null)
                .show();
    }

    private void aprovarJustificativaSemTexto(JustificativaFalta item) {
        if (item == null || item.getId() == null || rhUid == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Confirmar Aprovação")
                .setMessage("Deseja aprovar a justificativa de falta para a data selecionada?")
                .setPositiveButton("SIM, APROVAR", (dialog, which) -> {
                    justificativaFaltaDAO.responderSolicitacao(item.getId(), rhUid, "APROVADO", "Aprovado pelo RH.")
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Justificativa de falta aprovada com sucesso!", Toast.LENGTH_SHORT).show();
                                carregarJustificativasDoFuncionario();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this, "Falha ao registrar aprovação: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show());
                })
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void recusarJustificativaComMotivo(JustificativaFalta item) {
        if (item == null || item.getId() == null || rhUid == null) return;

        final EditText etMotivo = new EditText(this);
        etMotivo.setHint("Motivo da recusa (obrigatório)");
        etMotivo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        new AlertDialog.Builder(this)
                .setTitle("Recusar Justificativa")
                .setMessage("Informe a justificativa do RH para recusar esta solicitação:")
                .setView(etMotivo)
                .setPositiveButton("CONFIRMAR RECUSA", (dialog, which) -> {
                    String motivo = etMotivo.getText() != null ? etMotivo.getText().toString().trim() : "";

                    if (motivo.isEmpty()) {
                        Toast.makeText(this, "O motivo da recusa é obrigatório.", Toast.LENGTH_LONG).show();
                        return;
                    }

                    justificativaFaltaDAO.responderSolicitacao(item.getId(), rhUid, "RECUSADO", motivo)
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Justificativa de falta recusada.", Toast.LENGTH_SHORT).show();
                                carregarJustificativasDoFuncionario();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this, "Falha ao registrar recusa: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show());
                })
                .setNegativeButton("CANCELAR", null)
                .setCancelable(false)
                .show();
    }
}
