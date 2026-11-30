package com.easyclock.app.service;

import com.easyclock.app.model.JornadaTrabalho;
import com.google.firebase.Timestamp;

import java.util.Calendar;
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

    public static long calcularMinutosTrabalhados(java.util.Date entrada, java.util.Date saidaAlmoco,
                                                  java.util.Date retornoAlmoco, java.util.Date saida) {
        long totalMs = 0L;

        if (entrada != null && saidaAlmoco != null && saidaAlmoco.after(entrada)) {
            totalMs += saidaAlmoco.getTime() - entrada.getTime();
        }

        if (retornoAlmoco != null && saida != null && saida.after(retornoAlmoco)) {
            totalMs += saida.getTime() - retornoAlmoco.getTime();
        }

        return totalMs / 60000L;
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
        if (calendar == null) return false;

        long appDay = converterCalendarParaDiaSemanaApp(calendar.get(Calendar.DAY_OF_WEEK));

        if (jornada == null || jornada.getDiasSemana() == null || jornada.getDiasSemana().isEmpty()) {
            return appDay >= 1L && appDay <= 5L;
        }

        return jornada.getDiasSemana().contains(appDay);
    }

    public static long obterMinutosPrevistosNoDia(JornadaTrabalho jornada, Calendar calendar) {
        if (!isDiaTrabalhoPrevisto(jornada, calendar)) {
            return 0L; // Dia de descanso (sábado ou domingo fora da escala) -> 0 min
        }

        if (jornada == null) return 480L; // 8 horas padrão para segunda a sexta

        return jornada.getCargaHorariaMinutos() > 0 ? jornada.getCargaHorariaMinutos() : 480L;
    }

    public static long calcularSaldoMinutos(long minutosTrabalhados, long minutosAbonados, long cargaPrevistaMinutos, long toleranciaMinutos) {
        long diferencaMinutos = (minutosTrabalhados + minutosAbonados) - cargaPrevistaMinutos;

        if (toleranciaMinutos > 0 && Math.abs(diferencaMinutos) <= toleranciaMinutos) {
            return 0L; // Dentro da margem de tolerância é considerado saldo zero
        }

        return diferencaMinutos;
    }

    public static long calcularSaldoMinutos(long minutosTrabalhados, long cargaPrevistaMinutos, long toleranciaMinutos) {
        return calcularSaldoMinutos(minutosTrabalhados, 0L, cargaPrevistaMinutos, toleranciaMinutos);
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
