package com.picasothedeal.threatmatrix.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.picasothedeal.threatmatrix.data.FeedItem
import com.picasothedeal.threatmatrix.data.score
import com.picasothedeal.threatmatrix.data.severityLabel
import com.picasothedeal.threatmatrix.ui.theme.FragmentMono
import com.picasothedeal.threatmatrix.ui.theme.HankenGrotesk
import com.picasothedeal.threatmatrix.ui.theme.LocalPalette
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

val SoftCorner = RoundedCornerShape(3.dp)

// small monospaced capitals, the voice of every control and caption
@Composable
fun Label(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.ink,
    size: TextUnit = 11.sp,
    maxLines: Int = Int.MAX_VALUE,
    underline: Boolean = false
) {
    Text(
        text = text.uppercase(Locale.ROOT),
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = FragmentMono,
            fontSize = size,
            lineHeight = 1.5.em,
            letterSpacing = 0.03.em,
            textDecoration = if (underline) TextDecoration.Underline else TextDecoration.None
        )
    )
}

@Composable
fun Body(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.ink,
    size: TextUnit = 15.sp,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = 1.45.em,
    letterSpacing: TextUnit = 0.em,
    maxLines: Int = Int.MAX_VALUE
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = HankenGrotesk,
            fontWeight = weight,
            fontSize = size,
            lineHeight = lineHeight,
            letterSpacing = letterSpacing
        )
    )
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, size: TextUnit = 30.sp) {
    Body(text, modifier, size = size, weight = FontWeight.Medium, lineHeight = 1.05.em, letterSpacing = (-0.035).em)
}

// bracketed text button, drawn small with a comfortable touch area
@Composable
fun BracketButton(
    label: String,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center
    ) {
        Label(
            text = "[ $label ]",
            modifier = Modifier
                .background(if (solid) palette.ink else Color.Transparent, SoftCorner)
                .padding(horizontal = 5.dp, vertical = 4.dp),
            color = if (solid) palette.paper else palette.ink,
            maxLines = 1
        )
    }
}

@Composable
fun BoxButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    accent: Color = LocalPalette.current.ink,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = 44.dp)
            .background(if (primary) accent else Color.Transparent, SoftCorner)
            .border(1.dp, accent, SoftCorner)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(label, color = if (primary) LocalPalette.current.paper else accent, size = 12.sp, maxLines = 1)
    }
}

@Composable
fun LinkButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Label(label, underline = true, maxLines = 1)
    }
}

@Composable
fun Option(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    mark: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = 38.dp)
            .background(if (selected) palette.ink else Color.Transparent, SoftCorner)
            .border(1.dp, palette.ink, SoftCorner)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mark != null) {
            Box(Modifier.size(8.dp).background(mark))
            Spacer(Modifier.width(7.dp))
        }
        Label(label, color = if (selected) palette.paper else palette.ink, maxLines = 1)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.padding(bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(LocalPalette.current.ink))
        Spacer(Modifier.width(8.dp))
        Label(text)
    }
}

@Composable
fun Rule(modifier: Modifier = Modifier, strong: Boolean = false) {
    val palette = LocalPalette.current
    Box(modifier.fillMaxWidth().height(1.dp).background(if (strong) palette.ink else palette.rule))
}

@Composable
fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    boxed: Boolean = true,
    fontSize: TextUnit = 16.sp,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = LocalPalette.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = TextStyle(color = palette.ink, fontFamily = HankenGrotesk, fontSize = fontSize),
        cursorBrush = SolidColor(palette.ink),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { field ->
            Row(
                modifier = Modifier
                    .then(if (boxed) Modifier.border(1.dp, palette.ink, SoftCorner).padding(horizontal = 12.dp) else Modifier)
                    .heightIn(min = 46.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
            ) {
                Box(Modifier.weight(1f).padding(vertical = if (singleLine) 0.dp else 12.dp)) {
                    if (value.isEmpty()) {
                        Body(placeholder, color = palette.faint, size = fontSize, maxLines = if (singleLine) 1 else 3)
                    }
                    field()
                }
                trailing?.invoke()
            }
        }
    )
}

// severity and flags

@Composable
fun severityColor(severity: String): Color = when (severity) {
    "critical" -> LocalPalette.current.critical
    "high" -> LocalPalette.current.high
    "medium" -> LocalPalette.current.medium
    else -> LocalPalette.current.low
}

@Composable
fun SeverityTag(item: FeedItem) {
    val severity = item.severity ?: return
    val color = severityColor(severity)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(8.dp).background(color))
        Label(severityLabel(severity), color = color)
        item.cvss?.let { Label(score(it)) }
    }
}

@Composable
fun Flag(text: String, solid: Boolean) {
    val palette = LocalPalette.current
    Label(
        text = text,
        modifier = Modifier
            .background(if (solid) palette.ink else Color.Transparent, SoftCorner)
            .border(1.dp, palette.ink, SoftCorner)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        color = if (solid) palette.paper else palette.ink,
        size = 10.sp,
        maxLines = 1
    )
}

