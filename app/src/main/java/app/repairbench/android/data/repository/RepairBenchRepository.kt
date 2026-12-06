package app.repairbench.android.data.repository

import android.content.Context
import androidx.room.withTransaction
import app.repairbench.android.data.local.AppPreferences
import app.repairbench.android.data.local.CatalogItemEntity
import app.repairbench.android.data.local.CustomerEntity
import app.repairbench.android.data.local.LineItemEntity
import app.repairbench.android.data.local.MessageTemplateEntity
import app.repairbench.android.data.local.PaymentEntity
import app.repairbench.android.data.local.RepairBenchDatabase
import app.repairbench.android.data.local.RepairTicketEntity
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.data.local.TicketEventEntity
import app.repairbench.android.data.local.TicketFtsEntity
import app.repairbench.android.data.local.TicketPhotoEntity
import app.repairbench.android.data.security.PasscodeCrypto
import app.repairbench.android.domain.model.ConditionState
import app.repairbench.android.domain.model.CustomerSummary
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.LineItemInput
import app.repairbench.android.domain.model.LineItemType
import app.repairbench.android.domain.model.PasscodeType
import app.repairbench.android.domain.model.PaymentInput
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.domain.model.PhotoStage
import app.repairbench.android.domain.model.StorageBreakdown
import app.repairbench.android.domain.model.TicketDetailBundle
import app.repairbench.android.domain.model.TicketDraft
import app.repairbench.android.domain.model.TicketEventType
import app.repairbench.android.domain.model.TicketJsonCodec
import app.repairbench.android.domain.model.TicketListItem
import app.repairbench.android.domain.model.TicketStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class RepairBenchRepository(
    private val context: Context,
    private val db: RepairBenchDatabase,
    private val prefs: AppPreferences
) {
    private val customerDao = db.customerDao()
    private val ticketDao = db.ticketDao()
    private val ftsDao = db.ticketFtsDao()
    private val lineItemDao = db.lineItemDao()
    private val paymentDao = db.paymentDao()
    private val photoDao = db.ticketPhotoDao()
    private val eventDao = db.ticketEventDao()
    private val shopProfileDao = db.shopProfileDao()
    private val catalogDao = db.catalogItemDao()
    private val templateDao = db.messageTemplateDao()

    val mediaRootDir: File
        get() = File(context.filesDir, "media").apply { mkdirs() }

    fun resolveMediaFile(relativePath: String): File {
        val clean = relativePath.removePrefix("media/")
        return File(mediaRootDir, clean)
    }

    suspend fun ensureDefaultsSeeded() = withContext(Dispatchers.IO) {
        if (shopProfileDao.getProfile() == null) {
            shopProfileDao.upsert(
                ShopProfileEntity(
                    id = 1,
                    currencyCode = RepairBenchDatabase.defaultCurrencyCode()
                )
            )
        }
        if (templateDao.getAll().isEmpty()) {
            templateDao.insertAll(RepairBenchDatabase.defaultTemplates())
        }
        if (catalogDao.getAll().isEmpty()) {
            catalogDao.insertAll(RepairBenchDatabase.defaultCatalogItems())
        }
    }

    fun observeShopProfile(): Flow<ShopProfileEntity> =
        shopProfileDao.observeProfile().map { it ?: ShopProfileEntity(currencyCode = RepairBenchDatabase.defaultCurrencyCode()) }

    suspend fun getShopProfile(): ShopProfileEntity =
        shopProfileDao.getProfile() ?: ShopProfileEntity(currencyCode = RepairBenchDatabase.defaultCurrencyCode())

    suspend fun saveShopProfile(profile: ShopProfileEntity) = withContext(Dispatchers.IO) {
        shopProfileDao.upsert(profile.copy(id = 1))
    }

    fun observeAllTicketListItems(): Flow<List<TicketListItem>> = combine(
        ticketDao.observeAll(),
        customerDao.observeAll(),
        lineItemDao.observeAll(),
        paymentDao.observeAll(),
        photoDao.observeAll()
    ) { tickets, customers, lineItems, payments, photos ->
        val customerMap = customers.associateBy { it.id }
        val lineMap = lineItems.groupBy { it.ticketId }
        val payMap = payments.groupBy { it.ticketId }
        val photoMap = photos.groupBy { it.ticketId }

        tickets.map { t ->
            val items = lineMap[t.id].orEmpty().map {
                LineItemInput(it.quantityHundredths, it.unitPriceMinor, it.unitCostMinor)
            }
            val pays = payMap[t.id].orEmpty().map {
                PaymentInput(PaymentType.fromString(it.paymentType), it.amountMinor)
            }
            val financials = FinancialCalculator.calculate(
                items = items,
                payments = pays,
                discountMinor = t.discountMinor,
                taxRateBps = t.taxRateBps,
                taxEnabled = t.taxEnabled,
                fallbackEstimateMinor = t.estimateMinor
            )
            TicketListItem(
                ticket = t,
                customer = customerMap[t.customerId],
                financials = financials,
                photoCount = photoMap[t.id]?.size ?: 0
            )
        }
    }

    fun observeTicketDetail(ticketId: String): Flow<TicketDetailBundle?> = combine(
        ticketDao.observeById(ticketId),
        customerDao.observeAll(),
        lineItemDao.observeForTicket(ticketId),
        paymentDao.observeForTicket(ticketId),
        photoDao.observeForTicket(ticketId),
        eventDao.observeForTicket(ticketId)
    ) { arr ->
        val ticket = arr[0] as? RepairTicketEntity ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        val customers = arr[1] as List<CustomerEntity>
        @Suppress("UNCHECKED_CAST")
        val lineItems = arr[2] as List<LineItemEntity>
        @Suppress("UNCHECKED_CAST")
        val payments = arr[3] as List<PaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val photos = arr[4] as List<TicketPhotoEntity>
        @Suppress("UNCHECKED_CAST")
        val events = arr[5] as List<TicketEventEntity>

        val customer = customers.firstOrNull { it.id == ticket.customerId }
            ?: CustomerEntity(id = ticket.customerId, fullName = "Unknown Customer")

        val financials = FinancialCalculator.calculate(
            items = lineItems.map { LineItemInput(it.quantityHundredths, it.unitPriceMinor, it.unitCostMinor) },
            payments = payments.map { PaymentInput(PaymentType.fromString(it.paymentType), it.amountMinor) },
            discountMinor = ticket.discountMinor,
            taxRateBps = ticket.taxRateBps,
            taxEnabled = ticket.taxEnabled,
            fallbackEstimateMinor = ticket.estimateMinor
        )

        TicketDetailBundle(
            ticket = ticket,
            customer = customer,
            lineItems = lineItems,
            payments = payments,
            photos = photos,
            events = events,
            financials = financials,
            accessories = TicketJsonCodec.decodeAccessories(ticket.accessoriesJson),
            conditionChecklist = TicketJsonCodec.decodeChecklist(ticket.conditionChecklistJson),
            decryptedPasscode = PasscodeCrypto.decrypt(ticket.passcodeValue)
        )
    }

    suspend fun getTicketDetailOnce(ticketId: String): TicketDetailBundle? = withContext(Dispatchers.IO) {
        val ticket = ticketDao.getById(ticketId) ?: return@withContext null
        val customer = customerDao.getById(ticket.customerId)
            ?: CustomerEntity(id = ticket.customerId, fullName = "Unknown Customer")
        val lineItems = lineItemDao.getForTicket(ticketId)
        val payments = paymentDao.getForTicket(ticketId)
        val photos = photoDao.getForTicket(ticketId)
        val events = eventDao.getForTicket(ticketId)
        val financials = FinancialCalculator.calculate(
            items = lineItems.map { LineItemInput(it.quantityHundredths, it.unitPriceMinor, it.unitCostMinor) },
            payments = payments.map { PaymentInput(PaymentType.fromString(it.paymentType), it.amountMinor) },
            discountMinor = ticket.discountMinor,
            taxRateBps = ticket.taxRateBps,
            taxEnabled = ticket.taxEnabled,
            fallbackEstimateMinor = ticket.estimateMinor
        )
        TicketDetailBundle(
            ticket = ticket,
            customer = customer,
            lineItems = lineItems,
            payments = payments,
            photos = photos,
            events = events,
            financials = financials,
            accessories = TicketJsonCodec.decodeAccessories(ticket.accessoriesJson),
            conditionChecklist = TicketJsonCodec.decodeChecklist(ticket.conditionChecklistJson),
            decryptedPasscode = PasscodeCrypto.decrypt(ticket.passcodeValue)
        )
    }

    fun observeCustomerSummaries(): Flow<List<CustomerSummary>> = combine(
        customerDao.observeAll(),
        observeAllTicketListItems()
    ) { customers, tickets ->
        val ticketsByCustomer = tickets.groupBy { it.ticket.customerId }
        customers.map { c ->
            val list = ticketsByCustomer[c.id].orEmpty()
            CustomerSummary(
                customer = c,
                ticketCount = list.size,
                activeTicketCount = list.count { it.status.isActiveQueue },
                totalSpentMinor = list.sumOf { it.financials.netPaidMinor },
                totalBalanceDueMinor = list.sumOf { it.financials.balanceDueMinor.coerceAtLeast(0L) },
                lastVisitAt = list.maxOfOrNull { it.ticket.createdAt }
            )
        }
    }

    fun observeAllCustomers(): Flow<List<CustomerEntity>> = customerDao.observeAll()
    fun observeDistinctBrands(): Flow<List<String>> = ticketDao.observeDistinctBrands()
    fun observeDistinctModels(): Flow<List<String>> = ticketDao.observeDistinctModels()
    fun observeCatalogItems(): Flow<List<CatalogItemEntity>> = catalogDao.observeAll()
    fun observeMessageTemplates(): Flow<List<MessageTemplateEntity>> = templateDao.observeAll()
    fun observeAllPayments(): Flow<List<PaymentEntity>> = paymentDao.observeAll()

    suspend fun searchTicketIdsFts(rawQuery: String): Set<String> = withContext(Dispatchers.IO) {
        val tokens = rawQuery.trim()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^\\p{L}\\p{N}_-]"), "") }
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return@withContext emptySet()
        val ftsQuery = tokens.joinToString(" ") { "$it*" }
        return@withContext try {
            ftsDao.searchTicketIds(ftsQuery).toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun resolveQrToTicketId(rawQr: String): String? = withContext(Dispatchers.IO) {
        val trimmed = rawQr.trim()
        // Expected: repairbench://ticket/RB-0142?id=8f3a9c12
        if (trimmed.startsWith("repairbench://ticket/", ignoreCase = true)) {
            val rest = trimmed.substringAfter("repairbench://ticket/")
            val ticketNumberPart = rest.substringBefore("?").trim()
            val idPrefix = if (rest.contains("id=")) {
                rest.substringAfter("id=").substringBefore("&").trim()
            } else {
                ""
            }
            if (idPrefix.isNotBlank()) {
                ticketDao.getByIdPrefix(idPrefix)?.let { return@withContext it.id }
            }
            if (ticketNumberPart.isNotBlank()) {
                ticketDao.getByTicketNumber(ticketNumberPart)?.let { return@withContext it.id }
            }
        }
        // Fallback: direct ticket number or UUID
        ticketDao.getByTicketNumber(trimmed)?.let { return@withContext it.id }
        ticketDao.getById(trimmed)?.let { return@withContext it.id }
        null
    }

    suspend fun createTicketFromDraft(draft: TicketDraft): RepairTicketEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val profile = getShopProfile()
        val currency = profile.currencyCode

        val estimateMinor = FinancialCalculator.parseMajorToMinor(draft.estimateText, currency)
        val depositMinor = FinancialCalculator.parseMajorToMinor(draft.depositText, currency)?.takeIf { it > 0L }

        val accessories = buildList {
            addAll(draft.selectedAccessories)
            if (draft.customAccessoryNote.isNotBlank()) {
                add(draft.customAccessoryNote.trim())
            }
        }

        val createdTicket = db.withTransaction {
            val customer = if (draft.selectedCustomerId != null) {
                val existing = customerDao.getById(draft.selectedCustomerId)
                if (existing != null) {
                    val updated = existing.copy(
                        fullName = draft.customerName.trim().ifBlank { existing.fullName },
                        phonePrimary = draft.customerPhone.trim().ifBlank { existing.phonePrimary },
                        phoneSecondary = draft.customerSecondaryPhone.trim().ifBlank { existing.phoneSecondary },
                        email = draft.customerEmail.trim().ifBlank { existing.email },
                        notes = draft.customerNotes.trim().ifBlank { existing.notes },
                        updatedAt = now
                    )
                    customerDao.upsert(updated)
                    updated
                } else {
                    CustomerEntity(
                        fullName = draft.customerName.trim(),
                        phonePrimary = draft.customerPhone.trim(),
                        phoneSecondary = draft.customerSecondaryPhone.trim().ifBlank { null },
                        email = draft.customerEmail.trim().ifBlank { null },
                        notes = draft.customerNotes.trim().ifBlank { null },
                        createdAt = now,
                        updatedAt = now
                    ).also { customerDao.upsert(it) }
                }
            } else {
                CustomerEntity(
                    fullName = draft.customerName.trim(),
                    phonePrimary = draft.customerPhone.trim(),
                    phoneSecondary = draft.customerSecondaryPhone.trim().ifBlank { null },
                    email = draft.customerEmail.trim().ifBlank { null },
                    notes = draft.customerNotes.trim().ifBlank { null },
                    createdAt = now,
                    updatedAt = now
                ).also { customerDao.upsert(it) }
            }

            // Generate sequential unique ticket number
            var seq = profile.nextTicketNumber.coerceAtLeast(1)
            var ticketNo = formatTicketNumber(profile.ticketPrefix, seq)
            while (ticketDao.getByTicketNumber(ticketNo) != null) {
                seq++
                ticketNo = formatTicketNumber(profile.ticketPrefix, seq)
            }
            shopProfileDao.updateNextTicketNumber(seq + 1)

            val encryptedPasscode = if (draft.passcodeType != PasscodeType.NONE && draft.passcodeValue.isNotBlank()) {
                PasscodeCrypto.encrypt(draft.passcodeValue.trim())
            } else {
                null
            }

            val ticket = RepairTicketEntity(
                id = UUID.randomUUID().toString(),
                ticketNumber = ticketNo,
                customerId = customer.id,
                status = TicketStatus.RECEIVED.name,
                priority = draft.priority.name,
                deviceCategory = draft.deviceCategory.name,
                deviceBrand = draft.deviceBrand.trim().ifBlank { null },
                deviceModel = draft.deviceModel.trim(),
                deviceColor = draft.deviceColor.trim().ifBlank { null },
                imeiOrSerial = draft.imeiOrSerial.trim().ifBlank { null },
                accessoriesJson = TicketJsonCodec.encodeAccessories(accessories),
                conditionChecklistJson = TicketJsonCodec.encodeChecklist(draft.conditionChecklist),
                conditionNotes = draft.conditionNotes.trim().ifBlank { null },
                passcodeType = if (encryptedPasscode != null) draft.passcodeType.name else PasscodeType.NONE.name,
                passcodeValue = encryptedPasscode,
                reportedProblem = draft.reportedProblem.trim(),
                estimateMinor = estimateMinor,
                discountMinor = 0L,
                taxRateBps = profile.defaultTaxRateBps,
                taxEnabled = profile.defaultTaxRateBps > 0,
                intakeSignaturePath = draft.intakeSignaturePath,
                promisedAt = draft.promisedAt,
                createdAt = now,
                updatedAt = now
            )

            ticketDao.upsert(ticket)
            syncFts(ticket, customer)

            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticket.id,
                    eventType = TicketEventType.CREATED.name,
                    toStatus = TicketStatus.RECEIVED.name,
                    message = "Device checked in (${listOfNotNull(ticket.deviceBrand, ticket.deviceModel).joinToString(" ")})",
                    createdAt = now
                )
            )

            if (depositMinor != null) {
                paymentDao.upsert(
                    PaymentEntity(
                        ticketId = ticket.id,
                        paymentType = PaymentType.DEPOSIT.name,
                        method = draft.depositMethod.name,
                        amountMinor = depositMinor,
                        referenceNote = "Intake deposit",
                        paidAt = now
                    )
                )
                eventDao.insert(
                    TicketEventEntity(
                        ticketId = ticket.id,
                        eventType = TicketEventType.PAYMENT_RECORDED.name,
                        message = "Intake deposit of ${FinancialCalculator.formatMoney(depositMinor, currency)} via ${draft.depositMethod.label}",
                        createdAt = now + 1
                    )
                )
            }

            if (draft.pendingPhotoPaths.isNotEmpty()) {
                val photoEntities = draft.pendingPhotoPaths.mapIndexed { idx, relPath ->
                    val file = resolveMediaFile(relPath)
                    TicketPhotoEntity(
                        ticketId = ticket.id,
                        stage = PhotoStage.BEFORE.name,
                        filePath = relPath,
                        takenAt = now + idx,
                        sizeBytes = if (file.exists()) file.length() else 0L
                    )
                }
                photoDao.insertAll(photoEntities)
                eventDao.insert(
                    TicketEventEntity(
                        ticketId = ticket.id,
                        eventType = TicketEventType.PHOTO_ADDED.name,
                        message = "Added ${photoEntities.size} intake photo(s)",
                        createdAt = now + 2
                    )
                )
            }

            ticket
        }

        prefs.clearIntakeDraft()
        prefs.incrementTicketsSinceBackup()
        createdTicket
    }

    suspend fun updateTicketStatus(
        ticketId: String,
        newStatus: TicketStatus,
        note: String? = null
    ) = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val ticket = ticketDao.getById(ticketId) ?: return@withTransaction
            val oldStatus = TicketStatus.fromString(ticket.status)
            if (oldStatus == newStatus && note.isNullOrBlank()) return@withTransaction

            val shouldPurgePasscode = newStatus == TicketStatus.DELIVERED && settings.autoPurgePasscodeOnDelivery
            val updated = ticket.copy(
                status = newStatus.name,
                passcodeType = if (shouldPurgePasscode) PasscodeType.NONE.name else ticket.passcodeType,
                passcodeValue = if (shouldPurgePasscode) null else ticket.passcodeValue,
                completedAt = if (newStatus == TicketStatus.READY && ticket.completedAt == null) now else ticket.completedAt,
                deliveredAt = if (newStatus == TicketStatus.DELIVERED) now else ticket.deliveredAt,
                updatedAt = now
            )
            ticketDao.update(updated)

            val detailMsg = buildString {
                append("Status changed from ${oldStatus.label} to ${newStatus.label}")
                if (!note.isNullOrBlank()) append(" — ${note.trim()}")
                if (shouldPurgePasscode && !ticket.passcodeValue.isNullOrBlank()) {
                    append(" (Unlock credentials auto-purged)")
                }
            }
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.STATUS_CHANGED.name,
                    fromStatus = oldStatus.name,
                    toStatus = newStatus.name,
                    message = detailMsg,
                    createdAt = now
                )
            )
        }
    }

    suspend fun updateTicketOverview(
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
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = ticketDao.getById(ticketId) ?: return@withTransaction
            val encryptedPasscode = if (passcodeType != PasscodeType.NONE && !passcodePlain.isNullOrBlank()) {
                PasscodeCrypto.encrypt(passcodePlain.trim())
            } else {
                null
            }
            val updated = existing.copy(
                deviceBrand = deviceBrand?.trim()?.ifBlank { null },
                deviceModel = deviceModel.trim().ifBlank { existing.deviceModel },
                deviceColor = deviceColor?.trim()?.ifBlank { null },
                imeiOrSerial = imeiOrSerial?.trim()?.ifBlank { null },
                reportedProblem = reportedProblem.trim().ifBlank { existing.reportedProblem },
                repairSummary = repairSummary?.trim()?.ifBlank { null },
                conditionNotes = conditionNotes?.trim()?.ifBlank { null },
                conditionChecklistJson = TicketJsonCodec.encodeChecklist(conditionChecklist),
                accessoriesJson = TicketJsonCodec.encodeAccessories(accessories),
                passcodeType = if (encryptedPasscode != null) passcodeType.name else PasscodeType.NONE.name,
                passcodeValue = encryptedPasscode,
                promisedAt = promisedAt,
                updatedAt = now
            )
            ticketDao.update(updated)
            customerDao.getById(updated.customerId)?.let { syncFts(updated, it) }
        }
    }

    suspend fun updateTicketSignature(ticketId: String, isPickup: Boolean, relativePath: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = ticketDao.getById(ticketId) ?: return@withTransaction
            val updated = if (isPickup) {
                existing.copy(pickupSignaturePath = relativePath, updatedAt = now)
            } else {
                existing.copy(intakeSignaturePath = relativePath, updatedAt = now)
            }
            ticketDao.update(updated)
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.NOTE_INTERNAL.name,
                    message = if (isPickup) "Customer pickup signature captured" else "Customer intake signature captured",
                    createdAt = now
                )
            )
        }
    }

    suspend fun purgeTicketPasscode(ticketId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = ticketDao.getById(ticketId) ?: return@withTransaction
            ticketDao.update(
                existing.copy(
                    passcodeType = PasscodeType.NONE.name,
                    passcodeValue = null,
                    updatedAt = now
                )
            )
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.NOTE_INTERNAL.name,
                    message = "Device unlock credentials manually purged",
                    createdAt = now
                )
            )
        }
    }

    suspend fun addLineItem(
        ticketId: String,
        type: LineItemType,
        name: String,
        sku: String?,
        quantityHundredths: Int,
        unitCostMinor: Long?,
        unitPriceMinor: Long
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val profile = getShopProfile()
        db.withTransaction {
            val existingItems = lineItemDao.getForTicket(ticketId)
            val entity = LineItemEntity(
                ticketId = ticketId,
                itemType = type.name,
                name = name.trim(),
                partSku = sku?.trim()?.ifBlank { null },
                quantityHundredths = quantityHundredths.coerceAtLeast(1),
                unitCostMinor = unitCostMinor,
                unitPriceMinor = unitPriceMinor.coerceAtLeast(0L),
                sortOrder = existingItems.size
            )
            lineItemDao.upsert(entity)
            touchTicket(ticketId, now)
            val total = FinancialCalculator.lineTotalMinor(entity.quantityHundredths, entity.unitPriceMinor)
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.ESTIMATE_UPDATED.name,
                    message = "Added ${type.label}: ${entity.name} (${FinancialCalculator.formatMoney(total, profile.currencyCode)})",
                    createdAt = now
                )
            )
        }
    }

    suspend fun deleteLineItem(ticketId: String, itemId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            lineItemDao.deleteById(itemId)
            touchTicket(ticketId, now)
        }
    }

    suspend fun updateTicketFinancialSettings(
        ticketId: String,
        estimateMinor: Long?,
        discountMinor: Long,
        taxEnabled: Boolean,
        taxRateBps: Int
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val ticket = ticketDao.getById(ticketId) ?: return@withTransaction
            ticketDao.update(
                ticket.copy(
                    estimateMinor = estimateMinor,
                    discountMinor = discountMinor.coerceAtLeast(0L),
                    taxEnabled = taxEnabled,
                    taxRateBps = taxRateBps.coerceIn(0, 10000),
                    updatedAt = now
                )
            )
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.ESTIMATE_UPDATED.name,
                    message = "Updated estimate / discount / tax configuration",
                    createdAt = now
                )
            )
        }
    }

    suspend fun recordPayment(
        ticketId: String,
        type: PaymentType,
        method: PaymentMethod,
        amountMinor: Long,
        referenceNote: String?
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val profile = getShopProfile()
        db.withTransaction {
            val entity = PaymentEntity(
                ticketId = ticketId,
                paymentType = type.name,
                method = method.name,
                amountMinor = amountMinor.coerceAtLeast(1L),
                referenceNote = referenceNote?.trim()?.ifBlank { null },
                paidAt = now
            )
            paymentDao.upsert(entity)
            touchTicket(ticketId, now)
            val amtText = FinancialCalculator.formatMoney(entity.amountMinor, profile.currencyCode)
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.PAYMENT_RECORDED.name,
                    message = "${type.label} of $amtText via ${method.label}" +
                        (entity.referenceNote?.let { " ($it)" } ?: ""),
                    createdAt = now
                )
            )
        }
    }

    suspend fun deletePayment(ticketId: String, paymentId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            paymentDao.deleteById(paymentId)
            touchTicket(ticketId, now)
        }
    }

    suspend fun addPhotosToTicket(
        ticketId: String,
        stage: PhotoStage,
        relativePaths: List<String>,
        caption: String? = null
    ) = withContext(Dispatchers.IO) {
        if (relativePaths.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        db.withTransaction {
            val entities = relativePaths.mapIndexed { idx, relPath ->
                val f = resolveMediaFile(relPath)
                TicketPhotoEntity(
                    ticketId = ticketId,
                    stage = stage.name,
                    filePath = relPath,
                    caption = caption?.trim()?.ifBlank { null },
                    takenAt = now + idx,
                    sizeBytes = if (f.exists()) f.length() else 0L
                )
            }
            photoDao.insertAll(entities)
            touchTicket(ticketId, now)
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.PHOTO_ADDED.name,
                    message = "Added ${entities.size} ${stage.label} photo(s)",
                    createdAt = now
                )
            )
        }
    }

    suspend fun updatePhotoCaption(photo: TicketPhotoEntity, caption: String) = withContext(Dispatchers.IO) {
        photoDao.upsert(photo.copy(caption = caption.trim().ifBlank { null }))
    }

    suspend fun deletePhoto(photo: TicketPhotoEntity) = withContext(Dispatchers.IO) {
        photoDao.deleteById(photo.id)
        val file = resolveMediaFile(photo.filePath)
        if (file.exists()) file.delete()
    }

    suspend fun addInternalNote(ticketId: String, message: String) = withContext(Dispatchers.IO) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        db.withTransaction {
            eventDao.insert(
                TicketEventEntity(
                    ticketId = ticketId,
                    eventType = TicketEventType.NOTE_INTERNAL.name,
                    message = trimmed,
                    createdAt = now
                )
            )
            touchTicket(ticketId, now)
        }
    }

    suspend fun deleteTicket(ticketId: String) = withContext(Dispatchers.IO) {
        val photos = photoDao.getForTicket(ticketId)
        val ticket = ticketDao.getById(ticketId)
        db.withTransaction {
            ftsDao.deleteByTicketId(ticketId)
            ticketDao.deleteById(ticketId)
        }
        photos.forEach { resolveMediaFile(it.filePath).delete() }
        ticket?.intakeSignaturePath?.let { resolveMediaFile(it).delete() }
        ticket?.pickupSignaturePath?.let { resolveMediaFile(it).delete() }
    }

    suspend fun upsertCustomer(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = customer.copy(updatedAt = now)
        db.withTransaction {
            customerDao.upsert(updated)
            val tickets = ticketDao.getByCustomer(updated.id)
            tickets.forEach { syncFts(it, updated) }
        }
    }

    suspend fun deleteCustomerIfNoTickets(customer: CustomerEntity): Boolean = withContext(Dispatchers.IO) {
        val tickets = ticketDao.getByCustomer(customer.id)
        if (tickets.isNotEmpty()) return@withContext false
        customerDao.delete(customer)
        true
    }

    suspend fun upsertCatalogItem(item: CatalogItemEntity) = withContext(Dispatchers.IO) {
        catalogDao.upsert(item)
    }

    suspend fun deleteCatalogItem(id: String) = withContext(Dispatchers.IO) {
        catalogDao.deleteById(id)
    }

    suspend fun upsertMessageTemplate(template: MessageTemplateEntity) = withContext(Dispatchers.IO) {
        templateDao.upsert(template)
    }

    suspend fun deleteMessageTemplate(id: String) = withContext(Dispatchers.IO) {
        templateDao.deleteById(id)
    }

    suspend fun computeStorageBreakdown(): StorageBreakdown = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(RepairBenchDatabase.DB_NAME)
        val walFile = File(dbFile.path + "-wal")
        val dbBytes = (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (walFile.exists()) walFile.length() else 0L)

        val photosDir = File(mediaRootDir, "photos")
        val photoFiles = photosDir.listFiles()?.filter { it.isFile }.orEmpty()
        val photosBytes = photoFiles.sumOf { it.length() }

        val sigDir = File(mediaRootDir, "signatures")
        val sigBytes = sigDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

        val logoFile = File(mediaRootDir, "logo.png")
        val logoBytes = if (logoFile.exists()) logoFile.length() else 0L

        StorageBreakdown(
            databaseBytes = dbBytes,
            photosBytes = photosBytes,
            signaturesBytes = sigBytes,
            logoBytes = logoBytes,
            photoCount = photoFiles.size
        )
    }

    suspend fun getOldArchivedPhotos(olderThanMonths: Int): List<TicketPhotoEntity> = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - olderThanMonths * 30L * 24L * 60L * 60L * 1000L
        val terminalIds = ticketDao.getAll()
            .filter {
                val st = TicketStatus.fromString(it.status)
                st.isTerminal && (it.deliveredAt ?: it.updatedAt) < cutoff
            }
            .map { it.id }
            .toSet()
        photoDao.getAll().filter { it.ticketId in terminalIds }
    }

    suspend fun prunePhotos(photos: List<TicketPhotoEntity>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (p in photos) {
            photoDao.deleteById(p.id)
            val f = resolveMediaFile(p.filePath)
            if (f.exists() && f.delete()) deleted++
        }
        deleted
    }

    suspend fun rebuildFtsIndex() = withContext(Dispatchers.IO) {
        db.withTransaction {
            ftsDao.deleteAll()
            val customers = customerDao.getAll().associateBy { it.id }
            val tickets = ticketDao.getAll()
            val entries = tickets.map { t ->
                val c = customers[t.customerId]
                TicketFtsEntity(
                    ticketId = t.id,
                    ticketNumber = t.ticketNumber,
                    customerName = c?.fullName.orEmpty(),
                    customerPhone = c?.phonePrimary.orEmpty(),
                    deviceBrand = t.deviceBrand.orEmpty(),
                    deviceModel = t.deviceModel,
                    imeiOrSerial = t.imeiOrSerial.orEmpty(),
                    reportedProblem = t.reportedProblem
                )
            }
            ftsDao.insertAll(entries)
        }
    }

    private suspend fun syncFts(ticket: RepairTicketEntity, customer: CustomerEntity) {
        ftsDao.deleteByTicketId(ticket.id)
        ftsDao.insert(
            TicketFtsEntity(
                ticketId = ticket.id,
                ticketNumber = ticket.ticketNumber,
                customerName = customer.fullName,
                customerPhone = customer.phonePrimary,
                deviceBrand = ticket.deviceBrand.orEmpty(),
                deviceModel = ticket.deviceModel,
                imeiOrSerial = ticket.imeiOrSerial.orEmpty(),
                reportedProblem = ticket.reportedProblem
            )
        )
    }

    private suspend fun touchTicket(ticketId: String, now: Long) {
        val existing = ticketDao.getById(ticketId) ?: return
        ticketDao.update(existing.copy(updatedAt = now))
    }

    private fun formatTicketNumber(prefix: String, sequence: Int): String {
        val cleanPrefix = prefix.ifBlank { "RB-" }
        return "$cleanPrefix${sequence.toString().padStart(4, '0')}"
    }
}
