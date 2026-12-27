package com.example.uitest

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay

fun String.breakAll(): String = buildString {
    val s = this@breakAll
    for (i in s.indices) {
        append(s[i])
        if (i < s.lastIndex && s[i] != ' ' && s[i + 1] != ' ') append('\u200B')
    }
}

@Composable
fun CaptureApp() {
    val density = LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density, 1f)) { Screen() }
}

@Composable
private fun Screen() {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val reduced = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val scope = rememberCoroutineScope()
    val cap = remember { Capture(scope) }
    val orbit = remember { Orbit() }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val top = insets.calculateTopPadding()
    val bottom = insets.calculateBottomPadding()

    var open by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    val reveal = remember { Animatable(0f) }
    val content = remember { Animatable(0f) }
    var center by remember { mutableStateOf(Offset.Zero) }
    var radius by remember { mutableStateOf(0f) }
    var stagePos by remember { mutableStateOf(Offset.Zero) }
    var panelPos by remember { mutableStateOf(Offset.Zero) }
    var panelSize by remember { mutableStateOf(Size.Zero) }
    val pillFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    val panelScroll = rememberScrollState()
    val duration = if (reduced) 0 else 520
    val easing = CubicBezierEasing(.65f, 0f, .35f, 1f)

    BackHandler(enabled = open) { open = false }

    fun geometry() {
        val f = orbit.frame ?: return
        val x = stagePos.x + f.x * density - panelPos.x
        val y = stagePos.y + f.y * density - panelPos.y
        center = Offset(x, y)
        radius = hypot(max(x, panelSize.width - x), max(y, panelSize.height - y)) + 4 * density
    }

    LaunchedEffect(open) {
        if (open) {
            reveal.snapTo(0f)
            visible = true
            withFrameNanos { }
            withFrameNanos { }
            panelScroll.scrollTo(0)
            geometry()
            reveal.animateTo(1f, tween(duration, easing = easing))
            runCatching { closeFocus.requestFocus() }
        } else if (visible) {
            geometry()
            reveal.snapTo(1f)
            runCatching { pillFocus.requestFocus() }
            reveal.animateTo(0f, tween(duration, easing = easing))
            visible = false
        }
    }
    LaunchedEffect(open) {
        if (open) {
            if (!reduced) delay(220)
            content.animateTo(1f, tween(if (reduced) 0 else 250, easing = Ease))
        } else content.animateTo(0f, tween(if (reduced) 0 else 250, easing = Ease))
    }

    var toast by remember { mutableStateOf("") }
    var toastCount by remember { mutableIntStateOf(0) }
    var toastOn by remember { mutableStateOf(false) }
    LaunchedEffect(toastCount) {
        if (toastCount > 0) {
            toastOn = true
            delay(1800)
            toastOn = false
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(C.page).onPreviewKeyEvent {
            if (open && it.key == Key.Escape && it.type == KeyEventType.KeyDown) {
                open = false
                true
            } else false
        },
        contentAlignment = Alignment.TopCenter
    ) {
        val height = maxHeight
        val stageHeight = max(290f, min(430f, height.value * .52f)).dp
        Box(
            Modifier.widthIn(max = 430.dp).fillMaxSize().clipToBounds().background(C.bg)
                .drawWithContent {
                    drawContent()
                    val w = 1.dp.toPx()
                    drawRect(C.ln, Offset.Zero, Size(w, size.height))
                    drawRect(C.ln, Offset(size.width - w, 0f), Size(w, size.height))
                }
                .padding(horizontal = 1.dp)
        ) {
            Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = top + 12.dp, bottom = bottom + 12.dp)) {
                Row(
                    Modifier.padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText("Captura", Modifier.weight(1f), ts(20f, weight = FontWeight.SemiBold, spacing = -.01f))
                    BasicText(
                        "127.0.0.1:8080",
                        Modifier.box(C.sf, 16.dp).padding(horizontal = 11.dp, vertical = 6.dp),
                        ts(12f, C.mu, mono = true)
                    )
                }
                Stage(
                    cap, orbit, reduced, pillFocus, { open = true },
                    Modifier.fillMaxWidth().height(stageHeight).onGloballyPositioned { stagePos = it.positionInRoot() }
                )
                MainButton(cap)
                Strip(cap)
                Terminal(
                    cap,
                    Modifier.weight(1f).layout { measurable, c ->
                        val h = max(c.maxHeight, 110.dp.roundToPx())
                        val p = measurable.measure(c.copy(minHeight = h, maxHeight = h))
                        layout(p.width, c.maxHeight) { p.place(0, 0) }
                    }
                )
            }

            val scrim by animateFloatAsState(if (open) 1f else 0f, tween(if (reduced) 0 else 400, easing = Ease), label = "scrim")
            val src = remember { MutableInteractionSource() }
            Box(
                Modifier.fillMaxSize().alpha(scrim).background(Color(0x8C0A0A0C))
                    .then(if (open) Modifier.clickable(src, null) { open = false } else Modifier)
            )

            if (visible) {
                val shape = RoundedCornerShape(18.dp)
                PanelContent(
                    cap, closeFocus, panelScroll, { open = false },
                    {
                        toast = it
                        toastCount++
                    },
                    Modifier
                        .padding(start = 14.dp, end = 14.dp, top = height * .08f, bottom = height * .08f)
                        .fillMaxSize()
                        .onGloballyPositioned {
                            panelPos = it.positionInRoot()
                            panelSize = Size(it.size.width.toFloat(), it.size.height.toFloat())
                        }
                        .drawWithContent {
                            val path = Path().apply { addOval(Rect(center, radius * reveal.value)) }
                            clipPath(path) { this@drawWithContent.drawContent() }
                        }
                        .box(C.sf, 18.dp, Color(0xFF43464D))
                        .clip(shape)
                        .clickable(remember { MutableInteractionSource() }, null) { }
                        .graphicsLayer { alpha = content.value }
                )
            }

            val shown by animateFloatAsState(if (toastOn) 1f else 0f, tween(if (reduced) 0 else 250, easing = Ease), label = "toast")
            BasicText(
                toast,
                Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 24.dp)
                    .graphicsLayer {
                        alpha = shown
                        translationY = (1 - shown) * 16.dp.toPx()
                    }
                    .background(C.light, RoundedCornerShape(18.dp))
                    .padding(horizontal = 15.dp, vertical = 8.dp),
                ts(13f, C.bg),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MainButton(cap: Capture) {
    val run = cap.st == St.Running
    val enabled = cap.st == St.Stopped || run
    val spec = tween<Color>(200, easing = Ease)
    val bg by animateColorAsState(if (run) C.sf2 else C.light, spec, label = "bg")
    val fg by animateColorAsState(if (run) C.rd else C.bg, spec, label = "fg")
    val alpha by animateFloatAsState(if (enabled) 1f else .5f, tween(200, easing = Ease), label = "alpha")
    val src = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
        BasicText(
            cap.st.button,
            Modifier.widthIn(max = 230.dp).fillMaxWidth().alpha(alpha)
                .tap(src, 11.dp, enabled) { cap.toggle() }
                .box(bg, 11.dp, if (run) C.ln else Color.Transparent)
                .padding(horizontal = if (run) 15.dp else 14.dp, vertical = if (run) 12.dp else 11.dp),
            ts(14f, fg, FontWeight.SemiBold).copy(textAlign = TextAlign.Center)
        )
    }
}

@Composable
private fun Strip(cap: Capture) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.padding(bottom = 10.dp).fillMaxWidth().height(IntrinsicSize.Min)
            .clip(shape).box(C.ln, 12.dp).padding(1.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        listOf("Requisições" to cap.req.toString(), "Bloqueadas" to cap.blk.toString(), "Dados" to cap.data())
            .forEach { (label, value) ->
                Column(Modifier.weight(1f).fillMaxHeight().background(C.sf).padding(horizontal = 10.dp, vertical = 8.dp)) {
                    BasicText(label, style = ts(11f, C.mu))
                    BasicText(value, style = ts(15f, weight = FontWeight.Medium, mono = true, line = 19.6f / 15f))
                }
            }
    }
}

@Composable
private fun Terminal(cap: Capture, modifier: Modifier) {
    val scroll: ScrollState = rememberScrollState()
    LaunchedEffect(cap.seq) {
        withFrameNanos { }
        scroll.scrollTo(scroll.maxValue)
    }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).box(C.sf, 12.dp).padding(1.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText("captura.log", Modifier.weight(1f), ts(12f, C.mu, mono = true, line = null))
            val src = remember { MutableInteractionSource() }
            val hovered by src.collectIsHoveredAsState()
            BasicText(
                "Limpar",
                Modifier.tap(src, 7.dp) { cap.clear() }
                    .background(if (hovered) C.sf2 else Color.Transparent, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                ts(12f, C.mu, mono = true, line = null)
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
        SelectionContainer(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 10.dp, vertical = 8.dp)) {
                cap.lines.forEach { line ->
                    BasicText(
                        buildAnnotatedString {
                            line.parts.forEach { (text, color) ->
                                withStyle(SpanStyle(color = color)) { append(text.breakAll()) }
                            }
                        },
                        style = ts(12f, mono = true, line = 1.55f)
                    )
                }
            }
        }
    }
}
