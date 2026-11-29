package com.easyclock.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.Holerite;
import com.easyclock.app.service.AnexoHelper;

import java.util.ArrayList;
import java.util.List;

public class HoleriteAdapter extends RecyclerView.Adapter<HoleriteAdapter.HoleriteViewHolder> {

    public interface OnHoleriteClickListener {
        void onClick(Holerite holerite);
    }

    private final List<Holerite> lista = new ArrayList<>();
    private final OnHoleriteClickListener listener;

    public HoleriteAdapter(OnHoleriteClickListener listener) {
        this.listener = listener;
    }

    public void setLista(List<Holerite> novaLista) {
        lista.clear();
        if (novaLista != null) {
            lista.addAll(novaLista);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HoleriteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_holerite, parent, false);
        return new HoleriteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HoleriteViewHolder holder, int position) {
        holder.bind(lista.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class HoleriteViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvMesAnoHolerite;
        private final TextView tvDetalheHolerite;
        private final ImageButton btnBaixarHolerite;

        public HoleriteViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMesAnoHolerite = itemView.findViewById(R.id.tvMesAnoHolerite);
            tvDetalheHolerite = itemView.findViewById(R.id.tvDetalheHolerite);
            btnBaixarHolerite = itemView.findViewById(R.id.btnBaixarHolerite);
        }

        public void bind(Holerite item, OnHoleriteClickListener listener) {
            if (item == null) return;

            if (tvMesAnoHolerite != null) {
                String mesAno = item.getMesAnoExibicao() != null ? item.getMesAnoExibicao() :
                        item.getMesReferencia() + "/" + item.getAnoReferencia();
                tvMesAnoHolerite.setText("Holerite - " + mesAno);
            }

            if (tvDetalheHolerite != null) {
                String arq = item.getNomeArquivo() != null ? item.getNomeArquivo() : "Documento PDF";
                String tam = item.getTamanhoBytes() > 0 ? " (" + AnexoHelper.formatarTamanho(item.getTamanhoBytes()) + ")" : "";
                tvDetalheHolerite.setText(arq + tam);
            }

            if (btnBaixarHolerite != null) {
                btnBaixarHolerite.setOnClickListener(v -> {
                    if (listener != null) listener.onClick(item);
                });
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onClick(item);
            });
        }
    }
}
