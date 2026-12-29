package com.oranos.app.ui.finance

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.data.local.TransactionEntity
import com.oranos.app.data.settings.AppSettings
import com.oranos.app.ui.components.EmptyState
import com.oranos.app.ui.components.OranosCard
import com.oranos.app.ui.components.formatDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

fun formatMoney(value: Double): String = String.format(Locale.US, "%,.2f", value)

private val categoryKeys = listOf("food", "transport", "bills", "shopping", "health", "fun", "salary", "other")

fun categoryLabelRes(key: String): Int = when (key) {
    "food" -> R.string.cat_food
    "transport" -> R.string.cat_transport
    "bills" -> R.string.cat_bills
    "shopping" -> R.string.cat_shopping
    "health" -> R.string.cat_health
    "fun" -> R.string.cat_fun
    "salary" -> R.string.cat_salary
    else -> R.string.cat_other
}

class FinanceViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val transactions = c.financeRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings = c.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun save(existing: TransactionEntity?, type: String, amount: Double, category: String, note: String) {
        viewModelScope.launch {
            val tx = existing?.copy(type = type, amount = amount, category = category, note = note)
                ?: TransactionEntity(type = type, amount = amount, category = category, note = note)
            c.financeRepository.save(tx)
        }
    }

    fun delete(tx: TransactionEntity) {
        viewModelScope.launch { c.financeRepository.delete(tx) }
    }

    fun setBudget(amount: Double) {
        viewModelScope.launch { c.settingsRepository.setMonthlyBudget(amount) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    container: AppContainer,
    onBack: () -> Unit,
    vm: FinanceViewModel = viewModel()
) {
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var month by remember { mutableStateOf(YearMonth.now()) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    var showBudget by remember { mutableStateOf(false) }

    val zone = ZoneId.systemDefault()
    val monthStart = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val monthEnd = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val monthTx = transactions.filter { it.date in monthStart until monthEnd }

    val income = monthTx.filter { it.type == "income" }.sumOf { it.amount }
    val expense = monthTx.filter { it.type == "expense" }.sumOf { it.amount }
    val balance = income - expense

    val monthFormat = remember { java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val monthText = remember(month) { monthFormat.format(month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.finance_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editing = null
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = stringResource(R.string.finance_add))
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Month switcher
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                    }
                    Text(
                        text = monthText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }

            // Summary
            item {
                OranosCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.finance_balance),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatMoney(balance),
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FinanceMiniStat(
                                label = stringResource(R.string.finance_income),
                                value = formatMoney(income),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            FinanceMiniStat(
                                label = stringResource(R.string.finance_expense),
                                value = formatMoney(expense),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Budget card
            item {
                OranosCard(modifier = Modifier.fillMaxWidth(), onClick = { showBudget = true }) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.finance_budget),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.monthlyBudget <= 0.0) {
                                Text(
                                    text = stringResource(R.string.finance_budget_set),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (settings.monthlyBudget > 0.0) {
                            val budget = settings.monthlyBudget
                            val fraction = (expense / budget).toFloat().coerceIn(0f, 1f)
                            val left = budget - expense
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (left >= 0) {
                                    stringResource(R.string.finance_budget_used, formatMoney(expense), formatMoney(budget)) +
                                        " · " + stringResource(R.string.finance_budget_left, formatMoney(left))
                                } else {
                                    stringResource(R.string.finance_budget_over, formatMoney(-left))
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Transactions
            if (monthTx.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.Savings, text = stringResource(R.string.finance_empty))
                }
            } else {
                items(monthTx.size) { index ->
                    val tx = monthTx[index]
                    TransactionCard(tx = tx, onClick = {
                        editing = tx
                        showEditor = true
                    })
                }
            }
        }
    }

    if (showEditor) {
        TransactionEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { type, amount, category, note ->
                vm.save(editing, type, amount, category, note)
                showEditor = false
            },
            onDelete = if (editing != null) {
                {
                    editing?.let { vm.delete(it) }
                    showEditor = false
                }
            } else null
        )
    }

    if (showBudget) {
        BudgetDialog(
            initial = settings.monthlyBudget,
            onDismiss = { showBudget = false },
            onSave = { amount ->
                vm.setBudget(amount)
                showBudget = false
            }
        )
    }
}

@Composable
private fun FinanceMiniStat(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TransactionCard(tx: TransactionEntity, onClick: () -> Unit) {
    OranosCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(categoryLabelRes(tx.category)),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (tx.note.isNotBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatDate(tx.date),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = (if (tx.type == "income") "+" else "-") + formatMoney(tx.amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (tx.type == "income") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionEditorDialog(
    initial: TransactionEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Double, String, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    var type by remember { mutableStateOf(initial?.type ?: "expense") }
    var amountText by remember { mutableStateOf(initial?.amount?.let { if (it == 0.0) "" else formatMoney(it).replace(",", "") } ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "food") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val amount = amountText.trim().toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(stringResource(if (initial == null) R.string.finance_add else R.string.finance_edit))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "expense",
                        onClick = { type = "expense" },
                        label = { Text(stringResource(R.string.finance_expense)) }
                    )
                    FilterChip(
                        selected = type == "income",
                        onClick = { type = "income" },
                        label = { Text(stringResource(R.string.finance_income)) }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.finance_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.finance_category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    categoryKeys.forEach { key ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(stringResource(categoryLabelRes(key))) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.finance_note)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (amount != null && amount > 0.0) onSave(type, amount, category, note.trim()) },
                enabled = amount != null && amount > 0.0,
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}

@Composable
private fun BudgetDialog(
    initial: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var text by remember { mutableStateOf(if (initial > 0.0) formatMoney(initial).replace(",", "") else "") }
    val amount = text.trim().toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.finance_budget)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.finance_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (amount != null && amount >= 0.0) onSave(amount) },
                enabled = amount != null && amount >= 0.0,
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
