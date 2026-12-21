package com.danilkinkin.buckwheat.tracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.danilkinkin.buckwheat.R
import com.danilkinkin.buckwheat.data.entities.Transaction

@Composable
fun HistoryPage(
    expenses: List<Transaction>,
    categories: List<String>,
    code: String,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val filtered = remember(expenses, query, filter) {
        expenses.filter {
            (filter.isEmpty() || it.category == filter) &&
                (query.isBlank() || it.category.contains(query.trim(), true) || it.comment.contains(query.trim(), true))
        }.sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.uid })
    }
    val groups = remember(filtered) { filtered.groupBy { it.localDate() }.entries.toList() }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("History", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            query, { query = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Search notes or categories") }, singleLine = true,
        )
        Box {
            TextButton(onClick = { expanded = true }) { Text(if (filter.isEmpty()) "All categories ▾" else "$filter ▾") }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                (listOf("") + categories).forEach {
                    DropdownMenuItem(text = { Text(it.ifEmpty { "All categories" }) }, onClick = { filter = it; expanded = false })
                }
            }
        }
        Text("Total  ${money(filtered.expenseTotal(), code)}", style = MaterialTheme.typography.titleMedium)
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (expenses.isEmpty()) "No expenses yet" else "No matching expenses",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                groups.forEach { (day, entries) ->
                    item(key = "day-$day") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(shortDate(day), style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(money(entries.expenseTotal(), code), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    items(entries, key = { it.uid }) { expense ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onEdit(expense) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(expense.category, style = MaterialTheme.typography.titleMedium)
                                    if (expense.comment.isNotBlank()) Text(expense.comment, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(money(expense.value, code), style = MaterialTheme.typography.titleLarge)
                                }
                                IconButton(onClick = { onEdit(expense) }) {
                                    Icon(painterResource(R.drawable.ic_edit), contentDescription = "Edit expense")
                                }
                                IconButton(onClick = { onDelete(expense) }) {
                                    Icon(painterResource(R.drawable.ic_delete_forever), contentDescription = "Delete expense")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
