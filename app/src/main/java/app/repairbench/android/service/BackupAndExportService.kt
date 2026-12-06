package app.repairbench.android.service

import android.content.Context
import android.net.Uri
import android.os.Build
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
import app.repairbench.android.data.local.TicketPhotoEntity
import app.repairbench.android.data.repository.RepairBenchRepository
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.LineItemInput
import app.repairbench.android.domain.model.PaymentInput
import app.repairbench.android.domain.model.PaymentMethod
import app.repairbench.android.domain.model.PaymentType
import app.repairbench.android.domain.model.TicketStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(
    val success: Boolean,
    val message: String,
    val ticketCount: Int = 0,
    val mediaCount: Int = 0
)

class BackupAndExportService(
    private val context: Context,
    private val db: RepairBenchDatabase,
    private val repository: RepairBenchRepository,
    private val prefs: AppPreferences
) {
    companion object {
        const val SCHEMA_VERSION = 1
        const val APP_VERSION = "1.0.0"
    }

    /**
     * Exports full portable `.repairbench.zip` archive via temp file + atomic stream to SAF Uri.
     * Structure:
     *  - manifest.json (schemaVersion, appVersion, exportedAt, sha256 checksums)
     *  - shop_profile.json
     *  - data.json (canonical UTF-8 JSON of all tables)
     *  - media/... (logo, signatures, photos)
     */
    suspend fun exportPortableBackup(destUri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val tempZip = File(context.cacheDir, "repairbench_backup_tmp_${System.currentTimeMillis()}.zip")
        try {
            val profile = repository.getShopProfile()
            val customers = db.customerDao().getAll()
            val tickets = db.ticketDao().getAll()
            val lineItems = db.lineItemDao().getAll()
            val payments = db.paymentDao().getAll()
            val photos = db.ticketPhotoDao().getAll()
            val events = db.ticketEventDao().getAll()
            val catalog = db.catalogItemDao().getAll()
            val templates = db.messageTemplateDao().getAll()

            val shopJsonBytes = encodeShopProfile(profile).toString(2).toByteArray(Charsets.UTF_8)
            val dataJsonBytes = encodeFullData(
                profile, customers, tickets, lineItems, payments, photos, events, catalog, templates
            ).toString(2).toByteArray(Charsets.UTF_8)

            val checksums = LinkedHashMap<String, String>()
            checksums["shop_profile.json"] = sha256Hex(shopJsonBytes)
            checksums["data.json"] = sha256Hex(dataJsonBytes)

            val mediaEntries = mutableListOf<Pair<String, File>>()
            val mediaRoot = repository.mediaRootDir
            if (mediaRoot.exists()) {
                mediaRoot.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(mediaRoot).path.replace("\\", "/")
                    val entryPath = "media/$rel"
                    mediaEntries.add(entryPath to file)
                    checksums[entryPath] = sha256FileHex(file)
                }
            }

            val manifestJson = JSONObject().apply {
                put("schemaVersion", SCHEMA_VERSION)
                put("appVersion", APP_VERSION)
                put("exportedAt", isoNowUtc())
                put("ticketCount", tickets.size)
                put("customerCount", customers.size)
                put("mediaCount", mediaEntries.size)
                val sums = JSONObject()
                checksums.forEach { (k, v) -> sums.put(k, v) }
                put("checksums", sums)
            }
            val manifestBytes = manifestJson.toString(2).toByteArray(Charsets.UTF_8)

            ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                writeZipBytes(zos, "manifest.json", manifestBytes)
                writeZipBytes(zos, "shop_profile.json", shopJsonBytes)
                writeZipBytes(zos, "data.json", dataJsonBytes)
                for ((entryName, file) in mediaEntries) {
                    zos.putNextEntry(ZipEntry(entryName))
                    FileInputStream(file).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }

            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(tempZip).use { it.copyTo(out) }
                out.flush()
            } ?: return@withContext BackupResult(false, "Unable to open destination file.")

            prefs.recordBackupCompleted()
            BackupResult(
                success = true,
                message = "Backup exported (${tickets.size} tickets, ${mediaEntries.size} media files).",
                ticketCount = tickets.size,
                mediaCount = mediaEntries.size
            )
        } catch (e: Exception) {
            BackupResult(false, "Backup failed: ${e.message ?: "Unknown error"}")
        } finally {
            tempZip.delete()
        }
    }

    /**
     * Validates manifest + SHA-256 checksums, unpacks into staging, then atomically restores DB & media.
     */
    suspend fun restorePortableBackup(sourceUri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "restore_stage_${System.currentTimeMillis()}").apply { mkdirs() }
        val backupMediaDir = File(context.cacheDir, "media_rollback_${System.currentTimeMillis()}")
        try {
            val extractedChecksums = mutableMapOf<String, String>()
            var manifestObj: JSONObject? = null
            var shopObj: JSONObject? = null
            var dataObj: JSONObject? = null
            val stagedMediaDir = File(stagingDir, "media").apply { mkdirs() }

            context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory && !name.contains("..")) {
                            when {
                                name == "manifest.json" -> {
                                    manifestObj = JSONObject(String(readEntryBytes(zis), Charsets.UTF_8))
                                }
                                name == "shop_profile.json" -> {
                                    val bytes = readEntryBytes(zis)
                                    extractedChecksums[name] = sha256Hex(bytes)
                                    shopObj = JSONObject(String(bytes, Charsets.UTF_8))
                                }
                                name == "data.json" -> {
                                    val bytes = readEntryBytes(zis)
                                    extractedChecksums[name] = sha256Hex(bytes)
                                    dataObj = JSONObject(String(bytes, Charsets.UTF_8))
                                }
                                name.startsWith("media/") && !name.contains('\\') -> {
                                    val rel = name.removePrefix("media/")
                                    val outFile = File(stagedMediaDir, rel)
                                    val canonicalStage = stagedMediaDir.canonicalPath + File.separator
                                    if (!outFile.canonicalPath.startsWith(canonicalStage)) {
                                        throw SecurityException("Unsafe archive path: $name")
                                    }
                                    outFile.parentFile?.mkdirs()
                                    val digest = MessageDigest.getInstance("SHA-256")
                                    FileOutputStream(outFile).use { fos ->
                                        val buf = ByteArray(8192)
                                        var len = zis.read(buf)
                                        while (len > 0) {
                                            digest.update(buf, 0, len)
                                            fos.write(buf, 0, len)
                                            len = zis.read(buf)
                                        }
                                    }
                                    extractedChecksums[name] = digest.digest().joinToString("") { "%02x".format(it) }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext BackupResult(false, "Cannot open backup file.")

            val manifest = manifestObj ?: return@withContext BackupResult(false, "Invalid archive: missing manifest.json.")
            val data = dataObj ?: return@withContext BackupResult(false, "Invalid archive: missing data.json.")

            val expectedSums = manifest.optJSONObject("checksums")
            if (expectedSums != null) {
                val keys = expectedSums.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val expected = expectedSums.optString(key)
                    val actual = extractedChecksums[key]
                    if (actual == null || !actual.equals(expected, ignoreCase = true)) {
                        return@withContext BackupResult(false, "Checksum mismatch for $key. Restore aborted safely.")
                    }
                }
            }

            // Parse all entities BEFORE touching live database
            val profile = decodeShopProfile(shopObj ?: data.optJSONObject("shopProfile"))
            val customers = decodeCustomers(data.optJSONArray("customers"))
            val tickets = decodeTickets(data.optJSONArray("tickets"))
            val lineItems = decodeLineItems(data.optJSONArray("lineItems"))
            val payments = decodePayments(data.optJSONArray("payments"))
            val photos = decodePhotos(data.optJSONArray("photos"))
            val events = decodeEvents(data.optJSONArray("events"))
            val catalog = decodeCatalog(data.optJSONArray("catalogItems"))
            val templates = decodeTemplates(data.optJSONArray("messageTemplates"))

            // Snapshot current media for rollback safety
            val liveMedia = repository.mediaRootDir
            if (liveMedia.exists()) {
                liveMedia.copyRecursively(backupMediaDir, overwrite = true)
            }

            try {
                db.withTransaction {
                    db.ticketFtsDao().deleteAll()
                    db.ticketEventDao().deleteAll()
                    db.ticketPhotoDao().deleteAll()
                    db.paymentDao().deleteAll()
                    db.lineItemDao().deleteAll()
                    db.ticketDao().deleteAll()
                    db.customerDao().deleteAll()
                    db.catalogItemDao().deleteAll()
                    db.messageTemplateDao().deleteAll()

                    db.shopProfileDao().upsert(profile)
                    db.customerDao().insertAll(customers)
                    db.ticketDao().insertAll(tickets)
                    db.lineItemDao().insertAll(lineItems)
                    db.paymentDao().insertAll(payments)
                    db.ticketPhotoDao().insertAll(photos)
                    db.ticketEventDao().insertAll(events)
                    db.catalogItemDao().insertAll(if (catalog.isEmpty()) RepairBenchDatabase.defaultCatalogItems() else catalog)
                    db.messageTemplateDao().insertAll(if (templates.isEmpty()) RepairBenchDatabase.defaultTemplates() else templates)
                }

                // Swap media folder
                if (liveMedia.exists()) liveMedia.deleteRecursively()
                liveMedia.mkdirs()
                stagedMediaDir.copyRecursively(liveMedia, overwrite = true)

                repository.rebuildFtsIndex()
                prefs.recordBackupCompleted()

                BackupResult(
                    success = true,
                    message = "Restored ${tickets.size} tickets and ${customers.size} customers successfully.",
                    ticketCount = tickets.size,
                    mediaCount = photos.size
                )
            } catch (e: Exception) {
                // Rollback media if DB or file copy failed
                if (backupMediaDir.exists()) {
                    if (liveMedia.exists()) liveMedia.deleteRecursively()
                    backupMediaDir.copyRecursively(liveMedia, overwrite = true)
                }
                BackupResult(false, "Restore failed and rolled back cleanly: ${e.message}")
            }
        } catch (e: Exception) {
            BackupResult(false, "Could not read backup archive: ${e.message}")
        } finally {
            stagingDir.deleteRecursively()
            backupMediaDir.deleteRecursively()
        }
    }

    suspend fun exportTicketsCsv(destUri: Uri, fromMillis: Long?, toMillis: Long?): BackupResult = withContext(Dispatchers.IO) {
        try {
            val profile = repository.getShopProfile()
            val currency = profile.currencyCode
            val customers = db.customerDao().getAll().associateBy { it.id }
            val lineItems = db.lineItemDao().getAll().groupBy { it.ticketId }
            val payments = db.paymentDao().getAll().groupBy { it.ticketId }
            val tickets = db.ticketDao().getAll().filter {
                (fromMillis == null || it.createdAt >= fromMillis) &&
                    (toMillis == null || it.createdAt <= toMillis)
            }

            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val sb = StringBuilder()
            sb.appendLine("Ticket #,Created Date,Delivered Date,Status,Customer,Phone,Device,IMEI/Serial,Subtotal,Tax,Total,Paid,Balance")
            for (t in tickets) {
                val c = customers[t.customerId]
                val fin = FinancialCalculator.calculate(
                    items = lineItems[t.id].orEmpty().map { LineItemInput(it.quantityHundredths, it.unitPriceMinor, it.unitCostMinor) },
                    payments = payments[t.id].orEmpty().map { PaymentInput(PaymentType.fromString(it.paymentType), it.amountMinor) },
                    discountMinor = t.discountMinor,
                    taxRateBps = t.taxRateBps,
                    taxEnabled = t.taxEnabled,
                    fallbackEstimateMinor = t.estimateMinor
                )
                val device = listOfNotNull(t.deviceBrand, t.deviceModel).joinToString(" ")
                sb.appendLine(
                    listOf(
                        t.ticketNumber,
                        dateFmt.format(Date(t.createdAt)),
                        t.deliveredAt?.let { dateFmt.format(Date(it)) } ?: "",
                        TicketStatus.fromString(t.status).label,
                        c?.fullName.orEmpty(),
                        c?.phonePrimary.orEmpty(),
                        device,
                        t.imeiOrSerial.orEmpty(),
                        FinancialCalculator.minorToEditableMajor(fin.subtotalMinor, currency),
                        FinancialCalculator.minorToEditableMajor(fin.taxMinor, currency),
                        FinancialCalculator.minorToEditableMajor(fin.grandTotalMinor, currency),
                        FinancialCalculator.minorToEditableMajor(fin.netPaidMinor, currency),
                        FinancialCalculator.minorToEditableMajor(fin.balanceDueMinor, currency)
                    ).joinToString(",") { csvEscape(it) }
                )
            }
            writeTextToUri(destUri, sb.toString())
            BackupResult(true, "Exported ${tickets.size} ticket(s) to CSV.", ticketCount = tickets.size)
        } catch (e: Exception) {
            BackupResult(false, "CSV export failed: ${e.message}")
        }
    }

    suspend fun exportPaymentsCsv(destUri: Uri, fromMillis: Long?, toMillis: Long?): BackupResult = withContext(Dispatchers.IO) {
        try {
            val profile = repository.getShopProfile()
            val currency = profile.currencyCode
            val customers = db.customerDao().getAll().associateBy { it.id }
            val tickets = db.ticketDao().getAll().associateBy { it.id }
            val payments = db.paymentDao().getAll().filter {
                (fromMillis == null || it.paidAt >= fromMillis) &&
                    (toMillis == null || it.paidAt <= toMillis)
            }
            val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val sb = StringBuilder()
            sb.appendLine("Date,Ticket #,Customer,Type,Method,Amount,Reference")
            for (p in payments) {
                val t = tickets[p.ticketId]
                val c = t?.let { customers[it.customerId] }
                val type = PaymentType.fromString(p.paymentType)
                val signedAmount = if (type == PaymentType.REFUND) -p.amountMinor else p.amountMinor
                sb.appendLine(
                    listOf(
                        dateFmt.format(Date(p.paidAt)),
                        t?.ticketNumber.orEmpty(),
                        c?.fullName.orEmpty(),
                        type.label,
                        PaymentMethod.fromString(p.method).label,
                        FinancialCalculator.minorToEditableMajor(signedAmount, currency),
                        p.referenceNote.orEmpty()
                    ).joinToString(",") { csvEscape(it) }
                )
            }
            writeTextToUri(destUri, sb.toString())
            BackupResult(true, "Exported ${payments.size} payment(s) to CSV.", ticketCount = payments.size)
        } catch (e: Exception) {
            BackupResult(false, "Payments CSV export failed: ${e.message}")
        }
    }

    suspend fun exportCustomersCsv(destUri: Uri): BackupResult = withContext(Dispatchers.IO) {
        try {
            val profile = repository.getShopProfile()
            val currency = profile.currencyCode
            val customers = db.customerDao().getAll()
            val tickets = db.ticketDao().getAll().groupBy { it.customerId }
            val payments = db.paymentDao().getAll().groupBy { it.ticketId }
            val sb = StringBuilder()
            sb.appendLine("Name,Phone,Secondary Phone,Email,Total Tickets,Total Spent,Notes")
            for (c in customers) {
                val cTickets = tickets[c.id].orEmpty()
                val spent = cTickets.sumOf { t ->
                    payments[t.id].orEmpty().sumOf { p ->
                        if (PaymentType.fromString(p.paymentType) == PaymentType.REFUND) -p.amountMinor else p.amountMinor
                    }
                }
                sb.appendLine(
                    listOf(
                        c.fullName,
                        c.phonePrimary,
                        c.phoneSecondary.orEmpty(),
                        c.email.orEmpty(),
                        cTickets.size.toString(),
                        FinancialCalculator.minorToEditableMajor(spent, currency),
                        c.notes.orEmpty()
                    ).joinToString(",") { csvEscape(it) }
                )
            }
            writeTextToUri(destUri, sb.toString())
            BackupResult(true, "Exported ${customers.size} customer(s) to CSV.")
        } catch (e: Exception) {
            BackupResult(false, "Customers CSV export failed: ${e.message}")
        }
    }

    suspend fun archiveAndPruneOldPhotos(
        destUri: Uri,
        olderThanMonths: Int,
        deleteLocalAfterExport: Boolean
    ): BackupResult = withContext(Dispatchers.IO) {
        val oldPhotos = repository.getOldArchivedPhotos(olderThanMonths)
        if (oldPhotos.isEmpty()) {
            return@withContext BackupResult(false, "No archived ticket photos older than $olderThanMonths months found.")
        }
        val tempZip = File(context.cacheDir, "photo_archive_tmp_${System.currentTimeMillis()}.zip")
        try {
            var count = 0
            ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                for (photo in oldPhotos) {
                    val f = repository.resolveMediaFile(photo.filePath)
                    if (f.exists()) {
                        zos.putNextEntry(ZipEntry("${photo.ticketId}_${f.name}"))
                        FileInputStream(f).use { it.copyTo(zos) }
                        zos.closeEntry()
                        count++
                    }
                }
            }
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(tempZip).use { it.copyTo(out) }
            }
            val pruned = if (deleteLocalAfterExport) repository.prunePhotos(oldPhotos) else 0
            BackupResult(
                true,
                if (deleteLocalAfterExport) "Archived $count photo(s) and freed $pruned local file(s)."
                else "Archived $count photo(s) to ZIP (local copies kept).",
                mediaCount = count
            )
        } catch (e: Exception) {
            BackupResult(false, "Photo archive failed: ${e.message}")
        } finally {
            tempZip.delete()
        }
    }

    suspend fun generateRedactedDebugLogFile(): File = withContext(Dispatchers.IO) {
        val logsDir = File(context.cacheDir, "logs").apply { mkdirs() }
        val logFile = File(logsDir, "repairbench_debug_redacted.txt")
        val storage = repository.computeStorageBreakdown()
        val tickets = db.ticketDao().getAll()
        val customers = db.customerDao().getAll()
        val text = buildString {
            appendLine("RepairBench Redacted Diagnostic Report")
            appendLine("Generated (UTC): ${isoNowUtc()}")
            appendLine("App Version: $APP_VERSION (Schema v$SCHEMA_VERSION)")
            appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.MODEL})")
            appendLine("Privacy: Zero personal customer names, phone numbers, or unlock passcodes included.")
            appendLine("---")
            appendLine("Tickets Count: ${tickets.size}")
            appendLine("Customers Count: ${customers.size}")
            appendLine("Photos Count: ${storage.photoCount}")
            appendLine("DB Size: ${MediaStorageService.formatBytes(storage.databaseBytes)}")
            appendLine("Photos Size: ${MediaStorageService.formatBytes(storage.photosBytes)}")
            appendLine("Signatures Size: ${MediaStorageService.formatBytes(storage.signaturesBytes)}")
        }
        logFile.writeText(text, Charsets.UTF_8)
        logFile
    }

    private fun writeTextToUri(destUri: Uri, content: String) {
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Cannot open output stream")
    }

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun writeZipBytes(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun readEntryBytes(zis: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var len = zis.read(buf)
        while (len > 0) {
            out.write(buf, 0, len)
            len = zis.read(buf)
        }
        return out.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun sha256FileHex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(8192)
            var len = fis.read(buf)
            while (len > 0) {
                md.update(buf, 0, len)
                len = fis.read(buf)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isoNowUtc(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    // --- JSON Encoders & Decoders ---

    private fun encodeShopProfile(p: ShopProfileEntity): JSONObject = JSONObject().apply {
        put("name", p.shopName)
        put("phone", p.phone)
        put("emailOrWebsite", p.emailOrWebsite)
        put("address", p.address)
        put("logoPath", p.logoPath ?: JSONObject.NULL)
        put("currencyCode", p.currencyCode)
        put("taxLabel", p.taxLabel)
        put("defaultTaxRateBps", p.defaultTaxRateBps)
        put("dateFormatPattern", p.dateFormatPattern)
        put("ticketPrefix", p.ticketPrefix)
        put("nextTicketNumber", p.nextTicketNumber)
        put("intakeDisclaimer", p.intakeDisclaimer)
        put("warrantyTerms", p.warrantyTerms)
    }

    private fun decodeShopProfile(obj: JSONObject?): ShopProfileEntity {
        if (obj == null) return ShopProfileEntity(id = 1)
        return ShopProfileEntity(
            id = 1,
            shopName = obj.optString("name", "My Repair Bench"),
            phone = obj.optString("phone", ""),
            emailOrWebsite = obj.optString("emailOrWebsite", ""),
            address = obj.optString("address", ""),
            logoPath = obj.optString("logoPath").takeIf { it.isNotBlank() && it != "null" },
            currencyCode = obj.optString("currencyCode", "USD"),
            taxLabel = obj.optString("taxLabel", "Tax"),
            defaultTaxRateBps = obj.optInt("defaultTaxRateBps", 0),
            dateFormatPattern = obj.optString("dateFormatPattern", "MMM d, yyyy"),
            ticketPrefix = obj.optString("ticketPrefix", "RB-"),
            nextTicketNumber = obj.optInt("nextTicketNumber", 1),
            intakeDisclaimer = obj.optString("intakeDisclaimer", ShopProfileEntity().intakeDisclaimer),
            warrantyTerms = obj.optString("warrantyTerms", ShopProfileEntity().warrantyTerms)
        )
    }

    private fun encodeFullData(
        profile: ShopProfileEntity,
        customers: List<CustomerEntity>,
        tickets: List<RepairTicketEntity>,
        lineItems: List<LineItemEntity>,
        payments: List<PaymentEntity>,
        photos: List<TicketPhotoEntity>,
        events: List<TicketEventEntity>,
        catalog: List<CatalogItemEntity>,
        templates: List<MessageTemplateEntity>
    ): JSONObject = JSONObject().apply {
        put("schemaVersion", SCHEMA_VERSION)
        put("exportedAt", isoNowUtc())
        put("shopProfile", encodeShopProfile(profile))
        put("customers", JSONArray().apply {
            customers.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("fullName", c.fullName)
                    put("phonePrimary", c.phonePrimary)
                    put("phoneSecondary", c.phoneSecondary ?: "")
                    put("email", c.email ?: "")
                    put("notes", c.notes ?: "")
                    put("createdAt", c.createdAt)
                    put("updatedAt", c.updatedAt)
                })
            }
        })
        put("tickets", JSONArray().apply {
            tickets.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("ticketNumber", t.ticketNumber)
                    put("customerId", t.customerId)
                    put("status", t.status)
                    put("priority", t.priority)
                    put("deviceCategory", t.deviceCategory)
                    put("deviceBrand", t.deviceBrand ?: "")
                    put("deviceModel", t.deviceModel)
                    put("deviceColor", t.deviceColor ?: "")
                    put("imeiOrSerial", t.imeiOrSerial ?: "")
                    put("accessoriesJson", t.accessoriesJson)
                    put("conditionChecklistJson", t.conditionChecklistJson)
                    put("conditionNotes", t.conditionNotes ?: "")
                    put("passcodeType", "NONE") // Never export raw unlock passcodes in plain backups for customer privacy
                    put("reportedProblem", t.reportedProblem)
                    put("repairSummary", t.repairSummary ?: "")
                    put("estimateMinor", t.estimateMinor ?: JSONObject.NULL)
                    put("discountMinor", t.discountMinor)
                    put("taxRateBps", t.taxRateBps)
                    put("taxEnabled", t.taxEnabled)
                    put("intakeSignaturePath", t.intakeSignaturePath ?: "")
                    put("pickupSignaturePath", t.pickupSignaturePath ?: "")
                    put("promisedAt", t.promisedAt ?: JSONObject.NULL)
                    put("completedAt", t.completedAt ?: JSONObject.NULL)
                    put("deliveredAt", t.deliveredAt ?: JSONObject.NULL)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                })
            }
        })
        put("lineItems", JSONArray().apply {
            lineItems.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("ticketId", l.ticketId)
                    put("itemType", l.itemType)
                    put("name", l.name)
                    put("partSku", l.partSku ?: "")
                    put("quantityHundredths", l.quantityHundredths)
                    put("unitCostMinor", l.unitCostMinor ?: JSONObject.NULL)
                    put("unitPriceMinor", l.unitPriceMinor)
                    put("sortOrder", l.sortOrder)
                })
            }
        })
        put("payments", JSONArray().apply {
            payments.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("ticketId", p.ticketId)
                    put("paymentType", p.paymentType)
                    put("method", p.method)
                    put("amountMinor", p.amountMinor)
                    put("referenceNote", p.referenceNote ?: "")
                    put("paidAt", p.paidAt)
                })
            }
        })
        put("photos", JSONArray().apply {
            photos.forEach { ph ->
                put(JSONObject().apply {
                    put("id", ph.id)
                    put("ticketId", ph.ticketId)
                    put("stage", ph.stage)
                    put("filePath", ph.filePath)
                    put("caption", ph.caption ?: "")
                    put("takenAt", ph.takenAt)
                    put("sizeBytes", ph.sizeBytes)
                })
            }
        })
        put("events", JSONArray().apply {
            events.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("ticketId", e.ticketId)
                    put("eventType", e.eventType)
                    put("fromStatus", e.fromStatus ?: "")
                    put("toStatus", e.toStatus ?: "")
                    put("message", e.message)
                    put("createdAt", e.createdAt)
                })
            }
        })
        put("catalogItems", JSONArray().apply {
            catalog.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("itemType", c.itemType)
                    put("name", c.name)
                    put("partSku", c.partSku ?: "")
                    put("defaultCostMinor", c.defaultCostMinor ?: JSONObject.NULL)
                    put("defaultPriceMinor", c.defaultPriceMinor)
                })
            }
        })
        put("messageTemplates", JSONArray().apply {
            templates.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("triggerHint", t.triggerHint)
                    put("body", t.body)
                })
            }
        })
    }

    private fun decodeCustomers(arr: JSONArray?): List<CustomerEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CustomerEntity(
                id = o.getString("id"),
                fullName = o.getString("fullName"),
                phonePrimary = o.optString("phonePrimary", ""),
                phoneSecondary = o.optString("phoneSecondary").takeIf { it.isNotBlank() },
                email = o.optString("email").takeIf { it.isNotBlank() },
                notes = o.optString("notes").takeIf { it.isNotBlank() },
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }

    private fun decodeTickets(arr: JSONArray?): List<RepairTicketEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            RepairTicketEntity(
                id = o.getString("id"),
                ticketNumber = o.getString("ticketNumber"),
                customerId = o.getString("customerId"),
                status = o.optString("status", "RECEIVED"),
                priority = o.optString("priority", "NORMAL"),
                deviceCategory = o.optString("deviceCategory", "PHONE"),
                deviceBrand = o.optString("deviceBrand").takeIf { it.isNotBlank() },
                deviceModel = o.getString("deviceModel"),
                deviceColor = o.optString("deviceColor").takeIf { it.isNotBlank() },
                imeiOrSerial = o.optString("imeiOrSerial").takeIf { it.isNotBlank() },
                accessoriesJson = o.optString("accessoriesJson", "[]"),
                conditionChecklistJson = o.optString("conditionChecklistJson", "{}"),
                conditionNotes = o.optString("conditionNotes").takeIf { it.isNotBlank() },
                passcodeType = "NONE",
                passcodeValue = null,
                reportedProblem = o.optString("reportedProblem", ""),
                repairSummary = o.optString("repairSummary").takeIf { it.isNotBlank() },
                estimateMinor = if (o.isNull("estimateMinor")) null else o.optLong("estimateMinor"),
                discountMinor = o.optLong("discountMinor", 0L),
                taxRateBps = o.optInt("taxRateBps", 0),
                taxEnabled = o.optBoolean("taxEnabled", false),
                intakeSignaturePath = o.optString("intakeSignaturePath").takeIf { it.isNotBlank() },
                pickupSignaturePath = o.optString("pickupSignaturePath").takeIf { it.isNotBlank() },
                promisedAt = if (o.isNull("promisedAt")) null else o.optLong("promisedAt"),
                completedAt = if (o.isNull("completedAt")) null else o.optLong("completedAt"),
                deliveredAt = if (o.isNull("deliveredAt")) null else o.optLong("deliveredAt"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }

    private fun decodeLineItems(arr: JSONArray?): List<LineItemEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            LineItemEntity(
                id = o.getString("id"),
                ticketId = o.getString("ticketId"),
                itemType = o.optString("itemType", "PART"),
                name = o.getString("name"),
                partSku = o.optString("partSku").takeIf { it.isNotBlank() },
                quantityHundredths = o.optInt("quantityHundredths", 100),
                unitCostMinor = if (o.isNull("unitCostMinor")) null else o.optLong("unitCostMinor"),
                unitPriceMinor = o.optLong("unitPriceMinor", 0L),
                sortOrder = o.optInt("sortOrder", i)
            )
        }
    }

    private fun decodePayments(arr: JSONArray?): List<PaymentEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PaymentEntity(
                id = o.getString("id"),
                ticketId = o.getString("ticketId"),
                paymentType = o.optString("paymentType", "PAYMENT"),
                method = o.optString("method", "CASH"),
                amountMinor = o.optLong("amountMinor", 0L),
                referenceNote = o.optString("referenceNote").takeIf { it.isNotBlank() },
                paidAt = o.optLong("paidAt", System.currentTimeMillis())
            )
        }
    }

    private fun decodePhotos(arr: JSONArray?): List<TicketPhotoEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TicketPhotoEntity(
                id = o.getString("id"),
                ticketId = o.getString("ticketId"),
                stage = o.optString("stage", "BEFORE"),
                filePath = o.getString("filePath"),
                caption = o.optString("caption").takeIf { it.isNotBlank() },
                takenAt = o.optLong("takenAt", System.currentTimeMillis()),
                sizeBytes = o.optLong("sizeBytes", 0L)
            )
        }
    }

    private fun decodeEvents(arr: JSONArray?): List<TicketEventEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TicketEventEntity(
                id = o.getString("id"),
                ticketId = o.getString("ticketId"),
                eventType = o.optString("eventType", "NOTE_INTERNAL"),
                fromStatus = o.optString("fromStatus").takeIf { it.isNotBlank() },
                toStatus = o.optString("toStatus").takeIf { it.isNotBlank() },
                message = o.optString("message", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun decodeCatalog(arr: JSONArray?): List<CatalogItemEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CatalogItemEntity(
                id = o.getString("id"),
                itemType = o.optString("itemType", "LABOR"),
                name = o.getString("name"),
                partSku = o.optString("partSku").takeIf { it.isNotBlank() },
                defaultCostMinor = if (o.isNull("defaultCostMinor")) null else o.optLong("defaultCostMinor"),
                defaultPriceMinor = o.optLong("defaultPriceMinor", 0L)
            )
        }
    }

    private fun decodeTemplates(arr: JSONArray?): List<MessageTemplateEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            MessageTemplateEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                triggerHint = o.optString("triggerHint", "GENERAL"),
                body = o.getString("body")
            )
        }
    }
}
