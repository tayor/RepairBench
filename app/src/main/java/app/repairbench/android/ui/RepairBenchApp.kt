package app.repairbench.android.ui

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.repairbench.android.domain.model.PhotoStage
import app.repairbench.android.domain.model.TicketDraft
import app.repairbench.android.domain.model.TicketJsonCodec
import app.repairbench.android.ui.components.EmptyStateCard
import app.repairbench.android.ui.screens.BurstCameraScreen
import app.repairbench.android.ui.screens.CustomersScreen
import app.repairbench.android.ui.screens.LedgerReportsScreen
import app.repairbench.android.ui.screens.OnboardingScreen
import app.repairbench.android.ui.screens.QrBarcodeScannerScreen
import app.repairbench.android.ui.screens.SettingsScreen
import app.repairbench.android.ui.screens.TicketDetailScreen
import app.repairbench.android.ui.screens.TicketIntakeScreen
import app.repairbench.android.ui.screens.WorkbenchScreen
import app.repairbench.android.ui.theme.RepairBenchTheme
import kotlinx.coroutines.launch

private object Routes {
    const val MAIN = "main"
    const val INTAKE = "intake"
    const val DETAIL = "detail/{ticketId}"
    const val SETTINGS = "settings"
    const val QR_SCAN = "qr_scan"
    const val IMEI_SCAN = "imei_scan"
    const val CAMERA_INTAKE = "camera_intake"
    const val CAMERA_TICKET = "camera_ticket/{ticketId}/{stage}"

