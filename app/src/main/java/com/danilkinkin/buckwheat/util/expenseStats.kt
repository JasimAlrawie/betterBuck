package com.danilkinkin.buckwheat.util

import com.danilkinkin.buckwheat.data.entities.Transaction
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class ExpenseTotals(
    val today: BigDecimal = BigDecimal.ZERO,
    val thisWeek: BigDecimal = BigDecimal.ZERO,
    val thisMonth: BigDecimal = BigDecimal.ZERO,
    val thisYear: BigDecimal = BigDecimal.ZERO,
    val allTime: BigDecimal = BigDecimal.ZERO,
)

data class PeriodBarEntry(
    val label: String,
    val amount: BigDecimal,
    val isCurrent: Boolean = false,
)

fun calculateExpenseTotals(
    spends: List<Transaction>,
    referenceDate: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): ExpenseTotals {
    val weekStart = referenceDate.with(TemporalAdjusters.previousOrSame(getWeek(locale).first()))
    val weekEnd = weekStart.plusDays(6)
    val month = YearMonth.from(referenceDate)
    val year = referenceDate.year

    var today = BigDecimal.ZERO
    var thisWeek = BigDecimal.ZERO
    var thisMonth = BigDecimal.ZERO
    var thisYear = BigDecimal.ZERO
    var allTime = BigDecimal.ZERO

    spends.forEach { tx ->
        val txDate = tx.date.toLocalDate()
        val value = tx.value
        allTime += value
        if (txDate == referenceDate) {
            today += value
        }
        if (!txDate.isBefore(weekStart) && !txDate.isAfter(weekEnd)) {
            thisWeek += value
        }
        if (YearMonth.from(txDate) == month) {
            thisMonth += value
        }
        if (txDate.year == year) {
            thisYear += value
        }
    }

    return ExpenseTotals(
        today = today,
        thisWeek = thisWeek,
        thisMonth = thisMonth,
        thisYear = thisYear,
        allTime = allTime,
    )
}

fun buildWeekBarEntries(
    spends: List<Transaction>,
    referenceDate: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): List<PeriodBarEntry> {
    val weekOrder = getWeek(locale)
    val weekStart = referenceDate.with(TemporalAdjusters.previousOrSame(weekOrder.first()))

    val totalsByDate = spends
        .groupBy { it.date.toLocalDate() }
        .mapValues { (_, list) -> list.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.value } }

    return (0..6).map { offset ->
        val date = weekStart.plusDays(offset.toLong())
        val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(2)
        PeriodBarEntry(
            label = label,
            amount = totalsByDate[date] ?: BigDecimal.ZERO,
            isCurrent = date == referenceDate,
        )
    }
}

fun buildMonthBarEntries(
    spends: List<Transaction>,
    referenceDate: LocalDate = LocalDate.now(),
): List<PeriodBarEntry> {
    val month = YearMonth.from(referenceDate)
    val daysInMonth = month.lengthOfMonth()

    val monthSpends = spends.filter { YearMonth.from(it.date.toLocalDate()) == month }
    val totalsByDay = monthSpends
        .groupBy { it.date.toLocalDate().dayOfMonth }
        .mapValues { (_, list) -> list.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.value } }

    // Group into 5 clean buckets (1-7, 8-14, 15-21, 22-28, 29-end) for crisp mobile bar readability
    val ranges = buildList {
        add(1..7)
        add(8..14)
        add(15..21)
        add(22..28)
        if (daysInMonth > 28) add(29..daysInMonth)
    }

    return ranges.map { range ->
        val sum = range.fold(BigDecimal.ZERO) { acc, day ->
            acc + (totalsByDay[day] ?: BigDecimal.ZERO)
        }
        val label = if (range.first == range.last) {
            "${range.first}"
        } else {
            "${range.first}-${range.last}"
        }
        PeriodBarEntry(
            label = label,
            amount = sum,
            isCurrent = referenceDate.dayOfMonth in range,
        )
    }
}

fun buildYearBarEntries(
    spends: List<Transaction>,
    referenceDate: LocalDate = LocalDate.now(),
    locale: Locale = Locale.getDefault(),
): List<PeriodBarEntry> {
    val year = referenceDate.year
    val totalsByMonth = spends
        .filter { it.date.toLocalDate().year == year }
        .groupBy { it.date.toLocalDate().monthValue }
        .mapValues { (_, list) -> list.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.value } }

    return (1..12).map { monthNumber ->
        val ym = YearMonth.of(year, monthNumber)
        val label = ym.month.getDisplayName(TextStyle.NARROW, locale)
        PeriodBarEntry(
            label = label,
            amount = totalsByMonth[monthNumber] ?: BigDecimal.ZERO,
            isCurrent = monthNumber == referenceDate.monthValue,
        )
    }
}
