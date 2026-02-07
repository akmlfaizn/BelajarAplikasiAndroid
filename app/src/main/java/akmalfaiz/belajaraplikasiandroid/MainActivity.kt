package akmalfaiz.belajaraplikasiandroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import akmalfaiz.belajaraplikasiandroid.data.Transaction
import akmalfaiz.belajaraplikasiandroid.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ExpenseTrackerApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseTrackerApp(viewModel: MainViewModel = viewModel()) {
    val transactionList by viewModel.transactions.collectAsState()
    val totalBalance by viewModel.totalBalance.collectAsState()
    // val expenseStats by viewModel.expenseStats.collectAsState() // Kita hitung manual di UI agar sesuai filter bulan
    val currentFilter by viewModel.filterType.collectAsState()

    // State untuk Filter Bulan
    var selectedMonth by remember { mutableStateOf(Calendar.getInstance()) }

    // Filter Transaksi berdasarkan Bulan yang dipilih
    val filteredTransactions = remember(transactionList, selectedMonth) {
        transactionList.filter {
            val txDate = Calendar.getInstance().apply { timeInMillis = it.date }
            txDate.get(Calendar.MONTH) == selectedMonth.get(Calendar.MONTH) &&
                    txDate.get(Calendar.YEAR) == selectedMonth.get(Calendar.YEAR)
        }
    }

    // Hitung Statistik Pie Chart berdasarkan data yang SUDAH difilter bulan
    val monthlyExpenseStats = remember(filteredTransactions) {
        filteredTransactions.filter { it.isExpense }
            .groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
    }

    // State untuk Dialog (Tambah / Edit)
    var showDialog by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<Transaction?>(null) }

    // State untuk Dialog Konfirmasi Hapus
    var showDeleteDialog by remember { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<Transaction?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pengelola Keuangan") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                transactionToEdit = null // Reset ke mode tambah
                showDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Tambah")
            }
        }
    ) { paddingValues ->
        // Ganti LazyColumn utama dengan Column agar Header Diam (Fixed), List Scroll
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // 1. Kartu Saldo (Fixed/Diam) - Menampilkan Total Keseluruhan (Asset)
            BalanceCard(totalBalance)

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Navigasi Bulan (Filter Baru)
            MonthSelector(
                currentMonth = selectedMonth,
                onMonthChange = { newMonth -> selectedMonth = newMonth }
            )

            // 3. Visualisasi Chart (Data Per Bulan)
            if (monthlyExpenseStats.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Statistik Bulan Ini", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SimplePieChart(monthlyExpenseStats)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Filter Kategori (Fixed/Diam)
            FilterSection(currentFilter) { viewModel.setFilter(it) }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Header List (Fixed/Diam)
            Text("Riwayat Transaksi", style = MaterialTheme.typography.titleMedium)

            Spacer(modifier = Modifier.height(8.dp))

            // 6. List Items (Scrollable/Bisa digulir)
            if (filteredTransactions.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("Belum ada transaksi bulan ini", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredTransactions) { transaction ->
                        TransactionItem(
                            transaction = transaction,
                            onEdit = {
                                transactionToEdit = transaction
                                showDialog = true
                            },
                            onDelete = {
                                transactionToDelete = transaction
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }

        // Dialog Input Data (Tambah/Edit)
        if (showDialog) {
            TransactionDialog(
                transactionToEdit = transactionToEdit,
                onDismiss = { showDialog = false },
                onConfirm = { title, amount, isExpense, category ->
                    if (transactionToEdit == null) {
                        viewModel.addTransaction(title, amount, isExpense, category)
                    } else {
                        viewModel.updateTransaction(transactionToEdit!!.id, title, amount, isExpense, category)
                    }
                    showDialog = false
                }
            )
        }

        // Dialog Konfirmasi Hapus
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = {
                    showDeleteDialog = false
                    transactionToDelete = null
                },
                title = { Text("Hapus Item?") },
                text = { Text("Apakah Anda yakin ingin menghapus transaksi ini?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            transactionToDelete?.let { viewModel.deleteTransaction(it) }
                            showDeleteDialog = false
                            transactionToDelete = null
                        }
                    ) {
                        Text("Ya", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            transactionToDelete = null
                        }
                    ) {
                        Text("Batal")
                    }
                }
            )
        }
    }
}