    fun detail(ticketId: String) = "detail/$ticketId"
    fun cameraTicket(ticketId: String, stage: PhotoStage) = "camera_ticket/$ticketId/${stage.name}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepairBenchApp(
    viewModel: MainViewModel,
    incomingDeepLink: String?,
    onConsumeDeepLink: () -> Unit
) {
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val shopProfile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val allTickets by viewModel.allTickets.collectAsStateWithLifecycle()
    val filteredTickets by viewModel.filteredTickets.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val customerSummaries by viewModel.customerSummaries.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val allPayments by viewModel.allPayments.collectAsStateWithLifecycle()
    val catalogItems by viewModel.catalogItems.collectAsStateWithLifecycle()
    val templates by viewModel.messageTemplates.collectAsStateWithLifecycle()
    val learnedBrands by viewModel.learnedBrands.collectAsStateWithLifecycle()
    val learnedModels by viewModel.learnedModels.collectAsStateWithLifecycle()
    val storageBreakdown by viewModel.storageBreakdown.collectAsStateWithLifecycle()
    val showBackupBanner by viewModel.shouldShowBackupBanner.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingScannedImei by remember { mutableStateOf<String?>(null) }
    var pendingIntakePhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingDetailAutoAction by remember { mutableStateOf<String?>(null) }
    var qrScanError by remember { mutableStateOf<String?>(null) }
    var tabletSelectedTicketId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(incomingDeepLink) {
        if (!incomingDeepLink.isNullOrBlank()) {
            val resolved = viewModel.resolveQrToTicketId(incomingDeepLink)
            onConsumeDeepLink()
            if (resolved != null) {
                tabletSelectedTicketId = resolved
                navController.navigate(Routes.detail(resolved))
            } else {
                viewModel.emitMessage("Ticket from QR link was not found on this device")
            }
        }
    }

    RepairBenchTheme(themeMode = userSettings.themeMode) {
        if (isLocked && userSettings.biometricLockEnabled) {
            AppLockGateScreen(onUnlocked = { viewModel.unlockApp() })
            return@RepairBenchTheme
        }

        if (!userSettings.onboardingCompleted) {
            OnboardingScreen(
                initialProfile = shopProfile,
                mediaStorage = viewModel.container.mediaStorage,
                onComplete = { updated -> viewModel.completeOnboarding(updated) }
            )
            return@RepairBenchTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            NavHost(
                navController = navController,
                startDestination = Routes.MAIN
            ) {
                composable(Routes.MAIN) {
                    var selectedNavIndex by rememberSaveable { mutableIntStateOf(0) }

                    val openTicket: (String) -> Unit = { id ->
                        if (isWideScreen && selectedNavIndex == 0) {
                            tabletSelectedTicketId = id
                        } else {
                            navController.navigate(Routes.detail(id))
                        }
                    }

                    val navItems = listOf(
                        Triple("Workbench", Icons.Rounded.WorkOutline, "nav_workbench"),
                        Triple("Customers", Icons.Rounded.People, "nav_customers"),
                        Triple("Ledger", Icons.AutoMirrored.Rounded.ReceiptLong, "nav_ledger")
                    )

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Build,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column {
                                            Text(
                                                text = shopProfile.shopName.ifBlank { "RepairBench" },
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "100% Offline • Local Workbench",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = {
                                            qrScanError = null
                                            navController.navigate(Routes.QR_SCAN)
                                        },
                                        modifier = Modifier.testTag("top_scan_qr_button")
                                    ) {
                                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan Ticket QR Code")
                                    }
                                    IconButton(
                                        onClick = { navController.navigate(Routes.SETTINGS) },
                                        modifier = Modifier.testTag("top_settings_button")
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "Settings and Backup")
                                    }
                                }
                            )
                        },
                        floatingActionButton = {
                            if (selectedNavIndex == 0) {
                                ExtendedFloatingActionButton(
                                    onClick = { navController.navigate(Routes.INTAKE) },
                                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    text = { Text("New Ticket") },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_new_ticket")
                                )
                            }
                        },
                        bottomBar = {
                            if (!isWideScreen) {
                                Column {
                                    HorizontalDivider(
                                        thickness = 0.75.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    )
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        tonalElevation = 0.dp
                                    ) {
                                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                                            NavigationBarItem(
                                                selected = selectedNavIndex == idx,
                                                onClick = { selectedNavIndex = idx },
                                                icon = { Icon(icon, contentDescription = label) },
                                                label = { Text(label) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.testTag(tag)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isWideScreen) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Spacer(Modifier.height(8.dp))
                                    navItems.forEachIndexed { idx, (label, icon, tag) ->
                                        NavigationRailItem(
                                            selected = selectedNavIndex == idx,
                                            onClick = { selectedNavIndex = idx },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag(tag)
                                        )
                                    }
                                }
                                VerticalDivider()
                            }

                            when (selectedNavIndex) {
                                0 -> {
                                    if (isWideScreen) {
                                        // Canonical Tablet Two-Pane List-Detail Workbench Layout
                                        WorkbenchScreen(
                                            allTickets = allTickets,
                                            filteredTickets = filteredTickets,
                                            filterState = filterState,
                                            currencyCode = shopProfile.currencyCode,
                                            showBackupBanner = showBackupBanner,
                                            selectedTicketId = tabletSelectedTicketId,
                                            onSearchChange = viewModel::setSearchQuery,
                                            onSelectStatus = viewModel::setSelectedStatus,
                                            onToggleArchived = viewModel::setShowArchived,
                                            onToggleOverdue = viewModel::toggleOnlyOverdue,
                                            onToggleUnpaid = viewModel::toggleOnlyUnpaid,
                                            onSortChange = viewModel::setSortOrder,
                                            onOpenTicket = openTicket,
                                            onNewTicket = { navController.navigate(Routes.INTAKE) },
                                            onBackupNow = { navController.navigate(Routes.SETTINGS) },
                                            onDismissBackupBanner = viewModel::dismissBackupBanner,
                                            modifier = Modifier.weight(0.45f).fillMaxHeight()
                                        )
                                        VerticalDivider()
                                        Box(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                                            val activeId = tabletSelectedTicketId ?: filteredTickets.firstOrNull()?.ticket?.id
                                            if (activeId != null) {
                                                TicketDetailScreen(
                                                    ticketId = activeId,
                                                    viewModel = viewModel,
                                                    shopProfile = shopProfile,
                                                    catalogItems = catalogItems,
                                                    templates = templates,
                                                    highResPhotos = userSettings.highResPhotos,
                                                    showBackButton = false,
                                                    onOpenCameraForStage = { stage ->
                                                        navController.navigate(Routes.cameraTicket(activeId, stage))
                                                    },
                                                    onNavigateBack = { tabletSelectedTicketId = null }
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier.fillMaxSize().padding(32.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    EmptyStateCard(
                                                        icon = Icons.Rounded.WorkOutline,
                                                        title = "Select a Ticket",
                                                        description = "Choose a repair ticket on the left pane or tap New Ticket to check in a device."
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        WorkbenchScreen(
                                            allTickets = allTickets,
                                            filteredTickets = filteredTickets,
                                            filterState = filterState,
                                            currencyCode = shopProfile.currencyCode,
                                            showBackupBanner = showBackupBanner,
                                            selectedTicketId = null,
                                            onSearchChange = viewModel::setSearchQuery,
                                            onSelectStatus = viewModel::setSelectedStatus,
                                            onToggleArchived = viewModel::setShowArchived,
                                            onToggleOverdue = viewModel::toggleOnlyOverdue,
                                            onToggleUnpaid = viewModel::toggleOnlyUnpaid,
                                            onSortChange = viewModel::setSortOrder,
                                            onOpenTicket = openTicket,
                                            onNewTicket = { navController.navigate(Routes.INTAKE) },
                                            onBackupNow = { navController.navigate(Routes.SETTINGS) },
                                            onDismissBackupBanner = viewModel::dismissBackupBanner,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                1 -> CustomersScreen(
                                    customers = customerSummaries,
                                    allTickets = allTickets,
                                    currencyCode = shopProfile.currencyCode,
                                    onSaveCustomer = viewModel::saveCustomer,
                                    onDeleteCustomer = viewModel::deleteCustomer,
                                    onOpenTicket = { id -> navController.navigate(Routes.detail(id)) },
                                    modifier = Modifier.fillMaxSize()
                                )
                                2 -> LedgerReportsScreen(
                                    allTickets = allTickets,
                                    allPayments = allPayments,
                                    currencyCode = shopProfile.currencyCode,
                                    onExportTicketsCsv = viewModel::exportTicketsCsv,
                                    onExportPaymentsCsv = viewModel::exportPaymentsCsv,
                                    onExportCustomersCsv = viewModel::exportCustomersCsv,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                composable(Routes.INTAKE) {
                    val savedDraft = remember {
                        TicketJsonCodec.decodeDraft(userSettings.intakeDraftJson) ?: TicketDraft()
                    }
                    TicketIntakeScreen(
                        initialDraft = savedDraft,
                        customers = allCustomers,
                        learnedBrands = learnedBrands,
                        learnedModels = learnedModels,
                        currencyCode = shopProfile.currencyCode,
                        highResPhotos = userSettings.highResPhotos,
                        mediaStorage = viewModel.container.mediaStorage,
                        scannedImeiResult = pendingScannedImei,
                        capturedPhotoPaths = pendingIntakePhotos,
                        onConsumeExternalResults = {
                            pendingScannedImei = null
                            pendingIntakePhotos = emptyList()
                        },
                        onDraftChanged = viewModel::saveIntakeDraft,
                        onClearDraft = viewModel::clearIntakeDraft,
                        onScanImeiBarcode = { navController.navigate(Routes.IMEI_SCAN) },
                        onOpenBurstCamera = { navController.navigate(Routes.CAMERA_INTAKE) },
                        onSaveTicket = { draft, cb -> viewModel.createTicket(draft, cb) },
                        onOpenCreatedTicket = { id ->
                            navController.popBackStack()
                            navController.navigate(Routes.detail(id))
                        },
                        onPrintIntakePdf = { id ->
                            pendingDetailAutoAction = "pdf_intake"
                            navController.popBackStack()
                            navController.navigate(Routes.detail(id))
                        },
                        onPrintBagLabel = { id ->
                            pendingDetailAutoAction = "pdf_label"
                            navController.popBackStack()
                            navController.navigate(Routes.detail(id))
                        },
                        onSendIntakeUpdate = { id ->
                            pendingDetailAutoAction = "message"
                            navController.popBackStack()
                            navController.navigate(Routes.detail(id))
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("ticketId") { type = NavType.StringType })
                ) { backStack ->
                    val ticketId = backStack.arguments?.getString("ticketId") ?: return@composable
                    TicketDetailScreen(
                        ticketId = ticketId,
                        viewModel = viewModel,
                        shopProfile = shopProfile,
                        catalogItems = catalogItems,
                        templates = templates,
                        highResPhotos = userSettings.highResPhotos,
                        initialAutoAction = pendingDetailAutoAction,
                        onConsumeAutoAction = { pendingDetailAutoAction = null },
                        onOpenCameraForStage = { stage ->
                            navController.navigate(Routes.cameraTicket(ticketId, stage))
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        viewModel = viewModel,
                        shopProfile = shopProfile,
                        userSettings = userSettings,
                        catalogItems = catalogItems,
                        templates = templates,
                        storageBreakdown = storageBreakdown,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.QR_SCAN) {
                    QrBarcodeScannerScreen(
                        title = "Scan Ticket QR",
                        subtitle = "Point at RepairBench receipt or bag label",
                        qrOnly = true,
                        errorMessage = qrScanError,
                        onCodeDetected = { raw ->
                            scope.launch {
                                val resolvedId = viewModel.resolveQrToTicketId(raw)
                                if (resolvedId != null) {
                                    qrScanError = null
                                    navController.popBackStack()
                                    navController.navigate(Routes.detail(resolvedId))
                                } else {
                                    qrScanError = "No local ticket matches \"$raw\"."
                                }
                            }
                        },
                        onCancel = { navController.popBackStack() }
                    )
                }

                composable(Routes.IMEI_SCAN) {
                    QrBarcodeScannerScreen(
                        title = "Scan IMEI / Serial",
                        subtitle = "Align 1D barcode or QR from SIM tray / box",
                        qrOnly = false,
                        onCodeDetected = { code ->
                            pendingScannedImei = code
                            navController.popBackStack()
                        },
                        onCancel = { navController.popBackStack() }
                    )
                }

                composable(Routes.CAMERA_INTAKE) {
                    BurstCameraScreen(
                        title = "Intake Photos (Before)",
                        highResPhotos = userSettings.highResPhotos,
                        mediaStorage = viewModel.container.mediaStorage,
                        onDone = { paths ->
                            pendingIntakePhotos = paths
                            navController.popBackStack()
                        },
                        onCancel = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.CAMERA_TICKET,
                    arguments = listOf(
                        navArgument("ticketId") { type = NavType.StringType },
                        navArgument("stage") { type = NavType.StringType }
                    )
                ) { backStack ->
                    val ticketId = backStack.arguments?.getString("ticketId") ?: return@composable
                    val stage = PhotoStage.fromString(backStack.arguments?.getString("stage"))
                    BurstCameraScreen(
                        title = "${stage.label} Photos",
                        highResPhotos = userSettings.highResPhotos,
                        mediaStorage = viewModel.container.mediaStorage,
                        onDone = { paths ->
                            viewModel.addPhotosToTicket(ticketId, stage, paths)
                            navController.popBackStack()
                        },
                        onCancel = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppLockGateScreen(
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var statusMessage by remember { mutableStateOf("Authenticate to access your workbench records.") }

    fun launchPrompt() {
        if (activity == null) {
            onUnlocked()
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            onUnlocked()
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    statusMessage = errString.toString()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock RepairBench")
            .setSubtitle("Verify your identity to view customer tickets")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(Unit) { launchPrompt() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = "Locked",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text("RepairBench Locked", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            Button(onClick = { launchPrompt() }) {
                Text("Unlock with Biometric / PIN")
            }
        }
    }
}
