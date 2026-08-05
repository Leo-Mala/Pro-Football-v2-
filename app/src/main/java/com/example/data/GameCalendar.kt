package com.example.data

import java.time.LocalDate

object GameCalendar {
    fun getDateForWeek(season: Int, week: Int): LocalDate {
        // Start on January 10th of the season year
        val startDay = LocalDate.of(season, 1, 10)
        // Advance by 7 days for each week (1-indexed)
        return startDay.plusDays((week - 1) * 7L)
    }

    fun isTransferWindowOpen(season: Int, week: Int): Boolean {
        val date = getDateForWeek(season, week)
        val month = date.monthValue // 1 to 12
        return month == 1 || month == 2 || month == 7 || month == 8
    }

    fun getFormattedDate(season: Int, week: Int): String {
        val date = getDateForWeek(season, week)
        val day = date.dayOfMonth
        val monthStr = when (date.monthValue) {
            1 -> "Jan"
            2 -> "Fev"
            3 -> "Mar"
            4 -> "Abr"
            5 -> "Mai"
            6 -> "Jun"
            7 -> "Jul"
            8 -> "Ago"
            9 -> "Set"
            10 -> "Out"
            11 -> "Nov"
            12 -> "Dez"
            else -> ""
        }
        return "$day/$monthStr/${date.year}"
    }

    fun getLongFormattedDate(season: Int, week: Int): String {
        val date = getDateForWeek(season, week)
        val day = date.dayOfMonth
        val monthStr = when (date.monthValue) {
            1 -> "Janeiro"
            2 -> "Fevereiro"
            3 -> "Março"
            4 -> "Abril"
            5 -> "Maio"
            6 -> "Junho"
            7 -> "Julho"
            8 -> "Agosto"
            9 -> "Setembro"
            10 -> "Outubro"
            11 -> "Novembro"
            12 -> "Dezembro"
            else -> ""
        }
        return "$day de $monthStr de ${date.year}"
    }
}