// --- KOMPONEN BARU: NAVIGASI BULAN ---
@Composable
fun MonthSelector(currentMonth: Calendar, onMonthChange: (Calendar) -> Unit) {
    val formatter = SimpleDateFormat("MMMM yyyy", Locale("id", "ID"))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = MaterialTheme.shapes.medium)
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = {
            val newMonth = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            onMonthChange(newMonth)
        }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Bulan Lalu")
        }

        Text(
            text = formatter.format(currentMonth.time),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        IconButton(onClick = {
            val newMonth = (currentMonth.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            onMonthChange(newMonth)
        }) {
            Icon(Icons.Default.ArrowForward, contentDescription = "Bulan Depan")
        }
    }
}

// --- KOMPONEN CHART SEDERHANA ---
@Composable
fun SimplePieChart(data: Map<String, Double>) {
    val total = data.values.sum()
    val colors = listOf(
        Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFF81C784),
        Color(0xFFFFD54F), Color(0xFFBA68C8), Color(0xFF4DB6AC)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(140.dp)) {
                var startAngle = -90f
                data.entries.forEachIndexed { index, entry ->
                    val sweepAngle = (entry.value.toFloat() / total.toFloat()) * 360f
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        style = Stroke(width = 40f)
                    )
                    startAngle += sweepAngle
                }
            }
            Text(
                text = "Total\n${(total / 1000).toInt()}k",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Spacer(modifier = Modifier.width(24.dp))

        Column {
            data.entries.forEachIndexed { index, entry ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(colors[index % colors.size], CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${entry.key}: Rp ${(entry.value / 1000).toInt()}k",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

// --- KOMPONEN LAINNYA ---

@Composable
fun BalanceCard(balance: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text("Total Saldo (Dompet)", color = Color.White.copy(alpha = 0.8f))
            Text(
                text = "Rp ${"%,.0f".format(balance)}",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
fun FilterSection(currentFilter: String, onFilterSelected: (String) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        listOf("All", "Income", "Expense").forEach { filter ->
            FilterChip(
                selected = currentFilter == filter,
                onClick = { onFilterSelected(filter) },
                label = { Text(if(filter == "All") "Semua" else if(filter == "Income") "Pemasukan" else "Pengeluaran") }
            )
        }
    }
}

@Composable
fun TransactionItem(transaction: Transaction, onEdit: () -> Unit, onDelete: () -> Unit) {
    val dateFormatter = SimpleDateFormat("dd MMM", Locale.getDefault())

    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.clickable { onEdit() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(transaction.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "${transaction.category} • ${dateFormatter.format(Date(transaction.date))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (transaction.isExpense) "- " else "+ ") + "Rp ${"%,.0f".format(transaction.amount)}",
                    color = if (transaction.isExpense) Color.Red else Color(0xFF00C853),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color.Gray)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDialog(
    transactionToEdit: Transaction? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Boolean, String) -> Unit
) {
    var title by remember { mutableStateOf(transactionToEdit?.title ?: "") }
    var amount by remember { mutableStateOf(transactionToEdit?.amount?.toString() ?: "") }
    var category by remember { mutableStateOf(transactionToEdit?.category ?: "Makan") }
    var isExpense by remember { mutableStateOf(transactionToEdit?.isExpense ?: true) }

    val categories = if (isExpense) listOf("Makan", "Transport", "Belanja", "Tagihan", "Lainnya") else listOf("Gaji", "Hadiah", "Investasi", "Lainnya")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (transactionToEdit == null) "Transaksi Baru" else "Edit Transaksi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Keterangan") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tipe: ", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    FilterChip(selected = isExpense, onClick = { isExpense = true }, label = { Text("Keluar") })
                    Spacer(modifier = Modifier.width(8.dp))
                    FilterChip(selected = !isExpense, onClick = { isExpense = false }, label = { Text("Masuk") })
                }

                Text("Kategori:", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.take(3).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amountVal = amount.toDoubleOrNull()
                if (title.isNotEmpty() && amountVal != null) {
                    onConfirm(title, amountVal, isExpense, category)
                }
            }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}