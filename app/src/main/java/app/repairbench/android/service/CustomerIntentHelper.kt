package app.repairbench.android.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import app.repairbench.android.data.local.ShopProfileEntity
import app.repairbench.android.domain.model.FinancialCalculator
import app.repairbench.android.domain.model.TicketDetailBundle
import java.io.File

object CustomerIntentHelper {

    fun formatTemplate(
        templateBody: String,
        bundle: TicketDetailBundle,
        profile: ShopProfileEntity
    ): String {
        val currency = profile.currencyCode
        val total = FinancialCalculator.formatMoney(bundle.financials.grandTotalMinor, currency)
        val balance = FinancialCalculator.formatMoney(bundle.financials.balanceDueMinor.coerceAtLeast(0L), currency)
        return templateBody
            .replace("{customer_name}", bundle.customer.fullName)
            .replace("{ticket_no}", bundle.ticket.ticketNumber)
            .replace("{device}", bundle.deviceDisplayName)
            .replace("{status}", bundle.status.label)
            .replace("{total}", total)
            .replace("{balance}", balance)
            .replace("{shop_name}", profile.shopName.ifBlank { "RepairBench" })
    }

    fun dialPhone(context: Context, phone: String) {
        if (phone.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone.trim())}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun sendSms(context: Context, phone: String, message: String) {
        val uri = Uri.parse("smsto:${Uri.encode(phone.trim())}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun shareTextMessage(context: Context, message: String, phone: String? = null) {
        val digitsOnly = phone?.filter { it.isDigit() }.orEmpty()
        // Offer direct Android Share Sheet (works seamlessly with WhatsApp, Signal, Telegram, SMS offline handoff)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            if (digitsOnly.isNotBlank()) {
                putExtra("address", digitsOnly)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Send Customer Update").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun shareDebugLog(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "RepairBench Redacted Debug Log")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Export Debug Log").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
