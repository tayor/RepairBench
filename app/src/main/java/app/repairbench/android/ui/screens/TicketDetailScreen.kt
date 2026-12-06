package app.repairbench.android.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.repairbench.android.data.local.CatalogItemEntity
import app.repairbench.android.data.local.MessageTemplateEntity
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.PdfDocumentType
import app.repairbench.android.domain.model.PdfPageFormat
import app.repairbench.android.domain.model.PhotoStage
import app.repairbench.android.domain.model.TicketDetailBundle
import app.repairbench.android.domain.model.TicketStatus
import app.repairbench.android.service.CustomerIntentHelper
import app.repairbench.android.service.QrCodeService
import app.repairbench.android.ui.MainViewModel
import app.repairbench.android.ui.components.MonoTicketCode
import app.repairbench.android.ui.components.PaymentStatusPill
import app.repairbench.android.ui.components.SignaturePadDialog
import app.repairbench.android.ui.components.StatusPill
import app.repairbench.android.ui.components.statusIcon
import app.repairbench.android.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailScreen(
    ticketId: String,
    viewModel: MainViewModel,
    shopProfile: ShopProfileEntity,
    catalogItems: List<CatalogItemEntity>,
    templates: List<MessageTemplateEntity>,
    highResPhotos: Boolean,
    initialAutoAction: String? = null,
    onConsumeAutoAction: () -> Unit = {},
    showBackButton: Boolean = true,
    onOpenCameraForStage: (PhotoStage) -> Unit,
    onNavigateBack: () -> Unit
) {
    val bundle by remember(ticketId) { viewModel.observeTicketDetail(ticketId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember(ticketId) { mutableIntStateOf(0) }
    var showStatusSheet by remember { mutableStateOf(false) }
    var showUnpaidDeliveryWarning by remember { mutableStateOf(false) }
    var pendingStatusNote by remember { mutableStateOf("") }
    var showQrDialog by remember { mutableStateOf(false) }
    var showMessageSheet by remember { mutableStateOf(false) }
    var showPdfSheet by remember { mutableStateOf(false) }
    var initialPdfType by remember { mutableStateOf(PdfDocumentType.INTAKE_RECEIPT) }
    var showPickupSignatureDialog by remember { mutableStateOf(false) }
    var showIntakeSignatureDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    LaunchedEffect(initialAutoAction, bundle?.ticket?.id) {
        if (bundle != null && initialAutoAction != null) {
            when (initialAutoAction) {
                "pdf_intake" -> {
                    initialPdfType = PdfDocumentType.INTAKE_RECEIPT
                    showPdfSheet = true
                }
                "pdf_label" -> {
                    initialPdfType = PdfDocumentType.BAG_LABEL
                    showPdfSheet = true
                }
                "message" -> showMessageSheet = true
            }
            onConsumeAutoAction()
        }
    }

    if (showBackButton) {
        BackHandler(onBack = onNavigateBack)
    }

    val currentBundle = bundle
    if (currentBundle == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currency = shopProfile.currencyCode

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonoTicketCode(code = currentBundle.ticket.ticketNumber)
                        Text(
                            text = currentBundle.deviceDisplayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("detail_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showQrDialog = true }, modifier = Modifier.testTag("detail_qr_button")) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = "Show Ticket QR Code")
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More ticket actions")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Capture Pickup Signature") },
                                onClick = {
                                    showMoreMenu = false
                                    showPickupSignatureDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Ticket", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Persistent Sticky Header: Status Chip, Balance Pill, Quick Action Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusPill(
                            status = currentBundle.status,
                            onClick = { showStatusSheet = true },
                            modifier = Modifier.testTag("detail_status_pill")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaymentStatusPill(status = currentBundle.financials.paymentStatus)
                            Text(
                                text = FinancialCalculator.formatMoney(currentBundle.financials.balanceDueMinor, currency),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (currentBundle.financials.balanceDueMinor > 0L) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickActionButton(
                            icon = Icons.Rounded.Call,
                            label = "Call",
                            enabled = currentBundle.customer.phonePrimary.isNotBlank(),
                            onClick = { CustomerIntentHelper.dialPhone(context, currentBundle.customer.phonePrimary) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionButton(
                            icon = Icons.AutoMirrored.Rounded.Message,
                            label = "Notify",
                            onClick = { showMessageSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionButton(
                            icon = Icons.Rounded.PictureAsPdf,
                            label = "PDF",
                            onClick = {
                                initialPdfType = if (currentBundle.status == TicketStatus.READY || currentBundle.status == TicketStatus.DELIVERED) {
                                    PdfDocumentType.FINAL_INVOICE
                                } else {
                                    PdfDocumentType.INTAKE_RECEIPT
                                }
                                showPdfSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionButton(
                            icon = Icons.Rounded.QrCode2,
                            label = "Tag",
                            onClick = {
                                initialPdfType = PdfDocumentType.BAG_LABEL
                                showPdfSheet = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4-Tab Bar (Overview, Photos, Financials, Timeline)
            val tabTitles = listOf(
                "Overview",
                "Photos (${currentBundle.photos.size})",
                "Financials",
                "Timeline"
            )
            TabRow(selectedTabIndex = selectedTab) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("detail_tab_$index")
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> TicketOverviewTab(
                        bundle = currentBundle,
                        mediaStorage = viewModel.container.mediaStorage,
                        onSaveOverview = { brand, model, color, imei, prob, summary, condNotes, checklist, accs, pType, pVal, promised ->
                            viewModel.updateTicketOverview(
                                ticketId, brand, model, color, imei, prob, summary, condNotes, checklist, accs, pType, pVal, promised
                            )
                        },
                        onPurgePasscode = { viewModel.purgePasscode(ticketId) },
                        onCaptureIntakeSignature = { showIntakeSignatureDialog = true },
                        onCapturePickupSignature = { showPickupSignatureDialog = true }
                    )
                    1 -> TicketPhotosTab(
                        bundle = currentBundle,
                        mediaStorage = viewModel.container.mediaStorage,
                        highResPhotos = highResPhotos,
                        onOpenCameraForStage = onOpenCameraForStage,
                        onPhotosImported = { stage, paths -> viewModel.addPhotosToTicket(ticketId, stage, paths) },
                        onUpdateCaption = { photo, cap -> viewModel.updatePhotoCaption(photo, cap) },
                        onDeletePhoto = { photo -> viewModel.deletePhoto(photo) }
                    )
                    2 -> TicketFinancialsTab(
                        bundle = currentBundle,
                        shopProfile = shopProfile,
                        catalogItems = catalogItems,
                        onAddLineItem = { type, name, sku, qty, cost, price ->
                            viewModel.addLineItem(ticketId, type, name, sku, qty, cost, price)
                        },
                        onDeleteLineItem = { id -> viewModel.deleteLineItem(ticketId, id) },
                        onUpdateFinancialSettings = { est, disc, taxOn, taxBps ->
                            viewModel.updateTicketFinancialSettings(ticketId, est, disc, taxOn, taxBps)
                        },
                        onRecordPayment = { type, method, amt, ref ->
                            viewModel.recordPayment(ticketId, type, method, amt, ref)
                        },
                        onDeletePayment = { id -> viewModel.deletePayment(ticketId, id) }
                    )
                    3 -> TicketTimelineTab(
                        bundle = currentBundle,
                        onAddNote = { note -> viewModel.addInternalNote(ticketId, note) }
                    )
                }
            }
        }
    }

    // Status Transition Sheet
    if (showStatusSheet) {
        ModalBottomSheet(onDismissRequest = { showStatusSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Update Repair Status", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = pendingStatusNote,
                    onValueChange = { pendingStatusNote = it },
                    label = { Text("Optional status note (e.g., awaiting OLED part)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(4.dp))
                TicketStatus.entries.forEach { st ->
                    val isCurrent = st == currentBundle.status
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (st == TicketStatus.DELIVERED && currentBundle.financials.balanceDueMinor > 0L) {
                                    showStatusSheet = false
                                    showUnpaidDeliveryWarning = true
                                } else {
                                    viewModel.updateTicketStatus(ticketId, st, pendingStatusNote.ifBlank { null })
                                    pendingStatusNote = ""
                                    showStatusSheet = false
                                }
                            }
                            .testTag("select_status_${st.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(statusIcon(st), contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(
                                text = st.label,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCurrent) {
                                Text("Current", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Edge Case Guard: Delivering a ticket with unpaid balance
    if (showUnpaidDeliveryWarning) {
        val bal = FinancialCalculator.formatMoney(currentBundle.financials.balanceDueMinor, currency)
        AlertDialog(
            onDismissRequest = { showUnpaidDeliveryWarning = false },
            title = { Text("Unpaid Balance Warning") },
            text = {
                Text("A balance of $bal is still unpaid on ${currentBundle.ticket.ticketNumber}. Would you like to record payment first, or mark Delivered with balance due?")
            },
            confirmButton = {
                Button(onClick = {
                    showUnpaidDeliveryWarning = false
                    selectedTab = 2 // Jump to Financials tab
                }) {
                    Text("Record Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showUnpaidDeliveryWarning = false
                    viewModel.updateTicketStatus(ticketId, TicketStatus.DELIVERED, pendingStatusNote.ifBlank { "Delivered with unpaid balance ($bal)" })
                    pendingStatusNote = ""
                }) {
                    Text("Mark Delivered Anyway")
                }
            }
        )
    }

    // Ticket QR Dialog
    if (showQrDialog) {
        TicketQrDialog(
            bundle = currentBundle,
            onDismiss = { showQrDialog = false },
            onPrintTag = {
                showQrDialog = false
                initialPdfType = PdfDocumentType.BAG_LABEL
                showPdfSheet = true
            }
        )
    }

    // Customer Communication Sheet (Offline-safe Intents)
    if (showMessageSheet) {
        CustomerNotifySheet(
            bundle = currentBundle,
            profile = shopProfile,
            templates = templates,
            onDismiss = { showMessageSheet = false }
        )
    }

    // PDF Generator / Preview / Print / Share / Save Sheet
    if (showPdfSheet) {
        PdfActionSheet(
            bundle = currentBundle,
            initialType = initialPdfType,
            viewModel = viewModel,
            onDismiss = { showPdfSheet = false }
        )
    }

    // Signatures
    if (showIntakeSignatureDialog) {
        SignaturePadDialog(
            title = "Customer Intake Signature",
            subtitle = "Acceptance of arrival condition & intake disclaimer",
            onDismiss = { showIntakeSignatureDialog = false },
            onSignatureCaptured = { bmp ->
                showIntakeSignatureDialog = false
                scope.launch {
                    val rel = viewModel.container.mediaStorage.saveSignatureBitmap(bmp)
                    bmp.recycle()
                    if (rel != null) viewModel.saveTicketSignature(ticketId, isPickup = false, relativePath = rel)
                }
            }
        )
    }

    if (showPickupSignatureDialog) {
        SignaturePadDialog(
            title = "Customer Pickup Signature",
            subtitle = "Confirms device receipt and repair satisfaction",
            onDismiss = { showPickupSignatureDialog = false },
            onSignatureCaptured = { bmp ->
                showPickupSignatureDialog = false
                scope.launch {
                    val rel = viewModel.container.mediaStorage.saveSignatureBitmap(bmp)
                    bmp.recycle()
                    if (rel != null) viewModel.saveTicketSignature(ticketId, isPickup = true, relativePath = rel)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${currentBundle.ticket.ticketNumber}?") },
            text = { Text("This permanently removes the ticket, line items, payments, photos, and timeline from this device.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteTicket(ticketId, onDeleted = onNavigateBack)
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.75f else 0.35f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TicketQrDialog(
    bundle: TicketDetailBundle,
    onDismiss: () -> Unit,
    onPrintTag: () -> Unit
) {
    val payload = remember(bundle.ticket.id, bundle.ticket.ticketNumber) {
        QrCodeService.buildTicketPayload(bundle.ticket.ticketNumber, bundle.ticket.id)
    }
    val qrBitmap = remember(payload) { QrCodeService.generateQrBitmap(payload, 512) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = bundle.ticket.ticketNumber,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${bundle.deviceDisplayName} • ${bundle.customer.fullName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Ticket QR Code",
                            modifier = Modifier
                                .size(220.dp)
                                .padding(12.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = payload,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss) { Text("Close") }
                    Button(onClick = onPrintTag) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print Label")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerNotifySheet(
    bundle: TicketDetailBundle,
    profile: ShopProfileEntity,
    templates: List<MessageTemplateEntity>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val defaultTemplate = remember(templates, bundle.status) {
        templates.firstOrNull { it.triggerHint.equals(bundle.status.name, ignoreCase = true) }
            ?: templates.firstOrNull()
    }
    var messageBody by remember(defaultTemplate) {
        mutableStateOf(
            CustomerIntentHelper.formatTemplate(
                defaultTemplate?.body ?: "Hi {customer_name}, update on your {device} (#{ticket_no}): status is {status}.",
                bundle,
                profile
            )
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Notify ${bundle.customer.fullName}", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Uses offline Android Intents (SMS / WhatsApp / Share Sheet) — zero internet permission required.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (templates.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    templates.take(3).forEach { tpl ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                messageBody = CustomerIntentHelper.formatTemplate(tpl.body, bundle, profile)
                            },
                            label = { Text(tpl.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = messageBody,
                onValueChange = { messageBody = it },
                label = { Text("Message") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        CustomerIntentHelper.sendSms(context, bundle.customer.phonePrimary, messageBody)
                        onDismiss()
                    },
                    enabled = bundle.customer.phonePrimary.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send SMS")
                }
                OutlinedButton(
                    onClick = {
                        CustomerIntentHelper.shareTextMessage(context, messageBody, bundle.customer.phonePrimary)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp / Share")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfActionSheet(
    bundle: TicketDetailBundle,
    initialType: PdfDocumentType,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var docType by remember { mutableStateOf(initialType) }
    var pageFormat by remember { mutableStateOf(PdfPageFormat.A4) }
    var includePhotos by remember { mutableStateOf(false) }
    var generatedFile by remember { mutableStateOf<File?>(null) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isGenerating by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val f = generatedFile
        if (destUri != null && f != null) {
            scope.launch {
                val ok = viewModel.container.pdfService.copyPdfToUri(f, destUri)
                viewModel.emitMessage(if (ok) "PDF saved to device" else "Failed to save PDF")
            }
        }
    }

    LaunchedEffect(docType, pageFormat, includePhotos) {
        isGenerating = true
        val file = viewModel.generatePdfForTicket(bundle.ticket.id, docType, pageFormat, includePhotos)
        generatedFile = file
        previewPages = if (file != null) viewModel.container.pdfService.renderPreviewBitmaps(file) else emptyList()
        isGenerating = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("PDF Receipt & Label Studio", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PdfDocumentType.entries.forEach { t ->
                    FilterChip(
                        selected = docType == t,
                        onClick = { docType = t },
                        label = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PdfPageFormat.entries.forEach { fmt ->
                    val shortName = when (fmt) {
                        PdfPageFormat.A4 -> "A4"
                        PdfPageFormat.LETTER -> "Letter"
                        PdfPageFormat.THERMAL_80MM -> "80mm"
                        PdfPageFormat.THERMAL_58MM -> "58mm"
                    }
                    FilterChip(
                        selected = pageFormat == fmt,
                        onClick = { pageFormat = fmt },
                        label = { Text(shortName) }
                    )
                }
            }

            if (docType == PdfDocumentType.FINAL_INVOICE &&
                bundle.photos.isNotEmpty() &&
                (pageFormat == PdfPageFormat.A4 || pageFormat == PdfPageFormat.LETTER)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { includePhotos = !includePhotos }
                ) {
                    Checkbox(checked = includePhotos, onCheckedChange = { includePhotos = it })
                    Text("Include Before/After Photo Appendix (${bundle.photos.size} photos)", style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Live In-App Preview
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                if (isGenerating) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (previewPages.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Preview unavailable", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(previewPages) { bmp ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                shadowElevation = 2.dp
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "PDF preview page",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = generatedFile != null,
                    onClick = {
                        generatedFile?.let {
                            viewModel.container.pdfService.printPdf(context, it, "${bundle.ticket.ticketNumber}_${docType.name}")
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Print")
                }
                OutlinedButton(
                    enabled = generatedFile != null,
                    onClick = {
                        generatedFile?.let {
                            viewModel.container.pdfService.sharePdf(it, "${bundle.ticket.ticketNumber} ${docType.label}")
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share")
                }
                OutlinedButton(
                    enabled = generatedFile != null,
                    onClick = {
                        savePdfLauncher.launch("${bundle.ticket.ticketNumber}_${docType.name.lowercase()}.pdf")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Save")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
