package app.repairbench.android.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.repairbench.android.data.local.CatalogItemEntity
import app.repairbench.android.data.local.CustomerEntity
import app.repairbench.android.data.local.MessageTemplateEntity
import app.repairbench.android.data.local.PaymentEntity
import app.repairbench.android.data.local.RepairTicketEntity
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.data.local.TicketPhotoEntity
import app.repairbench.android.data.local.UserSettings
import app.repairbench.android.domain.model.AppThemeMode
import app.repairbench.android.domain.model.ConditionState
import app.repairbench.android.domain.model.CustomerSummary
import app.repairbench.android.domain.model.LineItemType
import app.repairbench.android.domain.model.PasscodeType
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.domain.model.PdfDocumentType
import app.repairbench.android.domain.model.PdfPageFormat
import app.repairbench.android.domain.model.PhotoStage
import app.repairbench.android.domain.model.StorageBreakdown
import app.repairbench.android.domain.model.TicketDetailBundle
import app.repairbench.android.domain.model.TicketDraft
import app.repairbench.android.domain.model.TicketJsonCodec
import app.repairbench.android.domain.model.TicketListItem
import app.repairbench.android.domain.model.TicketSortOrder
import app.repairbench.android.domain.model.TicketStatus
import app.repairbench.android.service.BackupResult
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class WorkbenchFilterState(
    val searchQuery: String = "",
    val selectedStatus: TicketStatus? = null,
    val showArchived: Boolean = false,
    val onlyOverdue: Boolean = false,
    val onlyUnpaid: Boolean = false,
    val sortOrder: TicketSortOrder = TicketSortOrder.LAST_UPDATED
)

