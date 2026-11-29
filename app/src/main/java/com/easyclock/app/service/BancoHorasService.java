package com.easyclock.app.service;

import com.easyclock.app.model.JornadaTrabalho;
import com.google.firebase.Timestamp;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class BancoHorasService {

    public static long calcularMinutosTrabalhados(Timestamp tEntrada, Timestamp tSaidaAlmoco,
                                                  Timestamp tRetornoAlmoco, Timestamp tSaida) {
        java.util.Date d1 = tEntrada != null ? tEntrada.toDate() : null;
        java.util.Date d2 = tSaidaAlmoco != null ? tSaidaAlmoco.toDate() : null;
        java.util.Date d3 = tRetornoAlmoco != null ? tRetornoAlmoco.toDate() : null;
        java.util.Date d4 = tSaida != null ? tSaida.toDate() : null;
        return calcularMinutosTrabalhados(d1, d2, d3, d4);
    }

    public static long calcularMinutosTrabalhados(java.util.Date dEntrada, java.util.Date dSaidaAlmoco,
                                                  java.util.Date dRetornoAlmoco, java.util.Date dSaida) {
        if (dEntrada == null) {
            return 0;
        }

        long totalMs = 0;

        // Caso A: Todas as 4 marcações existem
        if (dSaidaAlmoco != null && dRetornoAlmoco != null && dSaida != null) {
            long msTurno1 = dSaidaAlmoco.after(dEntrada) ? (dSaidaAlmoco.getTime() - dEntrada.getTime()) : 0;
            long msTurno2 = dSaida.after(dRetornoAlmoco) ? (dSaida.getTime() - dRetornoAlmoco.getTime()) : 0;
            totalMs = msTurno1 + msTurno2;
        }
        // Caso B: Apenas Entrada e Saída Final (Sem intervalo de almoço registrado)
        else if (dSaidaAlmoco == null && dRetornoAlmoco == null && dSaida != null) {
            totalMs = dSaida.after(dEntrada) ? (dSaida.getTime() - dEntrada.getTime()) : 0;
        }
        // Caso C: Entrada, Saída Almoço e Saída Final (faltou a marcação de Retorno do Almoço)
        else if (dSaidaAlmoco != null && dRetornoAlmoco == null && dSaida != null) {
            long msTurno1 = dSaidaAlmoco.after(dEntrada) ? (dSaidaAlmoco.getTime() - dEntrada.getTime()) : 0;
            long msTurno2 = dSaida.after(dSaidaAlmoco) ? (dSaida.getTime() - dSaidaAlmoco.getTime()) : 0;
            totalMs = msTurno1 + msTurno2;
        }
        // Caso D: Entrada, Retorno do Almoço e Saída Final (faltou a marcação de Saída do Almoço)
        else if (dSaidaAlmoco == null && dRetornoAlmoco != null && dSaida != null) {
            long msTurno1 = dRetornoAlmoco.after(dEntrada) ? (dRetornoAlmoco.getTime() - dEntrada.getTime()) : 0;
            long msTurno2 = dSaida.after(dRetornoAlmoco) ? (dSaida.getTime() - dRetornoAlmoco.getTime()) : 0;
            totalMs = msTurno1 + msTurno2;
        }
        // Caso E: Apenas Entrada e Saída do Almoço registradas até o momento
        else if (dSaidaAlmoco != null) {
            totalMs = dSaidaAlmoco.after(dEntrada) ? (dSaidaAlmoco.getTime() - dEntrada.getTime()) : 0;
        }

        return totalMs / (1000 * 60);
    }

    public static long converterCalendarParaDiaSemanaApp(int calendarDayOfWeek) {
        switch (calendarDayOfWeek) {
            case Calendar.MONDAY:
                return 1L; // Segunda
            case Calendar.TUESDAY:
                return 2L; // Terça
            case Calendar.WEDNESDAY:
                return 3L; // Quarta
            case Calendar.THURSDAY:
                return 4L; // Quinta
            case Calendar.FRIDAY:
                return 5L; // Sexta
            case Calendar.SATURDAY:
                return 6L; // Sábado
            case Calendar.SUNDAY:
                return 7L; // Domingo
            default:
                return 1L;
        }
    }

    public static boolean isDiaTrabalhoPrevisto(JornadaTrabalho jornada, Calendar calendar) {
        if (jornada == null || jornada.getDiasSemana() == null || jornada.getDiasSemana().isEmpty() || calendar == null) {
            return true; // Se não houver escala específica cadastrada, considera dia normal de trabalho
        }

        int calDay = calendar.get(Calendar.DAY_OF_WEEK);
        long appDay = converterCalendarParaDiaSemanaApp(calDay);

        List<Long> dias = jornada.getDiasSemana();
        for (Long d : dias) {
            if (d != null && (d.longValue() == appDay || d.intValue() == calDay)) {
                return true;
            }
        }
        return false;
    }

    public static long obterMinutosPrevistosNoDia(JornadaTrabalho jornada, Calendar calendar) {
        if (jornada == null) return 480; // 8 horas padrão

        if (isDiaTrabalhoPrevisto(jornada, calendar)) {
            return jornada.getCargaHorariaMinutos() > 0 ? jornada.getCargaHorariaMinutos() : 480;
        }

        return 0; // Dia de descanso (sábado ou domingo fora da escala) -> minutosPrevistos = 0
    }

    public static long calcularSaldoMinutos(long minutosTrabalhados, long minutosAbonados, long cargaPrevistaMinutos, long toleranciaMinutos) {
        long diferencaMinutos = (minutosTrabalhados + minutosAbonados) - cargaPrevistaMinutos;

        if (toleranciaMinutos > 0 && Math.abs(diferencaMinutos) <= toleranciaMinutos) {
            return 0; // Dentro da margem de tolerância é considerado saldo zero
        }

        return diferencaMinutos;
    }

    public static long calcularSaldoMinutos(long minutosTrabalhados, long cargaPrevistaMinutos, long toleranciaMinutos) {
        return calcularSaldoMinutos(minutosTrabalhados, 0, cargaPrevistaMinutos, toleranciaMinutos);
    }

    public static String formatarMinutosParaHoraString(long totalMinutos) {
        long absMinutos = Math.abs(totalMinutos);
        long horas = absMinutos / 60;
        long mins = absMinutos % 60;

        String sinal = "";
        if (totalMinutos > 0) {
            sinal = "+";
        } else if (totalMinutos < 0) {
            sinal = "-";
        }

        return String.format(Locale.getDefault(), "%s%02dh%02dmin", sinal, horas, mins);
    }
}
