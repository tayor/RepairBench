package app.repairbench.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.repairbench.android.data.local.PaymentEntity
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.domain.model.TicketListItem
import app.repairbench.android.ui.components.BenchDateFormatter
import app.repairbench.android.ui.components.EmptyStateCard
import app.repairbench.android.ui.components.SectionHeader
import app.repairbench.android.ui.theme.MonoFontFamily
import java.util.Calendar

enum class LedgerRange(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    THIS_YEAR("This Year"),
    ALL_TIME("All Time")
}

@Composable
fun LedgerReportsScreen(
    allTickets: List<TicketListItem>,
    allPayments: List<PaymentEntity>,
    currencyCode: String,
    onExportTicketsCsv: (android.net.Uri, Long?, Long?) -> Unit,
    onExportPaymentsCsv: (android.net.Uri, Long?, Long?) -> Unit,
    onExportCustomersCsv: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedRange by remember { mutableStateOf(LedgerRange.THIS_MONTH) }

    val (fromMillis, toMillis) = remember(selectedRange) {
        computeDateRange(selectedRange)
    }

    val ticketById = remember(allTickets) { allTickets.associateBy { it.ticket.id } }

    val filteredTickets = remember(allTickets, fromMillis, toMillis) {
        allTickets.filter {
            (fromMillis == null || it.ticket.createdAt >= fromMillis) &&
                (toMillis == null || it.ticket.createdAt <= toMillis)
        }
    }

    val filteredPayments = remember(allPayments, fromMillis, toMillis) {
        allPayments.filter {
            (fromMillis == null || it.paidAt >= fromMillis) &&
                (toMillis == null || it.paidAt <= toMillis)
        }
    }

    val netCollectedMinor = remember(filteredPayments) {
        filteredPayments.sumOf { p ->
            if (PaymentType.fromString(p.paymentType) == PaymentType.REFUND) -p.amountMinor else p.amountMinor
        }
    }

    val totalUnpaidBalanceMinor = remember(allTickets) {
        allTickets.filter { !it.status.isTerminal || it.financials.balanceDueMinor > 0L }
            .sumOf { it.financials.balanceDueMinor.coerceAtLeast(0L) }
    }

    val byMethod = remember(filteredPayments) {
        PaymentMethod.entries.associateWith { method ->
            filteredPayments.filter { PaymentMethod.fromString(it.method) == method }
                .sumOf { p ->
                    if (PaymentType.fromString(p.paymentType) == PaymentType.REFUND) -p.amountMinor else p.amountMinor
                }
        }.filterValues { it != 0L }
    }

    val ticketsCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportTicketsCsv(uri, fromMillis, toMillis) }

    val paymentsCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportPaymentsCsv(uri, fromMillis, toMillis) }

    val customersCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCustomersCsv(uri) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "range_chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LedgerRange.entries) { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.label) }
                    )
                }
            }
        }

        // KPI Summary Grid
        item(key = "kpi_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LedgerKpiCard(
                    label = "Collected (${selectedRange.label})",
                    value = FinancialCalculator.formatMoney(netCollectedMinor, currencyCode),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                LedgerKpiCard(
                    label = "Unpaid Balance (All)",
                    value = FinancialCalculator.formatMoney(totalUnpaidBalanceMinor, currencyCode),
                    accentColor = if (totalUnpaidBalanceMinor > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "counts_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LedgerKpiCard(
                    label = "Jobs in Period",
                    value = filteredTickets.size.toString(),
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                LedgerKpiCard(
                    label = "Payments Logged",
                    value = filteredPayments.size.toString(),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Breakdown by Payment Method
        if (byMethod.isNotEmpty()) {
            item(key = "by_method") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(title = "By Payment Method", subtitle = selectedRange.label)
                        byMethod.entries.forEach { (method, total) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(method.label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = FinancialCalculator.formatMoney(total, currencyCode),
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // CSV Exports for Bookkeeping
        item(key = "csv_exports") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Spreadsheet Exports (CSV)",
                        subtitle = "Open, human-readable bookkeeping files via Android Storage Access Framework"
                    )
                    OutlinedButton(
                        onClick = { ticketsCsvLauncher.launch("RepairBench_Tickets_${selectedRange.name.lowercase()}.csv") },
                        modifier = Modifier.fillMaxWidth().testTag("export_tickets_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Tickets Ledger CSV (${selectedRange.label})")
                    }
                    OutlinedButton(
                        onClick = { paymentsCsvLauncher.launch("RepairBench_Payments_${selectedRange.name.lowercase()}.csv") },
                        modifier = Modifier.fillMaxWidth().testTag("export_payments_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Payments Ledger CSV (${selectedRange.label})")
                    }
                    OutlinedButton(
                        onClick = { customersCsvLauncher.launch("RepairBench_Customers.csv") },
                        modifier = Modifier.fillMaxWidth().testTag("export_customers_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Customers Directory CSV")
                    }
                }
            }
        }

        // Payment Transactions Feed
        item(key = "ledger_header") {
            SectionHeader(title = "Payment Ledger", subtitle = "${filteredPayments.size} transaction(s)")
        }

        if (filteredPayments.isEmpty()) {
            item(key = "empty_ledger") {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "No payments in ${selectedRange.label}",
                    description = "Record deposits and payments on any repair ticket to populate your bookkeeping ledger."
                )
            }
        } else {
            items(filteredPayments, key = { it.id }) { p ->
                val ticketItem = ticketById[p.ticketId]
                val pType = PaymentType.fromString(p.paymentType)
                val pMethod = PaymentMethod.fromString(p.method)
                val sign = if (pType == PaymentType.REFUND) "-" else "+"

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ticketItem?.ticket?.ticketNumber ?: "Ticket"} • ${ticketItem?.customer?.fullName ?: "Customer"}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${pType.label} (${pMethod.label}) • ${BenchDateFormatter.formatCompactDateTime(p.paidAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            p.referenceNote?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = "$sign${FinancialCalculator.formatMoney(p.amountMinor, currencyCode)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (pType == PaymentType.REFUND) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerKpiCard(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

private fun computeDateRange(range: LedgerRange): Pair<Long?, Long?> {
    if (range == LedgerRange.ALL_TIME) return null to null
    val cal = Calendar.getInstance()
    return when (range) {
        LedgerRange.THIS_MONTH -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis to null
        }
        LedgerRange.LAST_MONTH -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
            val end = cal.timeInMillis - 1L
            cal.add(Calendar.MONTH, -1)
            cal.timeInMillis to end
        }
        LedgerRange.THIS_YEAR -> {
            cal.set(Calendar.MONTH, Calendar.JANUARY)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis to null
        }
        LedgerRange.ALL_TIME -> null to null
    }
}
