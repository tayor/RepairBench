package app.repairbench.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.TicketListItem
import app.repairbench.android.domain.model.TicketPriority
import app.repairbench.android.domain.model.TicketSortOrder
import app.repairbench.android.domain.model.TicketStatus
import app.repairbench.android.ui.WorkbenchFilterState
import app.repairbench.android.ui.components.BenchDateFormatter
import app.repairbench.android.ui.components.EmptyStateCard
import app.repairbench.android.ui.components.MonoTicketCode
import app.repairbench.android.ui.components.StatusPill
import app.repairbench.android.ui.components.UrgencyBadge
import app.repairbench.android.ui.components.categoryIcon
import app.repairbench.android.ui.components.statusIcon
import app.repairbench.android.ui.theme.LocalIsDarkTheme
import app.repairbench.android.ui.theme.MonoFontFamily
import app.repairbench.android.ui.theme.WorkbenchSemanticColors

@Composable
fun WorkbenchScreen(
    allTickets: List<TicketListItem>,
    filteredTickets: List<TicketListItem>,
    filterState: WorkbenchFilterState,
    currencyCode: String,
    showBackupBanner: Boolean,
    selectedTicketId: String?,
    onSearchChange: (String) -> Unit,
    onSelectStatus: (TicketStatus?) -> Unit,
    onToggleArchived: (Boolean) -> Unit,
    onToggleOverdue: () -> Unit,
    onToggleUnpaid: () -> Unit,
    onSortChange: (TicketSortOrder) -> Unit,
    onOpenTicket: (String) -> Unit,
    onNewTicket: () -> Unit,
    onBackupNow: () -> Unit,
    onDismissBackupBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val now = remember(allTickets) { System.currentTimeMillis() }
    val statusCounts = remember(allTickets) {
        allTickets.groupingBy { it.status }.eachCount()
    }
    val activeStatuses = remember {
        listOf(
            TicketStatus.RECEIVED,
            TicketStatus.DIAGNOSING,
            TicketStatus.WAITING_FOR_PARTS,
            TicketStatus.REPAIRING,
            TicketStatus.READY
        )
    }
    val archiveStatuses = remember {
        listOf(
            TicketStatus.DELIVERED,
            TicketStatus.UNREPAIRABLE,
            TicketStatus.CANCELLED
        )
    }

    var showSortMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Backup Reminder Banner
        if (showBackupBanner) {
            item(key = "backup_banner") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = "Backup reminder",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Local-only backup reminder",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Export a portable .repairbench.zip archive to keep shop records safe.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(onClick = onBackupNow) {
                            Text("Backup")
                        }
                        IconButton(onClick = onDismissBackupBanner) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss backup banner",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Modern Bench Status KPI Strip
        item(key = "bench_kpi_strip") {
            val activeBenchCount = activeStatuses.sumOf { statusCounts[it] ?: 0 }
            val readyCount = statusCounts[TicketStatus.READY] ?: 0
            val overdueCount = allTickets.count { it.isOverdue(now) }
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.05f)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ACTIVE BENCH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "$activeBenchCount open • $readyCount ready",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = if (overdueCount > 0) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (overdueCount > 0) "$overdueCount Overdue" else "On Schedule",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (overdueCount > 0) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Global Offline Search + Sort Row
        item(key = "search_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workbench_search_input"),
                    placeholder = {
                        Text(
                            text = "Ticket #, customer, phone, model, IMEI…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search tickets")
                    },
                    trailingIcon = {
                        if (filterState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )

                Box {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("sort_tickets_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort tickets")
                        }
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        TicketSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = order.label,
                                        fontWeight = if (order == filterState.sortOrder) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSortChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Interactive Status Overview Strip
        item(key = "status_overview") {
            val statusesToShow = if (filterState.showArchived) archiveStatuses else activeStatuses
            val isDark = LocalIsDarkTheme.current
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all_in_mode") {
                    val totalInMode = statusesToShow.sumOf { statusCounts[it] ?: 0 }
                    val selected = filterState.selectedStatus == null
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStatus(null) }
                            .testTag("status_card_all"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = totalInMode.toString(),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (filterState.showArchived) "All Archive" else "All Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(statusesToShow, key = { it.name }) { status ->
                    val count = statusCounts[status] ?: 0
                    val selected = filterState.selectedStatus == status
                    val sem = WorkbenchSemanticColors.forStatus(status, isDark)
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStatus(if (selected) null else status) }
                            .testTag("status_card_${status.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) sem.container else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) sem.accent else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = statusIcon(status),
                                    contentDescription = status.label,
                                    tint = sem.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = count.toString(),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) sem.content else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = status.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) sem.content else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Filter Chips Row
        item(key = "quick_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = !filterState.showArchived,
                        onClick = { onToggleArchived(false) },
                        label = { Text("Active Queue") },
                        leadingIcon = {
                            Icon(Icons.Rounded.WorkOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("filter_active_queue")
                    )
                }
                item {
                    FilterChip(
                        selected = filterState.showArchived,
                        onClick = { onToggleArchived(true) },
                        label = { Text("Archive") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("filter_archive_queue")
                    )
                }
                item {
                    val overdueCount = allTickets.count { it.isOverdue(now) }
                    FilterChip(
                        selected = filterState.onlyOverdue,
                        onClick = onToggleOverdue,
                        label = { Text(if (overdueCount > 0) "Overdue ($overdueCount)" else "Overdue") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.testTag("filter_overdue")
                    )
                }
                item {
                    FilterChip(
                        selected = filterState.onlyUnpaid,
                        onClick = onToggleUnpaid,
                        label = { Text("Unpaid Balance") },
                        modifier = Modifier.testTag("filter_unpaid")
                    )
                }
            }
        }

        // Ticket Cards List or Empty State
        if (filteredTickets.isEmpty()) {
            item(key = "empty_workbench") {
                val hasActiveFilter = filterState.searchQuery.isNotBlank() ||
                    filterState.selectedStatus != null ||
                    filterState.onlyOverdue ||
                    filterState.onlyUnpaid ||
                    filterState.showArchived
                EmptyStateCard(
                    icon = Icons.Rounded.Inventory2,
                    title = if (hasActiveFilter) "No matching tickets" else "Workbench is clear",
                    description = if (hasActiveFilter) {
                        "Try clearing your search or status filters to see other jobs."
                    } else {
                        "Tap New Ticket to check in a device with condition checklist, before/after photos, and instant QR receipt."
                    },
                    action = if (!hasActiveFilter) {
                        {
                            Button(
                                onClick = onNewTicket,
                                modifier = Modifier.testTag("empty_new_ticket_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Check In First Device")
                            }
                        }
                    } else null
                )
            }
        } else {
            items(filteredTickets, key = { it.ticket.id }) { item ->
                TicketQueueCard(
                    item = item,
                    currencyCode = currencyCode,
                    isSelected = item.ticket.id == selectedTicketId,
                    nowMillis = now,
                    onClick = { onOpenTicket(item.ticket.id) }
                )
            }
        }
    }
}

