package com.easyclock.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.easyclock.app.R;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.HoleriteDAO;
import com.easyclock.app.model.AnexoItem;
import com.easyclock.app.model.Funcionario;
import com.easyclock.app.model.Holerite;
import com.easyclock.app.service.AnexoHelper;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class HoleriteRhActivity extends AppCompatActivity {

    private static final String TAG = "HoleriteRhActivity";

    private MaterialToolbar toolbarHoleriteRh;
    private TextView tvInstrucaoHoleriteRh;
    private TextInputEditText etNomeFuncionarioHolerite;
    private TextInputEditText etSetorHolerite;
    private TextInputEditText etAnoHolerite;
    private TextView tvNomeArquivoAnexo;
    private MaterialButton btnSelecionarArquivo;
    private MaterialButton btnAnexarEConfirmarHolerite;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private HoleriteDAO holeriteDAO;

    private String rhUid;
    private String empresaIdRh;
    private String targetFuncionarioUid;
    private Funcionario funcionarioSelecionado;

    private Uri pdfSelecionadoUri;
    private AnexoItem anexoPdfInfo;

    private final ActivityResultLauncher<String[]> openDocumentLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    processarPdfSelecionado(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_holerite_rh);

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        holeriteDAO = new HoleriteDAO();

        if (getIntent() != null && getIntent().hasExtra("funcionarioUid")) {
            targetFuncionarioUid = getIntent().getStringExtra("funcionarioUid");
        }

        if (targetFuncionarioUid == null || targetFuncionarioUid.trim().isEmpty()) {
            Toast.makeText(this, "Funcionário destinatário não especificado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        toolbarHoleriteRh = findViewById(R.id.toolbarHoleriteRh);
        if (toolbarHoleriteRh != null) {
            toolbarHoleriteRh.setNavigationOnClickListener(v -> finish());
            toolbarHoleriteRh.setTitle("ANEXAR HOLERITE (PDF)");
        }

        tvInstrucaoHoleriteRh = findViewById(R.id.tvInstrucaoHoleriteRh);
        if (tvInstrucaoHoleriteRh != null) {
            tvInstrucaoHoleriteRh.setText("Confira o colaborador, selecione o ano e o mês de referência para anexar o arquivo PDF do holerite:");
        }

        etNomeFuncionarioHolerite = findViewById(R.id.etNomeFuncionarioHolerite);
        etSetorHolerite = findViewById(R.id.etSetorHolerite);
        etAnoHolerite = findViewById(R.id.etAnoHolerite);

        tvNomeArquivoAnexo = findViewById(R.id.tvNomeArquivoAnexo);
        btnSelecionarArquivo = findViewById(R.id.btnSelecionarArquivo);
        btnAnexarEConfirmarHolerite = findViewById(R.id.btnAnexarEConfirmarHolerite);

        if (etAnoHolerite != null) {
            int currentYear = Calendar.getInstance().get(Calendar.YEAR);
            etAnoHolerite.setText(String.valueOf(currentYear));
        }

        if (btnSelecionarArquivo != null) {
            btnSelecionarArquivo.setOnClickListener(v -> openDocumentLauncher.launch(new String[]{"application/pdf"}));
        }

        if (btnAnexarEConfirmarHolerite != null) {
            btnAnexarEConfirmarHolerite.setOnClickListener(v -> validarEAnexarHolerite());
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
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode gerenciar holerites.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    empresaIdRh = func.getEmpresaId();
                    carregarFuncionarioDestinatario();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Erro ao carregar perfil do RH.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarFuncionarioDestinatario() {
        if (empresaIdRh == null || empresaIdRh.trim().isEmpty() || targetFuncionarioUid == null) return;

        funcionarioDAO.buscarPorUid(targetFuncionarioUid)
                .addOnSuccessListener(f -> {
                    if (f == null || !"ATIVO".equalsIgnoreCase(f.getStatus()) || !empresaIdRh.equalsIgnoreCase(f.getEmpresaId())) {
                        Toast.makeText(this, "Funcionário destinatário não encontrado ou de outra empresa.", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    funcionarioSelecionado = f;

                    if (etNomeFuncionarioHolerite != null) {
                        String cargoStr = f.getCargo() != null && !f.getCargo().isEmpty() ? " (" + f.getCargo() + ")" : "";
                        etNomeFuncionarioHolerite.setText((f.getNome() != null ? f.getNome() : "Sem Nome") + cargoStr);
                    }

                    if (etSetorHolerite != null) {
                        etSetorHolerite.setText(f.getSetorId() != null ? f.getSetorId() : "Geral");
                    }

                    verificarECancelarHoleriteExistente(f);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Erro ao carregar dados do funcionário destinatário.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void verificarECancelarHoleriteExistente(Funcionario f) {
        if (f == null || f.getUid() == null) return;

        holeriteDAO.listarPorEmpresa(empresaIdRh)
                .addOnSuccessListener(lista -> {
                    if (lista == null) return;
                    Holerite holeriteAtivoRecente = null;
                    long max48hMs = 48L * 60L * 60L * 1000L;
                    long agoraMs = System.currentTimeMillis();

                    for (Holerite h : lista) {
                        if (h != null && f.getUid().equals(h.getFuncionarioId()) && !"CANCELADO".equalsIgnoreCase(h.getStatus())) {
                            long criadoMs = h.getCriadoEm() != null ? h.getCriadoEm().toDate().getTime() : agoraMs;
                            if ((agoraMs - criadoMs) < max48hMs) {
                                holeriteAtivoRecente = h;
                                break;
                            }
                        }
                    }

                    if (holeriteAtivoRecente != null && toolbarHoleriteRh != null) {
                        final Holerite hTarget = holeriteAtivoRecente;
                        toolbarHoleriteRh.inflateMenu(R.menu.menu_filtro_colaboradores);
                        toolbarHoleriteRh.getMenu().clear();
                        toolbarHoleriteRh.getMenu().add("CANCELAR HOLERITE").setOnMenuItemClickListener(item -> {
                            exibirDialogoCancelarHolerite(hTarget);
                            return true;
                        });
                    }
                });
    }

    private void exibirDialogoCancelarHolerite(Holerite h) {
        if (h == null || rhUid == null) return;

        final android.widget.EditText etMotivo = new android.widget.EditText(this);
        etMotivo.setHint("Motivo do cancelamento (obrigatório)");
        etMotivo.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        String mesAno = h.getMesAnoExibicao() != null ? h.getMesAnoExibicao() : (h.getMesReferencia() + "/" + h.getAnoReferencia());

        new AlertDialog.Builder(this)
                .setTitle("Cancelar holerite")
                .setMessage("Tem certeza de que deseja cancelar este holerite de " + mesAno + " para " + (funcionarioSelecionado != null ? funcionarioSelecionado.getNome() : h.getFuncionarioId()) + "? O documento deixará de estar disponível para o funcionário.")
                .setView(etMotivo)
                .setPositiveButton("CONFIRMAR CANCELAMENTO", (dialog, which) -> {
                    String motivoStr = etMotivo.getText() != null ? etMotivo.getText().toString().trim() : "";

                    if (motivoStr.isEmpty()) {
                        Toast.makeText(this, "Informe o motivo do cancelamento.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    holeriteDAO.cancelarHolerite(h.getId(), rhUid, motivoStr)
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Holerite cancelado com sucesso.", Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Erro ao cancelar holerite.";
                                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                            });
                })
                .setNegativeButton("VOLTAR", null)
                .show();
    }

    private void processarPdfSelecionado(Uri uri) {
        pdfSelecionadoUri = uri;
        anexoPdfInfo = AnexoHelper.obterInfoAnexo(this, uri);

        if (anexoPdfInfo != null) {
            if (!anexoPdfInfo.isPdf()) {
                Toast.makeText(this, "Por favor, selecione um arquivo válido no formato PDF.", Toast.LENGTH_LONG).show();
                pdfSelecionadoUri = null;
                anexoPdfInfo = null;
                if (tvNomeArquivoAnexo != null) tvNomeArquivoAnexo.setText("Nenhum arquivo PDF selecionado");
                return;
            }

            if (anexoPdfInfo.getTamanhoBytes() > AnexoHelper.LIMITE_TAMANHO_BYTES) {
                Toast.makeText(this, "O arquivo PDF excede o limite máximo de 10 MB.", Toast.LENGTH_LONG).show();
                pdfSelecionadoUri = null;
                anexoPdfInfo = null;
                if (tvNomeArquivoAnexo != null) tvNomeArquivoAnexo.setText("Nenhum arquivo PDF selecionado");
                return;
            }

            if (tvNomeArquivoAnexo != null) {
                tvNomeArquivoAnexo.setText(anexoPdfInfo.getNomeExibicao() + " (" + AnexoHelper.formatarTamanho(anexoPdfInfo.getTamanhoBytes()) + ")");
            }
        }
    }

    private void validarEAnexarHolerite() {
        if (funcionarioSelecionado == null) {
            Toast.makeText(this, "Nenhum colaborador destinatário selecionado.", Toast.LENGTH_SHORT).show();
            return;
        }

        String anoStr = etAnoHolerite != null && etAnoHolerite.getText() != null ? etAnoHolerite.getText().toString().trim() : "";
        if (anoStr.isEmpty() || !anoStr.matches("^[2-9][0-9]{3}$")) {
            if (etAnoHolerite != null) {
                etAnoHolerite.setError("Informe um ano válido (e.g. 2026).");
                etAnoHolerite.requestFocus();
            }
            return;
        }

        int ano = Integer.parseInt(anoStr);
        int mes = Calendar.getInstance().get(Calendar.YEAR) == ano ? (Calendar.getInstance().get(Calendar.MONTH) + 1) : 1;

        if (pdfSelecionadoUri == null || anexoPdfInfo == null) {
            Toast.makeText(this, "Por favor, selecione o arquivo PDF do holerite antes de confirmar.", Toast.LENGTH_LONG).show();
            return;
        }

        String[] mesesNomes = new String[]{"Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"};

        new AlertDialog.Builder(this)
                .setTitle("Selecionar Mês de Referência")
                .setSingleChoiceItems(mesesNomes, mes - 1, (dialog, which) -> {
                    int mesSel = which + 1;
                    dialog.dismiss();
                    executarPersistenciaHolerite(funcionarioSelecionado, mesSel, ano, mesesNomes[which]);
                })
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void executarPersistenciaHolerite(Funcionario func, int mes, int ano, String mesNome) {
        String mesAnoExib = mesNome + " / " + ano;

        if (btnAnexarEConfirmarHolerite != null) btnAnexarEConfirmarHolerite.setEnabled(false);

        Log.d(TAG, "HOLERITE_DEBUG: Checando existência prévia para " + func.getUid() + " (" + mes + "/" + ano + ")");

        holeriteDAO.verificarExisteHolerite(func.getUid(), mes, ano)
                .addOnSuccessListener(jaExiste -> {
                    Log.d(TAG, "HOLERITE_DEBUG: Checagem concluída. Documento já existe? " + jaExiste);
                    if (jaExiste) {
                        new AlertDialog.Builder(this)
                                .setTitle("Holerite Já Existente")
                                .setMessage("Já existe um holerite cadastrado para " + func.getNome() + " referente a " + mesAnoExib + ". Deseja substituir o arquivo?")
                                .setPositiveButton("SUBSTITUIR", (dialog, which) -> efetivarGravacaoHolerite(func, mes, ano, mesAnoExib))
                                .setNegativeButton("CANCELAR", (dialog, which) -> {
                                    if (btnAnexarEConfirmarHolerite != null) btnAnexarEConfirmarHolerite.setEnabled(true);
                                })
                                .setCancelable(false)
                                .show();
                    } else {
                        efetivarGravacaoHolerite(func, mes, ano, mesAnoExib);
                    }
                })
                .addOnFailureListener(e -> {
                    if (btnAnexarEConfirmarHolerite != null) btnAnexarEConfirmarHolerite.setEnabled(true);

                    Log.e(TAG, "HOLERITE_DEBUG: Erro ao verificar existência do holerite: " + e.getLocalizedMessage(), e);

                    if (e instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
                        com.google.firebase.firestore.FirebaseFirestoreException fe = (com.google.firebase.firestore.FirebaseFirestoreException) e;
                        if (fe.getCode() == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            Toast.makeText(this, "Acesso negado: Você não possui permissão para gerenciar holerites desta empresa.", Toast.LENGTH_LONG).show();
                            return;
                        }
                    }

                    Toast.makeText(this, "Erro de conexão ao verificar holerite: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void efetivarGravacaoHolerite(Funcionario func, int mes, int ano, String mesAnoExib) {
        List<AnexoItem> listaAnexos = new ArrayList<>();
        listaAnexos.add(anexoPdfInfo);

        String tempHolId = func.getUid() + "_" + ano + "_" + mes;

        Log.d("HOLERITE_DEBUG", String.format(
                "HOLERITE_DEBUG: Iniciando processamento do holerite para %s (UID: %s, Empresa: %s). RH Uid: %s (Empresa RH: %s)",
                func.getNome(), func.getUid(), func.getEmpresaId(), rhUid, empresaIdRh
        ));

        AnexoHelper.processarEEnviarAnexos(this, empresaIdRh, func.getUid(), "holerite", tempHolId, listaAnexos)
                .addOnSuccessListener(anexosProcessados -> {
                    AnexoItem processado = !anexosProcessados.isEmpty() ? anexosProcessados.get(0) : anexoPdfInfo;

                    Holerite h = new Holerite();
                    h.setFuncionarioId(func.getUid());
                    h.setEmpresaId(empresaIdRh);
                    h.setNomeFuncionario(func.getNome());
                    h.setMesReferencia(mes);
                    h.setAnoReferencia(ano);
                    h.setMesAnoExibicao(mesAnoExib);
                    h.setNomeArquivo(processado.getNomeExibicao());
                    h.setTamanhoBytes(processado.getTamanhoBytes());
                    h.setCaminhoStorage(processado.getCaminhoStorage());
                    h.setDownloadUrl(processado.getDownloadUrl());
                    h.setUriLocal(processado.getUriLocal());
                    h.setConteudoBase64(processado.getConteudoBase64());
                    h.setRhUid(rhUid);

                    holeriteDAO.salvarHolerite(h)
                            .addOnSuccessListener(id -> {
                                Log.d("HOLERITE_DEBUG", "HOLERITE_DEBUG: Sucesso ao anexar e disponibilizar holerite em holerites/" + id);
                                Toast.makeText(this, "Holerite PDF de " + mesAnoExib + " anexado com sucesso para " + func.getNome() + "!", Toast.LENGTH_LONG).show();
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                if (btnAnexarEConfirmarHolerite != null) btnAnexarEConfirmarHolerite.setEnabled(true);
                                Log.e("HOLERITE_DEBUG", String.format(
                                        "HOLERITE_DEBUG: Falha ao executar CREATE/SET em holerites/%s: %s | Mensagem: %s",
                                        tempHolId, e.getClass().getSimpleName(), e.getLocalizedMessage()
                                ), e);
                                Toast.makeText(this, "Falha ao salvar holerite no banco: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    if (btnAnexarEConfirmarHolerite != null) btnAnexarEConfirmarHolerite.setEnabled(true);
                    Log.e("HOLERITE_DEBUG", "HOLERITE_DEBUG: Falha no processamento do anexo PDF: " + e.getLocalizedMessage(), e);
                    Toast.makeText(this, "Erro ao processar arquivo PDF: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                });
    }
}
