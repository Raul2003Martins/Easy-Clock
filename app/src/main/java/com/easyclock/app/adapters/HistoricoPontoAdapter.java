package com.easyclock.app.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.easyclock.app.R;
import com.easyclock.app.model.HistoricoBancoHoras;
import com.easyclock.app.model.Ponto;
import com.easyclock.app.service.BancoHorasService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class HistoricoPontoAdapter extends RecyclerView.Adapter<HistoricoPontoAdapter.HistoricoViewHolder> {

    public static class DiaPontoSummary {
        public String dataReferencia;
        public String horaEntrada = "--:--";
        public String horaSaidaAlmoco = "--:--";
        public String horaRetornoAlmoco = "--:--";
        public String horaSaida = "--:--";
        public String statusExpediente = "";
        public String infoJornadaSnapshot = "";
        public long saldoMinutosDia = 0;
        public boolean isFechado = false;
    }

    private final List<DiaPontoSummary> resumosDias;

    public HistoricoPontoAdapter() {
        this.resumosDias = new ArrayList<>();
    }

    public static String formatarDataPtBr(String dataRef) {
        if (dataRef == null || dataRef.trim().isEmpty()) return "--/--/----";
        try {
            String[] parts = dataRef.trim().split("-");
            if (parts.length == 3) {
                return parts[2] + "/" + parts[1] + "/" + parts[0];
            }
        } catch (Exception ignored) {}
        return dataRef;
    }

    public void setPontos(List<Ponto> listaPontos) {
        setDados(listaPontos, null);
    }

    public void setDados(List<Ponto> listaPontos, List<HistoricoBancoHoras> listaHistorico) {
        this.resumosDias.clear();
        Map<String, DiaPontoSummary> mapa = new LinkedHashMap<>();
        SimpleDateFormat sdfTime = new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
        sdfTime.setTimeZone(TimeZone.getTimeZone("America/Sao_Paulo"));

        // 1. Processar pontos reais
        if (listaPontos != null) {
            for (Ponto p : listaPontos) {
                if (p == null || p.getDataReferencia() == null) continue;

                String dataRef = p.getDataReferencia().trim();
                DiaPontoSummary sum = mapa.get(dataRef);
                if (sum == null) {
                    sum = new DiaPontoSummary();
                    sum.dataReferencia = dataRef;
                    mapa.put(dataRef, sum);
                }

                String horaFormatted = "--:--";
                if (p.getHorarioAjustado() != null && !p.getHorarioAjustado().trim().isEmpty()) {
                    horaFormatted = p.getHorarioAjustado().trim();
                } else if (p.getDataHora() != null) {
                    horaFormatted = sdfTime.format(p.getDataHora().toDate());
                }

                if ("ENTRADA".equalsIgnoreCase(p.getTipoPonto())) {
                    sum.horaEntrada = horaFormatted;
                } else if ("SAIDA_ALMOCO".equalsIgnoreCase(p.getTipoPonto())) {
                    sum.horaSaidaAlmoco = horaFormatted;
                } else if ("RETORNO_ALMOCO".equalsIgnoreCase(p.getTipoPonto())) {
                    sum.horaRetornoAlmoco = horaFormatted;
                } else if ("SAIDA".equalsIgnoreCase(p.getTipoPonto())) {
                    sum.horaSaida = horaFormatted;
                }

                if (p.getJornadaSnapshot() != null && !p.getJornadaSnapshot().isEmpty()) {
                    Object ent = p.getJornadaSnapshot().get("entrada");
                    Object sai = p.getJornadaSnapshot().get("saida");
                    Object carga = p.getJornadaSnapshot().get("cargaHorariaMinutos");
                    sum.infoJornadaSnapshot = String.format("Jornada prevista: %s - %s (%s min)",
                            ent != null ? ent : "08:00",
                            sai != null ? sai : "17:00",
                            carga != null ? carga : "480");
                }
            }
        }

        // 2. Processar histórico de banco de horas (fechamentos automáticos, faltas e abonos)
        if (listaHistorico != null) {
            for (HistoricoBancoHoras h : listaHistorico) {
                if (h == null || h.getDataReferencia() == null || h.getDataReferencia().trim().isEmpty()) {
                    continue;
                }

                String tipo = h.getTipo();
                String sit = h.getSituacao();

                if (!"FECHAMENTO_AUTOMATICO".equalsIgnoreCase(tipo) && !"AUTOMATICO_EXPEDIENTE".equalsIgnoreCase(tipo)) {
                    continue;
                }

                if ("REGULARIZADO_ESCALA".equalsIgnoreCase(sit)) {
                    continue;
                }

                String dataRef = h.getDataReferencia().trim();
                DiaPontoSummary sum = mapa.get(dataRef);
                if (sum == null) {
                    sum = new DiaPontoSummary();
                    sum.dataReferencia = dataRef;
                    mapa.put(dataRef, sum);
                }

                sum.saldoMinutosDia = h.getMinutosSaldo();
                sum.isFechado = true;

                if ("FALTA_INTEGRAL".equalsIgnoreCase(sit)) {
                    sum.statusExpediente = "";
                } else if ("ENCERRADA_PENDENCIA".equalsIgnoreCase(sit)) {
                    sum.statusExpediente = "Encerrada com Pendência";
                } else if ("CONCLUIDO".equalsIgnoreCase(sit)) {
                    sum.statusExpediente = "Concluído";
                } else if ("FERIAS".equalsIgnoreCase(sit)) {
                    sum.statusExpediente = "Férias";
                } else if ("JUSTIFICADO".equalsIgnoreCase(sit)) {
                    sum.statusExpediente = "Ausência Justificada";
                } else if (sit != null && !sit.trim().isEmpty()) {
                    sum.statusExpediente = sit;
                }

                String saldoStr = BancoHorasService.formatarMinutosParaHoraString(h.getMinutosSaldo());
                long prev = h.getCargaPrevistaMinutos() > 0 ? h.getCargaPrevistaMinutos() : 480;
                if (sum.infoJornadaSnapshot == null || sum.infoJornadaSnapshot.trim().isEmpty() || sum.infoJornadaSnapshot.contains("Sem snapshot")) {
                    sum.infoJornadaSnapshot = "Jornada prevista: (" + prev + " min)\nSaldo do dia: " + saldoStr;
                } else {
                    sum.infoJornadaSnapshot = sum.infoJornadaSnapshot + "\nSaldo do dia: " + saldoStr;
                }
            }
        }

        // 3. Formatar status padrão para dias abertos não fechados administrativamente
        for (DiaPontoSummary sum : mapa.values()) {
            if (!sum.isFechado) {
                boolean temE = !"--:--".equals(sum.horaEntrada);
                boolean temSA = !"--:--".equals(sum.horaSaidaAlmoco);
                boolean temRA = !"--:--".equals(sum.horaRetornoAlmoco);
                boolean temS = !"--:--".equals(sum.horaSaida);

                if (temE && temSA && temRA && temS) {
                    sum.statusExpediente = "Concluído";
                } else if (temE) {
                    sum.statusExpediente = "Em andamento";
                } else {
                    sum.statusExpediente = "";
                }
            }
        }

        List<String> keys = new ArrayList<>(mapa.keySet());
        Collections.sort(keys, Collections.reverseOrder());
        for (String k : keys) {
            resumosDias.add(mapa.get(k));
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoricoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_historico_ponto_dia, parent, false);
        return new HistoricoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoricoViewHolder holder, int position) {
        DiaPontoSummary sum = resumosDias.get(position);
        holder.bind(sum);
    }

    @Override
    public int getItemCount() {
        return resumosDias.size();
    }

    static class HistoricoViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvDataHistorico;
        private final TextView tvSituacaoHistorico;
        private final TextView tvHorariosHistorico;
        private final TextView tvInfoJornadaHistorico;

        public HistoricoViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDataHistorico = itemView.findViewById(R.id.tvDataHistorico);
            tvSituacaoHistorico = itemView.findViewById(R.id.tvSituacaoHistorico);
            tvHorariosHistorico = itemView.findViewById(R.id.tvHorariosHistorico);
            tvInfoJornadaHistorico = itemView.findViewById(R.id.tvInfoJornadaHistorico);
        }

        public void bind(DiaPontoSummary sum) {
            if (sum == null) return;

            tvDataHistorico.setText(formatarDataPtBr(sum.dataReferencia));

            if (sum.statusExpediente == null || sum.statusExpediente.trim().isEmpty()) {
                tvSituacaoHistorico.setVisibility(View.GONE);
            } else {
                tvSituacaoHistorico.setVisibility(View.VISIBLE);
                tvSituacaoHistorico.setText(sum.statusExpediente);

                if ("Concluído".equalsIgnoreCase(sum.statusExpediente) || "Férias".equalsIgnoreCase(sum.statusExpediente) || "Ausência Justificada".equalsIgnoreCase(sum.statusExpediente) || "Dia sem expediente".equalsIgnoreCase(sum.statusExpediente)) {
                    tvSituacaoHistorico.setTextColor(Color.parseColor("#2E7D32"));
                } else if ("Em andamento".equalsIgnoreCase(sum.statusExpediente)) {
                    tvSituacaoHistorico.setTextColor(Color.parseColor("#1976D2"));
                } else {
                    tvSituacaoHistorico.setTextColor(Color.parseColor("#D32F2F"));
                }
            }

            String horariosText = String.format(Locale.getDefault(),
                    "E: %s | SA: %s | RA: %s | S: %s",
                    sum.horaEntrada, sum.horaSaidaAlmoco, sum.horaRetornoAlmoco, sum.horaSaida);
            tvHorariosHistorico.setText(horariosText);

            tvInfoJornadaHistorico.setText(sum.infoJornadaSnapshot);
        }
    }
}
