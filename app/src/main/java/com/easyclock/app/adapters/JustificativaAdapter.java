package com.easyclock.app.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.JustificativaFalta;

import java.util.ArrayList;
import java.util.List;

public class JustificativaAdapter extends RecyclerView.Adapter<JustificativaAdapter.JustificativaViewHolder> {

    public interface OnJustificativaClickListener {
        void onClick(JustificativaFalta item);
    }

    private final List<JustificativaFalta> lista = new ArrayList<>();
    private final OnJustificativaClickListener listener;

    public JustificativaAdapter(OnJustificativaClickListener listener) {
        this.listener = listener;
    }

    public void setLista(List<JustificativaFalta> novaLista) {
        lista.clear();
        if (novaLista != null) {
            lista.addAll(novaLista);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public JustificativaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_justificativa, parent, false);
        return new JustificativaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull JustificativaViewHolder holder, int position) {
        holder.bind(lista.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class JustificativaViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvDataJustificativa;
        private final TextView tvStatusJustificativa;
        private final TextView tvTextoJustificativa;
        private final LinearLayout layoutAnexoJustificativa;
        private final TextView tvNomeAnexo;

        public JustificativaViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDataJustificativa = itemView.findViewById(R.id.tvDataJustificativa);
            tvStatusJustificativa = itemView.findViewById(R.id.tvStatusJustificativa);
            tvTextoJustificativa = itemView.findViewById(R.id.tvTextoJustificativa);
            layoutAnexoJustificativa = itemView.findViewById(R.id.layoutAnexoJustificativa);
            tvNomeAnexo = itemView.findViewById(R.id.tvNomeAnexo);
        }

        public void bind(JustificativaFalta item, OnJustificativaClickListener listener) {
            if (item == null) return;

            if (tvDataJustificativa != null) {
                String dt = item.getDataFaltaExibicao() != null ? item.getDataFaltaExibicao() : item.getDataFalta();
                tvDataJustificativa.setText("Falta em: " + (dt != null ? dt : "--"));
            }

            if (tvTextoJustificativa != null) {
                tvTextoJustificativa.setText(item.getDescricao() != null ? item.getDescricao() : "Sem descrição.");
            }

            if (tvStatusJustificativa != null) {
                String st = item.getStatus() != null ? item.getStatus().toUpperCase() : "PENDENTE";
                tvStatusJustificativa.setText(st);

                if ("APROVADO".equalsIgnoreCase(st)) {
                    tvStatusJustificativa.setTextColor(Color.parseColor("#2E7D32"));
                } else if ("RECUSADO".equalsIgnoreCase(st)) {
                    tvStatusJustificativa.setTextColor(Color.parseColor("#D32F2F"));
                } else {
                    tvStatusJustificativa.setTextColor(Color.parseColor("#EF6C00"));
                }
            }

            if (layoutAnexoJustificativa != null && tvNomeAnexo != null) {
                if (item.getAnexos() != null && !item.getAnexos().isEmpty()) {
                    layoutAnexoJustificativa.setVisibility(View.VISIBLE);
                    tvNomeAnexo.setText(item.getAnexos().size() + " anexo(s) enviado(s)");
                } else {
                    layoutAnexoJustificativa.setVisibility(View.GONE);
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(item);
            });
        }
    }
}
