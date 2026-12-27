package com.example.uitest

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.view.PointerIcon.TYPE_GRAB
import android.view.PointerIcon.TYPE_GRABBING
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun Stage(cap: Capture, orbit: Orbit, reduced: Boolean, pillFocus: FocusRequester, onPill: () -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier.semantics { contentDescription = "Estado da captura" }) {
        val w = maxWidth.value
        val h = maxHeight.value
        val sz = min(w * .62f, h * .72f)
        val rs = sz * .425f
        val cx = w / 2
        val cy = h / 2
        val running = cap.st == St.Running
        val colorSpec = tween<Color>(if (reduced) 0 else 500, easing = Ease)
        val rope by animateColorAsState(if (running) C.gr else C.mu, colorSpec, label = "rope")

        LaunchedEffect(w, h, reduced) {
            while (true) withFrameNanos { orbit.tick(it, w.toDouble(), h.toDouble(), cap.st, reduced) }
        }

        Canvas(Modifier.fillMaxSize()) {
            val sw = sz * .7f
            val top = cy + rs + 10
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(102, 0, 0, 0)
                maskFilter = BlurMaskFilter((7.dp.toPx() - .5f) / .57735f, BlurMaskFilter.Blur.NORMAL)
            }
            drawIntoCanvas {
                it.nativeCanvas.drawOval(
                    (cx - sw / 2) * density, (top - 7) * density, (cx + sw / 2) * density, (top + 7) * density, paint
                )
            }
        }

        Canvas(Modifier.fillMaxSize().zIndex(1f)) {
            val f = orbit.frame ?: return@Canvas
            scale(density, Offset.Zero) {
                val path = Path().apply {
                    moveTo(cx, cy)
                    quadraticTo(f.qx, f.qy, f.x, f.y)
                }
                drawPath(path, rope, alpha = if (f.front) .75f else .4f, style = Stroke(1.4f, cap = StrokeCap.Round))
                drawCircle(rope, 3.5f, Offset(f.ax, f.ay))
            }
        }

        Orb(
            cap, orbit, reduced, sz,
            Modifier
                .zIndex(2f)
                .offset { IntOffset(((cx - sz / 2) * density).roundToInt(), ((cy - sz / 2) * density).roundToInt()) }
                .size(sz.dp)
        )

        Addon(orbit, running, reduced, pillFocus, onPill)

        Recenter(
            orbit.off,
            Modifier.zIndex(4f).align(Alignment.BottomEnd).padding(bottom = 6.dp)
        ) {
            orbit.reset = true
            orbit.dragging = false
        }
    }
}