class MainViewModel(val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val prefs = container.preferences

    val userSettings: StateFlow<UserSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserSettings()
    )

    val shopProfile: StateFlow<ShopProfileEntity> = repo.observeShopProfile().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ShopProfileEntity()
    )

    val allTickets: StateFlow<List<TicketListItem>> = repo.observeAllTicketListItems().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val customerSummaries: StateFlow<List<CustomerSummary>> = repo.observeCustomerSummaries().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allCustomers: StateFlow<List<CustomerEntity>> = repo.observeAllCustomers().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allPayments: StateFlow<List<PaymentEntity>> = repo.observeAllPayments().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val catalogItems: StateFlow<List<CatalogItemEntity>> = repo.observeCatalogItems().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val messageTemplates: StateFlow<List<MessageTemplateEntity>> = repo.observeMessageTemplates().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val learnedBrands: StateFlow<List<String>> = repo.observeDistinctBrands().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val learnedModels: StateFlow<List<String>> = repo.observeDistinctModels().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _filterState = MutableStateFlow(WorkbenchFilterState())
    val filterState: StateFlow<WorkbenchFilterState> = _filterState.asStateFlow()

    private val _ftsMatchedIds = MutableStateFlow<Set<String>?>(null)

    private val _storageBreakdown = MutableStateFlow(StorageBreakdown(0, 0, 0, 0, 0))
    val storageBreakdown: StateFlow<StorageBreakdown> = _storageBreakdown.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    private var lastPausedAt: Long = 0L

    private val _backupBannerDismissed = MutableStateFlow(false)

    val shouldShowBackupBanner: StateFlow<Boolean> = combine(
        userSettings,
        allTickets,
        _backupBannerDismissed
    ) { settings, tickets, dismissed ->
        if (dismissed || tickets.isEmpty() || settings.backupReminderDays <= 0) return@combine false
        val intervalMs = settings.backupReminderDays * 24L * 60L * 60L * 1000L
        val overdueByTime = settings.lastBackupTimestamp == 0L ||
            (System.currentTimeMillis() - settings.lastBackupTimestamp) > intervalMs
        val overdueByCount = settings.ticketsSinceLastBackup >= 10
        overdueByTime || overdueByCount
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val filteredTickets: StateFlow<List<TicketListItem>> = combine(
        allTickets,
        _filterState,
        _ftsMatchedIds
    ) { tickets, filter, ftsIds ->
        val now = System.currentTimeMillis()
        val query = filter.searchQuery.trim().lowercase()

        tickets.filter { item ->
            val matchesArchive = when {
                filter.selectedStatus != null -> item.status == filter.selectedStatus
                filter.showArchived -> item.status.isTerminal
                else -> item.status.isActiveQueue
            }
            val matchesOverdue = !filter.onlyOverdue || item.isOverdue(now)
            val matchesUnpaid = !filter.onlyUnpaid || item.financials.balanceDueMinor > 0L
            val matchesSearch = if (query.isEmpty()) {
                true
            } else {
                val ftsHit = ftsIds != null && item.ticket.id in ftsIds
                val fallbackHit = item.ticket.ticketNumber.lowercase().contains(query) ||
                    item.deviceDisplayName.lowercase().contains(query) ||
                    (item.customer?.fullName?.lowercase()?.contains(query) == true) ||
                    (item.customer?.phonePrimary?.lowercase()?.contains(query) == true) ||
                    (item.ticket.imeiOrSerial?.lowercase()?.contains(query) == true) ||
                    item.ticket.reportedProblem.lowercase().contains(query)
                ftsHit || fallbackHit
            }
            matchesArchive && matchesOverdue && matchesUnpaid && matchesSearch
        }.let { list ->
            when (filter.sortOrder) {
                TicketSortOrder.LAST_UPDATED -> list.sortedByDescending { it.ticket.updatedAt }
                TicketSortOrder.PROMISED_DATE -> list.sortedWith(
                    compareBy<TicketListItem> { it.ticket.promisedAt ?: Long.MAX_VALUE }
                        .thenByDescending { it.ticket.updatedAt }
                )
                TicketSortOrder.CREATED_DATE -> list.sortedByDescending { it.ticket.createdAt }
                TicketSortOrder.TICKET_NUMBER -> list.sortedByDescending { it.ticket.ticketNumber }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repo.ensureDefaultsSeeded()
            refreshStorageBreakdown()
        }
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            _filterState.debounce(120).collect { f ->
                val q = f.searchQuery.trim()
                _ftsMatchedIds.value = if (q.isEmpty()) null else repo.searchTicketIdsFts(q)
            }
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun dismissBackupBanner() {
        _backupBannerDismissed.value = true
    }

    fun onAppPaused() {
        lastPausedAt = System.currentTimeMillis()
    }

    fun onAppResumed() {
        val settings = userSettings.value
        if (!settings.biometricLockEnabled) {
            _isLocked.value = false
            return
        }
        if (lastPausedAt == 0L) {
            _isLocked.value = true
            return
        }
        val elapsedMin = (System.currentTimeMillis() - lastPausedAt) / 60_000L
        if (settings.autoLockTimeoutMinutes == 0 || elapsedMin >= settings.autoLockTimeoutMinutes) {
            _isLocked.value = true
        }
    }

    fun unlockApp() {
        _isLocked.value = false
        lastPausedAt = System.currentTimeMillis()
    }

    // --- Workbench Filters ---
    fun setSearchQuery(q: String) { _filterState.value = _filterState.value.copy(searchQuery = q) }
    fun setSelectedStatus(status: TicketStatus?) { _filterState.value = _filterState.value.copy(selectedStatus = status) }
    fun setShowArchived(show: Boolean) { _filterState.value = _filterState.value.copy(showArchived = show, selectedStatus = null) }
    fun toggleOnlyOverdue() { _filterState.value = _filterState.value.copy(onlyOverdue = !_filterState.value.onlyOverdue) }
    fun toggleOnlyUnpaid() { _filterState.value = _filterState.value.copy(onlyUnpaid = !_filterState.value.onlyUnpaid) }
    fun setSortOrder(order: TicketSortOrder) { _filterState.value = _filterState.value.copy(sortOrder = order) }

    // --- Ticket Detail & Operations ---
    fun observeTicketDetail(ticketId: String): Flow<TicketDetailBundle?> = repo.observeTicketDetail(ticketId)

    suspend fun resolveQrToTicketId(raw: String): String? = repo.resolveQrToTicketId(raw)

    fun saveIntakeDraft(draft: TicketDraft) {
        viewModelScope.launch {
            prefs.saveIntakeDraft(TicketJsonCodec.encodeDraft(draft))
        }
    }

    fun clearIntakeDraft() {
        viewModelScope.launch { prefs.clearIntakeDraft() }
    }

    fun createTicket(draft: TicketDraft, onCreated: (RepairTicketEntity) -> Unit) {
        viewModelScope.launch {
            val ticket = repo.createTicketFromDraft(draft)
            refreshStorageBreakdown()
            onCreated(ticket)
        }
    }

    fun updateTicketStatus(ticketId: String, status: TicketStatus, note: String? = null) {
        viewModelScope.launch {
            repo.updateTicketStatus(ticketId, status, note)
            emitMessage("Ticket moved to ${status.label}")
        }
    }

    fun updateTicketOverview(
        ticketId: String,
        deviceBrand: String?,
        deviceModel: String,
        deviceColor: String?,
        imeiOrSerial: String?,
        reportedProblem: String,
        repairSummary: String?,
        conditionNotes: String?,
        conditionChecklist: Map<String, ConditionState>,
        accessories: List<String>,
        passcodeType: PasscodeType,
        passcodePlain: String?,
        promisedAt: Long?
    ) {
        viewModelScope.launch {
            repo.updateTicketOverview(
                ticketId, deviceBrand, deviceModel, deviceColor, imeiOrSerial,
                reportedProblem, repairSummary, conditionNotes, conditionChecklist,
                accessories, passcodeType, passcodePlain, promisedAt
            )
            emitMessage("Ticket details saved")
        }
    }

    fun purgePasscode(ticketId: String) {
        viewModelScope.launch {
            repo.purgeTicketPasscode(ticketId)
            emitMessage("Unlock credentials purged")
        }
    }

    fun saveTicketSignature(ticketId: String, isPickup: Boolean, relativePath: String) {
        viewModelScope.launch {
            repo.updateTicketSignature(ticketId, isPickup, relativePath)
            refreshStorageBreakdown()
            emitMessage(if (isPickup) "Pickup signature saved" else "Intake signature saved")
        }
    }

    fun addLineItem(
        ticketId: String,
        type: LineItemType,
        name: String,
        sku: String?,
        quantityHundredths: Int,
        unitCostMinor: Long?,
        unitPriceMinor: Long
    ) {
        viewModelScope.launch {
            repo.addLineItem(ticketId, type, name, sku, quantityHundredths, unitCostMinor, unitPriceMinor)
        }
    }

    fun deleteLineItem(ticketId: String, itemId: String) {
        viewModelScope.launch { repo.deleteLineItem(ticketId, itemId) }
    }

    fun updateTicketFinancialSettings(
        ticketId: String,
        estimateMinor: Long?,
        discountMinor: Long,
        taxEnabled: Boolean,
        taxRateBps: Int
    ) {
        viewModelScope.launch {
            repo.updateTicketFinancialSettings(ticketId, estimateMinor, discountMinor, taxEnabled, taxRateBps)
            emitMessage("Financial settings updated")
        }
    }

    fun recordPayment(
        ticketId: String,
        type: PaymentType,
        method: PaymentMethod,
        amountMinor: Long,
        referenceNote: String?
    ) {
        viewModelScope.launch {
            repo.recordPayment(ticketId, type, method, amountMinor, referenceNote)
            emitMessage("${type.label} recorded")
        }
    }

    fun deletePayment(ticketId: String, paymentId: String) {
        viewModelScope.launch { repo.deletePayment(ticketId, paymentId) }
    }

    fun addPhotosToTicket(ticketId: String, stage: PhotoStage, relativePaths: List<String>, caption: String? = null) {
        viewModelScope.launch {
            repo.addPhotosToTicket(ticketId, stage, relativePaths, caption)
            refreshStorageBreakdown()
            emitMessage("Added ${relativePaths.size} photo(s)")
        }
    }

    fun updatePhotoCaption(photo: TicketPhotoEntity, caption: String) {
        viewModelScope.launch { repo.updatePhotoCaption(photo, caption) }
    }

    fun deletePhoto(photo: TicketPhotoEntity) {
        viewModelScope.launch {
            repo.deletePhoto(photo)
            refreshStorageBreakdown()
            emitMessage("Photo removed")
        }
    }

    fun addInternalNote(ticketId: String, note: String) {
        viewModelScope.launch { repo.addInternalNote(ticketId, note) }
    }

    fun deleteTicket(ticketId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repo.deleteTicket(ticketId)
            refreshStorageBreakdown()
            emitMessage("Ticket deleted")
            onDeleted()
        }
    }

    // --- Customers ---
    fun saveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repo.upsertCustomer(customer)
            emitMessage("Customer saved")
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            val ok = repo.deleteCustomerIfNoTickets(customer)
            if (ok) emitMessage("Customer deleted")
            else emitMessage("Cannot delete customer with existing repair tickets")
        }
    }

    // --- Shop Profile, Catalog, Templates, Settings ---
    fun saveShopProfile(profile: ShopProfileEntity) {
        viewModelScope.launch {
            repo.saveShopProfile(profile)
            emitMessage("Shop profile updated")
        }
    }

    fun completeOnboarding(profile: ShopProfileEntity?) {
        viewModelScope.launch {
            if (profile != null) repo.saveShopProfile(profile)
            prefs.setOnboardingCompleted(true)
        }
    }

    fun saveCatalogItem(item: CatalogItemEntity) {
        viewModelScope.launch {
            repo.upsertCatalogItem(item)
            emitMessage("Catalog item saved")
        }
    }

    fun deleteCatalogItem(id: String) {
        viewModelScope.launch { repo.deleteCatalogItem(id) }
    }

    fun saveMessageTemplate(template: MessageTemplateEntity) {
        viewModelScope.launch {
            repo.upsertMessageTemplate(template)
            emitMessage("Message template saved")
        }
    }

    fun deleteMessageTemplate(id: String) {
        viewModelScope.launch { repo.deleteMessageTemplate(id) }
    }

    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { prefs.setThemeMode(mode) } }
    fun setHighResPhotos(enabled: Boolean) { viewModelScope.launch { prefs.setHighResPhotos(enabled) } }
    fun setAutoPurgePasscode(enabled: Boolean) { viewModelScope.launch { prefs.setAutoPurgePasscode(enabled) } }
    fun setBiometricLock(enabled: Boolean) { viewModelScope.launch { prefs.setBiometricLock(enabled) } }
    fun setAutoLockTimeout(minutes: Int) { viewModelScope.launch { prefs.setAutoLockTimeoutMinutes(minutes) } }
    fun setBackupReminderDays(days: Int) { viewModelScope.launch { prefs.setBackupReminderDays(days) } }

    // --- Backup, Restore, Exports, Storage ---
    fun refreshStorageBreakdown() {
        viewModelScope.launch {
            _storageBreakdown.value = repo.computeStorageBreakdown()
        }
    }

    fun exportBackup(uri: Uri, onDone: (BackupResult) -> Unit) {
        viewModelScope.launch {
            val res = container.backupService.exportPortableBackup(uri)
            emitMessage(res.message)
            onDone(res)
        }
    }

    fun restoreBackup(uri: Uri, onDone: (BackupResult) -> Unit) {
        viewModelScope.launch {
            val res = container.backupService.restorePortableBackup(uri)
            refreshStorageBreakdown()
            emitMessage(res.message)
            onDone(res)
        }
    }

    fun exportTicketsCsv(uri: Uri, fromMillis: Long?, toMillis: Long?) {
        viewModelScope.launch {
            val res = container.backupService.exportTicketsCsv(uri, fromMillis, toMillis)
            emitMessage(res.message)
        }
    }

    fun exportPaymentsCsv(uri: Uri, fromMillis: Long?, toMillis: Long?) {
        viewModelScope.launch {
            val res = container.backupService.exportPaymentsCsv(uri, fromMillis, toMillis)
            emitMessage(res.message)
        }
    }

    fun exportCustomersCsv(uri: Uri) {
        viewModelScope.launch {
            val res = container.backupService.exportCustomersCsv(uri)
            emitMessage(res.message)
        }
    }

    fun archiveAndPruneOldPhotos(uri: Uri, olderThanMonths: Int, deleteLocal: Boolean) {
        viewModelScope.launch {
            val res = container.backupService.archiveAndPruneOldPhotos(uri, olderThanMonths, deleteLocal)
            refreshStorageBreakdown()
            emitMessage(res.message)
        }
    }

    suspend fun generatePdfForTicket(
        ticketId: String,
        docType: PdfDocumentType,
        format: PdfPageFormat,
        includePhotos: Boolean
    ): File? {
        val bundle = repo.getTicketDetailOnce(ticketId) ?: return null
        val profile = repo.getShopProfile()
        return container.pdfService.generatePdf(bundle, profile, docType, format, includePhotos)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
