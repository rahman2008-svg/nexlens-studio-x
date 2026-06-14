package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CanvasElement
import com.example.model.ElementType
import com.example.ui.theme.CyanNeon
import com.example.ui.theme.PinkNeon
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun CanvasWorkspace(
    adjustedBitmap: Bitmap?,
    elements: List<CanvasElement>,
    selectedElementId: String?,
    onElementSelect: (String?) -> Unit,
    onElementDragged: (String, Float, Float) -> Unit,
    onDeleteElement: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF030305))
            .pointerInput(Unit) {
                detectTapGestures {
                    onElementSelect(null) // deselect
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val maxWidthPx = constraints.maxWidth
        val maxHeightPx = constraints.maxHeight

        // Base Image editing box container
        Box(
            modifier = Modifier
                .wrapContentSize()
                .padding(16.dp),
            contentAlignment = Alignment.TopStart
        ) {
            // Background Image Render
            adjustedBitmap?.let { bitmap ->
                androidx.compose.foundation.Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Editing photo workspace",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            // Layer elements on top
            elements.forEach { element ->
                val isSelected = element.id == selectedElementId

                Box(
                    modifier = Modifier
                        .offset { IntOffset(element.x.roundToInt(), element.y.roundToInt()) }
                        .scale(element.scale)
                        .rotate(element.rotation)
                        .pointerInput(element.id) {
                            detectDragGestures(
                                onDragStart = { onElementSelect(element.id) }
                            ) { change, dragAmount ->
                                change.consume()
                                onElementDragged(
                                    element.id,
                                    element.x + dragAmount.x,
                                    element.y + dragAmount.y
                                )
                            }
                        }
                        .pointerInput(element.id) {
                            detectTapGestures {
                                onElementSelect(element.id)
                            }
                        }
                        .border(
                            width = if (isSelected) 1.5.dp else 0.dp,
                            color = if (isSelected) CyanNeon else Color.Transparent,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RenderElement(element = element)

                    // Quick Delete button above selected element layer
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (16).dp, y = (-24).dp)
                        ) {
                            IconButton(
                                onClick = { onDeleteElement(element.id) },
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(PinkNeon)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete element layer",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenderElement(element: CanvasElement) {
    when (element.type) {
        ElementType.TEXT -> {
            Text(
                text = element.text,
                color = parseColorSafely(element.colorHex),
                fontSize = element.fontSize.sp,
                fontWeight = FontWeight.Bold
            )
        }
        ElementType.SHAPE -> {
            // Render basic procedural geometric shapes beautifully offline
            val paintColor = parseColorSafely(element.colorHex)
            when (element.extraResName) {
                "circle" -> {
                    Canvas(modifier = Modifier.size(element.width.dp, element.height.dp)) {
                        drawCircle(color = paintColor)
                    }
                }
                "square" -> {
                    Box(
                        modifier = Modifier
                            .size(element.width.dp, element.height.dp)
                            .background(paintColor, RoundedCornerShape(4.dp))
                    )
                }
                "neon_border" -> {
                    Box(
                        modifier = Modifier
                            .size(element.width.dp, element.height.dp)
                            .border(3.dp, paintColor, RoundedCornerShape(8.dp))
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .size(element.width.dp, element.height.dp)
                            .background(paintColor)
                    )
                }
            }
        }
        ElementType.STICKER -> {
            // Render high-fidelity graphic badges procedural offline
            val badgeColor = when (element.extraResName) {
                "neon_star" -> CyanNeon
                "love_badge" -> PinkNeon
                "gradient_accent" -> Color(0xFF8B5CF6)
                else -> Color(0xFFFFCC00)
            }
            Box(
                modifier = Modifier
                    .size(element.width.dp, element.height.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.2f))
                    .border(2.dp, badgeColor, CircleShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (element.extraResName) {
                        "neon_star" -> "⭐ STAR"
                        "love_badge" -> "❤️ LOVE"
                        "gradient_accent" -> "✨ GLOW"
                        else -> "🔥 NEON"
                    },
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

fun parseColorSafely(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        Color.White
    }
}