@Composable
private fun Orb(cap: Capture, orbit: Orbit, reduced: Boolean, sz: Float, modifier: Modifier) {
    val st = cap.st
    val running = st == St.Running
    val busy = st == St.Starting || st == St.Stopping
    val spec = tween<Color>(if (reduced) 0 else 500, easing = Ease)
    val ring by animateColorAsState(if (running) C.gr else C.ln, spec, label = "ring")
    val tick by animateColorAsState(if (running) Color(0xFF4A6254) else C.ln, spec, label = "tick")
    val ripple = remember { Animatable(1f) }
    val spin = remember { Animatable(0f) }
    val arc = remember { Animatable(0f) }
    LaunchedEffect(running) {
        ripple.snapTo(1f)
        if (running && !reduced) {
            ripple.snapTo(0f)
            ripple.animateTo(1f, infiniteRepeatable(tween(3000, easing = CubicBezierEasing(0f, 0f, .58f, 1f))))
        }
    }
    LaunchedEffect(st) {
        spin.snapTo(0f)
        if (busy && !reduced) spin.animateTo(360f, infiniteRepeatable(tween(1200, easing = LinearEasing)))
    }
    LaunchedEffect(busy) {
        if (busy) arc.animateTo(1f, tween(if (reduced) 0 else 300, easing = Ease)) else arc.snapTo(0f)
    }

    val src = remember { MutableInteractionSource() }
    var grabbing by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val label = measurer.measure(st.label, ts(24f, weight = FontWeight.SemiBold))
    val sub = measurer.measure(cap.sub, ts(12f, C.mu, mono = true, line = null))

    Box(
        modifier
            .focusRing(keyboardFocused(src), (sz / 2).dp)
            .semantics {
                contentDescription = "Esfera de estado. Arraste ou use as setas para girar. ${st.label}, ${cap.sub}"
                liveRegion = LiveRegionMode.Polite
            }
            .onKeyEvent { e ->
                val k = when (e.key) {
                    Key.DirectionLeft -> -1 to 0
                    Key.DirectionRight -> 1 to 0
                    Key.DirectionUp -> 0 to -1
                    Key.DirectionDown -> 0 to 1
                    else -> null
                }
                if (k != null && e.type == KeyEventType.KeyDown) {
                    orbit.reset = false
                    orbit.turn(k.first * .25, k.second * .25)
                    true
                } else false
            }
            .focusable(interactionSource = src)
            .clip(CircleShape.takeIf { false } ?: androidx.compose.ui.graphics.RectangleShape)
            .pointerHoverIcon(PointerIcon(if (grabbing) TYPE_GRABBING else TYPE_GRAB))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val r = size.width / 2f
                    if ((down.position - Offset(r, r)).getDistance() > r) return@awaitEachGesture
                    down.consume()
                    orbit.reset = false
                    orbit.dragging = true
                    orbit.vx = 0.0
                    orbit.vy = 0.0
                    grabbing = true
                    var last = down.position
                    var time = down.uptimeMillis
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        c.consume()
                        if (!orbit.dragging || c.position == last) continue
                        val ax = (c.position.x - last.x) / density * .012
                        val ay = (c.position.y - last.y) / density * .012
                        val dt = max(.008, (c.uptimeMillis - time) / 1000.0)
                        orbit.turn(ax, ay)
                        orbit.vx = (ax / dt).coerceIn(-9.0, 9.0)
                        orbit.vy = (ay / dt).coerceIn(-9.0, 9.0)
                        last = c.position
                        time = c.uptimeMillis
                    }
                    orbit.dragging = false
                    grabbing = false
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val f = orbit.frame
            val center = Offset(80f, 80f)
            scale(size.width / 160f, Offset.Zero) {
                for (i in 0 until 48) {
                    val a = i / 48.0 * PI * 2
                    val c = cos(a).toFloat()
                    val s = sin(a).toFloat()
                    drawLine(tick, Offset(80 + c * 74, 80 + s * 74), Offset(80 + c * 79, 80 + s * 79), 1.5f)
                }
                val p = ripple.value
                if (running && p < 1f) scale(1 + .28f * p, center) {
                    drawCircle(C.gr, 68f, center, alpha = .4f * (1 - p), style = Stroke(1.2f))
                }
                drawCircle(
                    Brush.radialGradient(
                        0f to Color(0xFF3D4047), .55f to Color(0xFF272A2F), 1f to Color(0xFF16171A),
                        center = Offset(60.96f, 52.8f), radius = 115.6f
                    ), 68f, center
                )
                drawCircle(ring, 68f, center, style = Stroke(3f))
                clipPath(Path().apply { addOval(Rect(center, 68f)) }) {
                    if (f != null) surface(f.m)
                    rotate(-30f, Offset(58f, 50f)) {
                        drawOval(Color.White, Offset(32f, 35f), Size(52f, 30f), alpha = .05f)
                    }
                }
                if (busy) rotate(if (st == St.Stopping) -spin.value else spin.value, center) {
                    drawArc(
                        C.am, 0f, 100f / (2f * PI.toFloat() * 68f) * 360f, false,
                        Offset(12f, 12f), Size(136f, 136f), alpha = arc.value,
                        style = Stroke(3f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val f = orbit.frame ?: return@Canvas
            val la = asin(-M0[2][1])
            val lo0 = atan2(M0[2][0], M0[2][2])
            label(f, sz, la, lo0, label, sub)
            label(f, sz, la, lo0 + PI, label, sub)
        }
    }
}

private fun DrawScope.label(f: Frame, sz: Float, la: Double, lo: Double, a: TextLayoutResult, b: TextLayoutResult) {
    val c = cos(la)
    val sa = sin(la)
    val sl = sin(lo)
    val co = cos(lo)
    val n = apply(f.mt, c * sl, -sa, c * co)
    val e = apply(f.mt, co, 0.0, -sl)
    val north = apply(f.mt, -sa * sl, -c, -sa * co)
    val opacity = (n[2] * 3 - .2).coerceIn(0.0, 1.0).toFloat()
    if (opacity <= 0f) return
    val rs = sz * .425
    val matrix = Matrix().apply {
        setValues(
            floatArrayOf(
                e[0].toFloat(), -north[0].toFloat(), ((sz / 2 + rs * n[0]) * density).toFloat(),
                e[1].toFloat(), -north[1].toFloat(), ((sz / 2 + rs * n[1]) * density).toFloat(),
                0f, 0f, 1f
            )
        )
    }
    val width = max(a.size.width, b.size.width).toFloat()
    val gap = 2.dp.toPx()
    val height = a.size.height + gap + b.size.height
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.nativeCanvas.concat(matrix)
        canvas.translate(-width / 2, -height / 2)
        drawText(a, topLeft = Offset((width - a.size.width) / 2, 0f), alpha = opacity)
        drawText(b, topLeft = Offset((width - b.size.width) / 2, a.size.height + gap), alpha = opacity)
        canvas.restore()
    }
}

private fun DrawScope.surface(m: M3) {
    val front = Path()
    val back = Path()
    for (line in Lines) {
        var pf = false
        var pb = false
        for ((la, lo) in line) {
            val p = project(m, la, lo)
            val x = p[0].toFloat()
            val y = p[1].toFloat()
            if (p[2] >= 0) {
                if (pf) front.lineTo(x, y) else front.moveTo(x, y)
                pf = true
                pb = false
            } else {
                if (pb) back.lineTo(x, y) else back.moveTo(x, y)
                pb = true
                pf = false
            }
        }
    }
    drawPath(back, Color.White, alpha = .05f, style = Stroke(1f))
    drawPath(front, Color.White, alpha = .16f, style = Stroke(1f))
    for ((la, lo) in Dots) {
        val p = project(m, la, lo)
        if (p[2] > .05) drawCircle(Color.White, (1 + p[2]).toFloat(), Offset(p[0].toFloat(), p[1].toFloat()), alpha = .22f)
    }
    val north = project(m, PI / 2, 0.0)
    if (north[2] > 0) drawCircle(C.bl, 3f, Offset(north[0].toFloat(), north[1].toFloat()), alpha = .7f)
}

@Composable
private fun Addon(orbit: Orbit, running: Boolean, reduced: Boolean, focus: FocusRequester, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val front by remember { derivedStateOf { orbit.frame?.front ?: true } }
    val dot by animateColorAsState(if (running) C.gr else C.mu, tween(if (reduced) 0 else 500, easing = Ease), label = "dot")
    Row(
        Modifier
            .zIndex(if (front) 3f else 1f)
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = Constraints.Infinity))
                layout(p.width, p.height) {
                    val f = orbit.frame
                    if (f != null) p.placeWithLayer(
                        (f.x * density - p.width / 2f).roundToInt(),
                        (f.y * density - p.height / 2f).roundToInt()
                    ) {
                        scaleX = f.scale
                        scaleY = f.scale
                    }
                }
            }
            .focusRequester(focus)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        val mouse = e.changes.first().type == PointerType.Mouse
                        when (e.type) {
                            PointerEventType.Enter, PointerEventType.Press -> orbit.hover = true
                            PointerEventType.Exit -> orbit.hover = false
                            PointerEventType.Release -> if (!mouse) orbit.hover = false
                        }
                    }
                }
            }
            .tap(src, 18.dp, onClick = onClick)
            .box(if (hovered) Color(0xFF33363C) else C.sf2, 18.dp, Color(0xFF4A4D55))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(7.dp)) { drawCircle(dot) }
        BasicText("Addon 1", style = ts(13f, weight = FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun Recenter(enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val hot = enabled && hovered
    val bg by animateColorAsState(if (hot) C.sf2 else C.sf, tween(200, easing = Ease), label = "bg")
    val fg by animateColorAsState(if (hot) C.tx else C.mu, tween(200, easing = Ease), label = "fg")
    val alpha by animateFloatAsState(if (enabled) 1f else .35f, tween(200, easing = Ease), label = "alpha")
    var tip by remember { mutableStateOf(false) }
    LaunchedEffect(hovered) {
        tip = false
        if (hovered) {
            delay(500)
            tip = true
        }
    }
    Box(
        modifier
            .alpha(alpha)
            .tap(src, 10.dp, enabled, onClick)
            .box(bg, 10.dp)
            .size(34.dp)
            .semantics { contentDescription = "Centralizar esfera" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(18.dp)) {
            scale(size.width / 24f, Offset.Zero) {
                drawCircle(fg, 3f, Offset(12f, 12f), style = Stroke(1.8f))
                listOf(
                    Offset(12f, 3f) to Offset(12f, 6f), Offset(12f, 18f) to Offset(12f, 21f),
                    Offset(3f, 12f) to Offset(6f, 12f), Offset(18f, 12f) to Offset(21f, 12f)
                ).forEach { drawLine(fg, it.first, it.second, 1.8f, StrokeCap.Round) }
            }
        }
        if (tip) Popup(alignment = Alignment.TopEnd, offset = IntOffset(0, -80)) {
            BasicText("Centralizar", Modifier.box(C.sf2, 4.dp).padding(horizontal = 6.dp, vertical = 3.dp), ts(12f))
        }
    }
}