@Composable
private fun TicketQueueCard(
    item: TicketListItem,
    currencyCode: String,
    isSelected: Boolean,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val sem = WorkbenchSemanticColors.forStatus(item.status, isDark)
    val overdue = item.isOverdue(nowMillis)
    val dueToday = item.isDueToday(nowMillis)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("ticket_card_${item.ticket.ticketNumber}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Left semantic color bar for fast visual scanning
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(116.dp)
                    .background(sem.accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonoTicketCode(code = item.ticket.ticketNumber)
                        if (item.priority != TicketPriority.NORMAL) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.PriorityHigh,
                                        contentDescription = item.priority.label,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = item.priority.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    StatusPill(status = item.status, compact = true)
                }

                // Device + Customer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = categoryIcon(item.category),
                        contentDescription = item.category.label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = item.deviceDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = buildString {
                        append(item.customer?.fullName ?: "Walk-in Customer")
                        val phone = item.customer?.phonePrimary
                        if (!phone.isNullOrBlank()) append("  •  $phone")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = item.ticket.reportedProblem,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Footer: Urgency badges, promised date, photo count, balance due
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (overdue) {
                            UrgencyBadge(label = "OVERDUE", isOverdue = true)
                        } else if (dueToday) {
                            UrgencyBadge(label = "DUE TODAY", isOverdue = false)
                        } else if (item.ticket.promisedAt != null && !item.status.isTerminal) {
                            Text(
                                text = "Due ${BenchDateFormatter.formatCompactDateTime(item.ticket.promisedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (item.photoCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PhotoCamera,
                                    contentDescription = "Photo count",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${item.photoCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Balance or Total
                    val fin = item.financials
                    if (item.hasUnpaidBalanceOnReady) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = "Due ${FinancialCalculator.formatMoney(fin.balanceDueMinor, currencyCode)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    } else if (fin.grandTotalMinor > 0L) {
                        Text(
                            text = if (fin.balanceDueMinor <= 0L) {
                                "PAID ${FinancialCalculator.formatMoney(fin.grandTotalMinor, currencyCode)}"
                            } else {
                                "Bal ${FinancialCalculator.formatMoney(fin.balanceDueMinor, currencyCode)}"
                            },
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (fin.balanceDueMinor <= 0L) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