// exploit likelihood drawn as a ruler, one tick per five percent
@Composable
fun Ruler(value: Double, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val filled = max(if (value > 0) 1 else 0, (value * RULER_TICKS).roundToInt())
    Canvas(modifier.width(80.dp).height(11.dp)) {
        val step = 4.dp.toPx()
        repeat(RULER_TICKS) { i ->
            val on = i < filled
            val height = if (on) size.height else 6.dp.toPx()
            drawRect(
                color = if (on) palette.ink else palette.faint,
                topLeft = Offset(i * step, size.height - height),
                size = Size(1.dp.toPx(), height),
                alpha = if (on) 1f else 0.6f
            )
        }
    }
}

// the strip of ruler ticks in the header, a short mark every 6dp and a taller one every 30dp
@Composable
fun TickStrip(modifier: Modifier = Modifier) {
    val ink = LocalPalette.current.ink
    Canvas(modifier.height(10.dp)) {
        val step = 6.dp.toPx()
        var i = 0
        while (i * step < size.width) {
            val height = if (i % 5 == 0) size.height else size.height / 2
            drawRect(ink, Offset(i * step, size.height - height), Size(1.dp.toPx(), height), alpha = 0.55f)
            i++
        }
    }
}

// icons and logo

private fun path(data: String, evenOdd: Boolean = false): Path =
    PathParser().parsePathString(data).toPath().apply { if (evenOdd) fillType = PathFillType.EvenOdd }

@Composable
fun HeartIcon(filled: Boolean, color: Color, modifier: Modifier = Modifier) {
    val heart = remember { path("M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10Z") }
    IconCanvas(modifier) {
        if (filled) drawPath(heart, color)
        drawPath(heart, color, style = Stroke(1.6f))
    }
}

@Composable
fun CommentIcon(color: Color, modifier: Modifier = Modifier) {
    val bubble = remember { path("M5 5h14v11H10l-5 4V5Z") }
    IconCanvas(modifier) { drawPath(bubble, color, style = Stroke(1.6f)) }
}

@Composable
fun ExternalIcon(color: Color, modifier: Modifier = Modifier) {
    val arrow = remember { path("M9 6h9v9M18 6 7 17") }
    IconCanvas(modifier) { drawPath(arrow, color, style = Stroke(1.6f, cap = StrokeCap.Round)) }
}

@Composable
private fun IconCanvas(modifier: Modifier, draw: DrawScope.() -> Unit) {
    Canvas(modifier.size(15.dp)) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) { draw() }
    }
}

private class Moth {
    val wings = listOf(
        path("M28 20.5C20.5 15.5 9 15 2 19.5 0.5 26 3 33 8.5 36.5 15.5 37.5 22.5 35.5 28 31ZM8.9 26a3.6 3.6 0 1 0 7.2 0a3.6 3.6 0 1 0 -7.2 0Z", evenOdd = true),
        path("M27.5 32.5C22 35.5 14.5 38 12 43 11 50 15.5 55.5 21.5 56 26.5 53.5 29.5 47 29.5 39ZM16.4 46a3.1 3.1 0 1 0 6.2 0a3.1 3.1 0 1 0 -6.2 0Z", evenOdd = true),
        path("M10.8 26a1.7 1.7 0 1 0 3.4 0a1.7 1.7 0 1 0 -3.4 0Z"),
        path("M18.1 46a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0 -2.8 0Z"),
        path("M30.8 17.5C27.5 16 23.8 12 22.6 6.5 27 8.5 30.2 12.5 32 16.8Z")
    )
    val veins = path("M5.3 21.5C4.2 26 5.8 30.5 9.6 33.4M14.4 49C15.8 52 18.4 53.4 21.2 53.2M26 23.5 17.5 21M26.3 27.5 18.5 30.5")
    val antenna = path("M30.6 16.6 24.4 9.2M27.8 15.2 29.2 12.6M25.9 13 27.4 10.6M24.5 10.8 25.7 8.9")
    val body = listOf(
        path("M29.2 18.2a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0Z"),
        path("M32 20.5C36 20.5 37.8 23.5 37.8 27 37.8 30 35.5 32 32 32 28.5 32 26.2 30 26.2 27 26.2 23.5 28 20.5 32 20.5Z"),
        path("M27.2 33.4H36.8C37.3 40 36 47 32 52.5 28 47 26.7 40 27.2 33.4Z")
    )
    val bands = path("M27.3 37.6H36.7M27.9 42H36.1M29.3 46.3H34.7")
}

// the emperor moth from the website, flap keeps the wings moving while data loads
@Composable
fun Logo(modifier: Modifier = Modifier, flap: Boolean = false) {
    val palette = LocalPalette.current
    val moth = remember { Moth() }
    val fold = if (flap) {
        val transition = rememberInfiniteTransition(label = "moth")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.62f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "wings"
        )
        value
    } else 1f

    Canvas(modifier) {
        scale(size.minDimension / 64f, pivot = Offset.Zero) {
            val center = Offset(32f, 30f)
            for (side in listOf(1f, -1f)) {
                scale(scaleX = side * fold, scaleY = 1f, pivot = center) {
                    moth.wings.forEach { drawPath(it, palette.ink) }
                    drawPath(moth.veins, palette.paper, style = Stroke(1.1f, cap = StrokeCap.Round))
                    drawPath(moth.antenna, palette.paper, style = Stroke(0.8f, cap = StrokeCap.Round))
                }
            }
            moth.body.forEach { drawPath(it, palette.ink) }
            drawPath(moth.bands, palette.paper, style = Stroke(1.1f))
        }
    }
}

private const val RULER_TICKS = 20
