package com.abood.buds4pro.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.abood.buds4pro.ui.theme.LocalOneUiColors

/**
 * Original high-craft Jetpack Compose Canvas artwork of the Galaxy Buds4 Pro pair
 * (brushed metallic blade stems, matte charcoal acoustic chamber, silicone tips, and ambient radial glow).
 * 100% clean original vector code safe for Public MIT release.
 */
@Composable
fun Buds4ProHeroArtwork(
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(175.dp),
    leftConnected: Boolean = true,
    rightConnected: Boolean = true
) {
    val c = LocalOneUiColors.current
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height * 0.48f

        // Subtle radial ambient glow matching One UI 7 Buds4 Pro header backdrop
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.spotlightTop.copy(alpha = 0.85f),
                    c.spotlightTop.copy(alpha = 0.28f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = size.width * 0.48f
            ),
            radius = size.width * 0.48f,
            center = Offset(cx, cy)
        )

        val budSpacing = size.width * 0.145f
        val scale = (size.height / 175f).coerceIn(0.65f, 1.35f)

        drawSingleBud4Pro(
            center = Offset(cx - budSpacing, cy),
            isLeft = true,
            scale = scale,
            alpha = if (leftConnected) 1f else 0.35f
        )
        drawSingleBud4Pro(
            center = Offset(cx + budSpacing, cy),
            isLeft = false,
            scale = scale,
            alpha = if (rightConnected) 1f else 0.35f
        )
    }
}

private fun DrawScope.drawSingleBud4Pro(
    center: Offset,
    isLeft: Boolean,
    scale: Float,
    alpha: Float
) {
    val dir = if (isLeft) -1f else 1f // tip points outward

    // Soft drop shadow beneath stem
    drawOval(
        color = Color.Black.copy(alpha = 0.38f * alpha),
        topLeft = Offset(center.x - 18f * scale, center.y + 56f * scale),
        size = Size(36f * scale, 10f * scale)
    )

    // Silicone eartip (matte graphite)
    val tipCenter = Offset(center.x + dir * 24f * scale, center.y - 26f * scale)
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF3E424A).copy(alpha), Color(0xFF1A1C20).copy(alpha)),
            start = Offset(tipCenter.x - 14f * scale, tipCenter.y - 16f * scale),
            end = Offset(tipCenter.x + 14f * scale, tipCenter.y + 16f * scale)
        ),
        topLeft = Offset(tipCenter.x - 14f * scale, tipCenter.y - 15f * scale),
        size = Size(28f * scale, 30f * scale)
    )

    // Acoustic dark housing bulb
    val headCenter = Offset(center.x + dir * 10f * scale, center.y - 28f * scale)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF454952).copy(alpha), Color(0xFF1C1E23).copy(alpha)),
            start = Offset(headCenter.x - 18f * scale, headCenter.y - 20f * scale),
            end = Offset(headCenter.x + 18f * scale, headCenter.y + 20f * scale)
        ),
        topLeft = Offset(headCenter.x - 18f * scale, headCenter.y - 19f * scale),
        size = Size(36f * scale, 38f * scale),
        cornerRadius = CornerRadius(17f * scale, 17f * scale)
    )

    // Outer dark metallic housing behind brushed titanium blade
    val stemW = 20f * scale
    val stemH = 96f * scale
    val stemLeft = center.x - stemW / 2f
    val stemTop = center.y - 44f * scale
    drawRoundRect(
        color = Color(0xFF23262C).copy(alpha = alpha),
        topLeft = Offset(stemLeft - dir * 2f * scale, stemTop),
        size = Size(stemW + 2f * scale, stemH),
        cornerRadius = CornerRadius(9f * scale, 9f * scale)
    )

    // Brushed metallic titanium blade face (Buds4 Pro signature flat metallic blade)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFB4BCC6).copy(alpha),
                Color(0xFF8C949E).copy(alpha),
                Color(0xFFA9B1BB).copy(alpha),
                Color(0xFF7B838D).copy(alpha)
            ),
            startY = stemTop,
            endY = stemTop + stemH
        ),
        topLeft = Offset(stemLeft, stemTop),
        size = Size(stemW, stemH),
        cornerRadius = CornerRadius(9f * scale, 9f * scale)
    )

    // Subtle specular rim highlight
    drawRoundRect(
        color = Color(0xFFE5EAF0).copy(alpha = 0.45f * alpha),
        topLeft = Offset(stemLeft + 1.5f * scale, stemTop + 2f * scale),
        size = Size(stemW - 3f * scale, stemH - 4f * scale),
        cornerRadius = CornerRadius(8f * scale, 8f * scale),
        style = Stroke(width = 1.2f * scale)
    )

    // Top acoustic mesh grille circle on blade
    drawCircle(
        color = Color(0xFF2F333A).copy(alpha = 0.85f * alpha),
        radius = 5.5f * scale,
        center = Offset(center.x, stemTop + 12f * scale)
    )
    drawCircle(
        color = Color(0xFF6B727C).copy(alpha = 0.55f * alpha),
        radius = 3.2f * scale,
        center = Offset(center.x, stemTop + 12f * scale)
    )

    // Subtle vertical brushed-metal center groove
    drawLine(
        color = Color(0xFF5D646E).copy(alpha = 0.35f * alpha),
        start = Offset(center.x, stemTop + 22f * scale),
        end = Offset(center.x, stemTop + stemH - 10f * scale),
        strokeWidth = 1.4f * scale,
        cap = StrokeCap.Round
    )
}

