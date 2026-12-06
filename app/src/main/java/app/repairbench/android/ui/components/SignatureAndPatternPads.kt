package app.repairbench.android.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlin.math.hypot

/**
 * On-screen finger/stylus signature pad that renders crisp strokes and exports a PNG Bitmap.
 */
@Composable
fun SignaturePadDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSignatureCaptured: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 260)) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("signature_canvas_box"),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        currentStroke = listOf(start)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStroke = currentStroke + change.position
                                    },
                                    onDragEnd = {
                                        if (currentStroke.isNotEmpty()) {
                                            strokes.add(currentStroke)
                                            currentStroke = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        currentStroke = emptyList()
                                    }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Subtle baseline
                            val baseY = size.height * 0.78f
                            drawLine(
                                color = Color(0xFFCBD5E1),
                                start = Offset(24f, baseY),
                                end = Offset(size.width - 24f, baseY),
                                strokeWidth = 2f
                            )

                            val allStrokes = if (currentStroke.isNotEmpty()) strokes + listOf(currentStroke) else strokes
                            for (pts in allStrokes) {
                                if (pts.size == 1) {
                                    drawCircle(Color(0xFF0F172A), radius = 4f, center = pts.first())
                                } else if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) {
                                            lineTo(pts[i].x, pts[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(0xFF0F172A),
                                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }

                        if (strokes.isEmpty() && currentStroke.isEmpty()) {
                            Text(
                                text = "Sign here with finger or stylus",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            strokes.clear()
                            currentStroke = emptyList()
                        },
                        modifier = Modifier.testTag("signature_clear_button")
                    ) {
                        Text("Clear")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            enabled = strokes.isNotEmpty(),
                            onClick = {
                                val bmp = renderStrokesToBitmap(strokes.toList(), canvasSize)
                                onSignatureCaptured(bmp)
                            },
                            modifier = Modifier.testTag("signature_save_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

private fun renderStrokesToBitmap(strokes: List<List<Offset>>, canvasSize: IntSize): Bitmap {
    val outW = 720
    val outH = 260
    val srcW = canvasSize.width.coerceAtLeast(1).toFloat()
    val srcH = canvasSize.height.coerceAtLeast(1).toFloat()
    val scaleX = outW / srcW
    val scaleY = outH / srcH

    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    c.drawColor(AndroidColor.WHITE)

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        style = AndroidPaint.Style.STROKE
        strokeWidth = 5.5f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    for (pts in strokes) {
        if (pts.isEmpty()) continue
        if (pts.size == 1) {
            c.drawPoint(pts[0].x * scaleX, pts[0].y * scaleY, paint)
        } else {
            val p = AndroidPath().apply {
                moveTo(pts[0].x * scaleX, pts[0].y * scaleY)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x * scaleX, pts[i].y * scaleY)
                }
            }
            c.drawPath(p, paint)
        }
    }
    return bmp
}

/**
 * Interactive 3x3 Android unlock pattern recorder & viewer.
 * Encodes pattern as hyphenated 1..9 digits (e.g., "1-2-5-8-9").
 */
@Composable
fun PatternLockGrid(
    patternValue: String,
    editable: Boolean,
    onPatternChanged: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val selectedDots = remember(patternValue) {
        patternValue.split("-")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..9 }
            .distinct()
    }
    var dragDots by remember(patternValue) { mutableStateOf(selectedDots) }
    var activePointer by remember { mutableStateOf<Offset?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val dotIdleColor = MaterialTheme.colorScheme.outline

    fun findDotAt(pos: Offset, width: Float, height: Float): Int? {
        val cellW = width / 3f
        val cellH = height / 3f
        val hitRadius = minOf(cellW, cellH) * 0.34f
        for (idx in 0 until 9) {
            val col = idx % 3
            val row = idx / 3
            val cx = cellW * (col + 0.5f)
            val cy = cellH * (row + 0.5f)
            if (hypot(pos.x - cx, pos.y - cy) <= hitRadius) {
                return idx + 1
            }
        }
        return null
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Canvas(
                modifier = Modifier
                    .width(200.dp)
                    .aspectRatio(1f)
                    .padding(12.dp)
                    .then(
                        if (editable) {
                            Modifier
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val dot = findDotAt(start, size.width.toFloat(), size.height.toFloat())
                                            dragDots = if (dot != null) listOf(dot) else emptyList()
                                            activePointer = start
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            activePointer = change.position
                                            val dot = findDotAt(change.position, size.width.toFloat(), size.height.toFloat())
                                            if (dot != null && dot !in dragDots) {
                                                dragDots = dragDots + dot
                                            }
                                        },
                                        onDragEnd = {
                                            activePointer = null
                                            onPatternChanged?.invoke(dragDots.joinToString("-"))
                                        },
                                        onDragCancel = {
                                            activePointer = null
                                        }
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures { tap ->
                                        val dot = findDotAt(tap, size.width.toFloat(), size.height.toFloat())
                                        if (dot != null) {
                                            val next = if (dot in dragDots) dragDots else dragDots + dot
                                            dragDots = next
                                            onPatternChanged?.invoke(next.joinToString("-"))
                                        }
                                    }
                                }
                        } else {
                            Modifier
                        }
                    )
            ) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                fun centerOf(dot: Int): Offset {
                    val idx = dot - 1
                    return Offset(cellW * (idx % 3 + 0.5f), cellH * (idx / 3 + 0.5f))
                }

                val dots = if (editable) dragDots else selectedDots

                // Draw connecting segments
                for (i in 0 until dots.size - 1) {
                    drawLine(
                        color = primaryColor,
                        start = centerOf(dots[i]),
                        end = centerOf(dots[i + 1]),
                        strokeWidth = 8f,
                        cap = StrokeCap.Round
                    )
                }
                val pointer = activePointer
                if (editable && pointer != null && dots.isNotEmpty()) {
                    drawLine(
                        color = primaryColor.copy(alpha = 0.5f),
                        start = centerOf(dots.last()),
                        end = pointer,
                        strokeWidth = 6f,
                        cap = StrokeCap.Round
                    )
                }

                // Draw 9 nodes
                for (dot in 1..9) {
                    val c = centerOf(dot)
                    val isSelected = dot in dots
                    val isStart = dots.firstOrNull() == dot
                    if (isSelected) {
                        drawCircle(
                            color = (if (isStart) secondaryColor else primaryColor).copy(alpha = 0.22f),
                            radius = 24f,
                            center = c
                        )
                    }
                    drawCircle(
                        color = when {
                            isStart -> secondaryColor
                            isSelected -> primaryColor
                            else -> dotIdleColor
                        },
                        radius = if (isSelected) 11f else 7f,
                        center = c
                    )
                }
            }
        }

        if (editable) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (dragDots.isEmpty()) "Draw 3×3 pattern" else "Sequence: ${dragDots.joinToString(" → ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (dragDots.isNotEmpty()) {
                    TextButton(onClick = {
                        dragDots = emptyList()
                        onPatternChanged?.invoke("")
                    }) {
                        Text("Clear")
                    }
                }
            }
        } else if (selectedDots.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Start (amber) → ${selectedDots.joinToString(" → ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
