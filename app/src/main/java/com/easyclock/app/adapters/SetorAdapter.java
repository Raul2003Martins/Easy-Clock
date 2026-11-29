package com.easyclock.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.Setor;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SetorAdapter extends RecyclerView.Adapter<SetorAdapter.SetorViewHolder> {

    public interface OnSetorAcaoListener {
        void onEditarSetor(Setor setor);
        void onAlternarStatusSetor(Setor setor);
    }

    private final List<Setor> listaCompleta = new ArrayList<>();
    private final List<Setor> listaFiltrada = new ArrayList<>();
    private Map<String, Integer> mapaContagemColaboradores;
    private final OnSetorAcaoListener listener;

    public SetorAdapter(OnSetorAcaoListener listener) {
        this.listener = listener;
    }

    public void setLista(List<Setor> novaLista, Map<String, Integer> mapaContagem) {
        this.listaCompleta.clear();
        if (novaLista != null) {
            this.listaCompleta.addAll(novaLista);
        }
        this.mapaContagemColaboradores = mapaContagem;
        filtrar("");
    }

    public void filtrar(String texto) {
        listaFiltrada.clear();
        String termo = texto != null ? texto.toLowerCase().trim() : "";

        if (termo.isEmpty()) {
            listaFiltrada.addAll(listaCompleta);
        } else {
            for (Setor s : listaCompleta) {
                if (s.getNome() != null && s.getNome().toLowerCase().contains(termo)) {
                    listaFiltrada.add(s);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SetorViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_setor, parent, false);
        return new SetorViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull SetorViewHolder holder, int position) {
        Setor s = listaFiltrada.get(position);
        int count = 0;
        if (mapaContagemColaboradores != null && s.getId() != null && mapaContagemColaboradores.containsKey(s.getId())) {
            Integer c = mapaContagemColaboradores.get(s.getId());
            if (c != null) count = c;
        }
        holder.bind(s, count, listener);
    }

    @Override
    public int getItemCount() {
        return listaFiltrada.size();
    }

    static class SetorViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvNomeSetor;
        private final TextView tvStatusColaboradoresSetor;
        private final ImageButton btnEditarSetor;
        private final MaterialButton btnAlternarStatusSetor;

        public SetorViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNomeSetor = itemView.findViewById(R.id.tvNomeSetor);
            tvStatusColaboradoresSetor = itemView.findViewById(R.id.tvStatusColaboradoresSetor);
            btnEditarSetor = itemView.findViewById(R.id.btnEditarSetor);
            btnAlternarStatusSetor = itemView.findViewById(R.id.btnAlternarStatusSetor);
        }

        public void bind(Setor s, int countColaboradores, OnSetorAcaoListener listener) {
            if (s == null) return;

            if (tvNomeSetor != null) {
                tvNomeSetor.setText(s.getNome() != null ? s.getNome() : "Sem nome");
            }

            if (tvStatusColaboradoresSetor != null) {
                String statusStr = s.isAtivo() ? "Ativo" : "Inativo";
                String text = countColaboradores + " colaborador(es) — " + statusStr;
                tvStatusColaboradoresSetor.setText(text);
                if (!s.isAtivo()) {
                    tvStatusColaboradoresSetor.setTextColor(itemView.getContext().getResources().getColor(R.color.button_danger));
                } else {
                    tvStatusColaboradoresSetor.setTextColor(itemView.getContext().getResources().getColor(R.color.text_secondary));
                }
            }

            if (btnAlternarStatusSetor != null) {
                btnAlternarStatusSetor.setText(s.isAtivo() ? "Desativar" : "Reativar");
                btnAlternarStatusSetor.setOnClickListener(v -> {
                    if (listener != null) listener.onAlternarStatusSetor(s);
                });
            }

            if (btnEditarSetor != null) {
                btnEditarSetor.setOnClickListener(v -> {
                    if (listener != null) listener.onEditarSetor(s);
                });
            }
        }
    }
}
