package com.easyclock.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.BuildConfig;
import com.easyclock.app.R;
import com.easyclock.app.adapters.FuncionarioAdapter;
import com.easyclock.app.adapters.SetorAdapter;
import com.easyclock.app.adapters.SolicitacaoCadastroAdapter;
import com.easyclock.app.dao.BancoHorasDAO;
import com.easyclock.app.dao.FuncionarioDAO;
import com.easyclock.app.dao.SetorDAO;
import com.easyclock.app.model.Funcionario;
import com.easyclock.app.model.Setor;
import com.easyclock.app.service.AutenticacaoService;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ColaboradoresActivity extends AppCompatActivity {

    private MaterialToolbar toolbarColaboradores;
    private TextInputEditText etSearchColaborador;
    private TabLayout tabLayoutColaboradores;
    private MaterialButton btnCriarNovoSetor;
    private RecyclerView rvColaboradores;
    private ProgressBar pbLoadingColaboradores;
    private TextView tvEmptyStateColaboradores;

    private AutenticacaoService autenticacaoService;
    private FuncionarioDAO funcionarioDAO;
    private SetorDAO setorDAO;
    private BancoHorasDAO bancoHorasDAO;

    private FuncionarioAdapter funcionarioAdapter;
    private SolicitacaoCadastroAdapter solicitacaoAdapter;
    private SetorAdapter setorAdapter;

    private String empresaIdRh;
    private int abaAtual = 0; // 0: Funcionários, 1: Solicitações, 2: Setores
    private String filtroStatusColaborador = "ATIVO"; // ATIVO ou DESLIGADO

    private final Map<String, String> mapaSetoresNomes = new HashMap<>();
    private final Map<String, Long> mapaSaldosMinutos = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_colaboradores);

        if (BuildConfig.DEBUG) {
            Log.d("ColaboradoresActivity", "onCreate: Inicializando ColaboradoresActivity...");
        }

        autenticacaoService = new AutenticacaoService();
        funcionarioDAO = new FuncionarioDAO();
        setorDAO = new SetorDAO();
        bancoHorasDAO = new BancoHorasDAO();

        inicializarComponentes();
        configurarAdapters();
        configurarListeners();
        carregarDadosRh();
    }

    private void inicializarComponentes() {
        toolbarColaboradores = findViewById(R.id.toolbarColaboradores);
        etSearchColaborador = findViewById(R.id.etSearchColaborador);
        tabLayoutColaboradores = findViewById(R.id.tabLayoutColaboradores);
        btnCriarNovoSetor = findViewById(R.id.btnCriarNovoSetor);
        rvColaboradores = findViewById(R.id.rvColaboradores);
        pbLoadingColaboradores = findViewById(R.id.pbLoadingColaboradores);
        tvEmptyStateColaboradores = findViewById(R.id.tvEmptyStateColaboradores);

        if (rvColaboradores != null) {
            rvColaboradores.setLayoutManager(new LinearLayoutManager(this));
        }
    }

    private void configurarAdapters() {
        funcionarioAdapter = new FuncionarioAdapter(
                funcionario -> {
                    if (funcionario == null) return;

                    if ("DESLIGADO".equalsIgnoreCase(funcionario.getStatus())) {
                        String[] opcoesDesligado = new String[]{"Ver Espelho de Ponto"};
                        new AlertDialog.Builder(this)
                                .setTitle((funcionario.getNome() != null ? funcionario.getNome() : "Colaborador") + " (Desligado)")
                                .setItems(opcoesDesligado, (dialog, which) -> {
                                    if (which == 0) {
                                        Intent intent = new Intent(ColaboradoresActivity.this, EspelhoPontoFuncionarioActivity.class);
                                        intent.putExtra("funcionarioUid", funcionario.getUid());
                                        intent.putExtra("funcionarioNome", funcionario.getNome());
                                        startActivity(intent);
                                    }
                                })
                                .setNegativeButton("CANCELAR", null)
                                .show();
                    } else {
                        String[] opcoes = new String[]{"Ver Espelho de Ponto", "Autorizar Recadastro Facial", "Deletar funcionário"};
                        new AlertDialog.Builder(this)
                                .setTitle(funcionario.getNome() != null ? funcionario.getNome() : "Opções do Colaborador")
                                .setItems(opcoes, (dialog, which) -> {
                                    if (which == 0) {
                                        Intent intent = new Intent(ColaboradoresActivity.this, EspelhoPontoFuncionarioActivity.class);
                                        intent.putExtra("funcionarioUid", funcionario.getUid());
                                        intent.putExtra("funcionarioNome", funcionario.getNome());
                                        startActivity(intent);
                                    } else if (which == 1) {
                                        confirmarAutorizacaoRecadastroFacial(funcionario);
                                    } else if (which == 2) {
                                        confirmarDesligamentoFuncionario(funcionario);
                                    }
                                })
                                .setNegativeButton("CANCELAR", null)
                                .show();
                    }
                },
                funcionario -> {
                    if (funcionario != null && !"DESLIGADO".equalsIgnoreCase(funcionario.getStatus())) {
                        abrirDialogoEditarColaborador(funcionario);
                    }
                }
        );

        solicitacaoAdapter = new SolicitacaoCadastroAdapter(new SolicitacaoCadastroAdapter.OnSolicitacaoAcaoListener() {
            @Override
            public void onAprovar(Funcionario funcionario) {
                confirmarAprovacao(funcionario);
            }

            @Override
            public void onRecusar(Funcionario funcionario) {
                confirmarRecusa(funcionario);
            }
        });

        setorAdapter = new SetorAdapter(new SetorAdapter.OnSetorAcaoListener() {
            @Override
            public void onEditarSetor(Setor setor) {
                abrirDialogoEditarSetor(setor);
            }

            @Override
            public void onAlternarStatusSetor(Setor setor) {
                alternarStatusSetor(setor);
            }
        });

        if (rvColaboradores != null) {
            rvColaboradores.setAdapter(funcionarioAdapter);
        }
    }

    private void configurarListeners() {
        if (toolbarColaboradores != null) {
            toolbarColaboradores.setNavigationOnClickListener(v -> finish());
            toolbarColaboradores.inflateMenu(R.menu.menu_filtro_colaboradores);
            toolbarColaboradores.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.action_filtrar_colaboradores) {
                    exibirDialogoFiltroStatusColaboradores();
                    return true;
                }
                return false;
            });
        }

        if (btnCriarNovoSetor != null) {
            btnCriarNovoSetor.setOnClickListener(v -> abrirDialogoCriarSetor());
        }

        if (tabLayoutColaboradores != null) {
            tabLayoutColaboradores.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
                @Override
                public void onTabSelected(TabLayout.Tab tab) {
                    abaAtual = tab.getPosition();
                    if (abaAtual == 0) {
                        if (btnCriarNovoSetor != null) btnCriarNovoSetor.setVisibility(View.GONE);
                        if (rvColaboradores != null) rvColaboradores.setAdapter(funcionarioAdapter);
                        carregarFuncionariosAtivos();
                    } else if (abaAtual == 1) {
                        if (btnCriarNovoSetor != null) btnCriarNovoSetor.setVisibility(View.GONE);
                        if (rvColaboradores != null) rvColaboradores.setAdapter(solicitacaoAdapter);
                        carregarSolicitacoesPendentes();
                    } else {
                        if (btnCriarNovoSetor != null) btnCriarNovoSetor.setVisibility(View.VISIBLE);
                        if (rvColaboradores != null) rvColaboradores.setAdapter(setorAdapter);
                        carregarSetores();
                    }
                }

                @Override
                public void onTabUnselected(TabLayout.Tab tab) {}

                @Override
                public void onTabReselected(TabLayout.Tab tab) {}
            });
        }

        if (etSearchColaborador != null) {
            etSearchColaborador.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String termo = s != null ? s.toString() : "";
                    if (abaAtual == 0) {
                        funcionarioAdapter.filtrar(termo);
                    } else if (abaAtual == 1) {
                        solicitacaoAdapter.filtrar(termo);
                    } else {
                        setorAdapter.filtrar(termo);
                    }
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void carregarDadosRh() {
        String uid = autenticacaoService.getUidAtual();
        if (uid == null) {
            Toast.makeText(this, "Usuário não autenticado.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        exibirLoading(true);

        funcionarioDAO.buscarPorUid(uid)
                .addOnSuccessListener(rh -> {
                    if (rh == null || !"RH".equalsIgnoreCase(rh.getPerfil()) || !"ATIVO".equalsIgnoreCase(rh.getStatus())) {
                        exibirLoading(false);
                        Toast.makeText(this, "Acesso restrito ao perfil de RH ativo.", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    empresaIdRh = rh.getEmpresaId();
                    carregarMapeamentosEFuncionarios();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar dados do usuário RH: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void carregarMapeamentosEFuncionarios() {
        if (empresaIdRh == null) return;

        setorDAO.listarPorEmpresa(empresaIdRh)
                .addOnSuccessListener(setores -> {
                    mapaSetoresNomes.clear();
                    if (setores != null) {
                        for (Setor s : setores) {
                            if (s.getId() != null && s.getNome() != null) {
                                mapaSetoresNomes.put(s.getId(), s.getNome());
                            }
                        }
                    }

                    bancoHorasDAO.listarPorEmpresa(empresaIdRh)
                            .addOnSuccessListener(bancos -> {
                                mapaSaldosMinutos.clear();
                                if (bancos != null) {
                                    for (com.easyclock.app.model.BancoHoras bh : bancos) {
                                        if (bh.getFuncionarioId() != null) {
                                            mapaSaldosMinutos.put(bh.getFuncionarioId(), bh.getSaldoTotalMinutos());
                                        }
                                    }
                                }
                                if ("DESLIGADO".equalsIgnoreCase(filtroStatusColaborador)) {
                                    carregarFuncionariosDesligados();
                                } else {
                                    carregarFuncionariosAtivos();
                                }
                            })
                            .addOnFailureListener(e -> carregarFuncionariosAtivos());
                })
                .addOnFailureListener(e -> carregarFuncionariosAtivos());
    }

    private void exibirDialogoFiltroStatusColaboradores() {
        String[] opcoesFiltro = new String[]{"Ativos", "Desligados"};
        int selecaoInicial = "DESLIGADO".equalsIgnoreCase(filtroStatusColaborador) ? 1 : 0;

        new AlertDialog.Builder(this)
                .setTitle("Filtrar Colaboradores")
                .setSingleChoiceItems(opcoesFiltro, selecaoInicial, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 1) {
                        filtroStatusColaborador = "DESLIGADO";
                        carregarFuncionariosDesligados();
                    } else {
                        filtroStatusColaborador = "ATIVO";
                        carregarFuncionariosAtivos();
                    }
                })
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void carregarFuncionariosAtivos() {
        if (empresaIdRh == null) return;

        exibirLoading(true);

        funcionarioDAO.listarPorEmpresa(empresaIdRh)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    List<Funcionario> ativos = new ArrayList<>();
                    if (lista != null) {
                        for (Funcionario f : lista) {
                            if ("ATIVO".equalsIgnoreCase(f.getStatus())) {
                                ativos.add(f);
                            }
                        }
                    }

                    funcionarioAdapter.setLista(ativos, mapaSetoresNomes, mapaSaldosMinutos);
                    if (etSearchColaborador != null && etSearchColaborador.getText() != null) {
                        funcionarioAdapter.filtrar(etSearchColaborador.getText().toString());
                    }

                    atualizarEmptyState(ativos.isEmpty());
                    processarFechamentoColetivoRh(ativos);
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar funcionários: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void carregarFuncionariosDesligados() {
        if (empresaIdRh == null) return;

        exibirLoading(true);

        funcionarioDAO.listarDesligadosPorEmpresa(empresaIdRh)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    List<Funcionario> desligados = lista != null ? lista : new ArrayList<>();
                    funcionarioAdapter.setLista(desligados, mapaSetoresNomes, mapaSaldosMinutos);

                    if (etSearchColaborador != null && etSearchColaborador.getText() != null) {
                        funcionarioAdapter.filtrar(etSearchColaborador.getText().toString());
                    }

                    if (desligados.isEmpty()) {
                        if (tvEmptyStateColaboradores != null) {
                            tvEmptyStateColaboradores.setText("Nenhum funcionário desligado encontrado.");
                            tvEmptyStateColaboradores.setVisibility(View.VISIBLE);
                        }
                    } else {
                        atualizarEmptyState(false);
                    }
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar desligados: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void confirmarDesligamentoFuncionario(Funcionario funcionario) {
        if (funcionario == null || funcionario.getUid() == null) return;

        String nomeDisplay = funcionario.getNome() != null ? funcionario.getNome() : funcionario.getUid();
        String mensagem = String.format("Tem certeza de que deseja desligar %s da empresa? O funcionário perderá o acesso ao sistema, mas todos os seus registros históricos serão preservados.", nomeDisplay);

        new AlertDialog.Builder(this)
                .setTitle("Desligar funcionário")
                .setMessage(mensagem)
                .setPositiveButton("CONFIRMAR DESLIGAMENTO", (dialog, which) -> executarDesligamentoFuncionario(funcionario))
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void executarDesligamentoFuncionario(Funcionario funcionario) {
        String rhUid = autenticacaoService.getUidAtual();
        if (funcionario == null || funcionario.getUid() == null || rhUid == null || empresaIdRh == null) return;

        exibirLoading(true);

        funcionarioDAO.desligarFuncionario(funcionario.getUid(), empresaIdRh, rhUid)
                .addOnSuccessListener(unused -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Funcionário desligado com sucesso.", Toast.LENGTH_SHORT).show();
                    carregarFuncionariosAtivos();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Log.e("ColaboradoresActivity", "Erro ao desligar funcionário UID=" + funcionario.getUid() + ": ", e);
                    new AlertDialog.Builder(this)
                            .setTitle("Falha no Desligamento")
                            .setMessage("Não foi possível desligar o funcionário. Verifique suas permissões e tente novamente.")
                            .setPositiveButton("OK", null)
                            .show();
                });
    }

    private void processarFechamentoColetivoRh(List<Funcionario> funcionarios) {
        if (empresaIdRh == null || funcionarios == null || funcionarios.isEmpty()) return;

        com.easyclock.app.service.JornadaFechamentoService fechamentoService = new com.easyclock.app.service.JornadaFechamentoService();
        for (Funcionario f : funcionarios) {
            if (f != null && f.getUid() != null && "ATIVO".equalsIgnoreCase(f.getStatus())) {
                fechamentoService.processarJornadasPendentes(empresaIdRh, f.getUid());
            }
        }
    }

    private void carregarSolicitacoesPendentes() {
        if (empresaIdRh == null) return;

        exibirLoading(true);

        funcionarioDAO.listarPendentes(empresaIdRh)
                .addOnSuccessListener(lista -> {
                    exibirLoading(false);

                    List<Funcionario> pendentes = lista != null ? lista : new ArrayList<>();
                    solicitacaoAdapter.setLista(pendentes);

                    if (etSearchColaborador != null && etSearchColaborador.getText() != null) {
                        solicitacaoAdapter.filtrar(etSearchColaborador.getText().toString());
                    }

                    atualizarEmptyState(pendentes.isEmpty());
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar solicitações: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void carregarSetores() {
        if (empresaIdRh == null) return;

        exibirLoading(true);

        setorDAO.listarPorEmpresa(empresaIdRh)
                .addOnSuccessListener(setores -> {
                    funcionarioDAO.listarAtivosPorEmpresa(empresaIdRh)
                            .addOnSuccessListener(funcionariosAtivos -> {
                                exibirLoading(false);

                                Map<String, Integer> contagemMap = new HashMap<>();
                                if (funcionariosAtivos != null) {
                                    for (Funcionario f : funcionariosAtivos) {
                                        if (f.getSetorId() != null && !f.getSetorId().trim().isEmpty()) {
                                            String sid = f.getSetorId().trim();
                                            contagemMap.put(sid, contagemMap.getOrDefault(sid, 0) + 1);
                                        }
                                    }
                                }

                                List<Setor> listaSetores = setores != null ? setores : new ArrayList<>();
                                setorAdapter.setLista(listaSetores, contagemMap);

                                if (etSearchColaborador != null && etSearchColaborador.getText() != null) {
                                    setorAdapter.filtrar(etSearchColaborador.getText().toString());
                                }

                                if (listaSetores.isEmpty()) {
                                    if (tvEmptyStateColaboradores != null) {
                                        tvEmptyStateColaboradores.setText("Nenhum setor cadastrado. Crie um setor para organizar os colaboradores da empresa.");
                                        tvEmptyStateColaboradores.setVisibility(View.VISIBLE);
                                    }
                                } else {
                                    atualizarEmptyState(false);
                                }
                            })
                            .addOnFailureListener(e -> {
                                exibirLoading(false);
                                Toast.makeText(this, "Erro ao contar colaboradores do setor: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Erro ao carregar setores: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void abrirDialogoEditarColaborador(Funcionario f) {
        if (f == null || f.getUid() == null) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_editar_colaborador, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etNome = dialogView.findViewById(R.id.etNomeColaboradorEditar);
        TextInputEditText etCargo = dialogView.findViewById(R.id.etCargoColaboradorEditar);
        TextInputEditText etMatricula = dialogView.findViewById(R.id.etMatriculaColaboradorEditar);
        Spinner spSetores = dialogView.findViewById(R.id.spSetoresColaborador);
        Spinner spPerfil = dialogView.findViewById(R.id.spPerfilColaborador);
        MaterialButton btnSalvar = dialogView.findViewById(R.id.btnSalvarEditarColaborador);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarEditarColaborador);

        if (etNome != null) etNome.setText(f.getNome() != null ? f.getNome() : "");
        if (etCargo != null) etCargo.setText(f.getCargo() != null ? f.getCargo() : "");
        if (etMatricula != null) etMatricula.setText(f.getMatricula() != null ? f.getMatricula() : "");

        // Opções do Spinner de Perfil
        List<String> perfisList = new ArrayList<>();
        perfisList.add("Funcionário");
        perfisList.add("Recursos Humanos (RH)");
        ArrayAdapter<String> perfilAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, perfisList);
        perfilAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spPerfil != null) {
            spPerfil.setAdapter(perfilAdapter);
            if ("RH".equalsIgnoreCase(f.getPerfil())) {
                spPerfil.setSelection(1);
            } else {
                spPerfil.setSelection(0);
            }
        }

        // Opções do Spinner de Setores
        List<Setor> listaSetoresAtivos = new ArrayList<>();
        List<String> setoresNomesList = new ArrayList<>();
        setoresNomesList.add("Sem setor definido");

        setorDAO.listarAtivosPorEmpresa(empresaIdRh)
                .addOnSuccessListener(setores -> {
                    if (setores != null) {
                        listaSetoresAtivos.addAll(setores);
                        for (Setor s : setores) {
                            setoresNomesList.add(s.getNome() != null ? s.getNome() : "Setor");
                        }
                    }

                    ArrayAdapter<String> setorAdapterSpinner = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, setoresNomesList);
                    setorAdapterSpinner.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    if (spSetores != null) {
                        spSetores.setAdapter(setorAdapterSpinner);

                        // Selecionar o setor atual do funcionário
                        if (f.getSetorId() != null && !f.getSetorId().trim().isEmpty()) {
                            for (int i = 0; i < listaSetoresAtivos.size(); i++) {
                                if (f.getSetorId().trim().equals(listaSetoresAtivos.get(i).getId())) {
                                    spSetores.setSelection(i + 1);
                                    break;
                                }
                            }
                        }
                    }
                });

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnSalvar != null) {
            btnSalvar.setOnClickListener(v -> {
                String novoNome = etNome != null && etNome.getText() != null ? etNome.getText().toString().trim() : "";
                String novoCargo = etCargo != null && etCargo.getText() != null ? etCargo.getText().toString().trim() : "";
                String novaMatricula = etMatricula != null && etMatricula.getText() != null ? etMatricula.getText().toString().trim() : "";

                if (novoNome.isEmpty()) {
                    if (etNome != null) etNome.setError("Informe o nome do funcionário.");
                    return;
                }

                int selSetorPos = spSetores != null ? spSetores.getSelectedItemPosition() : 0;
                int selPerfilPos = spPerfil != null ? spPerfil.getSelectedItemPosition() : 0;

                String novoSetorId = "";
                String novoSetorNome = "Sem setor definido";
                if (selSetorPos > 0 && selSetorPos - 1 < listaSetoresAtivos.size()) {
                    Setor sSel = listaSetoresAtivos.get(selSetorPos - 1);
                    novoSetorId = sSel.getId();
                    novoSetorNome = sSel.getNome();
                }

                String novoPerfil = selPerfilPos == 1 ? "RH" : "FUNCIONARIO";

                String nomeAtual = f.getNome() != null ? f.getNome().trim() : "";
                String cargoAtual = f.getCargo() != null ? f.getCargo().trim() : "";
                String matriculaAtual = f.getMatricula() != null ? f.getMatricula().trim() : "";
                String perfilAtual = f.getPerfil() != null ? f.getPerfil().toUpperCase() : "FUNCIONARIO";
                String setorAtualId = f.getSetorId() != null ? f.getSetorId() : "";

                // Verificar se houve alteração real
                if (novoNome.equals(nomeAtual) && novoCargo.equals(cargoAtual) && novaMatricula.equals(matriculaAtual)
                        && novoPerfil.equals(perfilAtual) && novoSetorId.equals(setorAtualId)) {
                    dialog.dismiss();
                    Toast.makeText(this, "Nenhuma alteração foi realizada.", Toast.LENGTH_SHORT).show();
                    return;
                }

                dialog.dismiss();

                final String finalNovoNome = novoNome;
                final String finalNovoCargo = novoCargo;
                final String finalNovaMatricula = novaMatricula;
                final String finalNovoSetorId = novoSetorId;
                final String finalNovoSetorNome = novoSetorNome;
                final String finalNovoPerfil = novoPerfil;

                // Diálogo com Resumo das Alterações Cadastrais
                StringBuilder resumoChanges = new StringBuilder("Resumo das Alterações:\n");
                if (!novoNome.equals(nomeAtual)) resumoChanges.append("• Nome: ").append(nomeAtual).append(" -> ").append(novoNome).append("\n");
                if (!novoCargo.equals(cargoAtual)) resumoChanges.append("• Cargo: ").append(cargoAtual).append(" -> ").append(novoCargo).append("\n");
                if (!novaMatricula.equals(matriculaAtual)) resumoChanges.append("• Matrícula: ").append(matriculaAtual).append(" -> ").append(novaMatricula).append("\n");
                if (!novoSetorId.equals(setorAtualId)) resumoChanges.append("• Setor: ").append(mapaSetoresNomes.getOrDefault(setorAtualId, "Sem setor")).append(" -> ").append(novoSetorNome).append("\n");
                if (!novoPerfil.equals(perfilAtual)) resumoChanges.append("• Perfil: ").append(perfilAtual).append(" -> ").append(novoPerfil).append("\n");

                resumoChanges.append("\nTem certeza de que deseja salvar as alterações cadastrais deste funcionário?");

                new AlertDialog.Builder(this)
                        .setTitle("Confirmar Alterações Cadastrais")
                        .setMessage(resumoChanges.toString())
                        .setPositiveButton("CONFIRMAR ALTERAÇÕES", (d, w) ->
                                executarSalvarAlteracaoColaborador(f, finalNovoNome, finalNovoCargo, finalNovaMatricula, finalNovoSetorId, finalNovoSetorNome, finalNovoPerfil, perfilAtual, setorAtualId)
                        )
                        .setNegativeButton("CANCELAR", null)
                        .show();
            });
        }

        dialog.show();
    }

    private void executarSalvarAlteracaoColaborador(Funcionario f, String novoNome, String novoCargo, String novaMatricula, String novoSetorId, String novoSetorNome, String novoPerfil, String perfilAnterior, String setorAnteriorId) {
        String rhUid = autenticacaoService.getUidAtual();
        if (f == null || f.getUid() == null || rhUid == null) return;

        exibirLoading(true);

        Map<String, Object> auditMap = new HashMap<>();
        auditMap.put("tipoOperacao", "EDICAO_CADASTRO_COLABORADOR");
        auditMap.put("nomeAnterior", f.getNome());
        auditMap.put("nomeNovo", novoNome);
        auditMap.put("cargoNovo", novoCargo);
        auditMap.put("setorAnteriorId", setorAnteriorId);
        auditMap.put("setorNovoId", novoSetorId);
        auditMap.put("setorNovoNome", novoSetorNome);
        auditMap.put("perfilAnterior", perfilAnterior);
        auditMap.put("perfilNovo", novoPerfil);

        funcionarioDAO.atualizarDadosColaborador(f.getUid(), empresaIdRh, novoNome, novoCargo, novaMatricula, novoSetorId, novoPerfil, rhUid, auditMap)
                .addOnSuccessListener(unused -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Cadastro do colaborador atualizado com sucesso!", Toast.LENGTH_SHORT).show();
                    carregarMapeamentosEFuncionarios();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Falha ao atualizar colaborador: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void abrirDialogoCriarSetor() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_criar_setor, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etNome = dialogView.findViewById(R.id.etNomeCriarSetor);
        MaterialButton btnConfirmar = dialogView.findViewById(R.id.btnConfirmarCriarSetor);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarCriarSetor);

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirmar != null) {
            btnConfirmar.setOnClickListener(v -> {
                String nomeStr = etNome != null && etNome.getText() != null ? etNome.getText().toString().trim() : "";

                if (nomeStr.isEmpty()) {
                    Toast.makeText(this, "Informe o nome do setor.", Toast.LENGTH_SHORT).show();
                    return;
                }

                String rhUid = autenticacaoService.getUidAtual();
                if (empresaIdRh == null || rhUid == null) return;

                btnConfirmar.setEnabled(false);
                exibirLoading(true);

                setorDAO.criarSetor(empresaIdRh, nomeStr, rhUid)
                        .addOnSuccessListener(id -> {
                            exibirLoading(false);
                            dialog.dismiss();
                            Toast.makeText(this, "Setor '" + nomeStr + "' criado com sucesso!", Toast.LENGTH_SHORT).show();
                            carregarSetores();
                        })
                        .addOnFailureListener(e -> {
                            exibirLoading(false);
                            btnConfirmar.setEnabled(true);
                            new AlertDialog.Builder(this)
                                    .setTitle("Falha ao Criar Setor")
                                    .setMessage(e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Erro ao criar setor.")
                                    .setPositiveButton("OK", null)
                                    .show();
                        });
            });
        }

        dialog.show();
    }

    private void abrirDialogoEditarSetor(Setor s) {
        if (s == null || s.getId() == null) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_editar_setor, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText etNome = dialogView.findViewById(R.id.etNomeEditarSetor);
        MaterialButton btnSalvar = dialogView.findViewById(R.id.btnSalvarEditarSetor);
        MaterialButton btnCancelar = dialogView.findViewById(R.id.btnCancelarEditarSetor);

        if (etNome != null && s.getNome() != null) {
            etNome.setText(s.getNome());
        }

        if (btnCancelar != null) {
            btnCancelar.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnSalvar != null) {
            btnSalvar.setOnClickListener(v -> {
                String nomeStr = etNome != null && etNome.getText() != null ? etNome.getText().toString().trim() : "";

                if (nomeStr.isEmpty()) {
                    Toast.makeText(this, "Informe o nome do setor.", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (nomeStr.equalsIgnoreCase(s.getNome())) {
                    dialog.dismiss();
                    return;
                }

                btnSalvar.setEnabled(false);
                exibirLoading(true);

                setorDAO.atualizarNomeSetor(s.getId(), empresaIdRh, nomeStr)
                        .addOnSuccessListener(unused -> {
                            exibirLoading(false);
                            dialog.dismiss();
                            Toast.makeText(this, "Setor atualizado com sucesso!", Toast.LENGTH_SHORT).show();
                            carregarSetores();
                        })
                        .addOnFailureListener(e -> {
                            exibirLoading(false);
                            btnSalvar.setEnabled(true);
                            Toast.makeText(this, "Erro ao renomear setor: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                        });
            });
        }

        dialog.show();
    }

    private void alternarStatusSetor(Setor s) {
        if (s == null || s.getId() == null || empresaIdRh == null) return;

        boolean novoStatus = !s.isAtivo();
        String acaoStr = novoStatus ? "reativar" : "desativar";

        new AlertDialog.Builder(this)
                .setTitle("Confirmar Alteração de Status")
                .setMessage("Deseja " + acaoStr + " o setor '" + (s.getNome() != null ? s.getNome() : "Selecionado") + "'?")
                .setPositiveButton("CONFIRMAR", (dialog, which) -> {
                    exibirLoading(true);
                    setorDAO.alternarStatusSetor(s.getId(), empresaIdRh, novoStatus)
                            .addOnSuccessListener(unused -> {
                                exibirLoading(false);
                                Toast.makeText(this, "Status do setor alterado com sucesso!", Toast.LENGTH_SHORT).show();
                                carregarSetores();
                            })
                            .addOnFailureListener(e -> {
                                exibirLoading(false);
                                new AlertDialog.Builder(this)
                                        .setTitle("Operação Bloqueada")
                                        .setMessage(e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Erro ao alterar status do setor.")
                                        .setPositiveButton("OK", null)
                                        .show();
                            });
                })
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void confirmarAutorizacaoRecadastroFacial(Funcionario funcionario) {
        if (funcionario == null || funcionario.getUid() == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Autorizar Recadastro Facial")
                .setMessage("Deseja autorizar o recadastro facial para " + (funcionario.getNome() != null ? funcionario.getNome() : "este colaborador") + "?\n\nNo próximo acesso, o colaborador poderá realizar um novo cadastro com o algoritmo atualizado v2.")
                .setPositiveButton("AUTORIZAR", (dialog, which) -> executarAutorizacaoRecadastro(funcionario))
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void executarAutorizacaoRecadastro(Funcionario funcionario) {
        String rhUid = autenticacaoService.getUidAtual();
        if (funcionario == null || funcionario.getUid() == null || rhUid == null) return;

        exibirLoading(true);

        com.easyclock.app.dao.SolicitacaoRecadastroDAO recadastroDAO = new com.easyclock.app.dao.SolicitacaoRecadastroDAO();
        recadastroDAO.aprovarSolicitacao(funcionario.getUid(), rhUid)
                .addOnSuccessListener(unused -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Recadastro facial autorizado com sucesso!", Toast.LENGTH_LONG).show();
                    carregarFuncionariosAtivos();
                })
                .addOnFailureListener(e -> {
                    Map<String, Object> updateMap = new HashMap<>();
                    updateMap.put("solicitacaoRecadastroAutorizada", true);
                    updateMap.put("solicitacaoRecadastroPendente", false);

                    funcionarioDAO.atualizarCampos(funcionario.getUid(), updateMap)
                            .addOnSuccessListener(unused2 -> {
                                exibirLoading(false);
                                Toast.makeText(this, "Recadastro facial autorizado com sucesso!", Toast.LENGTH_LONG).show();
                                carregarFuncionariosAtivos();
                            })
                            .addOnFailureListener(err -> {
                                exibirLoading(false);
                                Toast.makeText(this, "Erro ao autorizar recadastro: " + err.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                            });
                });
    }

    private void confirmarAprovacao(Funcionario funcionario) {
        if (funcionario == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Confirmar Aprovação")
                .setMessage("Deseja aprovar o cadastro de " + (funcionario.getNome() != null ? funcionario.getNome() : "este funcionário") + "?")
                .setPositiveButton("APROVAR", (dialog, which) -> executarAprovacao(funcionario))
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void executarAprovacao(Funcionario funcionario) {
        exibirLoading(true);

        autenticacaoService.aprovarFuncionario(funcionario.getUid())
                .addOnSuccessListener(result -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Funcionário aprovado com sucesso!", Toast.LENGTH_SHORT).show();
                    carregarSolicitacoesPendentes();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Erro ao aprovar funcionário.";
                    new AlertDialog.Builder(this)
                            .setTitle("Falha na Aprovação")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show();
                });
    }

    private void confirmarRecusa(Funcionario funcionario) {
        if (funcionario == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Confirmar Recusa")
                .setMessage("Deseja recusar o cadastro de " + (funcionario.getNome() != null ? funcionario.getNome() : "este funcionário") + "?")
                .setPositiveButton("RECUSAR", (dialog, which) -> executarRecusa(funcionario))
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void executarRecusa(Funcionario funcionario) {
        exibirLoading(true);

        autenticacaoService.recusarFuncionario(funcionario.getUid())
                .addOnSuccessListener(result -> {
                    exibirLoading(false);
                    Toast.makeText(this, "Cadastro recusado com sucesso.", Toast.LENGTH_SHORT).show();
                    carregarSolicitacoesPendentes();
                })
                .addOnFailureListener(e -> {
                    exibirLoading(false);
                    String msg = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "Erro ao recusar funcionário.";
                    new AlertDialog.Builder(this)
                            .setTitle("Falha na Recusa")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show();
                });
    }

    private void exibirLoading(boolean carregando) {
        if (pbLoadingColaboradores != null) {
            pbLoadingColaboradores.setVisibility(carregando ? View.VISIBLE : View.GONE);
        }
        if (rvColaboradores != null) {
            rvColaboradores.setVisibility(carregando ? View.GONE : View.VISIBLE);
        }
        if (carregando && tvEmptyStateColaboradores != null) {
            tvEmptyStateColaboradores.setVisibility(View.GONE);
        }
    }

    private void atualizarEmptyState(boolean vazia) {
        if (tvEmptyStateColaboradores != null) {
            tvEmptyStateColaboradores.setText(R.string.nenhum_registro_encontrado);
            tvEmptyStateColaboradores.setVisibility(vazia ? View.VISIBLE : View.GONE);
        }
    }
}
