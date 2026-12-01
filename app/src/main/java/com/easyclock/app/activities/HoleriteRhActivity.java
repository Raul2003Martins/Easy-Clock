package com.easyclock.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.adapters.HoleriteRhAdapter;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class HoleriteRhActivity extends AppCompatActivity {

    private static final String TAG = "HoleriteRhActivity";

    private ProgressBar progressBarHoleritesRh;
    private Spinner spFuncionariosHoleriteRh;
    private TextView tvEmptyStateHoleritesRh;
    private RecyclerView rvHistoricoHoleritesRh;
    private MaterialButton btnAbrirModalEnviarHolerite;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private HoleriteDAO holeriteDAO;
    private HoleriteRhAdapter holeriteRhAdapter;

    private String rhUid;
    private String empresaIdRh;
    private String targetFuncionarioUidInitial;

    private final List<Funcionario> listaFuncionarios = new ArrayList<>();
    private Funcionario funcionarioSelecionado;

    private Uri pdfSelecionadoUri;
    private AnexoItem anexoPdfInfo;
    private TextView tvNomeArquivoPdfModalRef;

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
            targetFuncionarioUidInitial = getIntent().getStringExtra("funcionarioUid");
        }

        inicializarComponentes();
        carregarEValidarRh();
    }

    private void inicializarComponentes() {
        MaterialToolbar toolbarHoleriteRh = findViewById(R.id.toolbarHoleriteRh);
        if (toolbarHoleriteRh != null) {
            toolbarHoleriteRh.setNavigationOnClickListener(v -> finish());
            toolbarHoleriteRh.setTitle("Gerenciar Holerites");
        }

        progressBarHoleritesRh = findViewById(R.id.progressBarHoleritesRh);
        spFuncionariosHoleriteRh = findViewById(R.id.spFuncionariosHoleriteRh);
        tvEmptyStateHoleritesRh = findViewById(R.id.tvEmptyStateHoleritesRh);
        rvHistoricoHoleritesRh = findViewById(R.id.rvHistoricoHoleritesRh);
        btnAbrirModalEnviarHolerite = findViewById(R.id.btnAbrirModalEnviarHolerite);

        holeriteRhAdapter = new HoleriteRhAdapter(new HoleriteRhAdapter.OnHoleriteRhActionListener() {
            @Override
            public void onVisualizar(Holerite holerite) {
                abrirHoleritePdf(holerite);
            }

            @Override
            public void onCancelar(Holerite holerite) {
                exibirDialogoCancelarHolerite(holerite);
            }
        });

        if (rvHistoricoHoleritesRh != null) {
            rvHistoricoHoleritesRh.setLayoutManager(new LinearLayoutManager(this));
            rvHistoricoHoleritesRh.setAdapter(holeriteRhAdapter);
        }

        if (btnAbrirModalEnviarHolerite != null) {
            btnAbrirModalEnviarHolerite.setEnabled(false);
            btnAbrirModalEnviarHolerite.setOnClickListener(v -> abrirModalEnviarHolerite());
        }
    }

    private void carregarEValidarRh() {
        rhUid = autenticacaoService.getUidAtual();
        if (rhUid == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        exibirLoading(true);

        funcionarioDAO.buscarPorUid(rhUid)
                .addOnSuccessListener(func -> {
                    if (func == null || !"RH".equalsIgnoreCase(func.getPerfil()) || !"ATIVO".equalsIgnoreCase(func.getStatus())) {
                        exibirLoading(false);
                        Toast.makeText(this, "Acesso negado. Apenas RH ativo pode gerenciar holerites.", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    empresaIdRh = func.getEmpresaId();
                    carregarListaFuncionariosEmpresa();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar perfil do RH.", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void carregarListaFuncionariosEmpresa() {
        if (empresaIdRh == null || empresaIdRh.trim().isEmpty()) return;

        funcionarioDAO.listarPorEmpresa(empresaIdRh)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    listaFuncionarios.clear();
                    if (lista != null) {
                        for (Funcionario f : lista) {
                            if (f != null && f.getUid() != null) {
                                listaFuncionarios.add(f);
                            }
                        }
                    }

                    // Ordenar por nome alfabético
                    Collections.sort(listaFuncionarios, Comparator.comparing(f -> (f.getNome() != null ? f.getNome().toLowerCase() : "")));

                    List<String> nomesSpinner = new ArrayList<>();
                    nomesSpinner.add("Selecione o funcionário");

                    int preSelectIndex = 0;
                    for (int i = 0; i < listaFuncionarios.size(); i++) {
                        Funcionario f = listaFuncionarios.get(i);
                        String rotulo = (f.getNome() != null ? f.getNome() : "Sem nome");
                        if ("DESLIGADO".equalsIgnoreCase(f.getStatus())) {
                            rotulo += " (Desligado)";
                        }
                        nomesSpinner.add(rotulo);

                        if (targetFuncionarioUidInitial != null && targetFuncionarioUidInitial.equals(f.getUid())) {
                            preSelectIndex = i + 1;
                        }
                    }

                    ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(HoleriteRhActivity.this, android.R.layout.simple_spinner_item, nomesSpinner);
                    spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

                    if (spFuncionariosHoleriteRh != null) {
                        spFuncionariosHoleriteRh.setAdapter(spinnerAdapter);
                        spFuncionariosHoleriteRh.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                            @Override
                            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                                if (position > 0 && position - 1 < listaFuncionarios.size()) {
                                    funcionarioSelecionado = listaFuncionarios.get(position - 1);
                                    if (btnAbrirModalEnviarHolerite != null) {
                                        boolean isDesligado = "DESLIGADO".equalsIgnoreCase(funcionarioSelecionado.getStatus());
                                        btnAbrirModalEnviarHolerite.setEnabled(!isDesligado);
                                    }
                                    carregarHistoricoHoleritesColaborador(funcionarioSelecionado.getUid());
                                } else {
                                    funcionarioSelecionado = null;
                                    if (btnAbrirModalEnviarHolerite != null) {
                                        btnAbrirModalEnviarHolerite.setEnabled(false);
                                    }
                                    if (holeriteRhAdapter != null) {
                                        holeriteRhAdapter.setLista(null);
                                    }
                                    atualizarEmptyState("Selecione um funcionário para consultar seus holerites.", true);
                                }
                            }

                            @Override
                            public void onNothingSelected(AdapterView<?> parent) {
                            }
                        });

                        if (preSelectIndex > 0) {
                            spFuncionariosHoleriteRh.setSelection(preSelectIndex);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar colaboradores: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void carregarHistoricoHoleritesColaborador(String funcUid) {
        if (funcUid == null || empresaIdRh == null) return;

        exibirLoading(true);

        holeriteDAO.listarPorEmpresa(empresaIdRh)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    List<Holerite> holeritesColaborador = new ArrayList<>();
                    if (lista != null) {
                        for (Holerite h : lista) {
                            if (h != null && funcUid.equals(h.getFuncionarioId())) {
                                holeritesColaborador.add(h);
                            }
                        }
                    }

                    // Ordenar por ano e mês decrescente
                    Collections.sort(holeritesColaborador, (h1, h2) -> {
                        int compAno = Integer.compare(h2.getAnoReferencia(), h1.getAnoReferencia());
                        if (compAno != 0) return compAno;
                        return Integer.compare(h2.getMesReferencia(), h1.getMesReferencia());
                    });

                    if (holeriteRhAdapter != null) {
                        holeriteRhAdapter.setLista(holeritesColaborador);
                    }

                    boolean vazia = holeritesColaborador.isEmpty();
                    atualizarEmptyState("Nenhum holerite enviado para este funcionário.", vazia);
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar histórico: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void abrirModalEnviarHolerite() {
        if (funcionarioSelecionado == null) {
            Toast.makeText(this, "Selecione um funcionário destinatário.", Toast.LENGTH_SHORT).show();
            return;
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_enviar_holerite, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etNome = dialogView.findViewById(R.id.etNomeFuncionarioEnviarHoleriteModal);
        Spinner spMes = dialogView.findViewById(R.id.spMesEnviarHoleriteModal);
        TextInputEditText etAno = dialogView.findViewById(R.id.etAnoEnviarHoleriteModal);
        MaterialButton btnSelecionarPdf = dialogView.findViewById(R.id.btnSelecionarPdfModal);
        tvNomeArquivoPdfModalRef = dialogView.findViewById(R.id.tvNomeArquivoPdfModal);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarEnviarModal);
        MaterialButton btnEnviar = dialogView.findViewById(R.id.btnEnviarHoleriteModal);

        if (etNome != null) {
            etNome.setText(funcionarioSelecionado.getNome() != null ? funcionarioSelecionado.getNome() : "");
        }

        int anoAtual = Calendar.getInstance().get(Calendar.YEAR);
        int mesAtual = Calendar.getInstance().get(Calendar.MONTH) + 1;

        if (etAno != null) {
            etAno.setText(String.valueOf(anoAtual));
        }

        String[] mesesNomes = new String[]{"Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"};
        ArrayAdapter<String> mesAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, mesesNomes);
        mesAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spMes != null) {
            spMes.setAdapter(mesAdapter);
            spMes.setSelection(mesAtual - 1);
        }

        pdfSelecionadoUri = null;
        anexoPdfInfo = null;
        if (tvNomeArquivoPdfModalRef != null) {
            tvNomeArquivoPdfModalRef.setText("Nenhum arquivo PDF selecionado");
        }

        if (btnSelecionarPdf != null) {
            btnSelecionarPdf.setOnClickListener(v -> openDocumentLauncher.launch(new String[]{"application/pdf"}));
        }

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        final Funcionario finalFunc = funcionarioSelecionado;

        if (btnEnviar != null) {
            btnEnviar.setOnClickListener(v -> {
                String anoStr = etAno != null && etAno.getText() != null ? etAno.getText().toString().trim() : "";

                if (anoStr.isEmpty() || !anoStr.matches("^[2-9][0-9]{3}$")) {
                    if (etAno != null) etAno.setError("Informe um ano válido.");
                    return;
                }

                int anoSel = Integer.parseInt(anoStr);
                int mesSel = (spMes != null ? spMes.getSelectedItemPosition() : 0) + 1;
                String mesNomeSel = mesesNomes[mesSel - 1];

                if (pdfSelecionadoUri == null || anexoPdfInfo == null) {
                    Toast.makeText(this, "Selecione o arquivo PDF do holerite.", Toast.LENGTH_SHORT).show();
                    return;
                }

                String confirmMsg = String.format(Locale.getDefault(),
                        "Resumo do Envio:\n• Funcionário: %s\n• Competência: %s / %d\n• Arquivo: %s\n\nTem certeza de que deseja enviar este holerite para o funcionário selecionado?",
                        finalFunc.getNome(), mesNomeSel, anoSel, anexoPdfInfo.getNomeExibicao());

                new AlertDialog.Builder(this)
                        .setTitle("Confirmar envio")
                        .setMessage(confirmMsg)
                        .setPositiveButton("CONFIRMAR ENVIO", (cDialog, which) -> {
                            btnEnviar.setEnabled(false);
                            exibirLoading(true);

                            efetivarPersistenciaHolerite(dialog, finalFunc, mesSel, anoSel, mesNomeSel + " / " + anoSel, btnEnviar);
                        })
                        .setNegativeButton("VOLTAR", null)
                        .show();
            });
        }

        dialog.show();
    }

    private void processarPdfSelecionado(Uri uri) {
        pdfSelecionadoUri = uri;
        anexoPdfInfo = AnexoHelper.obterInfoAnexo(this, uri);

        if (anexoPdfInfo != null) {
            if (!anexoPdfInfo.isPdf()) {
                Toast.makeText(this, "Selecione um arquivo válido no formato PDF.", Toast.LENGTH_SHORT).show();
                pdfSelecionadoUri = null;
                anexoPdfInfo = null;
                if (tvNomeArquivoPdfModalRef != null) tvNomeArquivoPdfModalRef.setText("Nenhum arquivo PDF selecionado");
                return;
            }

            if (anexoPdfInfo.getTamanhoBytes() > AnexoHelper.LIMITE_TAMANHO_BYTES) {
                Toast.makeText(this, "O arquivo PDF excede o limite de 10 MB.", Toast.LENGTH_SHORT).show();
                pdfSelecionadoUri = null;
                anexoPdfInfo = null;
                if (tvNomeArquivoPdfModalRef != null) tvNomeArquivoPdfModalRef.setText("Nenhum arquivo PDF selecionado");
                return;
            }

            if (tvNomeArquivoPdfModalRef != null) {
                tvNomeArquivoPdfModalRef.setText(anexoPdfInfo.getNomeExibicao() + " (" + AnexoHelper.formatarTamanho(anexoPdfInfo.getTamanhoBytes()) + ")");
            }
        }
    }

    private void efetivarPersistenciaHolerite(AlertDialog dialog, Funcionario func, int mes, int ano, String mesAnoExib, MaterialButton btnEnviar) {
        List<AnexoItem> listaAnexos = new ArrayList<>();
        listaAnexos.add(anexoPdfInfo);

        // Gera ID único garantindo que o holerite anterior (mesmo cancelado) seja preservado
        String timestampUnico = String.valueOf(System.currentTimeMillis());
        String tempHolId = func.getUid() + "_" + ano + "_" + mes + "_" + timestampUnico;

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
                                exibirLoading(false);
                                dialog.dismiss();
                                Toast.makeText(this, "Holerite de " + mesAnoExib + " enviado com sucesso para " + func.getNome() + "!", Toast.LENGTH_LONG).show();
                                carregarHistoricoHoleritesColaborador(func.getUid());
                            })
                            .addOnFailureListener(e -> {
                                exibirLoading(false);
                                btnEnviar.setEnabled(true);
                                Toast.makeText(this, "Falha ao salvar holerite: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    btnEnviar.setEnabled(true);
                    Toast.makeText(this, "Erro ao processar arquivo PDF: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void abrirHoleritePdf(Holerite h) {
        if (h == null) return;

        AnexoItem item = new AnexoItem(
                h.getId(),
                h.getNomeArquivo() != null ? h.getNomeArquivo() : "holerite.pdf",
                h.getMimeType() != null ? h.getMimeType() : "application/pdf",
                h.getTamanhoBytes(),
                h.getUriLocal()
        );
        item.setCaminhoStorage(h.getCaminhoStorage());
        item.setDownloadUrl(h.getDownloadUrl());
        item.setConteudoBase64(h.getConteudoBase64());

        AnexoHelper.abrirAnexo(this, item);
    }

    private void exibirDialogoCancelarHolerite(Holerite h) {
        if (h == null || rhUid == null) return;

        final EditText etMotivo = new EditText(this);
        etMotivo.setHint("Motivo do cancelamento (obrigatório)");
        etMotivo.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        String mesAno = h.getMesAnoExibicao() != null ? h.getMesAnoExibicao() : (h.getMesReferencia() + "/" + h.getAnoReferencia());
        String nomeTarget = funcionarioSelecionado != null ? funcionarioSelecionado.getNome() : h.getFuncionarioId();

        new AlertDialog.Builder(this)
                .setTitle("Cancelar holerite")
                .setMessage("Tem certeza de que deseja cancelar este holerite de " + mesAno + " para " + nomeTarget + "? O documento deixará de estar disponível para o funcionário.")
                .setView(etMotivo)
                .setPositiveButton("CONFIRMAR CANCELAMENTO", (cDialog, which) -> {
                    String motivoStr = etMotivo.getText() != null ? etMotivo.getText().toString().trim() : "";

                    if (motivoStr.isEmpty()) {
                        Toast.makeText(this, "Informe o motivo do cancelamento.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    exibirLoading(true);

                    holeriteDAO.cancelarHolerite(h.getId(), rhUid, motivoStr)
                            .addOnSuccessListener(unused -> {
                                exibirLoading(false);
                                Toast.makeText(this, "Holerite cancelado com sucesso.", Toast.LENGTH_SHORT).show();
                                if (funcionarioSelecionado != null) {
                                    carregarHistoricoHoleritesColaborador(funcionarioSelecionado.getUid());
                                }
                            })
                            .addOnFailureListener(e -> {
                                exibirLoading(false);
                                String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Erro ao cancelar holerite.";
                                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                            });
                })
                .setNegativeButton("VOLTAR", null)
                .show();
    }

    private void exibirLoading(boolean carregando) {
        if (progressBarHoleritesRh != null) {
            progressBarHoleritesRh.setVisibility(carregando ? View.VISIBLE : View.GONE);
        }
        if (rvHistoricoHoleritesRh != null) {
            rvHistoricoHoleritesRh.setVisibility(carregando ? View.GONE : View.VISIBLE);
        }
        if (carregando && tvEmptyStateHoleritesRh != null) {
            tvEmptyStateHoleritesRh.setVisibility(View.GONE);
        }
    }

    private void atualizarEmptyState(String mensagem, boolean vazia) {
        if (tvEmptyStateHoleritesRh != null) {
            tvEmptyStateHoleritesRh.setText(mensagem);
            tvEmptyStateHoleritesRh.setVisibility(vazia ? View.VISIBLE : View.GONE);
        }
        if (rvHistoricoHoleritesRh != null) {
            rvHistoricoHoleritesRh.setVisibility(vazia ? View.GONE : View.VISIBLE);
        }
    }
}
