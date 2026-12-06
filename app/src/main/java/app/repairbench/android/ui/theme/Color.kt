package app.repairbench.android.ui.theme

import androidx.compose.ui.graphics.Color
import app.repairbench.android.domain.model.PaymentStatus
import app.repairbench.android.domain.model.TicketStatus

// Precision ESD Workbench Light Palette
val BenchNavy = Color(0xFF0E4474)
val BenchNavyLight = Color(0xFF1A5E9A)
val BenchSky = Color(0xFF0284C7)
val BenchCopper = Color(0xFFD97706)
val BenchEmerald = Color(0xFF059669)
val BenchRose = Color(0xFFDC2626)

val LightBackground = Color(0xFFF4F6F9)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE8EEF5)
val LightOutline = Color(0xFFCBD5E1)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)

// Precision ESD Workbench Dark Palette
val DarkPrimary = Color(0xFF38BDF8)
val DarkOnPrimary = Color(0xFF042236)
val DarkPrimaryContainer = Color(0xFF0C3654)
val DarkOnPrimaryContainer = Color(0xFFBAE6FD)
val DarkSecondary = Color(0xFFF59E0B)
val DarkOnSecondary = Color(0xFF2E1A00)
val DarkSecondaryContainer = Color(0xFF452804)
val DarkOnSecondaryContainer = Color(0xFFFDE68A)
val DarkBackground = Color(0xFF0B1117)
val DarkSurface = Color(0xFF131B24)
val DarkSurfaceVariant = Color(0xFF1C2734)
val DarkOutline = Color(0xFF2D3C4E)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)

// OLED True Black overrides
val OledBackground = Color(0xFF000000)
val OledSurface = Color(0xFF0B0F14)
val OledSurfaceVariant = Color(0xFF151C24)

data class StatusColors(
    val container: Color,
    val content: Color,
    val accent: Color
)

object WorkbenchSemanticColors {
    fun forStatus(status: TicketStatus, dark: Boolean): StatusColors = when (status) {
        TicketStatus.RECEIVED -> if (dark) {
            StatusColors(Color(0xFF172B44), Color(0xFF93C5FD), Color(0xFF60A5FA))
        } else {
            StatusColors(Color(0xFFE0F2FE), Color(0xFF075985), Color(0xFF0284C7))
        }
        TicketStatus.DIAGNOSING -> if (dark) {
            StatusColors(Color(0xFF2B1E4E), Color(0xFFC4B5FD), Color(0xFFA78BFA))
        } else {
            StatusColors(Color(0xFFEDE9FE), Color(0xFF5B21B6), Color(0xFF7C3AED))
        }
        TicketStatus.WAITING_FOR_PARTS -> if (dark) {
            StatusColors(Color(0xFF422806), Color(0xFFFCD34D), Color(0xFFF59E0B))
        } else {
            StatusColors(Color(0xFFFEF3C7), Color(0xFF92400E), Color(0xFFD97706))
        }
        TicketStatus.REPAIRING -> if (dark) {
            StatusColors(Color(0xFF083842), Color(0xFF67E8F9), Color(0xFF06B6D4))
        } else {
            StatusColors(Color(0xFFCFFAFE), Color(0xFF155E75), Color(0xFF0891B2))
        }
        TicketStatus.READY -> if (dark) {
            StatusColors(Color(0xFF063A2B), Color(0xFF6EE7B7), Color(0xFF10B981))
        } else {
            StatusColors(Color(0xFFD1FAE5), Color(0xFF065F46), Color(0xFF059669))
        }
        TicketStatus.DELIVERED -> if (dark) {
            StatusColors(Color(0xFF1E293B), Color(0xFFCBD5E1), Color(0xFF94A3B8))
        } else {
            StatusColors(Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFF64748B))
        }
        TicketStatus.UNREPAIRABLE, TicketStatus.CANCELLED -> if (dark) {
            StatusColors(Color(0xFF45121B), Color(0xFFFCA5A5), Color(0xFFF43F5E))
        } else {
            StatusColors(Color(0xFFFFE4E6), Color(0xFF9F1239), Color(0xFFE11D48))
        }
    }

    fun forPayment(status: PaymentStatus, dark: Boolean): StatusColors = when (status) {
        PaymentStatus.PAID -> if (dark) {
            StatusColors(Color(0xFF063A2B), Color(0xFF6EE7B7), Color(0xFF10B981))
        } else {
            StatusColors(Color(0xFFD1FAE5), Color(0xFF065F46), Color(0xFF059669))
        }
        PaymentStatus.DEPOSIT_PAID, PaymentStatus.PARTIALLY_PAID -> if (dark) {
            StatusColors(Color(0xFF422806), Color(0xFFFCD34D), Color(0xFFF59E0B))
        } else {
            StatusColors(Color(0xFFFEF3C7), Color(0xFF92400E), Color(0xFFD97706))
        }
        PaymentStatus.UNPAID -> if (dark) {
            StatusColors(Color(0xFF45121B), Color(0xFFFCA5A5), Color(0xFFEF4444))
        } else {
            StatusColors(Color(0xFFFEE2E2), Color(0xFF991B1B), Color(0xFFDC2626))
        }
        PaymentStatus.OVERPAID -> if (dark) {
            StatusColors(Color(0xFF172B44), Color(0xFF93C5FD), Color(0xFF3B82F6))
        } else {
            StatusColors(Color(0xFFDBEAFE), Color(0xFF1E40AF), Color(0xFF2563EB))
        }
    }

    fun overdueBadge(dark: Boolean): StatusColors = if (dark) {
        StatusColors(Color(0xFF521219), Color(0xFFFECACA), Color(0xFFEF4444))
    } else {
        StatusColors(Color(0xFFFEE2E2), Color(0xFF991B1B), Color(0xFFDC2626))
    }

    fun dueTodayBadge(dark: Boolean): StatusColors = if (dark) {
        StatusColors(Color(0xFF472904), Color(0xFFFDE68A), Color(0xFFF59E0B))
    } else {
        StatusColors(Color(0xFFFEF3C7), Color(0xFF92400E), Color(0xFFD97706))
    }
}
