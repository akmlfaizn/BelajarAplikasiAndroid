package akmalfaiz.belajaraplikasiandroid.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import akmalfaiz.belajaraplikasiandroid.data.AppDatabase
import akmalfaiz.belajaraplikasiandroid.data.Transaction
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDatabase.getDatabase(application).transactionDao()

    private val _filterType = MutableStateFlow("All")
    val filterType: StateFlow<String> = _filterType

    // Data Transaksi Utama
    val transactions: StateFlow<List<Transaction>> = combine(
        dao.getAllTransactions(),
        _filterType
    ) { list, type ->
        when (type) {
            "Expense" -> list.filter { it.isExpense }
            "Income" -> list.filter { !it.isExpense }
            else -> list
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Data Total Saldo
    val totalBalance: StateFlow<Double> = dao.getAllTransactions().map { list ->
        list.sumOf { if (it.isExpense) -it.amount else it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Data Statistik untuk Chart (Hanya Pengeluaran)
    val expenseStats: StateFlow<Map<String, Double>> = dao.getAllTransactions().map { list ->
        list.filter { it.isExpense }
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun setFilter(type: String) {
        _filterType.value = type
    }

    // CREATE
    fun addTransaction(title: String, amount: Double, isExpense: Boolean, category: String) {
        viewModelScope.launch {
            val transaction = Transaction(
                title = title,
                amount = amount,
                isExpense = isExpense,
                category = category
            )
            dao.insertTransaction(transaction)
        }
    }

    // UPDATE (Baru)
    fun updateTransaction(id: Int, title: String, amount: Double, isExpense: Boolean, category: String) {
        viewModelScope.launch {
            val transaction = Transaction(
                id = id, // ID lama tetap dipakai agar menimpa data yang benar
                title = title,
                amount = amount,
                isExpense = isExpense,
                category = category
            )
            dao.updateTransaction(transaction)
        }
    }

    // DELETE
    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            dao.deleteTransaction(transaction)
        }
    }
}