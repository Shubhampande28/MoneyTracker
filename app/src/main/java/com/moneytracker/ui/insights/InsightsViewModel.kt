package com.moneytracker.ui.insights

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moneytracker.data.MoneyRepository
import com.moneytracker.data.entity.Direction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

data class MerchantSpend(val name: String, val amount: Double)

/** One category's spend this month and last month, for the month-over-month breakdown. */
data class CategorySlice(
    val label: String,
    val icon: String,
    val thisMonth: Double,
    val lastMonth: Double,
)

data class InsightsUiState(
    val thisWeekSpend: Double = 0.0,
    val lastWeekSpend: Double = 0.0,
    val topMerchants: List<MerchantSpend> = emptyList(),
    val categories: List<CategorySlice> = emptyList(),
    val loading: Boolean = true,
) {
    val weekDelta: Double get() = thisWeekSpend - lastWeekSpend
    val thisMonthTotal: Double get() = categories.sumOf { it.thisMonth }
}

class InsightsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MoneyRepository(app)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<InsightsUiState> =
        // Recompute whenever the transaction set changes.
        repo.transactions
            .mapLatest { compute() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    private suspend fun compute(): InsightsUiState {
        val (wkStart, wkEnd) = MoneyRepository.weekRange()
        val (lwStart, lwEnd) = MoneyRepository.lastWeekRange()
        val (mStart, mEnd) = MoneyRepository.monthRange()
        val (lmStart, lmEnd) = MoneyRepository.lastMonthRange()

        val thisWeek = repo.totalSpentBetween(wkStart, wkEnd)
        val lastWeek = repo.totalSpentBetween(lwStart, lwEnd)

        val topMerchants = repo.topCounterparties(Direction.DEBIT, mStart, mEnd, 5)
            .map { MerchantSpend(it.counterparty.ifBlank { "Unknown" }, it.total) }

        val categoriesById = repo.categoryList().associateBy { it.id }
        val thisMonthByCat = repo.spendByCategoryBetween(mStart, mEnd).associate { it.categoryId to it.total }
        val lastMonthByCat = repo.spendByCategoryBetween(lmStart, lmEnd).associate { it.categoryId to it.total }

        val allCatIds = (thisMonthByCat.keys + lastMonthByCat.keys)
        val slices = allCatIds.map { id ->
            val cat = id?.let { categoriesById[it] }
            CategorySlice(
                label = cat?.name ?: "Uncategorized",
                icon = cat?.icon ?: "❓",
                thisMonth = thisMonthByCat[id] ?: 0.0,
                lastMonth = lastMonthByCat[id] ?: 0.0,
            )
        }.sortedByDescending { it.thisMonth }

        return InsightsUiState(
            thisWeekSpend = thisWeek,
            lastWeekSpend = lastWeek,
            topMerchants = topMerchants,
            categories = slices,
            loading = false,
        )
    }
}
