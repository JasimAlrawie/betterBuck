package com.danilkinkin.buckwheat.tracker

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.danilkinkin.buckwheat.data.ExtendCurrency
import com.danilkinkin.buckwheat.data.dao.TransactionDao
import com.danilkinkin.buckwheat.data.entities.Transaction
import com.danilkinkin.buckwheat.data.entities.TransactionType
import com.danilkinkin.buckwheat.di.SpendsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Currency
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class TrackerViewModel @Inject constructor(
    private val dao: TransactionDao,
    private val repository: SpendsRepository,
    @ApplicationContext context: Context,
) : ViewModel() {
    private val preferences = context.getSharedPreferences("expense_tracker", Context.MODE_PRIVATE)
    private val defaults = listOf("Food", "Transport", "Shopping", "Bills", "Health", "Entertainment", "Other")
    private val _customCategories = MutableStateFlow(preferences.getStringSet("categories", emptySet())!!.toList().sorted())
    val customCategories = _customCategories.asStateFlow()
    val expenses = dao.getAll(TransactionType.SPENT)
    val currency = repository.getCurrency().asLiveData()

    fun categories(custom: List<String>, expenses: List<Transaction>): List<String> =
        (defaults + custom + expenses.map { it.category }).distinct()

    fun addCategory(name: String): Boolean {
        val clean = name.trim().take(30)
        if (clean.isEmpty() || (defaults + _customCategories.value).any { it.equals(clean, ignoreCase = true) }) return false
        val updated = (_customCategories.value + clean).sorted()
        preferences.edit().putStringSet("categories", updated.toSet()).apply()
        _customCategories.value = updated
        return true
    }

    fun removeCategory(name: String) {
        val updated = _customCategories.value.filterNot { it == name }
        preferences.edit().putStringSet("categories", updated.toSet()).apply()
        _customCategories.value = updated
    }

    fun setCurrency(code: String, done: (Boolean) -> Unit) {
        val normalized = code.trim().uppercase(Locale.ROOT)
        if (runCatching { Currency.getInstance(normalized) }.isFailure) {
            done(false)
            return
        }
        viewModelScope.launch {
            val result = runCatching { repository.changeDisplayCurrency(ExtendCurrency.getInstance(normalized)) }
            done(result.isSuccess)
        }
    }

    fun save(amount: BigDecimal, date: LocalDate, category: String, note: String, id: Int?, done: (Boolean) -> Unit) {
        if (amount <= BigDecimal.ZERO) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val zone = ZoneId.systemDefault()
                    val previousTime = id?.let { dao.getById(it)?.date?.toInstant()?.atZone(zone)?.toLocalTime() }
                    val time = previousTime ?: LocalTime.now()
                    val transaction = Transaction(
                        type = TransactionType.SPENT,
                        value = amount,
                        date = Date.from(date.atTime(time).atZone(zone).toInstant()),
                        comment = note.trim(),
                        category = category,
                    ).apply { if (id != null) uid = id }
                    if (id == null) dao.insert(transaction) else dao.update(transaction)
                }
            }
            done(result.isSuccess)
        }
    }

    fun delete(expense: Transaction, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { dao.deleteById(expense.uid) } }
            done(result.isSuccess)
        }
    }
}
