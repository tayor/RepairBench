package app.repairbench.android.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.domain.model.BenchPresets
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.service.MediaStorageService
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    initialProfile: ShopProfileEntity,
    mediaStorage: MediaStorageService,
    onComplete: (ShopProfileEntity?) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var shopName by remember { mutableStateOf(initialProfile.shopName) }
    var phone by remember { mutableStateOf(initialProfile.phone) }
    var address by remember { mutableStateOf(initialProfile.address) }
    var logoPath by remember { mutableStateOf(initialProfile.logoPath) }

    var currencyCode by remember { mutableStateOf(initialProfile.currencyCode) }
    var taxLabel by remember { mutableStateOf(initialProfile.taxLabel) }
    var taxPct by remember { mutableStateOf(FinancialCalculator.formatTaxBps(initialProfile.defaultTaxRateBps).removeSuffix("%")) }
    var ticketPrefix by remember { mutableStateOf(initialProfile.ticketPrefix) }
    var startNumber by remember { mutableStateOf(initialProfile.nextTicketNumber.toString()) }

    val scope = rememberCoroutineScope()
    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = mediaStorage.saveShopLogo(uri)
                if (saved != null) logoPath = saved
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Step ${step + 1} of 2",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TextButton(
                        onClick = { onComplete(null) },
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text("Skip for now")
                    }
                }

                Text(
                    text = if (step == 0) "Welcome to RepairBench" else "Financials & Ticket Numbering",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (step == 0) {
                        "Your offline-first electronics repair workbench. Set up your shop header for printed receipts and QR tags."
                    } else {
                        "Configure your local currency, optional tax default, and starting ticket number (useful if migrating from paper books)."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (step == 0) {
                    // Local-Only Notice Banner
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Column {
                                Text(
                                    text = "100% Offline • Zero Internet Permission",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "All tickets, customer records, and photos stay privately on this device. Export a portable .repairbench.zip backup anytime in Settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = { Text("Shop / Workbench Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_shop_name")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Shop Phone (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Shop Address (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            logoPath?.let { path ->
                                AsyncImage(
                                    model = mediaStorage.resolveRelativePath(path),
                                    contentDescription = "Shop logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column {
                                Text("Shop Logo (Optional)", style = MaterialTheme.typography.titleSmall)
                                Text("Printed at the top of PDF receipts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (logoPath != null) "Change" else "Pick Logo")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { step = 1 },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("onboarding_next_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Continue to Step 2")
                    }
                } else {
                    Text("Currency Code", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BenchPresets.commonCurrencyCodes) { code ->
                            FilterChip(
                                selected = currencyCode == code,
                                onClick = { currencyCode = code },
                                label = { Text("$code (${FinancialCalculator.symbolFor(code)})") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = taxLabel,
                            onValueChange = { taxLabel = it },
                            label = { Text("Tax Label") },
                            placeholder = { Text("VAT / GST / Tax") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = taxPct,
                            onValueChange = { taxPct = it },
                            label = { Text("Default Tax %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = ticketPrefix,
                            onValueChange = { ticketPrefix = it },
                            label = { Text("Ticket Prefix") },
                            placeholder = { Text("RB-") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startNumber,
                            onValueChange = { startNumber = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Starting Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { step = 0 },
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Back")
                        }
                        Button(
                            onClick = {
                                val nextSeq = startNumber.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                val taxBps = FinancialCalculator.parsePercentToBps(taxPct) ?: 0
                                val updated = initialProfile.copy(
                                    id = 1,
                                    shopName = shopName.trim().ifBlank { "My Repair Bench" },
                                    phone = phone.trim(),
                                    address = address.trim(),
                                    logoPath = logoPath,
                                    currencyCode = currencyCode,
                                    taxLabel = taxLabel.trim().ifBlank { "Tax" },
                                    defaultTaxRateBps = taxBps,
                                    ticketPrefix = ticketPrefix.trim().ifBlank { "RB-" },
                                    nextTicketNumber = nextSeq
                                )
                                onComplete(updated)
                            },
                            modifier = Modifier.weight(1.4f).height(52.dp).testTag("onboarding_finish_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Open Workbench")
                        }
                    }
                }
            }
        }
    }
}
