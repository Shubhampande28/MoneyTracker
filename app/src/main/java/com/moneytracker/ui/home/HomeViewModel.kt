package com.moneytracker.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moneytracker.data.MoneyRepository
import com.moneytracker.data.PreferencesRepository
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MoneyRepository(app)
    private val prefs = PreferencesRepository(app)

    val transactions: StateFlow<List<TransactionEntity>> =
        repo.transactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<Category>> =
        repo.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Null while loading; "" means not set yet (prompt the user). */
    val userName: StateFlow<String?> =
        prefs.userName.map { it as String? }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setName(name: String) {
        viewModelScope.launch { prefs.setUserName(name) }
    }

    /** Assign a category and remember the merchant→category rule for future auto-tagging. */
    fun categorize(txn: TransactionEntity, categoryId: Long?) {
        viewModelScope.launch { repo.categorizeAndRemember(txn, categoryId) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repo.deleteTransaction(id) }
    }

    fun rename(id: Long, name: String) {
        viewModelScope.launch { repo.renameCounterparty(id, name) }
    }

    /** Edit amount / direction / date / note of an existing transaction. */
    fun editTransaction(id: Long, amount: Double, direction: Direction, timestamp: Long, note: String?) {
        viewModelScope.launch { repo.updateTransactionDetails(id, amount, direction, timestamp, note) }
    }

    fun addManual(amount: Double, direction: Direction, merchant: String, categoryId: Long?) {
        viewModelScope.launch {
            repo.addManualTransaction(amount, direction, merchant, categoryId, System.currentTimeMillis())
        }
    }
}
