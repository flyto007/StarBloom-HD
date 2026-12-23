package com.starbloom.hd.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class StarDot(val x: Float, val y: Float, val radius: Float, val alpha: Float, val tint: Int)

private val starField: List<StarDot> = run {
    val random = Random(20261222)
    List(86) {
        StarDot(
            x = random.nextFloat(),
            y = random.nextFloat(),
            radius = 0.55f + random.nextFloat() * 1.05f,
            alpha = 0.10f + random.nextFloat() * 0.32f,
            tint = random.nextInt(3)
        )
    }
}

@Composable
fun StarryBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF071424), Color(0xFF09192B), Color(0xFF06101D)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Aurora-like glows, deliberately subtle so dense text stays readable.
        val skyCenter = Offset(w * 0.86f, h * 0.02f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(SB.Sky.copy(alpha = 0.19f), SB.Violet.copy(alpha = 0.05f), Color.Transparent),
                center = skyCenter,
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = skyCenter
        )
        val mintCenter = Offset(w * 0.08f, h * 0.92f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(SB.Mint.copy(alpha = 0.12f), Color.Transparent),
                center = mintCenter,
                radius = w * 0.58f
            ),
            radius = w * 0.58f,
            center = mintCenter
        )
        // Faint orbital arcs add depth without competing with content.
        drawCircle(
            color = SB.Sky.copy(alpha = 0.055f),
            radius = w * 0.33f,
            center = Offset(w * 0.9f, -h * 0.08f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4f)
        )
        drawCircle(
            color = SB.Mint.copy(alpha = 0.045f),
            radius = w * 0.44f,
            center = Offset(w * 0.9f, -h * 0.08f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.0f)
        )
        for (i in 0 until 7) {
            val angle = Math.toRadians(24.0 + i * 22.0)
            val radius = w * 0.44f
            drawCircle(
                color = SB.Sky.copy(alpha = 0.12f),
                radius = if (i % 2 == 0) 1.6f else 1.05f,
                center = Offset(w * 0.9f + cos(angle).toFloat() * radius, -h * 0.08f + sin(angle).toFloat() * radius)
            )
        }
        for (star in starField) {
            val tint = when (star.tint) {
                0 -> Color.White
                1 -> SB.MintSoft
                else -> SB.Cream
            }
            drawCircle(
                color = tint.copy(alpha = star.alpha),
                radius = star.radius,
                center = Offset(star.x * w, star.y * h)
            )
        }
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    background: Brush = Brush.linearGradient(listOf(Color(0xF2132C46), Color(0xF20B1B2E))),
    borderColor: Color = Color.White.copy(alpha = 0.09f),
    contentPadding: PaddingValues = PaddingValues(22.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun PrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    height: Dp = 58.dp,
    colors: List<Color> = listOf(SB.Mint, Color(0xFF6DD0FF)),
    contentColor: Color = Color(0xFF052126)
) {
    val shape = RoundedCornerShape(19.dp)
    val background = if (enabled) {
        Brush.horizontalGradient(colors)
    } else {
        Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.06f)))
    }
    Row(
        modifier = modifier
            .heightIn(min = height)
            .clip(shape)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (enabled) contentColor else SB.TextMuted,
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = if (enabled) contentColor else SB.TextMuted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = if (enabled) contentColor else SB.TextMuted,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun OutlineActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 58.dp,
    contentColor: Color = SB.TextPrimary,
    borderColor: Color = Color.White.copy(alpha = 0.17f)
) {
    val shape = RoundedCornerShape(19.dp)
    Row(
        modifier = modifier
            .heightIn(min = height)
            .clip(shape)
            .background(Color.White.copy(alpha = if (enabled) 0.045f else 0.025f))
            .border(1.dp, if (enabled) borderColor else Color.White.copy(alpha = 0.08f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (enabled) contentColor else SB.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = if (enabled) contentColor else SB.TextMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PillChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    leadingDot: Boolean = false,
    fontSize: Int = 12,
    backgroundAlpha: Float = 0.12f,
    border: Boolean = true
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = backgroundAlpha))
            .then(if (border) Modifier.border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(50)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingDot) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text = text, color = color, fontSize = fontSize.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ScreenTitle(
    overline: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = overline.uppercase(), style = SBType.Overline)
            Spacer(Modifier.height(7.dp))
            Text(text = title, style = SBType.PageTitle)
            Spacer(Modifier.height(8.dp))
            Text(text = subtitle, style = SBType.PageSubtitle)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

@Composable
fun DividerLine(modifier: Modifier = Modifier, color: Color = SB.Divider) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun GradientProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.07f))
    ) {
        if (clamped > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(SB.Mint, SB.Sky)))
            )
        }
    }
}

@Composable
fun CenteredContent(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center, content = content)
}

@Composable
fun MaxWidthBox(width: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = width), content = content)
    }
}
