package app.repairbench.android.domain.model

import app.repairbench.android.data.local.CustomerEntity
import app.repairbench.android.data.local.LineItemEntity
import app.repairbench.android.data.local.PaymentEntity
import app.repairbench.android.data.local.RepairTicketEntity
import app.repairbench.android.data.local.TicketEventEntity
import app.repairbench.android.data.local.TicketPhotoEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class TicketListItem(
    val ticket: RepairTicketEntity,
    val customer: CustomerEntity?,
    val financials: FinancialSummary,
    val photoCount: Int
) {
    val status: TicketStatus get() = TicketStatus.fromString(ticket.status)
    val priority: TicketPriority get() = TicketPriority.fromString(ticket.priority)
    val category: DeviceCategory get() = DeviceCategory.fromString(ticket.deviceCategory)

    val deviceDisplayName: String
        get() = listOfNotNull(
            ticket.deviceBrand?.takeIf { it.isNotBlank() },
            ticket.deviceModel.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { "Unknown Device" }

    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val promised = ticket.promisedAt ?: return false
        if (status == TicketStatus.READY || status.isTerminal) return false
        return promised < nowMillis
    }

    fun isDueToday(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val promised = ticket.promisedAt ?: return false
        if (status == TicketStatus.READY || status.isTerminal) return false
        if (promised < nowMillis) return false
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val calPromised = Calendar.getInstance().apply { timeInMillis = promised }
        return calNow.get(Calendar.YEAR) == calPromised.get(Calendar.YEAR) &&
            calNow.get(Calendar.DAY_OF_YEAR) == calPromised.get(Calendar.DAY_OF_YEAR)
    }

    val hasUnpaidBalanceOnReady: Boolean
        get() = status == TicketStatus.READY && financials.balanceDueMinor > 0L
}

