package com.danilkinkin.buckwheat.tracker

import com.danilkinkin.buckwheat.data.entities.Transaction
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class ExpensePeriod(val title: String) {
    DAY("Day"), WEEK("Week"), MONTH("Month"), YEAR("Year");

    fun start(anchor: LocalDate): LocalDate = when (this) {
        DAY -> anchor
        WEEK -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> anchor.withDayOfMonth(1)
        YEAR -> anchor.withDayOfYear(1)
    }

    fun shift(date: LocalDate, amount: Long): LocalDate = when (this) {
        DAY -> date.plusDays(amount)
        WEEK -> date.plusWeeks(amount)
        MONTH -> date.plusMonths(amount)
        YEAR -> date.plusYears(amount)
    }

    fun contains(date: LocalDate, anchor: LocalDate): Boolean {
        val first = start(anchor)
        return !date.isBefore(first) && date.isBefore(shift(first, 1))
    }
}

fun Transaction.localDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(date.time).atZone(zone).toLocalDate()

fun List<Transaction>.expenseTotal(): BigDecimal =
    fold(BigDecimal.ZERO) { total, expense -> total + expense.value }