/**
 * Animated pinch-and-swipe stem illustration for MediaControlsScreen (original vector Canvas).
 */
@Composable
fun PinchGestureIllustration(modifier: Modifier = Modifier.fillMaxWidth().height(190.dp)) {
    val inf = rememberInfiniteTransition(label = "pinch")
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val c = LocalOneUiColors.current

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.45f
        val scale = (size.height / 190f).coerceIn(0.75f, 1.25f)

        // Draw single Buds4 Pro angled slightly
        drawSingleBud4Pro(Offset(cx, cy), isLeft = true, scale = scale * 1.1f, alpha = 1f)

        // Pulsing blue pinch touch indicator ring on the blade stem
        val pinchSpot = Offset(cx, cy + 20f * scale)
        drawCircle(
            color = c.accentBlue.copy(alpha = (1f - pulse) * 0.45f),
            radius = (14f + pulse * 26f) * scale,
            center = pinchSpot
        )
        drawCircle(
            color = c.accentBlue.copy(alpha = 0.72f),
            radius = 12f * scale,
            center = pinchSpot
        )

        // Stylized thumb silhouette pinching the stem
        val fingerPath = Path().apply {
            moveTo(cx + 95f * scale, size.height)
            cubicTo(
                cx + 68f * scale, cy + 22f * scale,
                cx + 35f * scale, cy + 4f * scale,
                cx + 6f * scale, cy + 18f * scale
            )
            cubicTo(
                cx - 10f * scale, cy + 26f * scale,
                cx - 4f * scale, cy + 48f * scale,
                cx + 16f * scale, cy + 56f * scale
            )
            lineTo(cx + 34f * scale, size.height)
            close()
        }
        drawPath(
            path = fingerPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF8C6E63), Color(0xFF6B534B)),
                start = Offset(cx, cy + 15f * scale),
                end = Offset(cx + 80f * scale, size.height)
            )
        )
    }
}

/**
 * Animated Nod-Yes / Shake-No illustration for HeadGesturesScreen.
 */
@Composable
fun HeadGestureIllustration(
    lastPositive: Boolean?,
    modifier: Modifier = Modifier.fillMaxWidth().height(150.dp)
) {
    val inf = rememberInfiniteTransition(label = "head")
    val phase by inf.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "head_motion"
    )
    val c = LocalOneUiColors.current

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val dx = if (lastPositive == false) phase * 18f else 0f
        val dy = if (lastPositive != false) phase * 12f else 0f
        val headCenter = Offset(cx + dx, cy + dy)

        // Glow ring reflecting last detected hardware gesture
        val ringColor = when (lastPositive) {
            true -> Color(0xFF34D399)
            false -> Color(0xFFF87171)
            null -> c.accentBlue
        }
        drawCircle(
            color = ringColor.copy(alpha = 0.22f),
            radius = 54f,
            center = headCenter
        )
        drawCircle(
            color = ringColor,
            radius = 38f,
            center = headCenter,
            style = Stroke(width = 4f)
        )
        // Minimalist earbuds dots on ears
        drawCircle(color = Color(0xFFD4DCE5), radius = 7f, center = Offset(headCenter.x - 42f, headCenter.y + 4f))
        drawCircle(color = Color(0xFFD4DCE5), radius = 7f, center = Offset(headCenter.x + 42f, headCenter.y + 4f))
    }
}
