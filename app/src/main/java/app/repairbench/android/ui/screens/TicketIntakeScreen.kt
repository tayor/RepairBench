package app.repairbench.android.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import app.repairbench.android.data.local.CustomerEntity
import app.repairbench.android.data.local.RepairTicketEntity
import app.repairbench.android.domain.model.BenchPresets
import app.repairbench.android.domain.model.ConditionState
import app.repairbench.android.domain.model.DeviceCategory
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.PasscodeType
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.TicketDraft
import app.repairbench.android.domain.model.TicketPriority
import app.repairbench.android.service.MediaStorageService
import app.repairbench.android.ui.components.BenchDateFormatter
import app.repairbench.android.ui.components.PatternLockGrid
import app.repairbench.android.ui.components.SectionHeader
import app.repairbench.android.ui.components.SignaturePadDialog
import app.repairbench.android.ui.components.categoryIcon
import app.repairbench.android.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketIntakeScreen(
    initialDraft: TicketDraft,
    customers: List<CustomerEntity>,
    learnedBrands: List<String>,
    learnedModels: List<String>,
    currencyCode: String,
    highResPhotos: Boolean,
    mediaStorage: MediaStorageService,
    scannedImeiResult: String?,
    capturedPhotoPaths: List<String>,
    onConsumeExternalResults: () -> Unit,
    onDraftChanged: (TicketDraft) -> Unit,
    onClearDraft: () -> Unit,
    onScanImeiBarcode: () -> Unit,
    onOpenBurstCamera: () -> Unit,
    onSaveTicket: (TicketDraft, (RepairTicketEntity) -> Unit) -> Unit,
    onOpenCreatedTicket: (String) -> Unit,
    onPrintIntakePdf: (String) -> Unit,
    onPrintBagLabel: (String) -> Unit,
    onSendIntakeUpdate: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    var draft by remember { mutableStateOf(initialDraft) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var createdTicket by remember { mutableStateOf<RepairTicketEntity?>(null) }
    var showValidationError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Merge results returning from CameraX barcode scanner or burst camera
    LaunchedEffect(scannedImeiResult, capturedPhotoPaths) {
        var changed = false
        var updated = draft
        if (!scannedImeiResult.isNullOrBlank()) {
            updated = updated.copy(imeiOrSerial = scannedImeiResult)
            changed = true
        }
        if (capturedPhotoPaths.isNotEmpty()) {
            updated = updated.copy(pendingPhotoPaths = (updated.pendingPhotoPaths + capturedPhotoPaths).distinct())
            changed = true
        }
        if (changed) {
            draft = updated
            onConsumeExternalResults()
        }
    }

    // Resilient auto-save draft to DataStore
    LaunchedEffect(draft) {
        delay(350)
        onDraftChanged(draft)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val savedPaths = uris.mapNotNull { uri ->
                    mediaStorage.saveCompressedPhoto(uri, highResPhotos)
                }
                if (savedPaths.isNotEmpty()) {
                    draft = draft.copy(pendingPhotoPaths = draft.pendingPhotoPaths + savedPaths)
                }
            }
        }
    }

    BackHandler(onBack = onNavigateBack)

    val matchingCustomers = remember(draft.customerName, draft.customerPhone, customers, draft.selectedCustomerId) {
        if (draft.selectedCustomerId != null) return@remember emptyList()
        val q = (draft.customerName.ifBlank { draft.customerPhone }).trim().lowercase()
        if (q.length < 2) emptyList()
        else customers.filter {
            it.fullName.lowercase().contains(q) || it.phonePrimary.lowercase().contains(q)
        }.take(4)
    }

    val imeiWarning = remember(draft.imeiOrSerial) {
        FinancialCalculator.isImeiLuhnWarningNeeded(draft.imeiOrSerial)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Device Check-In") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("intake_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            draft = TicketDraft()
                            onClearDraft()
                        },
                        modifier = Modifier.testTag("intake_reset_button")
                    ) {
                        Text("Reset")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (showValidationError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(8.dp))
                            showValidationError?.let { errMsg ->
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // SECTION 1: CUSTOMER
            item(key = "section_customer") {
                IntakeSectionCard(title = "1. Customer", subtitle = "Select returning client or add new inline") {
                    if (draft.selectedCustomerId != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = draft.customerName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (draft.customerPhone.isNotBlank()) {
                                        Text(
                                            text = draft.customerPhone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                                TextButton(onClick = {
                                    draft = draft.copy(
                                        selectedCustomerId = null,
                                        customerName = "",
                                        customerPhone = "",
                                        customerSecondaryPhone = "",
                                        customerEmail = "",
                                        customerNotes = ""
                                    )
                                }) {
                                    Text("Change")
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = draft.customerName,
                            onValueChange = { draft = draft.copy(customerName = it) },
                            label = { Text("Customer Full Name *") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("intake_customer_name"),
                            singleLine = true
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = draft.customerPhone,
                            onValueChange = { draft = draft.copy(customerPhone = it) },
                            label = { Text("Primary Phone (recommended)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("intake_customer_phone"),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                        )

                        if (matchingCustomers.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Existing customers found:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            matchingCustomers.forEach { c ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            draft = draft.copy(
                                                selectedCustomerId = c.id,
                                                customerName = c.fullName,
                                                customerPhone = c.phonePrimary,
                                                customerSecondaryPhone = c.phoneSecondary.orEmpty(),
                                                customerEmail = c.email.orEmpty(),
                                                customerNotes = c.notes.orEmpty()
                                            )
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(c.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(c.phonePrimary, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.customerEmail,
                                onValueChange = { draft = draft.copy(customerEmail = it) },
                                label = { Text("Email (opt.)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                            )
                            OutlinedTextField(
                                value = draft.customerNotes,
                                onValueChange = { draft = draft.copy(customerNotes = it) },
                                label = { Text("Client Note") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            // SECTION 2: DEVICE IDENTIFICATION
            item(key = "section_device") {
                IntakeSectionCard(title = "2. Device Identification", subtitle = "Category, model, IMEI/serial & accessories") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DeviceCategory.entries) { cat ->
                            FilterChip(
                                selected = draft.deviceCategory == cat,
                                onClick = { draft = draft.copy(deviceCategory = cat) },
                                label = { Text(cat.label) },
                                leadingIcon = {
                                    Icon(categoryIcon(cat), contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.deviceBrand,
                            onValueChange = { draft = draft.copy(deviceBrand = it) },
                            label = { Text("Brand") },
                            placeholder = { Text("Apple, Samsung…") },
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("intake_device_brand"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = draft.deviceModel,
                            onValueChange = { draft = draft.copy(deviceModel = it) },
                            label = { Text("Model *") },
                            placeholder = { Text("iPhone 14 Pro") },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("intake_device_model"),
                            singleLine = true
                        )
                    }

                    // Learned local suggestions
                    val brandSuggestions = remember(draft.deviceBrand, learnedBrands) {
                        if (draft.deviceBrand.isBlank()) learnedBrands.take(4)
                        else learnedBrands.filter {
                            it.contains(draft.deviceBrand, ignoreCase = true) && !it.equals(draft.deviceBrand, ignoreCase = true)
                        }.take(4)
                    }
                    if (brandSuggestions.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(brandSuggestions) { sug ->
                                FilterChip(
                                    selected = false,
                                    onClick = { draft = draft.copy(deviceBrand = sug) },
                                    label = { Text(sug) }
                                )
                            }
                        }
                    }

                    val modelSuggestions = remember(draft.deviceModel, learnedModels) {
                        if (draft.deviceModel.length < 2) emptyList()
                        else learnedModels.filter {
                            it.contains(draft.deviceModel, ignoreCase = true) && !it.equals(draft.deviceModel, ignoreCase = true)
                        }.take(4)
                    }
                    if (modelSuggestions.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modelSuggestions) { sug ->
                                FilterChip(
                                    selected = false,
                                    onClick = { draft = draft.copy(deviceModel = sug) },
                                    label = { Text(sug) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.deviceColor,
                        onValueChange = { draft = draft.copy(deviceColor = it) },
                        label = { Text("Color / Visual Identifier") },
                        placeholder = { Text("Midnight Black, blue silicone case") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.imeiOrSerial,
                            onValueChange = { draft = draft.copy(imeiOrSerial = it) },
                            label = { Text("IMEI / Serial Number") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_imei_input"),
                            singleLine = true,
                            isError = imeiWarning,
                            supportingText = if (imeiWarning) {
                                { Text("15-digit IMEI checksum warning (non-blocking)") }
                            } else null
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            IconButton(
                                onClick = onScanImeiBarcode,
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("intake_scan_imei_button")
                            ) {
                                Icon(
                                    Icons.Rounded.QrCodeScanner,
                                    contentDescription = "Scan IMEI or Serial barcode",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Accessories Left With Device", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BenchPresets.defaultAccessories.forEach { acc ->
                            val selected = acc in draft.selectedAccessories
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) draft.selectedAccessories - acc else draft.selectedAccessories + acc
                                    draft = draft.copy(selectedAccessories = next)
                                },
                                label = { Text(acc) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = draft.customAccessoryNote,
                        onValueChange = { draft = draft.copy(customAccessoryNote = it) },
                        label = { Text("Other accessory note (opt.)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }

            // SECTION 3: REPORTED PROBLEM & SCHEDULE
            item(key = "section_problem") {
                IntakeSectionCard(title = "3. Reported Problem & Schedule", subtitle = "Tap quick tags or type detailed fault") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BenchPresets.quickProblemTags.forEach { tag ->
                            val included = draft.reportedProblem.contains(tag, ignoreCase = true)
                            FilterChip(
                                selected = included,
                                onClick = {
                                    val next = if (included) {
                                        draft.reportedProblem
                                    } else {
                                        if (draft.reportedProblem.isBlank()) tag else "${draft.reportedProblem}, $tag"
                                    }
                                    draft = draft.copy(reportedProblem = next)
                                },
                                label = { Text(tag) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.reportedProblem,
                        onValueChange = { draft = draft.copy(reportedProblem = it) },
                        label = { Text("Reported Problem *") },
                        placeholder = { Text("Describe fault, symptoms, or customer request…") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("intake_problem_input"),
                        minLines = 3,
                        maxLines = 5
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TicketPriority.entries.forEach { p ->
                            FilterChip(
                                selected = draft.priority == p,
                                onClick = { draft = draft.copy(priority = p) },
                                label = { Text(p.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Promised Pickup Date / Time", style = MaterialTheme.typography.labelLarge)
                    draft.promisedAt?.let { promisedTs ->
                        Text(
                            text = "Promised: ${BenchDateFormatter.formatDateTime(promisedTs)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    val now = System.currentTimeMillis()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { draft = draft.copy(promisedAt = now + 2L * 3600_000L) }) { Text("+2 hrs") }
                        OutlinedButton(onClick = { draft = draft.copy(promisedAt = now + 24L * 3600_000L) }) { Text("Tomorrow") }
                        OutlinedButton(onClick = { draft = draft.copy(promisedAt = now + 3L * 24L * 3600_000L) }) { Text("+3 days") }
                        OutlinedButton(onClick = { draft = draft.copy(promisedAt = now + 7L * 24L * 3600_000L) }) { Text("+1 week") }
                        if (draft.promisedAt != null) {
                            TextButton(onClick = { draft = draft.copy(promisedAt = null) }) { Text("Clear") }
                        }
                    }
                }
            }

            // SECTION 4: INTAKE CONDITION CHECKLIST & PASSCODE
            item(key = "section_condition") {
                IntakeSectionCard(
                    title = "4. Condition Checklist & Passcode",
                    subtitle = "Tap each check to toggle Untested → OK → Issue"
                ) {
                    draft.conditionChecklist.entries.forEach { (key, state) ->
                        val chipColor = when (state) {
                            ConditionState.OK -> MaterialTheme.colorScheme.tertiaryContainer
                            ConditionState.ISSUE -> MaterialTheme.colorScheme.errorContainer
                            ConditionState.UNTESTED -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val textColor = when (state) {
                            ConditionState.OK -> MaterialTheme.colorScheme.onTertiaryContainer
                            ConditionState.ISSUE -> MaterialTheme.colorScheme.onErrorContainer
                            ConditionState.UNTESTED -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = key, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        val nextMap = LinkedHashMap(draft.conditionChecklist)
                                        nextMap[key] = state.next()
                                        draft = draft.copy(conditionChecklist = nextMap)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = chipColor
                            ) {
                                Text(
                                    text = state.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.conditionNotes,
                        onValueChange = { draft = draft.copy(conditionNotes = it) },
                        label = { Text("Pre-existing Damage Notes") },
                        placeholder = { Text("Scratches, dents, missing screws, swollen battery…") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Device Unlock Credentials (Encrypted)", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PasscodeType.entries.forEach { pt ->
                            FilterChip(
                                selected = draft.passcodeType == pt,
                                onClick = { draft = draft.copy(passcodeType = pt, passcodeValue = "") },
                                label = { Text(pt.label) }
                            )
                        }
                    }
                    when (draft.passcodeType) {
                        PasscodeType.PIN_PASSWORD -> {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = draft.passcodeValue,
                                onValueChange = { draft = draft.copy(passcodeValue = it) },
                                label = { Text("PIN or Password") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        PasscodeType.PATTERN -> {
                            Spacer(Modifier.height(10.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                PatternLockGrid(
                                    patternValue = draft.passcodeValue,
                                    editable = true,
                                    onPatternChanged = { draft = draft.copy(passcodeValue = it) }
                                )
                            }
                        }
                        PasscodeType.NONE -> Unit
                    }
                }
            }

            // SECTION 5: ESTIMATE, DEPOSIT, PHOTOS & SIGNATURE
            item(key = "section_photos_financials") {
                IntakeSectionCard(
                    title = "5. Photos, Estimate & Signature",
                    subtitle = "Capture arrival proof, optional quote/deposit & customer acceptance"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.estimateText,
                            onValueChange = { draft = draft.copy(estimateText = it) },
                            label = { Text("Initial Estimate ($currencyCode)") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_estimate_input"),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = draft.depositText,
                            onValueChange = { draft = draft.copy(depositText = it) },
                            label = { Text("Deposit Paid") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_deposit_input"),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    if (draft.depositText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(PaymentMethod.entries) { method ->
                                FilterChip(
                                    selected = draft.depositMethod == method,
                                    onClick = { draft = draft.copy(depositMethod = method) },
                                    label = { Text(method.label) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Intake Photos (Before Repair)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenBurstCamera,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_camera_button")
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Burst Camera")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("intake_gallery_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }

                    if (draft.pendingPhotoPaths.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(draft.pendingPhotoPaths) { relPath ->
                                val file: File = mediaStorage.resolveRelativePath(relPath)
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                ) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = "Intake photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                draft = draft.copy(pendingPhotoPaths = draft.pendingPhotoPaths - relPath)
                                            },
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove photo",
                                            modifier = Modifier.padding(4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Customer Intake Signature", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = if (draft.intakeSignaturePath != null) "Signature captured & ready for PDF" else "Optional acceptance of condition & terms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (draft.intakeSignaturePath != null) {
                            IconButton(onClick = { draft = draft.copy(intakeSignaturePath = null) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove signature")
                            }
                        }
                        OutlinedButton(
                            onClick = { showSignatureDialog = true },
                            modifier = Modifier.testTag("intake_signature_button")
                        ) {
                            Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (draft.intakeSignaturePath != null) "Re-sign" else "Sign")
                        }
                    }
                }
            }

            // SAVE BUTTON
            item(key = "save_cta") {
                Button(
                    onClick = {
                        when {
                            draft.customerName.isBlank() -> showValidationError = "Customer Name is required."
                            draft.deviceModel.isBlank() -> showValidationError = "Device Model is required."
                            draft.reportedProblem.isBlank() -> showValidationError = "Reported Problem is required."
                            else -> {
                                showValidationError = null
                                isSaving = true
                                onSaveTicket(draft) { ticket ->
                                    isSaving = false
                                    createdTicket = ticket
                                }
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("intake_save_ticket_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isSaving) "Creating Ticket…" else "Save Ticket & Generate QR", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (showSignatureDialog) {
        SignaturePadDialog(
            title = "Customer Intake Signature",
            subtitle = "Confirms device condition checklist and shop intake disclaimer.",
            onDismiss = { showSignatureDialog = false },
            onSignatureCaptured = { bmp ->
                showSignatureDialog = false
                scope.launch {
                    val relPath = mediaStorage.saveSignatureBitmap(bmp)
                    bmp.recycle()
                    if (relPath != null) {
                        draft = draft.copy(intakeSignaturePath = relPath)
                    }
                }
            }
        )
    }

    // Post-Save Instant Action Sheet per PRD 6.2
    createdTicket?.let { ticket ->
        ModalBottomSheet(
            onDismissRequest = {
                createdTicket = null
                onNavigateBack()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ticket ${ticket.ticketNumber} Created",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Device checked in as Received. Choose an instant handoff action:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        val id = ticket.id
                        createdTicket = null
                        onPrintIntakePdf(id)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Preview / Print / Share Intake Receipt (PDF)")
                }
                OutlinedButton(
                    onClick = {
                        val id = ticket.id
                        createdTicket = null
                        onPrintBagLabel(id)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Print Workbench Bag QR Label")
                }
                OutlinedButton(
                    onClick = {
                        val id = ticket.id
                        createdTicket = null
                        onSendIntakeUpdate(id)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Send Intake SMS / WhatsApp")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            createdTicket = null
                            onNavigateBack()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Back to Workbench")
                    }
                    TextButton(
                        onClick = {
                            val id = ticket.id
                            createdTicket = null
                            onOpenCreatedTicket(id)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open Ticket Details")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun IntakeSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(title = title, subtitle = subtitle)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
