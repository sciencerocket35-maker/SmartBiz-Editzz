package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.DancingScriptFamily
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.LightTextSecondary
import com.example.ui.theme.StudioEmerald

@Composable
fun SignaturePadDialog(
    onSaveSignature: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Draw, 1 = Type
    var typedName by remember { mutableStateOf("") }
    var inkColor by remember { mutableStateOf(Color(0xFF111827)) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasWidth by remember { mutableFloatStateOf(600f) }
    var canvasHeight by remember { mutableFloatStateOf(240f) }

    val inkPalette = listOf(
        Color(0xFF111827), // Charcoal Ink
        Color(0xFF1D4ED8), // Classic Blue Pen
        Color(0xFF047857)  // Emerald Ink
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.2.dp, LightOutline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Create Your Signature",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = LightTextPrimary
                )

                TabRow(selectedTabIndex = tab, containerColor = Color.White) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Draw") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Type") })
                }

                // Ink Color Picker
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ink color:", style = MaterialTheme.typography.bodySmall, color = LightTextSecondary)
                    inkPalette.forEach { c ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (inkColor == c) 3.dp else 1.dp,
                                    color = if (inkColor == c) StudioEmerald else LightOutline,
                                    shape = CircleShape
                                )
                                .clickable { inkColor = c }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (tab == 0) {
                        TextButton(
                            onClick = {
                                strokes.clear()
                                currentStroke = emptyList()
                            }
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }

                if (tab == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFBFCFD))
                            .border(1.5.dp, LightOutline, RoundedCornerShape(12.dp))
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
                                        if (currentStroke.size > 1) strokes.add(currentStroke)
                                        currentStroke = emptyList()
                                    }
                                )
                            }
                            .testTag("signature_canvas")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            canvasWidth = size.width.coerceAtLeast(1f)
                            canvasHeight = size.height.coerceAtLeast(1f)
                            // Baseline guide
                            drawLine(
                                color = Color(0xFFCBD5E1),
                                start = Offset(24f, size.height * 0.78f),
                                end = Offset(size.width - 24f, size.height * 0.78f),
                                strokeWidth = 1.5f
                            )
                            val allPaths = strokes + listOf(currentStroke)
                            allPaths.forEach { pts ->
                                if (pts.size > 1) {
                                    val p = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                    }
                                    drawPath(
                                        path = p,
                                        color = inkColor,
                                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }
                        if (strokes.isEmpty() && currentStroke.isEmpty()) {
                            Text(
                                text = "Sign here with your finger or mouse",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF6B7280),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = typedName,
                            onValueChange = { typedName = it },
                            label = { Text("Type your full name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFBFCFD))
                                .border(1.5.dp, LightOutline, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = typedName.ifBlank { "Your Signature" },
                                fontFamily = DancingScriptFamily,
                                fontSize = 36.sp,
                                color = inkColor
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = LightTextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = if (tab == 0) strokes.isNotEmpty() else typedName.isNotBlank(),
                        onClick = {
                            val bmp = if (tab == 0) {
                                renderStrokesToBitmap(strokes, canvasWidth, canvasHeight, inkColor.toArgb())
                            } else {
                                renderTypedSignature(typedName.trim(), inkColor.toArgb())
                            }
                            onSaveSignature(bmp)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("signature_save_button")
                    ) {
                        Text("Use Signature", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun renderStrokesToBitmap(
    strokes: List<List<Offset>>,
    srcW: Float,
    srcH: Float,
    colorArgb: Int
): Bitmap {
    val w = 640
    val h = 260
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    c.drawColor(AndroidColor.TRANSPARENT)
    val sx = w / srcW.coerceAtLeast(1f)
    val sy = h / srcH.coerceAtLeast(1f)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        style = AndroidPaint.Style.STROKE
        strokeWidth = 7f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    strokes.forEach { pts ->
        if (pts.size > 1) {
            val path = AndroidPath()
            path.moveTo(pts.first().x * sx, pts.first().y * sy)
            for (i in 1 until pts.size) path.lineTo(pts[i].x * sx, pts[i].y * sy)
            c.drawPath(path, paint)
        }
    }
    return bmp
}

private fun renderTypedSignature(text: String, colorArgb: Int): Bitmap {
    val w = 640
    val h = 200
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    c.drawColor(AndroidColor.TRANSPARENT)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        textSize = 72f
        textAlign = AndroidPaint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    }
    c.drawText(text, w / 2f, h * 0.64f, paint)
    return bmp
}
