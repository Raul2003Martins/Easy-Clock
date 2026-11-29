package com.easyclock.app.activities;

import android.app.DatePickerDialog;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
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
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class JustificativasActivity extends AppCompatActivity {

    private RecyclerView rvHistoricoJustificativas;
    private MaterialButton btnEnviarJustificativaFalta;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private JustificativaFaltaDAO justificativaFaltaDAO;
    private JustificativaAdapter justificativaAdapter;

    private String uidFuncionario;
    private String empresaIdFuncionario;
    private String nomeFuncionario;

    private String dialogDataFaltaTecnica = ""; // YYYY-MM-DD
    private String dialogDataFaltaExibicao = ""; // dd/MM/yyyy
    private final List<AnexoItem> dialogAnexosSelecionados = new ArrayList<>();
    private AnexoAdapter dialogAnexoAdapter;
    private Uri cameraTempUri;

    private final ActivityResultLauncher<String[]> openDocumentLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) adicionarAnexoDialog(uri);
            });

    private final ActivityResultLauncher<String> getContentLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) adicionarAnexoDialog(uri);
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), isSuccess -> {
                if (isSuccess && cameraTempUri != null) {
                    adicionarAnexoDialog(cameraTempUri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_justificativas);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        justificativaFaltaDAO = new JustificativaFaltaDAO();

        inicializarComponentes();
        carregarDadosEListarJustificativas();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarJustificativas = findViewById(R.id.toolbarJustificativas);
        if (toolbarJustificativas != null) {
            toolbarJustificativas.setNavigationOnClickListener(v -> finish());
        }

        rvHistoricoJustificativas = findViewById(R.id.rvHistoricoJustificativas);
        btnEnviarJustificativaFalta = findViewById(R.id.btnEnviarJustificativaFalta);

        justificativaAdapter = new JustificativaAdapter(item -> {
            if (item == null) return;

            String info = "Data da Falta: " + (item.getDataFaltaExibicao() != null ? item.getDataFaltaExibicao() : item.getDataFalta()) +
                    "\nStatus: " + (item.getStatus() != null ? item.getStatus() : "PENDENTE") +
                    "\n\nDescrição:\n" + (item.getDescricao() != null ? item.getDescricao() : "Sem descrição.") +
                    (item.getRespostaRh() != null && !item.getRespostaRh().isEmpty() ? "\n\nResposta do RH:\n" + item.getRespostaRh() : "");

            new AlertDialog.Builder(this)
                    .setTitle("Detalhes da Justificativa")
                    .setMessage(info)
                    .setPositiveButton("OK", null)
                    .show();
        });

        if (rvHistoricoJustificativas != null) {
            rvHistoricoJustificativas.setLayoutManager(new LinearLayoutManager(this));
            rvHistoricoJustificativas.setAdapter(justificativaAdapter);
        }

        if (btnEnviarJustificativaFalta != null) {
            btnEnviarJustificativaFalta.setOnClickListener(v -> exibirDialogEnviarJustificativa());
        }
    }

    private void carregarDadosEListarJustificativas() {
        uidFuncionario = autenticacaoService.getUidAtual();
        if (uidFuncionario == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        funcionarioDAO.buscarPorUid(uidFuncionario)
                .addOnSuccessListener(func -> {
                    if (func != null) {
                        nomeFuncionario = func.getNome();
                        empresaIdFuncionario = func.getEmpresaId();
                        atualizarListaJustificativas();
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Erro ao carregar perfil.", Toast.LENGTH_SHORT).show());
    }

    private void atualizarListaJustificativas() {
        if (uidFuncionario == null) return;

        justificativaFaltaDAO.listarPorFuncionario(uidFuncionario)
                .addOnSuccessListener(lista -> {
                    if (justificativaAdapter != null) {
                        justificativaAdapter.setLista(lista);
                    }
                })
                .addOnFailureListener(e -> Log.e("JustificativasActivity", "Erro ao listar justificativas", e));
    }

    private void exibirDialogEnviarJustificativa() {
        dialogAnexosSelecionados.clear();
        dialogDataFaltaTecnica = "";
        dialogDataFaltaExibicao = "";

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_enviar_justificativa, null);

        TextInputEditText etDiaFalta = dialogView.findViewById(R.id.etDiaFalta);
        TextInputEditText etDescricaoJustificativa = dialogView.findViewById(R.id.etDescricaoJustificativa);
        MaterialButton btnAnexarComprovante = dialogView.findViewById(R.id.btnAnexarComprovante);
        RecyclerView rvAnexosJustificativaDialog = dialogView.findViewById(R.id.rvAnexosJustificativaDialog);
        MaterialButton btnCancelarJustificativa = dialogView.findViewById(R.id.btnCancelarJustificativa);
        MaterialButton btnConfirmarEnviarJustificativa = dialogView.findViewById(R.id.btnConfirmarEnviarJustificativa);

        dialogAnexoAdapter = new AnexoAdapter(new AnexoAdapter.OnAnexoClickListener() {
            @Override
            public void onAbrir(AnexoItem anexo) {
                AnexoHelper.abrirAnexo(JustificativasActivity.this, anexo);
            }

            @Override
            public void onRemover(AnexoItem anexo) {
                dialogAnexosSelecionados.remove(anexo);
                dialogAnexoAdapter.setAnexos(dialogAnexosSelecionados);
            }
        }, true);

        if (rvAnexosJustificativaDialog != null) {
            rvAnexosJustificativaDialog.setLayoutManager(new LinearLayoutManager(this));
            rvAnexosJustificativaDialog.setAdapter(dialogAnexoAdapter);
        }

        // Define inicialmente a data de hoje para o campo de data da falta
        Calendar now = Calendar.getInstance();
        SimpleDateFormat sdfExib = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat sdfTec = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        dialogDataFaltaExibicao = sdfExib.format(now.getTime());
        dialogDataFaltaTecnica = sdfTec.format(now.getTime());
        if (etDiaFalta != null) etDiaFalta.setText(dialogDataFaltaExibicao);

        if (etDiaFalta != null) {
            etDiaFalta.setOnClickListener(v -> {
                DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                        (view, year, monthOfYear, dayOfMonth) -> {
                            Calendar sel = Calendar.getInstance();
                            sel.set(year, monthOfYear, dayOfMonth, 0, 0, 0);

                            dialogDataFaltaExibicao = sdfExib.format(sel.getTime());
                            dialogDataFaltaTecnica = sdfTec.format(sel.getTime());
                            etDiaFalta.setText(dialogDataFaltaExibicao);
                        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));

                datePickerDialog.getDatePicker().setMaxDate(System.currentTimeMillis());
                datePickerDialog.show();
            });
        }

        if (btnAnexarComprovante != null) {
            btnAnexarComprovante.setOnClickListener(v -> exibirDialogEscolhaAnexoDialog());
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();

        if (btnCancelarJustificativa != null) {
            btnCancelarJustificativa.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirmarEnviarJustificativa != null) {
            btnConfirmarEnviarJustificativa.setOnClickListener(v -> {
                String desc = etDescricaoJustificativa != null && etDescricaoJustificativa.getText() != null ?
                        etDescricaoJustificativa.getText().toString().trim() : "";

                if (dialogDataFaltaTecnica.isEmpty() || dialogDataFaltaExibicao.isEmpty()) {
                    Toast.makeText(this, "Selecione a data da falta.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (desc.isEmpty()) {
                    if (etDescricaoJustificativa != null) etDescricaoJustificativa.setError("Preencha a descrição da justificativa.");
                    return;
                }

                if (desc.length() < 10) {
                    if (etDescricaoJustificativa != null) etDescricaoJustificativa.setError("A descrição deve ter no mínimo 10 caracteres.");
                    return;
                }

                btnConfirmarEnviarJustificativa.setEnabled(false);

                justificativaFaltaDAO.verificarExisteSolicitacaoPendente(uidFuncionario, dialogDataFaltaTecnica)
                        .addOnSuccessListener(jaExiste -> {
                            if (jaExiste) {
                                btnConfirmarEnviarJustificativa.setEnabled(true);
                                Toast.makeText(this, "Já existe uma justificativa pendente para esta data de falta.", Toast.LENGTH_LONG).show();
                                return;
                            }

                            String tempSolId = "jus_" + System.currentTimeMillis();

                            AnexoHelper.processarEEnviarAnexos(this, empresaIdFuncionario, uidFuncionario, "justificativa", tempSolId, dialogAnexosSelecionados)
                                    .addOnSuccessListener(anexosProcessados -> {
                                        JustificativaFalta j = new JustificativaFalta();
                                        j.setFuncionarioId(uidFuncionario);
                                        j.setEmpresaId(empresaIdFuncionario);
                                        j.setNomeFuncionario(nomeFuncionario);
                                        j.setDataFalta(dialogDataFaltaTecnica);
                                        j.setDataFaltaExibicao(dialogDataFaltaExibicao);
                                        j.setDescricao(desc);
                                        j.setAnexos(anexosProcessados);

                                        justificativaFaltaDAO.criarSolicitacao(j)
                                                .addOnSuccessListener(id -> {
                                                    dialog.dismiss();
                                                    Toast.makeText(this, "Justificativa de falta enviada com sucesso!", Toast.LENGTH_SHORT).show();
                                                    atualizarListaJustificativas();
                                                })
                                                .addOnFailureListener(e -> {
                                                    btnConfirmarEnviarJustificativa.setEnabled(true);
                                                    Toast.makeText(this, "Falha ao enviar justificativa: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                                });
                                    })
                                    .addOnFailureListener(e -> {
                                        btnConfirmarEnviarJustificativa.setEnabled(true);
                                        Toast.makeText(this, "Erro ao processar anexos: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                                    });
                        })
                        .addOnFailureListener(e -> {
                            btnConfirmarEnviarJustificativa.setEnabled(true);
                            Toast.makeText(this, "Erro de conexão: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                        });
            });
        }

        dialog.show();
    }

    private void exibirDialogEscolhaAnexoDialog() {
        if (dialogAnexosSelecionados.size() >= AnexoHelper.LIMITE_QUANTIDADE) {
            Toast.makeText(this, "Limite máximo de " + AnexoHelper.LIMITE_QUANTIDADE + " anexos atingido.", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] opcoes = new String[]{"Documento PDF", "Galeria / Fotos", "Tirar Foto (Câmera)"};
        new AlertDialog.Builder(this)
                .setTitle("Anexar Comprovante de Falta")
                .setItems(opcoes, (dialog, which) -> {
                    if (which == 0) {
                        openDocumentLauncher.launch(new String[]{"application/pdf"});
                    } else if (which == 1) {
                        getContentLauncher.launch("image/*");
                    } else if (which == 2) {
                        abrirCameraParaAnexoDialog();
                    }
                })
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void abrirCameraParaAnexoDialog() {
        try {
            File picturesDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            File photoFile = new File(picturesDir, "foto_justificativa_" + System.currentTimeMillis() + ".jpg");
            cameraTempUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            takePictureLauncher.launch(cameraTempUri);
        } catch (Exception e) {
            Toast.makeText(this, "Erro ao preparar câmera: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void adicionarAnexoDialog(Uri uri) {
        AnexoItem item = AnexoHelper.obterInfoAnexo(this, uri);
        if (item != null) {
            if (item.getTamanhoBytes() > AnexoHelper.LIMITE_TAMANHO_BYTES) {
                Toast.makeText(this, "O arquivo " + item.getNomeExibicao() + " excede o limite de 10 MB.", Toast.LENGTH_LONG).show();
                return;
            }
            dialogAnexosSelecionados.add(item);
            if (dialogAnexoAdapter != null) {
                dialogAnexoAdapter.setAnexos(dialogAnexosSelecionados);
            }
        }
    }
}
