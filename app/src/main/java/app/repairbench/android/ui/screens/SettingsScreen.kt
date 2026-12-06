package app.repairbench.android.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import app.repairbench.android.data.local.CatalogItemEntity
import app.repairbench.android.data.local.MessageTemplateEntity
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.data.local.UserSettings
import app.repairbench.android.domain.model.AppThemeMode
import app.repairbench.android.domain.model.BenchPresets
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.LineItemType
import app.repairbench.android.domain.model.StorageBreakdown
import app.repairbench.android.service.CustomerIntentHelper
import app.repairbench.android.service.MediaStorageService
import app.repairbench.android.ui.MainViewModel
import app.repairbench.android.ui.components.BenchDateFormatter
import app.repairbench.android.ui.components.SectionHeader
import app.repairbench.android.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    shopProfile: ShopProfileEntity,
    userSettings: UserSettings,
    catalogItems: List<CatalogItemEntity>,
    templates: List<MessageTemplateEntity>,
    storageBreakdown: StorageBreakdown,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { viewModel.refreshStorageBreakdown() }
    BackHandler(onBack = onNavigateBack)

    // Editable Shop Profile local state
    var shopName by remember(shopProfile) { mutableStateOf(shopProfile.shopName) }
    var phone by remember(shopProfile) { mutableStateOf(shopProfile.phone) }
    var emailOrWeb by remember(shopProfile) { mutableStateOf(shopProfile.emailOrWebsite) }
    var address by remember(shopProfile) { mutableStateOf(shopProfile.address) }
    var logoPath by remember(shopProfile) { mutableStateOf(shopProfile.logoPath) }
    var currencyCode by remember(shopProfile) { mutableStateOf(shopProfile.currencyCode) }
    var taxLabel by remember(shopProfile) { mutableStateOf(shopProfile.taxLabel) }
    var taxPctText by remember(shopProfile) {
        mutableStateOf(FinancialCalculator.formatTaxBps(shopProfile.defaultTaxRateBps).removeSuffix("%"))
    }
    var ticketPrefix by remember(shopProfile) { mutableStateOf(shopProfile.ticketPrefix) }
    var nextTicketNum by remember(shopProfile) { mutableStateOf(shopProfile.nextTicketNumber.toString()) }
    var intakeDisclaimer by remember(shopProfile) { mutableStateOf(shopProfile.intakeDisclaimer) }
    var warrantyTerms by remember(shopProfile) { mutableStateOf(shopProfile.warrantyTerms) }

    var showCatalogDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pruneMonths by remember { mutableIntStateOf(12) }
    var deleteLocalAfterPrune by remember { mutableStateOf(true) }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = viewModel.container.mediaStorage.saveShopLogo(uri)
                if (saved != null) logoPath = saved
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri) {}
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    val pruneArchiveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.archiveAndPruneOldPhotos(uri, pruneMonths, deleteLocalAfterPrune)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Backup") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. PORTABLE BACKUP & RESTORE
            item(key = "settings_backup") {
                SettingsCard(
                    title = "Portable Backup & Restore",
                    subtitle = "Zero lock-in: exports manifest, JSON tables, and media into .repairbench.zip"
                ) {
                    val lastBackupText = if (userSettings.lastBackupTimestamp > 0L) {
                        "Last backup: ${BenchDateFormatter.formatDateTime(userSettings.lastBackupTimestamp)}"
                    } else {
                        "No backup exported yet"
                    }
                    Text(lastBackupText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
                                backupExportLauncher.launch("RepairBench_Backup_${stamp}.repairbench.zip")
                            },
                            modifier = Modifier.weight(1f).testTag("settings_export_backup_button")
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export ZIP")
                        }
                        OutlinedButton(
                            onClick = {
                                backupRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                            },
                            modifier = Modifier.weight(1f).testTag("settings_restore_backup_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore ZIP")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Backup Reminder Cadence", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7 to "7d", 14 to "14d", 30 to "30d", 0 to "Off").forEach { (days, lbl) ->
                            FilterChip(
                                selected = userSettings.backupReminderDays == days,
                                onClick = { viewModel.setBackupReminderDays(days) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }

            // 2. APPEARANCE, CAMERA & PRIVACY
            item(key = "settings_privacy_theme") {
                SettingsCard(title = "Appearance, Camera & Security", subtitle = "Bench ergonomics & customer data protection") {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = userSettings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    ToggleRow(
                        title = "High-Resolution Photos (2560px)",
                        subtitle = "Recommended for micro-soldering / board inspection (default 1600px)",
                        checked = userSettings.highResPhotos,
                        onCheckedChange = { viewModel.setHighResPhotos(it) }
                    )
                    ToggleRow(
                        title = "Auto-Purge Unlock Passcodes on Delivery",
                        subtitle = "Automatically wipes customer PIN/pattern when ticket is marked Delivered",
                        checked = userSettings.autoPurgePasscodeOnDelivery,
                        onCheckedChange = { viewModel.setAutoPurgePasscode(it) }
                    )
                    ToggleRow(
                        title = "App Lock (Biometric / Device PIN)",
                        subtitle = "Require fingerprint, face, or device PIN when opening RepairBench",
                        checked = userSettings.biometricLockEnabled,
                        onCheckedChange = { viewModel.setBiometricLock(it) }
                    )

                    if (userSettings.biometricLockEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Text("Auto-Lock Timeout", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Immediate", 1 to "1 min", 5 to "5 min", 9999 to "Never").forEach { (min, lbl) ->
                                FilterChip(
                                    selected = userSettings.autoLockTimeoutMinutes == min,
                                    onClick = { viewModel.setAutoLockTimeout(min) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. SHOP PROFILE & PDF DEFAULTS
            item(key = "settings_shop_profile") {
                SettingsCard(title = "Shop Profile & Receipt Terms", subtitle = "Printed on PDFs, invoices, and workbench QR tags") {
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = { Text("Shop Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = emailOrWeb,
                            onValueChange = { emailOrWeb = it },
                            label = { Text("Email / Website") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            logoPath?.let { path ->
                                AsyncImage(
                                    model = viewModel.container.mediaStorage.resolveRelativePath(path),
                                    contentDescription = "Shop logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Text("Shop Logo", style = MaterialTheme.typography.titleSmall)
                        }
                        OutlinedButton(onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (logoPath != null) "Change Logo" else "Add Logo")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Currency", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BenchPresets.commonCurrencyCodes) { code ->
                            FilterChip(
                                selected = currencyCode == code,
                                onClick = { currencyCode = code },
                                label = { Text("$code (${FinancialCalculator.symbolFor(code)})") }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = taxLabel,
                            onValueChange = { taxLabel = it },
                            label = { Text("Tax Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = taxPctText,
                            onValueChange = { taxPctText = it },
                            label = { Text("Default Tax %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ticketPrefix,
                            onValueChange = { ticketPrefix = it },
                            label = { Text("Ticket Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nextTicketNum,
                            onValueChange = { nextTicketNum = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Next Counter") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = intakeDisclaimer,
                        onValueChange = { intakeDisclaimer = it },
                        label = { Text("Intake Disclaimer (Drop-Off PDF)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = warrantyTerms,
                        onValueChange = { warrantyTerms = it },
                        label = { Text("Warranty Terms (Final Invoice PDF)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            viewModel.saveShopProfile(
                                shopProfile.copy(
                                    id = 1,
                                    shopName = shopName.trim().ifBlank { "My Repair Bench" },
                                    phone = phone.trim(),
                                    emailOrWebsite = emailOrWeb.trim(),
                                    address = address.trim(),
                                    logoPath = logoPath,
                                    currencyCode = currencyCode,
                                    taxLabel = taxLabel.trim().ifBlank { "Tax" },
                                    defaultTaxRateBps = FinancialCalculator.parsePercentToBps(taxPctText) ?: 0,
                                    ticketPrefix = ticketPrefix.trim().ifBlank { "RB-" },
                                    nextTicketNumber = nextTicketNum.toIntOrNull()?.coerceAtLeast(1) ?: shopProfile.nextTicketNumber,
                                    intakeDisclaimer = intakeDisclaimer.trim(),
                                    warrantyTerms = warrantyTerms.trim()
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_shop_profile_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Shop Profile")
                    }
                }
            }

            // 4. PARTS & SERVICES CATALOG
            item(key = "settings_catalog") {
                SettingsCard(
                    title = "Parts & Services Catalog (${catalogItems.size})",
                    subtitle = "1-tap presets for ticket financials",
                    trailing = {
                        TextButton(onClick = { showCatalogDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add")
                        }
                    }
                ) {
                    catalogItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${LineItemType.fromString(item.itemType).label} • ${FinancialCalculator.formatMoney(item.defaultPriceMinor, shopProfile.currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteCatalogItem(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete catalog item", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 5. MESSAGE TEMPLATES
            item(key = "settings_templates") {
                SettingsCard(
                    title = "Message Templates (${templates.size})",
                    subtitle = "Placeholders: {customer_name}, {ticket_no}, {device}, {status}, {total}, {balance}, {shop_name}",
                    trailing = {
                        TextButton(onClick = { showTemplateDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Add")
                        }
                    }
                ) {
                    templates.forEach { tpl ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                                Text(tpl.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            IconButton(onClick = { viewModel.deleteMessageTemplate(tpl.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete template", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 6. STORAGE BREAKDOWN & SAFE MEDIA PRUNER
            item(key = "settings_storage") {
                SettingsCard(
                    title = "Storage Manager & Media Archival",
                    subtitle = "Total used: ${MediaStorageService.formatBytes(storageBreakdown.totalBytes)}"
                ) {
                    StorageStatRow("SQLite Database", storageBreakdown.databaseBytes)
                    StorageStatRow("Evidence Photos (${storageBreakdown.photoCount})", storageBreakdown.photosBytes)
                    StorageStatRow("Customer Signatures", storageBreakdown.signaturesBytes)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("Archive & Prune Old Completed Photos", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Exports photos from Delivered/Cancelled tickets older than selected months to an external ZIP, keeping all financial & ticket records intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6, 12, 24).forEach { m ->
                            FilterChip(selected = pruneMonths == m, onClick = { pruneMonths = m }, label = { Text("${m}m+") })
                        }
                    }
                    ToggleRow(
                        title = "Delete local photos after ZIP archive",
                        subtitle = "Frees device storage immediately after archiving",
                        checked = deleteLocalAfterPrune,
                        onCheckedChange = { deleteLocalAfterPrune = it }
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { pruneArchiveLauncher.launch("RepairBench_PhotoArchive_${pruneMonths}m.zip") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export & Prune Old Photos")
                    }
                }
            }

            // 7. PRIVACY, ZERO-TELEMETRY & ABOUT
            item(key = "settings_about") {
                SettingsCard(
                    title = "Open Source & Zero-Telemetry Guarantee",
                    subtitle = "RepairBench v1.0.0 • GNU GPLv3 • Zero INTERNET Permission"
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = "No ads, no accounts, no analytics, and no remote crash SDKs.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val logFile = viewModel.container.backupService.generateRedactedDebugLogFile()
                                CustomerIntentHelper.shareDebugLog(context, logFile)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Redacted Debug Log")
                    }
                }
            }
        }
    }

    // Restore Confirmation Dialog
    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Restore Portable Backup?") },
            text = {
                Text("This verifies manifest SHA-256 checksums and replaces your current local database and media with the selected .repairbench.zip archive. Automatic safety rollback protects against mid-restore errors.")
            },
            confirmButton = {
                Button(onClick = {
                    pendingRestoreUri = null
                    viewModel.restoreBackup(uri) {}
                }) { Text("Verify & Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancel") }
            }
        )
    }

    if (showCatalogDialog) {
        AddCatalogItemDialog(
            currencyCode = shopProfile.currencyCode,
            onDismiss = { showCatalogDialog = false },
            onSave = { item ->
                viewModel.saveCatalogItem(item)
                showCatalogDialog = false
            }
        )
    }

    if (showTemplateDialog) {
        AddMessageTemplateDialog(
            onDismiss = { showTemplateDialog = false },
            onSave = { tpl ->
                viewModel.saveMessageTemplate(tpl)
                showTemplateDialog = false
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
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
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StorageStatRow(label: String, bytes: Long) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = MediaStorageService.formatBytes(bytes),
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AddCatalogItemDialog(
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (CatalogItemEntity) -> Unit
) {
    var type by remember { mutableStateOf(LineItemType.LABOR) }
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Catalog Preset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LineItemType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU / Code (opt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cost,
                        onValueChange = { cost = it },
                        label = { Text("Internal Cost") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Price ($currencyCode) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            val pMinor = FinancialCalculator.parseMajorToMinor(price, currencyCode)
            Button(
                enabled = name.isNotBlank() && pMinor != null,
                onClick = {
                    val price = pMinor ?: return@Button
                    onSave(
                        CatalogItemEntity(
                            itemType = type.name,
                            name = name.trim(),
                            partSku = sku.trim().ifBlank { null },
                            defaultCostMinor = FinancialCalculator.parseMajorToMinor(cost, currencyCode),
                            defaultPriceMinor = price
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddMessageTemplateDialog(
    onDismiss: () -> Unit,
    onSave: (MessageTemplateEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var body by remember {
        mutableStateOf("Hi {customer_name}, update for your {device} (#{ticket_no}): status is {status}. Balance: {balance}. — {shop_name}")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Message Template") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Template Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message Body *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && body.isNotBlank(),
                onClick = { onSave(MessageTemplateEntity(name = name.trim(), body = body.trim())) }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
