package app.repairbench.android.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import app.repairbench.android.data.local.CatalogItemEntity
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.data.local.TicketPhotoEntity
import app.repairbench.android.domain.model.ConditionState
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.LineItemType
import app.repairbench.android.domain.model.PasscodeType
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.domain.model.PhotoStage
import app.repairbench.android.domain.model.TicketDetailBundle
import app.repairbench.android.domain.model.TicketEventType
import app.repairbench.android.service.MediaStorageService
import app.repairbench.android.ui.components.BenchDateFormatter
import app.repairbench.android.ui.components.PatternLockGrid
import app.repairbench.android.ui.components.SectionHeader
import app.repairbench.android.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TicketOverviewTab(
    bundle: TicketDetailBundle,
    mediaStorage: MediaStorageService,
    onSaveOverview: (
        brand: String?,
        model: String,
        color: String?,
        imei: String?,
        reportedProblem: String,
        repairSummary: String?,
        conditionNotes: String?,
        checklist: Map<String, ConditionState>,
        accessories: List<String>,
        passcodeType: PasscodeType,
        passcodePlain: String?,
        promisedAt: Long?
    ) -> Unit,
    onPurgePasscode: () -> Unit,
    onCaptureIntakeSignature: () -> Unit,
    onCapturePickupSignature: () -> Unit
) {
    var revealPasscode by remember(bundle.ticket.id) { mutableStateOf(false) }
    var repairSummary by remember(bundle.ticket.id, bundle.ticket.repairSummary) {
        mutableStateOf(bundle.ticket.repairSummary.orEmpty())
    }
    var conditionNotes by remember(bundle.ticket.id, bundle.ticket.conditionNotes) {
        mutableStateOf(bundle.ticket.conditionNotes.orEmpty())
    }
    var checklist by remember(bundle.ticket.id, bundle.conditionChecklist) {
        mutableStateOf(bundle.conditionChecklist)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Customer & Device Summary Card
        item {
            DetailCard(title = "Customer & Device") {
                InfoLine("Customer", bundle.customer.fullName)
                if (bundle.customer.phonePrimary.isNotBlank()) InfoLine("Phone", bundle.customer.phonePrimary)
                bundle.customer.email?.let { InfoLine("Email", it) }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                InfoLine("Category", bundle.category.label)
                InfoLine("Device", bundle.deviceDisplayName)
                bundle.ticket.deviceColor?.let { InfoLine("Color / Visual", it) }
                bundle.ticket.imeiOrSerial?.let { InfoLine("IMEI / Serial", it, mono = true) }
                InfoLine("Checked In", BenchDateFormatter.formatDateTime(bundle.ticket.createdAt))
                bundle.ticket.promisedAt?.let { InfoLine("Promised", BenchDateFormatter.formatDateTime(it)) }
                bundle.ticket.deliveredAt?.let { InfoLine("Delivered", BenchDateFormatter.formatDateTime(it)) }
                if (bundle.accessories.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Accessories Left", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        bundle.accessories.forEach { acc ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(acc, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        // Masked Unlock Credentials Card (Privacy Guarded)
        if (bundle.passcodeType != PasscodeType.NONE && !bundle.decryptedPasscode.isNullOrBlank()) {
            item {
                DetailCard(title = "Unlock Credentials (Privacy Shield)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (revealPasscode) {
                                    if (bundle.passcodeType == PasscodeType.PATTERN) "3×3 Pattern Revealed"
                                    else bundle.decryptedPasscode
                                } else {
                                    "••••••••  (Tap eye to reveal)"
                                },
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { revealPasscode = !revealPasscode },
                                modifier = Modifier.testTag("toggle_passcode_reveal")
                            ) {
                                Icon(
                                    if (revealPasscode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Reveal or hide passcode"
                                )
                            }
                            TextButton(onClick = onPurgePasscode) {
                                Text("Purge", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (revealPasscode && bundle.passcodeType == PasscodeType.PATTERN) {
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            PatternLockGrid(patternValue = bundle.decryptedPasscode, editable = false)
                        }
                    }
                }
            }
        }

        // Reported Problem & Customer-Facing Repair Summary
        item {
            DetailCard(title = "Problem & Repair Summary") {
                Text("Reported Problem", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(bundle.ticket.reportedProblem, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = repairSummary,
                    onValueChange = { repairSummary = it },
                    label = { Text("Customer-Facing Repair Summary (printed on Invoice)") },
                    placeholder = { Text("Replaced OLED assembly, tested Face ID, True Tone, and charging.") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = conditionNotes,
                    onValueChange = { conditionNotes = it },
                    label = { Text("Condition Notes") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveOverview(
                            bundle.ticket.deviceBrand,
                            bundle.ticket.deviceModel,
                            bundle.ticket.deviceColor,
                            bundle.ticket.imeiOrSerial,
                            bundle.ticket.reportedProblem,
                            repairSummary,
                            conditionNotes,
                            checklist,
                            bundle.accessories,
                            bundle.passcodeType,
                            bundle.decryptedPasscode,
                            bundle.ticket.promisedAt
                        )
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Notes & Checklist")
                }
            }
        }

        // Condition Checklist
        item {
            DetailCard(title = "Intake Condition Checklist") {
                checklist.entries.forEach { (key, state) ->
                    val bg = when (state) {
                        ConditionState.OK -> MaterialTheme.colorScheme.tertiaryContainer
                        ConditionState.ISSUE -> MaterialTheme.colorScheme.errorContainer
                        ConditionState.UNTESTED -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val fg = when (state) {
                        ConditionState.OK -> MaterialTheme.colorScheme.onTertiaryContainer
                        ConditionState.ISSUE -> MaterialTheme.colorScheme.onErrorContainer
                        ConditionState.UNTESTED -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(key, style = MaterialTheme.typography.bodyMedium)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = LinkedHashMap(checklist)
                                    next[key] = state.next()
                                    checklist = next
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = bg
                        ) {
                            Text(
                                text = state.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Signatures
        item {
            DetailCard(title = "Signatures") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SignatureSlot(
                        label = "Intake Signature",
                        relPath = bundle.ticket.intakeSignaturePath,
                        mediaStorage = mediaStorage,
                        onCapture = onCaptureIntakeSignature,
                        modifier = Modifier.weight(1f)
                    )
                    SignatureSlot(
                        label = "Pickup Signature",
                        relPath = bundle.ticket.pickupSignaturePath,
                        mediaStorage = mediaStorage,
                        onCapture = onCapturePickupSignature,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SignatureSlot(
    label: String,
    relPath: String?,
    mediaStorage: MediaStorageService,
    onCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        if (!relPath.isNullOrBlank()) {
            val file = mediaStorage.resolveRelativePath(relPath)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                AsyncImage(
                    model = file,
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .padding(4.dp)
                )
            }
        }
        OutlinedButton(onClick = onCapture, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (relPath != null) "Re-sign" else "Capture")
        }
    }
}

@Composable
fun TicketPhotosTab(
    bundle: TicketDetailBundle,
    mediaStorage: MediaStorageService,
    highResPhotos: Boolean,
    onOpenCameraForStage: (PhotoStage) -> Unit,
    onPhotosImported: (PhotoStage, List<String>) -> Unit,
    onUpdateCaption: (TicketPhotoEntity, String) -> Unit,
    onDeletePhoto: (TicketPhotoEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeImportStage by remember { mutableStateOf(PhotoStage.BEFORE) }
    var viewingPhoto by remember { mutableStateOf<TicketPhotoEntity?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val paths = uris.mapNotNull { mediaStorage.saveCompressedPhoto(it, highResPhotos) }
                if (paths.isNotEmpty()) onPhotosImported(activeImportStage, paths)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(PhotoStage.entries) { stage ->
            val stagePhotos = bundle.photos.filter { PhotoStage.fromString(it.stage) == stage }
            DetailCard(title = "${stage.label} (${stagePhotos.size})", subtitle = stage.subtitle) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenCameraForStage(stage) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            activeImportStage = stage
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }

                if (stagePhotos.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(stagePhotos, key = { it.id }) { photo ->
                            val file = mediaStorage.resolveRelativePath(photo.filePath)
                            Column(
                                modifier = Modifier
                                    .width(120.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewingPhoto = photo }
                            ) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = photo.caption ?: stage.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = photo.caption ?: BenchDateFormatter.formatCompactDateTime(photo.takenAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-screen pinch-to-zoom photo viewer + caption editor
    viewingPhoto?.let { photo ->
        PhotoViewerDialog(
            photo = photo,
            mediaStorage = mediaStorage,
            onDismiss = { viewingPhoto = null },
            onSaveCaption = { cap ->
                onUpdateCaption(photo, cap)
                viewingPhoto = photo.copy(caption = cap)
            },
            onDelete = {
                onDeletePhoto(photo)
                viewingPhoto = null
            }
        )
    }
}

@Composable
private fun PhotoViewerDialog(
    photo: TicketPhotoEntity,
    mediaStorage: MediaStorageService,
    onDismiss: () -> Unit,
    onSaveCaption: (String) -> Unit,
    onDelete: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var caption by remember(photo.id) { mutableStateOf(photo.caption.orEmpty()) }
    var editingCaption by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = mediaStorage.resolveRelativePath(photo.filePath),
                    contentDescription = photo.caption ?: "Evidence photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = PhotoStage.fromString(photo.stage).label,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = BenchDateFormatter.formatDateTime(photo.takenAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                    Row {
                        IconButton(onClick = { editingCaption = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit caption", tint = Color.White)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete photo", tint = Color(0xFFFCA5A5))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close viewer", tint = Color.White)
                        }
                    }
                }

                if (!photo.caption.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = photo.caption,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }

    if (editingCaption) {
        AlertDialog(
            onDismissRequest = { editingCaption = false },
            title = { Text("Photo Caption") },
            text = {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption (e.g., Corrosion near U2 IC)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCaption(caption)
                    editingCaption = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingCaption = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun TicketFinancialsTab(
    bundle: TicketDetailBundle,
    shopProfile: ShopProfileEntity,
    catalogItems: List<CatalogItemEntity>,
    onAddLineItem: (LineItemType, String, String?, Int, Long?, Long) -> Unit,
    onDeleteLineItem: (String) -> Unit,
    onUpdateFinancialSettings: (Long?, Long, Boolean, Int) -> Unit,
    onRecordPayment: (PaymentType, PaymentMethod, Long, String?) -> Unit,
    onDeletePayment: (String) -> Unit
) {
    val currency = shopProfile.currencyCode
    val fin = bundle.financials

    var showAddLineDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showAdjustDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Totals Summary Card
        item {
            DetailCard(
                title = "Financial Summary",
                trailing = {
                    TextButton(onClick = { showAdjustDialog = true }) { Text("Edit Quote/Tax") }
                }
            ) {
                bundle.ticket.estimateMinor?.let { est ->
                    MoneyRow("Initial Estimate", est, currency, muted = true)
                }
                if (bundle.lineItems.isNotEmpty()) {
                    MoneyRow("Subtotal (Parts + Labor)", fin.subtotalMinor, currency)
                }
                if (fin.discountMinor > 0L) {
                    MoneyRow("Discount", -fin.discountMinor, currency)
                }
                if (bundle.ticket.taxEnabled) {
                    MoneyRow(
                        "${shopProfile.taxLabel} (${FinancialCalculator.formatTaxBps(bundle.ticket.taxRateBps)})",
                        fin.taxMinor,
                        currency
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                MoneyRow("Grand Total", fin.grandTotalMinor, currency, bold = true)
                MoneyRow("Paid / Deposits", fin.netPaidMinor, currency)
                MoneyRow("Balance Due", fin.balanceDueMinor, currency, bold = true, highlightError = fin.balanceDueMinor > 0L)

                if (fin.hasPartCostData) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Internal Margin (Private)", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = "${FinancialCalculator.formatMoney(fin.netMarginMinor, currency)} (Cost ${FinancialCalculator.formatMoney(fin.totalPartCostMinor, currency)})",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }

        // Parts & Labor Line Items
        item {
            DetailCard(
                title = "Parts & Labor (${bundle.lineItems.size})",
                trailing = {
                    Button(
                        onClick = { showAddLineDialog = true },
                        modifier = Modifier.testTag("add_line_item_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Item")
                    }
                }
            ) {
                if (catalogItems.isNotEmpty()) {
                    Text("Quick Insert from Catalog:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(catalogItems, key = { it.id }) { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onAddLineItem(
                                        LineItemType.fromString(preset.itemType),
                                        preset.name,
                                        preset.partSku,
                                        100,
                                        preset.defaultCostMinor,
                                        preset.defaultPriceMinor
                                    )
                                },
                                label = {
                                    Text("${preset.name} (${FinancialCalculator.formatMoney(preset.defaultPriceMinor, currency)})")
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (bundle.lineItems.isEmpty()) {
                    Text(
                        text = "No itemized parts or labor yet. Add line items above to build the invoice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    bundle.lineItems.forEach { item ->
                        val total = FinancialCalculator.lineTotalMinor(item.quantityHundredths, item.unitPriceMinor)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${LineItemType.fromString(item.itemType).label} • Qty ${FinancialCalculator.formatQuantity(item.quantityHundredths)} × ${FinancialCalculator.formatMoney(item.unitPriceMinor, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FinancialCalculator.formatMoney(total, currency),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { onDeleteLineItem(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove line item", modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // Payments Ledger
        item {
            DetailCard(
                title = "Deposits & Payments (${bundle.payments.size})",
                trailing = {
                    Button(
                        onClick = { showPaymentDialog = true },
                        modifier = Modifier.testTag("record_payment_button")
                    ) {
                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Record")
                    }
                }
            ) {
                if (bundle.payments.isEmpty()) {
                    Text(
                        text = "No deposits or payments recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    bundle.payments.forEach { p ->
                        val pType = PaymentType.fromString(p.paymentType)
                        val pMethod = PaymentMethod.fromString(p.method)
                        val sign = if (pType == PaymentType.REFUND) "-" else "+"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${pType.label} • ${pMethod.label}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = BenchDateFormatter.formatDateTime(p.paidAt) +
                                        (p.referenceNote?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "$sign${FinancialCalculator.formatMoney(p.amountMinor, currency)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pType == PaymentType.REFUND) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                            )
                            IconButton(onClick = { onDeletePayment(p.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete payment", modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    if (showAddLineDialog) {
        AddLineItemDialog(
            currencyCode = currency,
            onDismiss = { showAddLineDialog = false },
            onAdd = { type, name, sku, qty, cost, price ->
                onAddLineItem(type, name, sku, qty, cost, price)
                showAddLineDialog = false
            }
        )
    }

    if (showPaymentDialog) {
        RecordPaymentDialog(
            currencyCode = currency,
            suggestedBalanceMinor = fin.balanceDueMinor.coerceAtLeast(0L),
            onDismiss = { showPaymentDialog = false },
            onRecord = { type, method, amt, ref ->
                onRecordPayment(type, method, amt, ref)
                showPaymentDialog = false
            }
        )
    }

    if (showAdjustDialog) {
        AdjustFinancialsDialog(
            bundle = bundle,
            currencyCode = currency,
            taxLabel = shopProfile.taxLabel,
            onDismiss = { showAdjustDialog = false },
            onSave = { est, disc, taxOn, taxBps ->
                onUpdateFinancialSettings(est, disc, taxOn, taxBps)
                showAdjustDialog = false
            }
        )
    }
}

@Composable
fun TicketTimelineTab(
    bundle: TicketDetailBundle,
    onAddNote: (String) -> Unit
) {
    var noteText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(bundle.events, key = { it.id }) { event ->
                val type = TicketEventType.fromString(event.eventType)
                val isInternal = type == TicketEventType.NOTE_INTERNAL
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isInternal) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isInternal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isInternal) "Internal Note (Private)" else type.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isInternal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = BenchDateFormatter.formatCompactDateTime(event.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(event.message, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Bottom Add Internal Note Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Add internal diagnostic note (not on receipt)…") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("internal_note_input"),
                    maxLines = 3
                )
                Button(
                    enabled = noteText.isNotBlank(),
                    onClick = {
                        onAddNote(noteText)
                        noteText = ""
                    },
                    modifier = Modifier.testTag("send_internal_note_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Add internal note", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(title = title, subtitle = subtitle, trailing = trailing)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontFamily = if (mono) MonoFontFamily else null,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MoneyRow(
    label: String,
    amountMinor: Long,
    currency: String,
    bold: Boolean = false,
    muted: Boolean = false,
    highlightError: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = FinancialCalculator.formatMoney(amountMinor, currency),
            fontFamily = MonoFontFamily,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = when {
                highlightError -> MaterialTheme.colorScheme.error
                muted -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun AddLineItemDialog(
    currencyCode: String,
    onDismiss: () -> Unit,
    onAdd: (LineItemType, String, String?, Int, Long?, Long) -> Unit
) {
    var type by remember { mutableStateOf(LineItemType.PART) }
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var costText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Part or Labor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LineItemType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Description *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty / Hrs") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Unit Price ($currencyCode) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.2f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Internal Cost (opt.)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU / Ref") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && FinancialCalculator.parseMajorToMinor(priceText, currencyCode) != null,
                onClick = {
                    val qty = FinancialCalculator.parseQuantityToHundredths(qtyText) ?: 100
                    val price = FinancialCalculator.parseMajorToMinor(priceText, currencyCode) ?: 0L
                    val cost = FinancialCalculator.parseMajorToMinor(costText, currencyCode)
                    onAdd(type, name, sku.ifBlank { null }, qty, cost, price)
                }
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordPaymentDialog(
    currencyCode: String,
    suggestedBalanceMinor: Long,
    onDismiss: () -> Unit,
    onRecord: (PaymentType, PaymentMethod, Long, String?) -> Unit
) {
    var type by remember { mutableStateOf(PaymentType.PAYMENT) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var amountText by remember {
        mutableStateOf(
            if (suggestedBalanceMinor > 0L) FinancialCalculator.minorToEditableMajor(suggestedBalanceMinor, currencyCode) else ""
        )
    }
    var refNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Payment / Deposit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencyCode) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                OutlinedTextField(
                    value = refNote,
                    onValueChange = { refNote = it },
                    label = { Text("Reference / Note (opt.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val parsed = FinancialCalculator.parseMajorToMinor(amountText, currencyCode)
            Button(
                enabled = parsed != null && parsed > 0L,
                onClick = {
                    val amount = parsed ?: return@Button
                    onRecord(type, method, amount, refNote.ifBlank { null })
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdjustFinancialsDialog(
    bundle: TicketDetailBundle,
    currencyCode: String,
    taxLabel: String,
    onDismiss: () -> Unit,
    onSave: (Long?, Long, Boolean, Int) -> Unit
) {
    var estText by remember {
        mutableStateOf(bundle.ticket.estimateMinor?.let { FinancialCalculator.minorToEditableMajor(it, currencyCode) }.orEmpty())
    }
    var discText by remember {
        mutableStateOf(if (bundle.ticket.discountMinor > 0L) FinancialCalculator.minorToEditableMajor(bundle.ticket.discountMinor, currencyCode) else "")
    }
    var taxEnabled by remember { mutableStateOf(bundle.ticket.taxEnabled) }
    var taxPctText by remember {
        mutableStateOf(FinancialCalculator.formatTaxBps(bundle.ticket.taxRateBps).removeSuffix("%"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Estimate, Discount & Tax") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = estText,
                    onValueChange = { estText = it },
                    label = { Text("Initial Estimate ($currencyCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = discText,
                    onValueChange = { discText = it },
                    label = { Text("Discount ($currencyCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Apply $taxLabel")
                    Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                }
                if (taxEnabled) {
                    OutlinedTextField(
                        value = taxPctText,
                        onValueChange = { taxPctText = it },
                        label = { Text("$taxLabel Rate (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val est = FinancialCalculator.parseMajorToMinor(estText, currencyCode)
                val disc = FinancialCalculator.parseMajorToMinor(discText, currencyCode) ?: 0L
                val bps = FinancialCalculator.parsePercentToBps(taxPctText) ?: bundle.ticket.taxRateBps
                onSave(est, disc, taxEnabled, bps)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