data class TicketDetailBundle(
    val ticket: RepairTicketEntity,
    val customer: CustomerEntity,
    val lineItems: List<LineItemEntity>,
    val payments: List<PaymentEntity>,
    val photos: List<TicketPhotoEntity>,
    val events: List<TicketEventEntity>,
    val financials: FinancialSummary,
    val accessories: List<String>,
    val conditionChecklist: Map<String, ConditionState>,
    val decryptedPasscode: String?
) {
    val status: TicketStatus get() = TicketStatus.fromString(ticket.status)
    val priority: TicketPriority get() = TicketPriority.fromString(ticket.priority)
    val category: DeviceCategory get() = DeviceCategory.fromString(ticket.deviceCategory)
    val passcodeType: PasscodeType get() = PasscodeType.fromString(ticket.passcodeType)

    val deviceDisplayName: String
        get() = listOfNotNull(
            ticket.deviceBrand?.takeIf { it.isNotBlank() },
            ticket.deviceModel.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank { "Unknown Device" }
}

data class CustomerSummary(
    val customer: CustomerEntity,
    val ticketCount: Int,
    val activeTicketCount: Int,
    val totalSpentMinor: Long,
    val totalBalanceDueMinor: Long,
    val lastVisitAt: Long?
)

data class StorageBreakdown(
    val databaseBytes: Long,
    val photosBytes: Long,
    val signaturesBytes: Long,
    val logoBytes: Long,
    val photoCount: Int
) {
    val totalBytes: Long get() = databaseBytes + photosBytes + signaturesBytes + logoBytes
}

data class TicketDraft(
    val selectedCustomerId: String? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val customerSecondaryPhone: String = "",
    val customerEmail: String = "",
    val customerNotes: String = "",
    val deviceCategory: DeviceCategory = DeviceCategory.PHONE,
    val deviceBrand: String = "",
    val deviceModel: String = "",
    val deviceColor: String = "",
    val imeiOrSerial: String = "",
    val selectedAccessories: List<String> = emptyList(),
    val customAccessoryNote: String = "",
    val conditionChecklist: Map<String, ConditionState> = BenchPresets.defaultChecklistKeys.associateWith { ConditionState.UNTESTED },
    val conditionNotes: String = "",
    val passcodeType: PasscodeType = PasscodeType.NONE,
    val passcodeValue: String = "",
    val reportedProblem: String = "",
    val promisedAt: Long? = null,
    val priority: TicketPriority = TicketPriority.NORMAL,
    val estimateText: String = "",
    val depositText: String = "",
    val depositMethod: PaymentMethod = PaymentMethod.CASH,
    val pendingPhotoPaths: List<String> = emptyList(),
    val intakeSignaturePath: String? = null
)

object TicketJsonCodec {
    fun encodeAccessories(list: List<String>): String {
        val arr = JSONArray()
        list.filter { it.isNotBlank() }.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeAccessories(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeChecklist(map: Map<String, ConditionState>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.name) }
        return obj.toString()
    }

    fun decodeChecklist(json: String?): Map<String, ConditionState> {
        val result = LinkedHashMap<String, ConditionState>()
        BenchPresets.defaultChecklistKeys.forEach { result[it] = ConditionState.UNTESTED }
        if (json.isNullOrBlank()) return result
        return try {
            val obj = JSONObject(json)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                result[key] = ConditionState.fromString(obj.optString(key))
            }
            result
        } catch (_: Exception) {
            result
        }
    }

    fun encodeDraft(draft: TicketDraft): String {
        val obj = JSONObject()
        obj.put("selectedCustomerId", draft.selectedCustomerId ?: "")
        obj.put("customerName", draft.customerName)
        obj.put("customerPhone", draft.customerPhone)
        obj.put("customerSecondaryPhone", draft.customerSecondaryPhone)
        obj.put("customerEmail", draft.customerEmail)
        obj.put("customerNotes", draft.customerNotes)
        obj.put("deviceCategory", draft.deviceCategory.name)
        obj.put("deviceBrand", draft.deviceBrand)
        obj.put("deviceModel", draft.deviceModel)
        obj.put("deviceColor", draft.deviceColor)
        obj.put("imeiOrSerial", draft.imeiOrSerial)
        obj.put("selectedAccessories", encodeAccessories(draft.selectedAccessories))
        obj.put("customAccessoryNote", draft.customAccessoryNote)
        obj.put("conditionChecklist", encodeChecklist(draft.conditionChecklist))
        obj.put("conditionNotes", draft.conditionNotes)
        obj.put("passcodeType", draft.passcodeType.name)
        obj.put("passcodeValue", draft.passcodeValue)
        obj.put("reportedProblem", draft.reportedProblem)
        obj.put("promisedAt", draft.promisedAt ?: -1L)
        obj.put("priority", draft.priority.name)
        obj.put("estimateText", draft.estimateText)
        obj.put("depositText", draft.depositText)
        obj.put("depositMethod", draft.depositMethod.name)
        val photoArr = JSONArray()
        draft.pendingPhotoPaths.forEach { photoArr.put(it) }
        obj.put("pendingPhotoPaths", photoArr)
        obj.put("intakeSignaturePath", draft.intakeSignaturePath ?: "")
        return obj.toString()
    }

    fun decodeDraft(json: String?): TicketDraft? {
        if (json.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(json)
            val promised = obj.optLong("promisedAt", -1L).takeIf { it > 0L }
            val photoArr = obj.optJSONArray("pendingPhotoPaths")
            val photos = mutableListOf<String>()
            if (photoArr != null) {
                for (i in 0 until photoArr.length()) {
                    photos.add(photoArr.getString(i))
                }
            }
            TicketDraft(
                selectedCustomerId = obj.optString("selectedCustomerId").takeIf { it.isNotBlank() },
                customerName = obj.optString("customerName"),
                customerPhone = obj.optString("customerPhone"),
                customerSecondaryPhone = obj.optString("customerSecondaryPhone"),
                customerEmail = obj.optString("customerEmail"),
                customerNotes = obj.optString("customerNotes"),
                deviceCategory = DeviceCategory.fromString(obj.optString("deviceCategory")),
                deviceBrand = obj.optString("deviceBrand"),
                deviceModel = obj.optString("deviceModel"),
                deviceColor = obj.optString("deviceColor"),
                imeiOrSerial = obj.optString("imeiOrSerial"),
                selectedAccessories = decodeAccessories(obj.optString("selectedAccessories")),
                customAccessoryNote = obj.optString("customAccessoryNote"),
                conditionChecklist = decodeChecklist(obj.optString("conditionChecklist")),
                conditionNotes = obj.optString("conditionNotes"),
                passcodeType = PasscodeType.fromString(obj.optString("passcodeType")),
                passcodeValue = obj.optString("passcodeValue"),
                reportedProblem = obj.optString("reportedProblem"),
                promisedAt = promised,
                priority = TicketPriority.fromString(obj.optString("priority")),
                estimateText = obj.optString("estimateText"),
                depositText = obj.optString("depositText"),
                depositMethod = PaymentMethod.fromString(obj.optString("depositMethod")),
                pendingPhotoPaths = photos,
                intakeSignaturePath = obj.optString("intakeSignaturePath").takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            null
        }
    }
}
