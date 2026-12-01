package com.easyclock.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.Holerite;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HoleriteRhAdapter extends RecyclerView.Adapter<HoleriteRhAdapter.HoleriteRhViewHolder> {

    public interface OnHoleriteRhActionListener {
        void onVisualizar(Holerite holerite);
        void onCancelar(Holerite holerite);
    }

    private final List<Holerite> lista = new ArrayList<>();
    private final OnHoleriteRhActionListener listener;

    public HoleriteRhAdapter(OnHoleriteRhActionListener listener) {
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
    public HoleriteRhViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_holerite_rh, parent, false);
        return new HoleriteRhViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HoleriteRhViewHolder holder, int position) {
        holder.bind(lista.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return lista.size();
    }

    static class HoleriteRhViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvMesAno;
        private final TextView tvDataEnvio;
        private final TextView tvStatus;
        private final TextView tvMotivoCancelamento;
        private final MaterialButton btnVisualizar;
        private final MaterialButton btnCancelar;

        public HoleriteRhViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMesAno = itemView.findViewById(R.id.tvMesAnoHoleriteItemRh);
            tvDataEnvio = itemView.findViewById(R.id.tvDataEnvioHoleriteItemRh);
            tvStatus = itemView.findViewById(R.id.tvStatusHoleriteItemRh);
            tvMotivoCancelamento = itemView.findViewById(R.id.tvMotivoCancelamentoItemRh);
            btnVisualizar = itemView.findViewById(R.id.btnVisualizarHoleriteItemRh);
            btnCancelar = itemView.findViewById(R.id.btnCancelarHoleriteItemRh);
        }

        public void bind(Holerite item, OnHoleriteRhActionListener listener) {
            if (item == null) return;

            String mesAnoStr = item.getMesAnoExibicao() != null ? item.getMesAnoExibicao() : (item.getMesReferencia() + " / " + item.getAnoReferencia());
            if (tvMesAno != null) tvMesAno.setText(mesAnoStr);

            String dataEnvioStr = "Enviado em: --";
            if (item.getCriadoEm() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy 'às' HH'h'mm", Locale.getDefault());
                dataEnvioStr = "Enviado em: " + sdf.format(item.getCriadoEm().toDate());
            }
            if (tvDataEnvio != null) tvDataEnvio.setText(dataEnvioStr);

            boolean isCancelado = "CANCELADO".equalsIgnoreCase(item.getStatus());

            if (tvStatus != null) {
                if (isCancelado) {
                    tvStatus.setText("CANCELADO");
                    tvStatus.setTextColor(itemView.getContext().getResources().getColor(R.color.button_danger));
                } else {
                    tvStatus.setText("DISPONÍVEL");
                    tvStatus.setTextColor(itemView.getContext().getResources().getColor(R.color.status_accepted));
                }
            }

            if (tvMotivoCancelamento != null) {
                if (isCancelado && item.getMotivoCancelamento() != null && !item.getMotivoCancelamento().trim().isEmpty()) {
                    tvMotivoCancelamento.setVisibility(View.VISIBLE);
                    tvMotivoCancelamento.setText("Motivo do cancelamento: " + item.getMotivoCancelamento().trim());
                } else {
                    tvMotivoCancelamento.setVisibility(View.GONE);
                }
            }

            if (btnVisualizar != null) {
                btnVisualizar.setOnClickListener(v -> {
                    if (listener != null) listener.onVisualizar(item);
                });
            }

            // Check 48h limit for cancellation
            long criadoMs = item.getCriadoEm() != null ? item.getCriadoEm().toDate().getTime() : System.currentTimeMillis();
            long diffMs = System.currentTimeMillis() - criadoMs;
            long max48hMs = 48L * 60L * 60L * 1000L;
            boolean elegivelCancelamento = !isCancelado && (diffMs < max48hMs);

            if (btnCancelar != null) {
                btnCancelar.setVisibility(elegivelCancelamento ? View.VISIBLE : View.GONE);
                btnCancelar.setOnClickListener(v -> {
                    if (listener != null) listener.onCancelar(item);
                });
            }
        }
    }
}
