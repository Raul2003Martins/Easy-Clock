package com.easyclock.app.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.AjustePonto;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class AjustePontoAdapter extends RecyclerView.Adapter<AjustePontoAdapter.AjusteViewHolder> {

    public interface OnAjustePontoClickListener {
        void onClick(AjustePonto ajuste);
    }

    private final List<AjustePonto> lista = new ArrayList<>();
    private final OnAjustePontoClickListener listener;

    public AjustePontoAdapter() {
        this(null);
    }

    public AjustePontoAdapter(OnAjustePontoClickListener listener) {
        this.listener = listener;
    }

    public void setLista(List<AjustePonto> novaLista) {
        this.lista.clear();
        if (novaLista != null) {
            this.lista.addAll(novaLista);
            // Ordenar da solicitação mais recente para a mais antiga
            Collections.sort(this.lista, (a1, a2) -> {
                if (a1.getDataSolicitacao() != null && a2.getDataSolicitacao() != null) {
                    return a2.getDataSolicitacao().compareTo(a1.getDataSolicitacao());
                }
                String d1 = a1.getDataReferencia() != null ? a1.getDataReferencia() : "";
                String d2 = a2.getDataReferencia() != null ? a2.getDataReferencia() : "";
                return d2.compareTo(d1);
            });
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AjusteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_solicitacao, parent, false);
        return new AjusteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AjusteViewHolder holder, int position) {
        holder.bind(lista.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class AjusteViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvTituloSolicitacao;
        private final TextView tvStatusSolicitacao;
        private final TextView tvDataSolicitacao;
        private final TextView tvResumoSolicitacao;

        public AjusteViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTituloSolicitacao = itemView.findViewById(R.id.tvTituloSolicitacao);
            tvStatusSolicitacao = itemView.findViewById(R.id.tvStatusSolicitacao);
            tvDataSolicitacao = itemView.findViewById(R.id.tvDataSolicitacao);
            tvResumoSolicitacao = itemView.findViewById(R.id.tvResumoSolicitacao);
        }

        public void bind(AjustePonto a, OnAjustePontoClickListener listener) {
            if (a == null) return;

            String tipoDisplay;
            if ("ENTRADA".equalsIgnoreCase(a.getTipoPonto())) {
                tipoDisplay = "Entrada";
            } else if ("SAIDA_ALMOCO".equalsIgnoreCase(a.getTipoPonto())) {
                tipoDisplay = "Saída Almoço";
            } else if ("RETORNO_ALMOCO".equalsIgnoreCase(a.getTipoPonto())) {
                tipoDisplay = "Retorno Almoço";
            } else if ("SAIDA".equalsIgnoreCase(a.getTipoPonto())) {
                tipoDisplay = "Saída Final";
            } else {
                tipoDisplay = a.getTipoPonto() != null ? a.getTipoPonto() : "Ponto";
            }

            if (tvTituloSolicitacao != null) {
                tvTituloSolicitacao.setText("Ajuste de Ponto (" + tipoDisplay + ")");
            }

            String dtExib = a.getDataExibicao() != null && !a.getDataExibicao().isEmpty()
                    ? a.getDataExibicao() : a.getDataReferencia();

            String resumo = String.format(Locale.getDefault(), "Ponto: %s às %s\nJustificativa: %s",
                    dtExib != null ? dtExib : "--",
                    a.getHorarioAjustado() != null ? a.getHorarioAjustado() : "--:--",
                    a.getMotivo() != null ? a.getMotivo() : "Sem justificativa");

            if ("RECUSADO".equalsIgnoreCase(a.getStatus()) && a.getRespostaRh() != null && !a.getRespostaRh().trim().isEmpty()) {
                resumo += "\nMotivo da recusa: " + a.getRespostaRh().trim();
            }

            if (tvResumoSolicitacao != null) {
                tvResumoSolicitacao.setText(resumo);
            }

            String dataSub = "";
            if (a.getDataSolicitacao() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                dataSub = "Solicitado em: " + sdf.format(a.getDataSolicitacao().toDate());
            }

            if (tvDataSolicitacao != null) {
                tvDataSolicitacao.setText(dataSub);
            }

            String statusStr = a.getStatus() != null ? a.getStatus().toUpperCase() : "PENDENTE";
            if (tvStatusSolicitacao != null) {
                if ("APROVADO".equalsIgnoreCase(statusStr)) {
                    tvStatusSolicitacao.setText("APROVADO");
                    tvStatusSolicitacao.setTextColor(Color.parseColor("#2E7D32"));
                } else if ("RECUSADO".equalsIgnoreCase(statusStr)) {
                    tvStatusSolicitacao.setText("REJEITADO");
                    tvStatusSolicitacao.setTextColor(Color.parseColor("#D32F2F"));
                } else {
                    tvStatusSolicitacao.setText("PENDENTE");
                    tvStatusSolicitacao.setTextColor(Color.parseColor("#EF6C00"));
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(a);
            });
        }
    }
}
