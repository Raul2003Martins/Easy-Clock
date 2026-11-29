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
import com.easyclock.app.model.Ferias;

import java.util.ArrayList;
import java.util.List;

public class SolicitacaoGenericaAdapter extends RecyclerView.Adapter<SolicitacaoGenericaAdapter.SolicitacaoViewHolder> {

    public interface OnSolicitacaoClickListener {
        void onClick(Object item);
    }

    private final List<Object> lista = new ArrayList<>();
    private final OnSolicitacaoClickListener listener;

    public SolicitacaoGenericaAdapter(OnSolicitacaoClickListener listener) {
        this.listener = listener;
    }

    public void setLista(List<?> novaLista) {
        lista.clear();
        if (novaLista != null) {
            lista.addAll(novaLista);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SolicitacaoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_solicitacao, parent, false);
        return new SolicitacaoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull SolicitacaoViewHolder holder, int position) {
        holder.bind(lista.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class SolicitacaoViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvTituloSolicitacao;
        private final TextView tvStatusSolicitacao;
        private final TextView tvDataSolicitacao;
        private final TextView tvResumoSolicitacao;

        public SolicitacaoViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTituloSolicitacao = itemView.findViewById(R.id.tvTituloSolicitacao);
            tvStatusSolicitacao = itemView.findViewById(R.id.tvStatusSolicitacao);
            tvDataSolicitacao = itemView.findViewById(R.id.tvDataSolicitacao);
            tvResumoSolicitacao = itemView.findViewById(R.id.tvResumoSolicitacao);
        }

        public void bind(Object item, OnSolicitacaoClickListener listener) {
            if (item == null) return;

            String status = "PENDENTE";
            String titulo = "Solicitação";
            String dataSub = "";
            String resumo = "";

            if (item instanceof Ferias) {
                Ferias f = (Ferias) item;
                status = f.getStatus() != null ? f.getStatus() : "PENDENTE";
                if ("ABONO_PECUNIARIO".equalsIgnoreCase(f.getTipoSolicitacao())) {
                    titulo = "Venda de Férias (Abono - " + f.getQuantidadeDias() + " dias)";
                    String per = f.getPeriodoAquisitivo() != null ? f.getPeriodoAquisitivo() : f.getDataInicioExibicao();
                    resumo = "Período Aquisitivo: " + (per != null ? per : "--") + " (" + f.getQuantidadeDias() + " dias)";
                } else {
                    titulo = "Férias (" + f.getQuantidadeDias() + " dias)";
                    String inicio = f.getDataInicioExibicao() != null ? f.getDataInicioExibicao() : f.getDataInicio();
                    String fim = f.getDataFimExibicao() != null ? f.getDataFimExibicao() : f.getDataFim();
                    resumo = "Período: " + (inicio != null ? inicio : "--") + " a " + (fim != null ? fim : "--");
                    if (f.getAnexos() != null && !f.getAnexos().isEmpty()) {
                        resumo += " | " + f.getAnexos().size() + " anexo(s)";
                    }
                }
            } else if (item instanceof AjustePonto) {
                AjustePonto a = (AjustePonto) item;
                titulo = "Ajuste de Ponto (" + (a.getTipoPonto() != null ? a.getTipoPonto() : "PONTO") + ")";
                status = a.getStatus() != null ? a.getStatus() : "PENDENTE";
                String dt = a.getDataExibicao() != null ? a.getDataExibicao() : a.getDataReferencia();
                resumo = "Data: " + (dt != null ? dt : "--") + " às " + (a.getHorarioAjustado() != null ? a.getHorarioAjustado() : "--");
                if (a.getAnexos() != null && !a.getAnexos().isEmpty()) {
                    resumo += " | " + a.getAnexos().size() + " anexo(s)";
                }
            }

            if (tvTituloSolicitacao != null) tvTituloSolicitacao.setText(titulo);
            if (tvResumoSolicitacao != null) tvResumoSolicitacao.setText(resumo);
            if (tvDataSolicitacao != null) tvDataSolicitacao.setText(dataSub.isEmpty() ? "Status: " + status : dataSub);

            if (tvStatusSolicitacao != null) {
                tvStatusSolicitacao.setText(status.toUpperCase());
                if ("APROVADO".equalsIgnoreCase(status)) {
                    tvStatusSolicitacao.setTextColor(Color.parseColor("#2E7D32"));
                } else if ("RECUSADO".equalsIgnoreCase(status)) {
                    tvStatusSolicitacao.setTextColor(Color.parseColor("#D32F2F"));
                } else {
                    tvStatusSolicitacao.setTextColor(Color.parseColor("#EF6C00"));
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(item);
            });
        }
    }
}
