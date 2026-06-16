package com.moneytracker.ui.review

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moneytracker.data.MoneyRepository
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReviewViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MoneyRepository(app)

    val unparsed: StateFlow<List<UnparsedNotification>> =
        repo.unparsed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<Category>> =
        repo.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun dismiss(id: Long) {
        viewModelScope.launch { repo.dismissUnparsed(id) }
    }

    /**
     * Turn a reviewed unparsed notification into a real transaction (the manual-categorize /
     * "training data" path), then remove it from the review queue.
     */
    fun convert(
        source: UnparsedNotification,
        amount: Double,
        direction: Direction,
        counterparty: String,
        categoryId: Long?,
    ) {
        viewModelScope.launch {
            repo.addTransaction(
                TransactionEntity(
                    amount = amount,
                    direction = direction,
                    counterparty = counterparty.ifBlank { "Unknown" },
                    categoryId = categoryId,
                    sourceApp = source.sourceApp,
                    accountHint = null,
                    timestamp = source.timestamp,
                    rawNotificationText = source.rawText,
                )
            )
            repo.dismissUnparsed(source.id)
        }
    }
}
