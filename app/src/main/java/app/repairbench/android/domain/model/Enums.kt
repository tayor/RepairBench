package app.repairbench.android.domain.model

enum class TicketStatus(
    val label: String,
    val shortLabel: String,
    val isActiveQueue: Boolean,
    val isTerminal: Boolean
) {
    RECEIVED("Received", "Received", true, false),
    DIAGNOSING("Diagnosing", "Diagnosing", true, false),
    WAITING_FOR_PARTS("Waiting for Parts", "Wait Parts", true, false),
    REPAIRING("Repairing", "Repairing", true, false),
    READY("Ready", "Ready", true, false),
    DELIVERED("Delivered", "Delivered", false, true),
    UNREPAIRABLE("Unrepairable / Returned", "Unrepairable", false, true),
    CANCELLED("Cancelled", "Cancelled", false, true);

    companion object {
        fun fromString(value: String?): TicketStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: RECEIVED
    }
}

enum class TicketPriority(val label: String) {
    NORMAL("Normal"),
    URGENT("Urgent"),
    RUSH("Rush");

    companion object {
        fun fromString(value: String?): TicketPriority =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NORMAL
    }
}

enum class DeviceCategory(val label: String) {
    PHONE("Phone"),
    LAPTOP("Laptop"),
    TABLET("Tablet"),
    DESKTOP("Desktop"),
    CONSOLE("Game Console"),
    SMARTWATCH("Smartwatch"),
    AUDIO("Audio"),
    OTHER("Other");

    companion object {
        fun fromString(value: String?): DeviceCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PHONE
    }
}

enum class ConditionState(val label: String) {
    UNTESTED("Untested"),
    OK("OK"),
    ISSUE("Issue");

    fun next(): ConditionState = when (this) {
        UNTESTED -> OK
        OK -> ISSUE
        ISSUE -> UNTESTED
    }

    companion object {
        fun fromString(value: String?): ConditionState =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UNTESTED
    }
}

enum class PasscodeType(val label: String) {
    NONE("None"),
    PIN_PASSWORD("PIN / Password"),
    PATTERN("3x3 Pattern");

    companion object {
        fun fromString(value: String?): PasscodeType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class LineItemType(val label: String) {
    PART("Part"),
    LABOR("Labor / Service");

    companion object {
        fun fromString(value: String?): LineItemType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PART
    }
}

enum class PaymentType(val label: String) {
    DEPOSIT("Deposit"),
    PAYMENT("Payment"),
    REFUND("Refund");

    companion object {
        fun fromString(value: String?): PaymentType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PAYMENT
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    BANK_TRANSFER("Bank Transfer"),
    MOBILE_MONEY("Mobile Money / UPI"),
    OTHER("Other");

    companion object {
        fun fromString(value: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CASH
    }
}

enum class PhotoStage(val label: String, val subtitle: String) {
    BEFORE("Before Repair", "Arrival condition & pre-existing marks"),
    DURING("During Repair", "Internal diagnostics & board findings"),
    AFTER("After Repair", "Completed work & test verification");

    companion object {
        fun fromString(value: String?): PhotoStage =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BEFORE
    }
}

enum class TicketEventType(val label: String) {
    CREATED("Ticket Created"),
    STATUS_CHANGED("Status Changed"),
    NOTE_INTERNAL("Internal Note"),
    PAYMENT_RECORDED("Payment Recorded"),
    PHOTO_ADDED("Photos Added"),
    ESTIMATE_UPDATED("Financials Updated");

    companion object {
        fun fromString(value: String?): TicketEventType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NOTE_INTERNAL
    }
}

enum class PaymentStatus(val label: String) {
    UNPAID("Unpaid"),
    DEPOSIT_PAID("Deposit Paid"),
    PARTIALLY_PAID("Partially Paid"),
    PAID("Paid"),
    OVERPAID("Overpaid / Refund Due")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Bench"),
    DARK("Dark Bench"),
    OLED("OLED True Black");

    companion object {
        fun fromString(value: String?): AppThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class PdfDocumentType(val label: String) {
    INTAKE_RECEIPT("Intake Receipt"),
    FINAL_INVOICE("Invoice & Repair Report"),
    BAG_LABEL("Workbench QR Tag")
}

enum class PdfPageFormat(val label: String, val widthPts: Int, val heightPts: Int) {
    A4("A4 (210 × 297 mm)", 595, 842),
    LETTER("US Letter (8.5 × 11 in)", 612, 792),
    THERMAL_80MM("80mm Thermal Receipt", 226, 680),
    THERMAL_58MM("58mm Thermal Receipt", 164, 580)
}

enum class TicketSortOrder(val label: String) {
    LAST_UPDATED("Last Updated"),
    PROMISED_DATE("Promised Date"),
    CREATED_DATE("Created Date"),
    TICKET_NUMBER("Ticket Number")
}

object BenchPresets {
    val defaultChecklistKeys = listOf(
        "Powers On",
        "Display / Glass Intact",
        "Back Glass / Housing Intact",
        "Charging Port",
        "Buttons & Switches",
        "Cameras / Lenses",
        "Liquid Damage Signs"
    )

    val defaultAccessories = listOf(
        "Charger / Adapter",
        "Protective Case",
        "SIM Card",
        "SIM Tray",
        "SD / Memory Card",
        "Bag / Sleeve",
        "Stylus / Pen",
        "Power Cable"
    )

    val quickProblemTags = listOf(
        "Cracked Screen",
        "Battery Drain",
        "No Power",
        "Charging Issue",
        "Water Damage",
        "Software / OS",
        "Keyboard",
        "Overheating",
        "Speaker / Mic",
        "Camera Fault"
    )

    val commonCurrencyCodes = listOf(
        "USD", "EUR", "GBP", "CAD", "AUD", "INR", "JPY", "KRW", "KWD", "BRL", "MXN", "NGN", "KES", "ZAR", "AED", "SGD", "PHP", "IDR"
    )
}
