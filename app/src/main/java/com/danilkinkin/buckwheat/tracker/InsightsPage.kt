package com.danilkinkin.buckwheat.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.danilkinkin.buckwheat.data.entities.Transaction
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private data class Bucket(val label: String, val value: BigDecimal)

private fun buckets(period: ExpensePeriod, start: LocalDate, expenses: List<Transaction>): List<Bucket> {
    val count = when (period) {
        ExpensePeriod.DAY -> 6
        ExpensePeriod.WEEK -> 7
        ExpensePeriod.MONTH -> start.lengthOfMonth()
        ExpensePeriod.YEAR -> 12
    }
    val values = MutableList(count) { BigDecimal.ZERO }
    expenses.forEach {
        val time = Instant.ofEpochMilli(it.date.time).atZone(ZoneId.systemDefault())
        val index = when (period) {
            ExpensePeriod.DAY -> time.hour / 4
            ExpensePeriod.WEEK -> ChronoUnit.DAYS.between(start, time.toLocalDate()).toInt()
            ExpensePeriod.MONTH -> time.dayOfMonth - 1
            ExpensePeriod.YEAR -> time.monthValue - 1
        }
        if (index in values.indices) values[index] = values[index] + it.value
    }
    return values.mapIndexed { index, value ->
        val label = when (period) {
            ExpensePeriod.DAY -> "%02d:00".format(index * 4)
            ExpensePeriod.WEEK -> start.plusDays(index.toLong()).format(DateTimeFormatter.ofPattern("EEE"))
            ExpensePeriod.MONTH -> (index + 1).toString()
            ExpensePeriod.YEAR -> start.plusMonths(index.toLong()).format(DateTimeFormatter.ofPattern("MMM"))
        }
        Bucket(label, value)
    }
}

@Composable
fun InsightsPage(expenses: List<Transaction>, code: String) {
    val today = LocalDate.now()
    var period by rememberSaveable { mutableStateOf(ExpensePeriod.MONTH) }
    var anchorText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val anchor = LocalDate.parse(anchorText)
    val start = period.start(anchor)
    val end = period.shift(start, 1)
    val current = period.contains(LocalDate.now(), anchor)
    val entries = remember(expenses, start, end) {
        expenses.filter { val day = it.localDate(); !day.isBefore(start) && day.isBefore(end) }
    }
    val total = remember(entries) { entries.expenseTotal() }
    val chart = remember(entries, period, start) { buckets(period, start, entries) }
    val byCategory = remember(entries) {
        entries.groupBy { it.category }.mapValues { it.value.expenseTotal() }.entries.sortedByDescending { it.value }
    }
    val days = if (current) ChronoUnit.DAYS.between(start, LocalDate.now()) + 1 else ChronoUnit.DAYS.between(start, end)
    val average = total.divide(days.coerceAtLeast(1).toBigDecimal(), 2, RoundingMode.HALF_EVEN)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Insights", style = MaterialTheme.typography.headlineMedium)
        Text("Current periods", style = MaterialTheme.typography.titleMedium)
        ExpensePeriod.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { item ->
                    val sum = remember(expenses, item, today) {
                        expenses.filter { item.contains(it.localDate(), today) }.expenseTotal()
                    }
                    Card(
                        Modifier.weight(1f).clickable { period = item; anchorText = today.toString() },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(if (item == ExpensePeriod.DAY) "Today" else "This ${item.title.lowercase()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(money(sum, code), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Text("Period details", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ExpensePeriod.entries.forEach {
                FilterChip(selected = period == it, onClick = { period = it; anchorText = LocalDate.now().toString() },
                    label = { Text(it.title) })
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { anchorText = period.shift(start, -1).toString() }) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
            Text(
                when (period) {
                    ExpensePeriod.DAY -> shortDate(start)
                    ExpensePeriod.WEEK -> "${shortDate(start)} – ${shortDate(end.minusDays(1))}"
                    ExpensePeriod.MONTH -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                    ExpensePeriod.YEAR -> start.year.toString()
                },
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { anchorText = period.shift(start, 1).toString() }) {
                Text("›", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("Total spending", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(money(total, code), style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Daily average", money(average, code), Modifier.weight(1f))
            StatTile("Expenses", entries.size.toString(), Modifier.weight(1f))
        }
        entries.maxByOrNull { it.value }?.let {
            StatTile("Largest expense · ${it.category}", money(it.value, code), Modifier.fillMaxWidth())
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Spending over time", style = MaterialTheme.typography.titleLarge)
                SpendingChart(chart, period, start, code)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("By category", style = MaterialTheme.typography.titleLarge)
                if (byCategory.isEmpty()) Text("No expenses in this period", color = MaterialTheme.colorScheme.onSurfaceVariant)
                val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary,
                    MaterialTheme.colorScheme.secondary, Color(0xFF408A83), Color(0xFF9271B1))
                byCategory.forEachIndexed { index, entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(entry.key, style = MaterialTheme.typography.bodyLarge)
                            Text(money(entry.value, code), style = MaterialTheme.typography.bodyLarge)
                        }
                        val fraction = if (total.signum() > 0) entry.value.divide(total, 4, RoundingMode.HALF_EVEN).toFloat() else 0f
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)) {
                            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                                .background(colors[index % colors.size]))
                        }
                        Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SpendingChart(chart: List<Bucket>, period: ExpensePeriod, start: LocalDate, code: String) {
    var selected by remember(period, start) { mutableStateOf<Int?>(null) }
    val max = chart.maxOfOrNull { it.value } ?: BigDecimal.ZERO
    BoxWithConstraints(Modifier.fillMaxWidth().height(130.dp)) {
        val height = maxHeight
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (chart.size > 20) 2.dp else 5.dp),
            verticalAlignment = Alignment.Bottom) {
            chart.forEachIndexed { index, bucket ->
                val fraction = if (max.signum() > 0) bucket.value.divide(max, 4, RoundingMode.HALF_EVEN).toFloat() else 0f
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { selected = index },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(Modifier.fillMaxWidth().height((height * fraction).coerceAtLeast(2.dp))
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                        .background(if (selected == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary))
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (chart.size <= 7) {
            chart.forEach { Text(it.label, style = MaterialTheme.typography.labelSmall) }
        } else {
            listOf(0, chart.size / 2, chart.lastIndex).forEach {
                Text(chart[it].label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    selected?.let { index ->
        Text("${chart[index].label} · ${money(chart[index].value, code)}", style = MaterialTheme.typography.labelLarge)
    }
}
