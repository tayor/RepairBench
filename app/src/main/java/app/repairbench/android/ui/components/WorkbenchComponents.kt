package app.repairbench.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tablet
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.repairbench.android.domain.model.DeviceCategory
import app.repairbench.android.domain.model.PaymentStatus
import app.repairbench.android.domain.model.TicketStatus
import app.repairbench.android.ui.theme.LocalIsDarkTheme
import app.repairbench.android.ui.theme.MonoFontFamily
import app.repairbench.android.ui.theme.WorkbenchSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun statusIcon(status: TicketStatus): ImageVector = when (status) {
    TicketStatus.RECEIVED -> Icons.Rounded.Inbox
    TicketStatus.DIAGNOSING -> Icons.Rounded.Search
    TicketStatus.WAITING_FOR_PARTS -> Icons.Rounded.HourglassTop
    TicketStatus.REPAIRING -> Icons.Rounded.Build
    TicketStatus.READY -> Icons.Rounded.CheckCircle
    TicketStatus.DELIVERED -> Icons.Rounded.DoneAll
    TicketStatus.UNREPAIRABLE -> Icons.Rounded.Block
    TicketStatus.CANCELLED -> Icons.Rounded.Cancel
}

fun categoryIcon(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.PHONE -> Icons.Rounded.Smartphone
    DeviceCategory.LAPTOP -> Icons.Rounded.Laptop
    DeviceCategory.TABLET -> Icons.Rounded.Tablet
    DeviceCategory.DESKTOP -> Icons.Rounded.Computer
    DeviceCategory.CONSOLE -> Icons.Rounded.SportsEsports
    DeviceCategory.SMARTWATCH -> Icons.Rounded.Watch
    DeviceCategory.AUDIO -> Icons.Rounded.Headphones
    DeviceCategory.OTHER -> Icons.Rounded.DevicesOther
}

@Composable
fun StatusPill(
    status: TicketStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val colors = WorkbenchSemanticColors.forStatus(status, isDark)
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(RoundedCornerShape(100.dp)).clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(100.dp),
        color = colors.container,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 4.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = statusIcon(status),
                contentDescription = status.label,
                tint = colors.content,
                modifier = Modifier.size(if (compact) 13.dp else 15.dp)
            )
            Text(
                text = if (compact) status.shortLabel else status.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PaymentStatusPill(
    status: PaymentStatus,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = WorkbenchSemanticColors.forPayment(status, isDark)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = colors.container,
        border = BorderStroke(0.75.dp, colors.accent.copy(alpha = 0.30f))
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun UrgencyBadge(
    label: String,
    isOverdue: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colors = if (isOverdue) {
        WorkbenchSemanticColors.overdueBadge(isDark)
    } else {
        WorkbenchSemanticColors.dueTodayBadge(isDark)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = colors.container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isOverdue) Icons.Rounded.Warning else Icons.Rounded.Schedule,
                contentDescription = label,
                tint = colors.content,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.content,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MonoTicketCode(
    code: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = code,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(Modifier.height(18.dp))
                action()
            }
        }
    }
}

object BenchDateFormatter {
    fun formatDateTime(millis: Long): String {
        val fmt = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun formatShortDate(millis: Long, pattern: String = "MMM d, yyyy"): String {
        return try {
            SimpleDateFormat(pattern.ifBlank { "MMM d, yyyy" }, Locale.getDefault()).format(Date(millis))
        } catch (_: Exception) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatCompactDateTime(millis: Long): String {
        return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))
    }
}
