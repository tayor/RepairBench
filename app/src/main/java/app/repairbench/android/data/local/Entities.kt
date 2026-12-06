package app.repairbench.android.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["full_name"]),
        Index(value = ["phone_primary"])
    ]
)
data class CustomerEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "full_name") val fullName: String,
    @ColumnInfo(name = "phone_primary") val phonePrimary: String = "",
    @ColumnInfo(name = "phone_secondary") val phoneSecondary: String? = null,
    @ColumnInfo(name = "email") val email: String? = null,
    @ColumnInfo(name = "notes") val notes: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "repair_tickets",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["ticket_number"], unique = true),
        Index(value = ["customer_id"]),
        Index(value = ["status"]),
        Index(value = ["imei_or_serial"])
    ]
)
data class RepairTicketEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "ticket_number") val ticketNumber: String,
    @ColumnInfo(name = "customer_id") val customerId: String,
    @ColumnInfo(name = "status") val status: String = "RECEIVED",
    @ColumnInfo(name = "priority") val priority: String = "NORMAL",
    @ColumnInfo(name = "device_category") val deviceCategory: String = "PHONE",
    @ColumnInfo(name = "device_brand") val deviceBrand: String? = null,
    @ColumnInfo(name = "device_model") val deviceModel: String,
    @ColumnInfo(name = "device_color") val deviceColor: String? = null,
    @ColumnInfo(name = "imei_or_serial") val imeiOrSerial: String? = null,
    @ColumnInfo(name = "accessories_json") val accessoriesJson: String = "[]",
    @ColumnInfo(name = "condition_checklist_json") val conditionChecklistJson: String = "{}",
    @ColumnInfo(name = "condition_notes") val conditionNotes: String? = null,
    @ColumnInfo(name = "passcode_type") val passcodeType: String = "NONE",
    @ColumnInfo(name = "passcode_value") val passcodeValue: String? = null,
    @ColumnInfo(name = "reported_problem") val reportedProblem: String,
    @ColumnInfo(name = "repair_summary") val repairSummary: String? = null,
    @ColumnInfo(name = "estimate_minor") val estimateMinor: Long? = null,
    @ColumnInfo(name = "discount_minor") val discountMinor: Long = 0L,
    @ColumnInfo(name = "tax_rate_bps") val taxRateBps: Int = 0,
    @ColumnInfo(name = "tax_enabled") val taxEnabled: Boolean = false,
    @ColumnInfo(name = "intake_signature_path") val intakeSignaturePath: String? = null,
    @ColumnInfo(name = "pickup_signature_path") val pickupSignaturePath: String? = null,
    @ColumnInfo(name = "promised_at") val promisedAt: Long? = null,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "delivered_at") val deliveredAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "line_items",
    foreignKeys = [
        ForeignKey(
            entity = RepairTicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["ticket_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ticket_id"])]
)
data class LineItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "ticket_id") val ticketId: String,
    @ColumnInfo(name = "item_type") val itemType: String = "PART",
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "part_sku") val partSku: String? = null,
    @ColumnInfo(name = "quantity_hundredths") val quantityHundredths: Int = 100,
    @ColumnInfo(name = "unit_cost_minor") val unitCostMinor: Long? = null,
    @ColumnInfo(name = "unit_price_minor") val unitPriceMinor: Long,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = RepairTicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["ticket_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ticket_id"]), Index(value = ["paid_at"])]
)
data class PaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "ticket_id") val ticketId: String,
    @ColumnInfo(name = "payment_type") val paymentType: String = "PAYMENT",
    @ColumnInfo(name = "method") val method: String = "CASH",
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "reference_note") val referenceNote: String? = null,
    @ColumnInfo(name = "paid_at") val paidAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ticket_photos",
    foreignKeys = [
        ForeignKey(
            entity = RepairTicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["ticket_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ticket_id"])]
)
data class TicketPhotoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "ticket_id") val ticketId: String,
    @ColumnInfo(name = "stage") val stage: String = "BEFORE",
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "caption") val caption: String? = null,
    @ColumnInfo(name = "taken_at") val takenAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long = 0L
)

@Entity(
    tableName = "ticket_events",
    foreignKeys = [
        ForeignKey(
            entity = RepairTicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["ticket_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ticket_id"]), Index(value = ["created_at"])]
)
data class TicketEventEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "ticket_id") val ticketId: String,
    @ColumnInfo(name = "event_type") val eventType: String,
    @ColumnInfo(name = "from_status") val fromStatus: String? = null,
    @ColumnInfo(name = "to_status") val toStatus: String? = null,
    @ColumnInfo(name = "message") val message: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shop_profile")
data class ShopProfileEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "shop_name") val shopName: String = "My Repair Bench",
    @ColumnInfo(name = "phone") val phone: String = "",
    @ColumnInfo(name = "email_or_website") val emailOrWebsite: String = "",
    @ColumnInfo(name = "address") val address: String = "",
    @ColumnInfo(name = "logo_path") val logoPath: String? = null,
    @ColumnInfo(name = "currency_code") val currencyCode: String = "USD",
    @ColumnInfo(name = "tax_label") val taxLabel: String = "Tax",
    @ColumnInfo(name = "default_tax_rate_bps") val defaultTaxRateBps: Int = 0,
    @ColumnInfo(name = "date_format_pattern") val dateFormatPattern: String = "MMM d, yyyy",
    @ColumnInfo(name = "ticket_prefix") val ticketPrefix: String = "RB-",
    @ColumnInfo(name = "next_ticket_number") val nextTicketNumber: Int = 1,
    @ColumnInfo(name = "intake_disclaimer") val intakeDisclaimer: String =
        "Customer is responsible for backing up data prior to service. We are not liable for data loss during repair. Devices left unclaimed for more than 60 days after completion notice may be recycled to cover storage and part costs.",
    @ColumnInfo(name = "warranty_terms") val warrantyTerms: String =
        "Repairs carry a 90-day limited warranty covering the replaced part and labor for the original fault only. Warranty is void on physical impact, liquid damage, or unauthorized tampering."
)

@Entity(tableName = "catalog_items")
data class CatalogItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "item_type") val itemType: String = "LABOR",
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "part_sku") val partSku: String? = null,
    @ColumnInfo(name = "default_cost_minor") val defaultCostMinor: Long? = null,
    @ColumnInfo(name = "default_price_minor") val defaultPriceMinor: Long
)

@Entity(tableName = "message_templates")
data class MessageTemplateEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "trigger_hint") val triggerHint: String = "GENERAL",
    @ColumnInfo(name = "body") val body: String
)

@Fts4
@Entity(tableName = "tickets_fts")
data class TicketFtsEntity(
    @ColumnInfo(name = "ticket_id") val ticketId: String,
    @ColumnInfo(name = "ticket_number") val ticketNumber: String,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "customer_phone") val customerPhone: String,
    @ColumnInfo(name = "device_brand") val deviceBrand: String,
    @ColumnInfo(name = "device_model") val deviceModel: String,
    @ColumnInfo(name = "imei_or_serial") val imeiOrSerial: String,
    @ColumnInfo(name = "reported_problem") val reportedProblem: String
)
