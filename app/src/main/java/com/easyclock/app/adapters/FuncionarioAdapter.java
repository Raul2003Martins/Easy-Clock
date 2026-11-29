package com.easyclock.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.Funcionario;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FuncionarioAdapter extends RecyclerView.Adapter<FuncionarioAdapter.FuncionarioViewHolder> {

    public interface OnFuncionarioClickListener {
        void onFuncionarioClick(Funcionario funcionario);
    }

    public interface OnEditarFuncionarioClickListener {
        void onEditarClick(Funcionario funcionario);
    }

    private final List<Funcionario> listaCompleta = new ArrayList<>();
    private final List<Funcionario> listaFiltrada = new ArrayList<>();
    private Map<String, String> mapaNomesSetores = new HashMap<>();
    private Map<String, Long> mapaSaldosMinutos = new HashMap<>();
    private final OnFuncionarioClickListener listener;
    private final OnEditarFuncionarioClickListener editarListener;

    public FuncionarioAdapter(OnFuncionarioClickListener listener) {
        this(listener, null);
    }

    public FuncionarioAdapter(OnFuncionarioClickListener listener, OnEditarFuncionarioClickListener editarListener) {
        this.listener = listener;
        this.editarListener = editarListener;
    }

    public void setLista(List<Funcionario> novaLista, Map<String, String> mapaNomesSetores, Map<String, Long> mapaSaldosMinutos) {
        this.listaCompleta.clear();
        if (novaLista != null) {
            this.listaCompleta.addAll(novaLista);
        }
        if (mapaNomesSetores != null) {
            this.mapaNomesSetores = mapaNomesSetores;
        }
        if (mapaSaldosMinutos != null) {
            this.mapaSaldosMinutos = mapaSaldosMinutos;
        }
        filtrar("");
    }

    public void setLista(List<Funcionario> novaLista) {
        setLista(novaLista, this.mapaNomesSetores, this.mapaSaldosMinutos);
    }

    public void filtrar(String texto) {
        listaFiltrada.clear();
        String termo = texto != null ? texto.toLowerCase().trim() : "";

        if (termo.isEmpty()) {
            listaFiltrada.addAll(listaCompleta);
        } else {
            for (Funcionario f : listaCompleta) {
                if (f.getNome() != null && f.getNome().toLowerCase().contains(termo)) {
                    listaFiltrada.add(f);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public FuncionarioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_colaborador, parent, false);
        return new FuncionarioViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FuncionarioViewHolder holder, int position) {
        Funcionario f = listaFiltrada.get(position);
        String nomeSetor = "Sem setor definido";
        if (f.getSetorId() != null && mapaNomesSetores.containsKey(f.getSetorId())) {
            String sName = mapaNomesSetores.get(f.getSetorId());
            if (sName != null && !sName.trim().isEmpty()) {
                nomeSetor = sName.trim();
            }
        }

        Long saldoMin = null;
        if (f.getUid() != null && mapaSaldosMinutos.containsKey(f.getUid())) {
            saldoMin = mapaSaldosMinutos.get(f.getUid());
        }

        holder.bind(f, nomeSetor, saldoMin, listener, editarListener);
    }

    @Override
    public int getItemCount() {
        return listaFiltrada.size();
    }

    static class FuncionarioViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvNome;
        private final TextView tvCargo;
        private final TextView tvSaldo;
        private final ImageButton btnEditarColaborador;

        public FuncionarioViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNome = itemView.findViewById(R.id.tvNomeColaborador);
            tvCargo = itemView.findViewById(R.id.tvCargoColaborador);
            tvSaldo = itemView.findViewById(R.id.tvSaldoHorasColaborador);
            btnEditarColaborador = itemView.findViewById(R.id.btnEditarColaboradorCard);
        }

        public void bind(Funcionario f, String nomeSetor, Long saldoMinutos, OnFuncionarioClickListener listener, OnEditarFuncionarioClickListener editarListener) {
            if (tvNome != null) {
                tvNome.setText(f.getNome() != null ? f.getNome() : "Sem nome");
            }

            if (tvCargo != null) {
                String perfilStr = "RH".equalsIgnoreCase(f.getPerfil()) ? "RH" : "Funcionário";
                String cargoSetorPerfil = nomeSetor + " · " + perfilStr;
                tvCargo.setText(cargoSetorPerfil);
            }

            if (tvSaldo != null) {
                if (saldoMinutos != null) {
                    tvSaldo.setText("Saldo Banco de Horas: " + com.easyclock.app.service.BancoHorasService.formatarMinutosParaHoraString(saldoMinutos));
                } else {
                    tvSaldo.setText(R.string.banco_horas_indisponivel);
                }
            }

            if (btnEditarColaborador != null) {
                if (editarListener != null) {
                    btnEditarColaborador.setVisibility(View.VISIBLE);
                    btnEditarColaborador.setOnClickListener(v -> editarListener.onEditarClick(f));
                } else {
                    btnEditarColaborador.setVisibility(View.GONE);
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onFuncionarioClick(f);
                }
            });
        }
    }
}
