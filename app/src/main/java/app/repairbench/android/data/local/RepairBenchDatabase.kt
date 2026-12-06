package app.repairbench.android.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import java.util.Currency
import java.util.Locale

@Database(
    entities = [
        CustomerEntity::class,
        RepairTicketEntity::class,
        LineItemEntity::class,
        PaymentEntity::class,
        TicketPhotoEntity::class,
        TicketEventEntity::class,
        ShopProfileEntity::class,
        CatalogItemEntity::class,
        MessageTemplateEntity::class,
        TicketFtsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RepairBenchDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun ticketDao(): TicketDao
    abstract fun ticketFtsDao(): TicketFtsDao
    abstract fun lineItemDao(): LineItemDao
    abstract fun paymentDao(): PaymentDao
    abstract fun ticketPhotoDao(): TicketPhotoDao
    abstract fun ticketEventDao(): TicketEventDao
    abstract fun shopProfileDao(): ShopProfileDao
    abstract fun catalogItemDao(): CatalogItemDao
    abstract fun messageTemplateDao(): MessageTemplateDao

    companion object {
        const val DB_NAME = "repairbench.db"

        fun create(context: Context): RepairBenchDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RepairBenchDatabase::class.java,
                DB_NAME
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }

        fun defaultCurrencyCode(): String {
            return try {
                Currency.getInstance(Locale.getDefault()).currencyCode
            } catch (_: Exception) {
                "USD"
            }
        }

        fun defaultTemplates(): List<MessageTemplateEntity> = listOf(
            MessageTemplateEntity(
                id = "tpl_intake",
                name = "Intake Confirmation",
                triggerHint = "RECEIVED",
                body = "Hi {customer_name}, we received your {device}. Ticket #{ticket_no}. Estimated total: {total}. — {shop_name}"
            ),
            MessageTemplateEntity(
                id = "tpl_quote",
                name = "Quote Approval",
                triggerHint = "DIAGNOSING",
                body = "Hi {customer_name}, diagnosis for your {device} (#{ticket_no}) is complete. Repair cost is {total}. Please reply to approve so we can proceed. — {shop_name}"
            ),
            MessageTemplateEntity(
                id = "tpl_ready",
                name = "Ready for Pickup",
                triggerHint = "READY",
                body = "Hi {customer_name}, your {device} (#{ticket_no}) is READY for pickup at {shop_name}! Balance due: {balance}."
            )
        )

        fun defaultCatalogItems(): List<CatalogItemEntity> = listOf(
            CatalogItemEntity(
                id = "cat_diag",
                itemType = "LABOR",
                name = "Diagnostic & Inspection Fee",
                partSku = "SVC-DIAG",
                defaultCostMinor = 0L,
                defaultPriceMinor = 2500L
            ),
            CatalogItemEntity(
                id = "cat_screen_labor",
                itemType = "LABOR",
                name = "Display Replacement Labor",
                partSku = "SVC-DISP",
                defaultCostMinor = 0L,
                defaultPriceMinor = 4500L
            ),
            CatalogItemEntity(
                id = "cat_battery_labor",
                itemType = "LABOR",
                name = "Battery Replacement Service",
                partSku = "SVC-BATT",
                defaultCostMinor = 0L,
                defaultPriceMinor = 3500L
            ),
            CatalogItemEntity(
                id = "cat_thermal",
                itemType = "LABOR",
                name = "Thermal Paste & Dust Cleaning",
                partSku = "SVC-THERM",
                defaultCostMinor = 300L,
                defaultPriceMinor = 5500L
            ),
            CatalogItemEntity(
                id = "cat_port",
                itemType = "PART",
                name = "USB-C Charging Port Assembly",
                partSku = "PRT-USBC",
                defaultCostMinor = 850L,
                defaultPriceMinor = 2500L
            )
        )
    }
}
