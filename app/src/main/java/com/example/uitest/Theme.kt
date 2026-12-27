package com.example.uitest

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

object C {
    val page = Color(0xFF151618)
    val bg = Color(0xFF1B1C1F)
    val sf = Color(0xFF232529)
    val sf2 = Color(0xFF2B2D32)
    val ln = Color(0xFF34373D)
    val tx = Color(0xFFC8CBD1)
    val mu = Color(0xFF868B94)
    val bl = Color(0xFF7D9BBD)
    val am = Color(0xFFB59D6B)
    val vi = Color(0xFF9B8DB8)
    val gr = Color(0xFF82A58F)
    val rd = Color(0xFFB58580)
    val light = Color(0xFFD0D3D9)
    val time = Color(0xFF62666E)
    val comment = Color(0xFF6C7078)
}

val Ease = CubicBezierEasing(.25f, .1f, .25f, 1f)

fun ts(
    size: Float,
    color: Color = C.tx,
    weight: FontWeight = FontWeight.Normal,
    mono: Boolean = false,
    line: Float? = 1.4f,
    spacing: Float = 0f
) = TextStyle(
    color = color,
    fontSize = size.sp,
    fontWeight = weight,
    fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
    lineHeight = if (line == null) TextUnit.Unspecified else (size * line).sp,
    letterSpacing = spacing.em,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)

fun Modifier.box(color: Color, radius: Dp, border: Color = C.ln): Modifier {
    val shape = RoundedCornerShape(radius)
    return background(color, shape).border(1.dp, border, shape)
}

fun Modifier.focusRing(show: Boolean, radius: Dp) = drawWithContent {
    drawContent()
    if (show) {
        val o = 3.dp.toPx()
        drawRoundRect(
            C.bl, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o),
            CornerRadius(radius.toPx() + o), style = Stroke(2.dp.toPx())
        )
    }
}

@Composable
fun keyboardFocused(src: MutableInteractionSource): Boolean {
    val focused by src.collectIsFocusedAsState()
    return focused && LocalInputModeManager.current.inputMode == InputMode.Keyboard
}

@Composable
fun Modifier.tap(src: MutableInteractionSource, radius: Dp, enabled: Boolean = true, onClick: () -> Unit): Modifier =
    focusRing(keyboardFocused(src), radius)
        .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
        .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
