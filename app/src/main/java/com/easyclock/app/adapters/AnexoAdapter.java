package com.easyclock.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.AnexoItem;
import com.easyclock.app.service.AnexoHelper;

import java.util.ArrayList;
import java.util.List;

public class AnexoAdapter extends RecyclerView.Adapter<AnexoAdapter.AnexoViewHolder> {

    public interface OnAnexoClickListener {
        void onAbrir(AnexoItem anexo);
        void onRemover(AnexoItem anexo);
    }

    private final List<AnexoItem> anexos = new ArrayList<>();
    private final OnAnexoClickListener listener;
    private final boolean modoEdicao;

    public AnexoAdapter(OnAnexoClickListener listener, boolean modoEdicao) {
        this.listener = listener;
        this.modoEdicao = modoEdicao;
    }

    public void setAnexos(List<AnexoItem> novosAnexos) {
        anexos.clear();
        if (novosAnexos != null) {
            anexos.addAll(novosAnexos);
        }
        notifyDataSetChanged();
    }

    public List<AnexoItem> getAnexos() {
        return anexos;
    }

    @NonNull
    @Override
    public AnexoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_anexo, parent, false);
        return new AnexoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AnexoViewHolder holder, int position) {
        AnexoItem item = anexos.get(position);
        holder.bind(item, listener, modoEdicao);
    }

    @Override
    public int getItemCount() {
        return anexos.size();
    }

    static class AnexoViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivIconeAnexo;
        private final TextView tvNomeAnexo;
        private final TextView tvTamanhoAnexo;
        private final ImageButton btnRemoverAnexo;

        public AnexoViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIconeAnexo = itemView.findViewById(R.id.ivIconeAnexo);
            tvNomeAnexo = itemView.findViewById(R.id.tvNomeAnexo);
            tvTamanhoAnexo = itemView.findViewById(R.id.tvTamanhoAnexo);
            btnRemoverAnexo = itemView.findViewById(R.id.btnRemoverAnexo);
        }

        public void bind(AnexoItem item, OnAnexoClickListener listener, boolean modoEdicao) {
            if (item == null) return;

            if (tvNomeAnexo != null) {
                tvNomeAnexo.setText(item.getNomeExibicao() != null ? item.getNomeExibicao() : "Anexo");
            }

            if (tvTamanhoAnexo != null) {
                tvTamanhoAnexo.setText(AnexoHelper.formatarTamanho(item.getTamanhoBytes()));
            }

            if (ivIconeAnexo != null) {
                if (item.isPdf()) {
                    ivIconeAnexo.setImageResource(R.drawable.ic_attach);
                } else {
                    ivIconeAnexo.setImageResource(R.drawable.ic_calendar);
                }
            }

            if (btnRemoverAnexo != null) {
                btnRemoverAnexo.setVisibility(modoEdicao ? View.VISIBLE : View.GONE);
                btnRemoverAnexo.setOnClickListener(v -> {
                    if (listener != null) listener.onRemover(item);
                });
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onAbrir(item);
            });
        }
    }
}
