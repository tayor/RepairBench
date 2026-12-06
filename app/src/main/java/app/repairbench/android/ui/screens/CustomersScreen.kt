package app.repairbench.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.repairbench.android.data.local.CustomerEntity
import app.repairbench.android.domain.model.CustomerSummary
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.TicketListItem
import app.repairbench.android.service.CustomerIntentHelper
import app.repairbench.android.ui.components.EmptyStateCard
import app.repairbench.android.ui.components.MonoTicketCode
import app.repairbench.android.ui.components.StatusPill
import app.repairbench.android.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    customers: List<CustomerSummary>,
    allTickets: List<TicketListItem>,
    currencyCode: String,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onOpenTicket: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var viewingSummary by remember { mutableStateOf<CustomerSummary?>(null) }

    val filtered = remember(customers, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) customers
        else customers.filter {
            it.customer.fullName.lowercase().contains(q) ||
                it.customer.phonePrimary.lowercase().contains(q) ||
                (it.customer.email?.lowercase()?.contains(q) == true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "cust_search") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search customers by name or phone…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customer_search_input")
                )
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("add_customer_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add customer")
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty_customers") {
                EmptyStateCard(
                    icon = Icons.Rounded.PeopleOutline,
                    title = if (search.isNotBlank()) "No matching customers" else "No customers yet",
                    description = "Customers are saved automatically during device check-in, or add repeat clients here.",
                    action = if (search.isBlank()) {
                        {
                            Button(onClick = { showAddDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Customer")
                            }
                        }
                    } else null
                )
            }
        } else {
            items(filtered, key = { it.customer.id }) { summary ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { viewingSummary = summary },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(summary.customer.fullName, style = MaterialTheme.typography.titleMedium)
                            if (summary.customer.phonePrimary.isNotBlank()) {
                                Text(
                                    text = summary.customer.phonePrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "${summary.ticketCount} ticket(s)" +
                                        if (summary.activeTicketCount > 0) " (${summary.activeTicketCount} active)" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Spent ${FinancialCalculator.formatMoney(summary.totalSpentMinor, currencyCode)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (summary.totalBalanceDueMinor > 0L) {
                                Text(
                                    text = "Balance Due: ${FinancialCalculator.formatMoney(summary.totalBalanceDueMinor, currencyCode)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        if (summary.customer.phonePrimary.isNotBlank()) {
                            IconButton(onClick = { CustomerIntentHelper.dialPhone(context, summary.customer.phonePrimary) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call customer", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { CustomerIntentHelper.sendSms(context, summary.customer.phonePrimary, "") }) {
                                Icon(Icons.Rounded.Sms, contentDescription = "SMS customer", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Customer Detail & Repair History Bottom Sheet
    viewingSummary?.let { summary ->
        val customerTickets = remember(allTickets, summary.customer.id) {
            allTickets.filter { it.ticket.customerId == summary.customer.id }
        }
        ModalBottomSheet(onDismissRequest = { viewingSummary = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(summary.customer.fullName, style = MaterialTheme.typography.headlineSmall)
                        if (summary.customer.phonePrimary.isNotBlank()) {
                            Text(summary.customer.phonePrimary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        summary.customer.email?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row {
                        IconButton(onClick = {
                            editingCustomer = summary.customer
                            viewingSummary = null
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit customer")
                        }
                        if (customerTickets.isEmpty()) {
                            IconButton(onClick = {
                                onDeleteCustomer(summary.customer)
                                viewingSummary = null
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete customer", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                summary.customer.notes?.takeIf { it.isNotBlank() }?.let { note ->
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(10.dp))
                    }
                }

                HorizontalDivider()
                Text("Repair History (${customerTickets.size})", style = MaterialTheme.typography.titleMedium)

                if (customerTickets.isEmpty()) {
                    Text("No tickets recorded for this customer yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    customerTickets.take(8).forEach { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewingSummary = null
                                    onOpenTicket(item.ticket.id)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        MonoTicketCode(code = item.ticket.ticketNumber)
                                        Text(item.deviceDisplayName, style = MaterialTheme.typography.titleSmall)
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(item.ticket.reportedProblem, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                StatusPill(status = item.status, compact = true)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showAddDialog || editingCustomer != null) {
        CustomerEditDialog(
            initial = editingCustomer,
            onDismiss = {
                showAddDialog = false
                editingCustomer = null
            },
            onSave = { entity ->
                onSaveCustomer(entity)
                showAddDialog = false
                editingCustomer = null
            }
        )
    }
}

@Composable
private fun CustomerEditDialog(
    initial: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.fullName.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phonePrimary.orEmpty()) }
    var phone2 by remember(initial) { mutableStateOf(initial?.phoneSecondary.orEmpty()) }
    var email by remember(initial) { mutableStateOf(initial?.email.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Customer" else "Edit Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Primary Phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone2,
                    onValueChange = { phone2 = it },
                    label = { Text("Secondary Phone (opt.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (opt.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (e.g. VIP, prefers WhatsApp)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val entity = (initial ?: CustomerEntity(fullName = name.trim())).copy(
                        fullName = name.trim(),
                        phonePrimary = phone.trim(),
                        phoneSecondary = phone2.trim().ifBlank { null },
                        email = email.trim().ifBlank { null },
                        notes = notes.trim().ifBlank { null }
                    )
                    onSave(entity)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
