package com.easyclock.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.HistoricoBancoHoras;
import com.easyclock.app.service.BancoHorasService;

import java.util.ArrayList;
import java.util.List;

public class HistoricoBancoHorasAdapter extends RecyclerView.Adapter<HistoricoBancoHorasAdapter.ViewHolder> {

    private final List<HistoricoBancoHoras> listaExibicao;

    public HistoricoBancoHorasAdapter(List<HistoricoBancoHoras> lista) {
        this.listaExibicao = new ArrayList<>();
        if (lista != null) {
            for (HistoricoBancoHoras h : lista) {
                if (!deveOcultarLancamento(h)) {
                    this.listaExibicao.add(h);
                }
            }
        }
    }

    public static boolean deveOcultarLancamento(HistoricoBancoHoras historico) {
        if (historico == null) return false;
        return "REGULARIZADO_ESCALA".equalsIgnoreCase(historico.getSituacao())
                && historico.getMinutosSaldo() == 0L;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_historico_banco_horas, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HistoricoBancoHoras item = listaExibicao.get(position);
        if (item == null) return;

        String dataBr = HistoricoPontoAdapter.formatarDataPtBr(item.getDataReferencia());
        String titulo;
        if ("AJUSTE_MANUAL_RH".equalsIgnoreCase(item.getTipo())) {
            titulo = "Ajuste Manual pelo RH";
        } else if ("FECHAMENTO_AUTOMATICO".equalsIgnoreCase(item.getTipo())) {
            titulo = "Encerramento de Jornada (" + dataBr + ")";
        } else {
            titulo = "Fechamento de Expediente (" + dataBr + ")";
        }

        holder.tvTituloItemBanco.setText(titulo);

        long minsSaldo = item.getMinutosSaldo();
        String saldoFormatted = BancoHorasService.formatarMinutosParaHoraString(minsSaldo);
        holder.tvSaldoItemBanco.setText(saldoFormatted);

        if (minsSaldo > 0) {
            holder.tvSaldoItemBanco.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.primary));
        } else if (minsSaldo < 0) {
            holder.tvSaldoItemBanco.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.button_danger));
        } else {
            holder.tvSaldoItemBanco.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
        }

        String just = item.getJustificativa();
        if (just != null) {
            just = just.replace("(FALTA_INTEGRAL)", "")
                       .replace("(ENCERRADA_PENDENCIA)", "")
                       .replace("(CONCLUIDO)", "")
                       .trim();
        }
        holder.tvJustificativaItemBanco.setText(just != null && !just.isEmpty() ? just : "--");
    }

    @Override
    public int getItemCount() {
        return listaExibicao.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTituloItemBanco;
        TextView tvSaldoItemBanco;
        TextView tvJustificativaItemBanco;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTituloItemBanco = itemView.findViewById(R.id.tvTituloItemBanco);
            tvSaldoItemBanco = itemView.findViewById(R.id.tvSaldoItemBanco);
            tvJustificativaItemBanco = itemView.findViewById(R.id.tvJustificativaItemBanco);
        }
    }
}
