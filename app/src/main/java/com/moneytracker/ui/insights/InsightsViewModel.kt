package com.moneytracker.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moneytracker.data.MoneyRepository
import com.moneytracker.data.PreferencesRepository
import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.theme.FlowPrimary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InsightsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MoneyRepository(app)
    private val prefs = PreferencesRepository(app)

    val transactions: StateFlow<List<TransactionEntity>> =
        repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Overall monthly spend target (0.0 = not set). */
    val monthlyBudget: StateFlow<Double> =
        prefs.monthlyBudget.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0.0)

    fun setMonthlyBudget(amount: Double) = viewModelScope.launch { prefs.setMonthlyBudget(amount) }

    val categories: StateFlow<List<Category>> =
        repo.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val budgets: StateFlow<List<Budget>> =
        repo.budgets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addCustomBudget(name: String, monthlyLimit: Double) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || monthlyLimit <= 0.0) return
        viewModelScope.launch {
            val categoryId = repo.addCategory(
                Category(
                    name = cleanName,
                    icon = iconFor(cleanName),
                    color = FlowPrimary.value.toLong(),
                )
            )
            repo.setBudget(categoryId, monthlyLimit)
        }
    }

    private fun iconFor(name: String): String = when {
        name.contains("grocery", true) -> "G"
        name.contains("light", true) || name.contains("bill", true) -> "L"
        name.contains("petrol", true) || name.contains("fuel", true) -> "P"
        name.contains("pet", true) -> "P"
        name.contains("internet", true) || name.contains("wifi", true) -> "I"
        else -> cleanInitial(name)
    }

    private fun cleanInitial(name: String): String = name.firstOrNull()?.uppercase() ?: "B"
}
