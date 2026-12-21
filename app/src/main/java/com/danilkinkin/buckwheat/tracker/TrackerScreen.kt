package com.danilkinkin.buckwheat.tracker

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.danilkinkin.buckwheat.R
import com.danilkinkin.buckwheat.data.entities.Transaction
import com.danilkinkin.buckwheat.data.SystemBarState
import com.danilkinkin.buckwheat.ui.colorButton
import com.danilkinkin.buckwheat.ui.colorOnButton
import com.danilkinkin.buckwheat.ui.isNightMode
import com.danilkinkin.buckwheat.util.setSystemStyle
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

private enum class TrackerPage(val title: String, val icon: Int) {
    ADD("Add", R.drawable.ic_keyboard),
    HISTORY("History", R.drawable.ic_calendar),
    INSIGHTS("Insights", R.drawable.ic_choice),
}

fun money(value: BigDecimal, code: String): String {
    val format = NumberFormat.getCurrencyInstance()
    runCatching { format.currency = Currency.getInstance(code) }
    format.minimumFractionDigits = 2
    format.maximumFractionDigits = 2
    return format.format(value)
}

fun shortDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

@Composable
fun TrackerScreen(vm: TrackerViewModel = hiltViewModel()) {
    val expenses by vm.expenses.observeAsState(emptyList())
    val custom by vm.customCategories.collectAsState()
    val savedCurrency by vm.currency.observeAsState()
    val code = savedCurrency?.value ?: remember {
        runCatching { Currency.getInstance(Locale.getDefault())?.currencyCode ?: "USD" }.getOrDefault("USD")
    }
    val night = isNightMode()
    setSystemStyle(
        style = {
            SystemBarState(
                statusBarColor = Color.Transparent,
                statusBarDarkIcons = !night,
                navigationBarColor = Color.Transparent,
                navigationBarDarkIcons = !night,
            )
        },
        key = night,
    )
    val categories = remember(custom, expenses) { vm.categories(custom, expenses) }
    var page by rememberSaveable { mutableStateOf(TrackerPage.ADD) }
    var amount by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var category by rememberSaveable { mutableStateOf("Food") }
    var note by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<Int?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var noteDialog by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Transaction?>(null) }
    var saving by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val date = LocalDate.parse(dateText)
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val snapshot = expenses
            val currencyCode = code
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = context.contentResolver.openOutputStream(uri) ?: error("Unable to open file")
                        stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                            writer.appendLine("Date,Amount,Currency,Category,Note")
                            snapshot.forEach {
                                val fields = listOf(it.localDate().toString(), it.value.toPlainString(),
                                    currencyCode, it.category, it.comment)
                                writer.appendLine(fields.joinToString(",") { field ->
                                    "\"" + field.replace("\"", "\"\"") + "\""
                                })
                            }
                        }
                    }
                }
                snackbar.showSnackbar(if (result.isSuccess) "Expenses exported" else "Could not export expenses")
            }
        }
    }

    fun reset() {
        amount = ""
        dateText = LocalDate.now().toString()
        note = ""
        editingId = null
    }
    fun edit(expense: Transaction) {
        editingId = expense.uid
        amount = expense.value.stripTrailingZeros().toPlainString()
        dateText = expense.localDate().toString()
        category = expense.category
        note = expense.comment
        page = TrackerPage.ADD
    }

    androidx.activity.compose.BackHandler(enabled = page != TrackerPage.ADD || editingId != null) {
        if (editingId != null) reset() else page = TrackerPage.ADD
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = colorButton) {
                TrackerPage.entries.forEach { item ->
                    NavigationBarItem(
                        selected = page == item,
                        onClick = { page = item },
                        icon = { Icon(painterResource(item.icon), contentDescription = null) },
                        label = { Text(item.title) },
                    )
                }
            }
        },
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Buckwheat", style = MaterialTheme.typography.titleLarge)
                    Text("Expense tracker", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { settings = true }) {
                    Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings")
                }
            }
            when (page) {
                TrackerPage.ADD -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val keypadHeight = (maxHeight - 225.dp).coerceIn(180.dp, 340.dp)
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                                Text(if (editingId == null) "New expense" else "Edit expense",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    money(amount.toBigDecimalOrNull() ?: BigDecimal.ZERO, code),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    DatePickerDialog(context, { _, year, month, day ->
                                        dateText = LocalDate.of(year, month + 1, day).toString()
                                    }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                                },
                            ) {
                                Text(if (date == LocalDate.now()) "Today" else shortDate(date), maxLines = 1)
                            }
                            Box(Modifier.weight(1f)) {
                                var expanded by remember { mutableStateOf(false) }
                                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(category, maxLines = 1)
                                }
                                DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                    categories.forEach { item ->
                                        DropdownMenuItem(text = { Text(item) }, onClick = {
                                            category = item
                                            expanded = false
                                        })
                                    }
                                    DropdownMenuItem(text = { Text("Manage categories") }, onClick = {
                                        expanded = false
                                        settings = true
                                    })
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { noteDialog = true }, modifier = Modifier.weight(1f)) {
                                Text(if (note.isBlank()) "Add note" else "Note: $note", maxLines = 1)
                            }
                            if (editingId != null) TextButton(onClick = { reset() }) { Text("Cancel") }
                        }
                        ExpenseKeypad(
                            modifier = Modifier.fillMaxWidth().height(keypadHeight),
                            onKey = { key ->
                                when (key) {
                                    "⌫" -> amount = amount.dropLast(1)
                                    "." -> if (!amount.contains('.')) amount = if (amount.isEmpty()) "0." else "$amount."
                                    else -> {
                                        val candidate = (if (amount == "0") "" else amount) + key
                                        if (candidate.substringBefore('.').length <= 12 &&
                                            candidate.substringAfter('.', "").length <= 2) amount = candidate
                                    }
                                }
                            },
                            canSave = (amount.toBigDecimalOrNull() ?: BigDecimal.ZERO) > BigDecimal.ZERO && !saving,
                            onSave = {
                                val value = amount.toBigDecimalOrNull()
                                if (value != null && value > BigDecimal.ZERO && !saving) {
                                    saving = true
                                    vm.save(value, date, category, note, editingId) { ok ->
                                        saving = false
                                        if (ok) {
                                            reset()
                                            scope.launch { snackbar.showSnackbar("Expense saved") }
                                        } else scope.launch { snackbar.showSnackbar("Could not save expense") }
                                    }
                                }
                            },
                        )
                    }
                }
                TrackerPage.HISTORY -> HistoryPage(expenses, categories, code, onEdit = ::edit, onDelete = { deleting = it })
                TrackerPage.INSIGHTS -> InsightsPage(expenses, code)
            }
        }
    }

    if (noteDialog) {
        var draft by remember { mutableStateOf(note) }
        AlertDialog(
            onDismissRequest = { noteDialog = false },
            title = { Text("Expense note") },
            text = { OutlinedTextField(draft, { draft = it.take(200) }, label = { Text("Optional note") }) },
            confirmButton = { TextButton(onClick = { note = draft; noteDialog = false }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { noteDialog = false }) { Text("Cancel") } },
        )
    }
    if (settings) TrackerSettings(vm, custom, code, onExport = {
        settings = false
        export.launch("expenses-${LocalDate.now()}.csv")
    }, onClose = { settings = false })
    deleting?.let { expense ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete expense?") },
            text = { Text("${expense.category} · ${money(expense.value, code)}") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    vm.delete(expense) { ok ->
                        if (ok && editingId == expense.uid) reset()
                        scope.launch { snackbar.showSnackbar(if (ok) "Expense deleted" else "Could not delete expense") }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExpenseKeypad(modifier: Modifier, onKey: (String) -> Unit, canSave: Boolean, onSave: () -> Unit) {
    val rows = listOf(listOf("7", "8", "9", "⌫"), listOf("4", "5", "6"), listOf("1", "2", "3"), listOf("0", "."))
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(3f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEachIndexed { index, row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.take(3).forEach { key ->
                        PadKey(key, Modifier.weight(if (index == 3 && key == "0") 2f else 1f).fillMaxHeight(),
                            onClick = { onKey(key) })
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PadKey("⌫", Modifier.weight(1f).fillMaxWidth(), secondary = true, onClick = { onKey("⌫") })
            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.weight(2f).fillMaxWidth().clickable(enabled = canSave, onClick = onSave),
                shape = RoundedCornerShape(28.dp),
                color = if (canSave) MaterialTheme.colorScheme.primaryContainer else colorButton,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Save", style = MaterialTheme.typography.titleMedium,
                        color = if (canSave) MaterialTheme.colorScheme.onPrimaryContainer else colorOnButton)
                }
            }
        }
    }
}

@Composable
private fun PadKey(key: String, modifier: Modifier, secondary: Boolean = false, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        color = if (secondary) MaterialTheme.colorScheme.secondaryContainer else colorButton,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(key, fontSize = 24.sp, color = if (secondary) MaterialTheme.colorScheme.onSecondaryContainer else colorOnButton,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TrackerSettings(
    vm: TrackerViewModel, custom: List<String>, code: String, onExport: () -> Unit, onClose: () -> Unit,
) {
    var currency by remember { mutableStateOf(code) }
    var category by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(currency, { currency = it.uppercase(Locale.ROOT).take(3) },
                    label = { Text("Currency code") }, singleLine = true)
                Text("Currency changes the display for all expenses. Amounts are not converted.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { vm.setCurrency(currency) { error = if (it) "" else "Enter a valid currency code" } }) {
                    Text("Save currency")
                }
                HorizontalDivider()
                Text("Custom categories", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(category, { category = it.take(30) }, label = { Text("Category name") }, singleLine = true)
                TextButton(onClick = {
                    if (vm.addCategory(category)) { category = ""; error = "" }
                    else error = "Enter a new category name"
                }) { Text("Add category") }
                custom.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item, Modifier.weight(1f))
                        TextButton(onClick = { vm.removeCategory(item) }) { Text("Remove") }
                    }
                }
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                HorizontalDivider()
                TextButton(onClick = onExport) { Text("Export expenses as CSV") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
    )
}
