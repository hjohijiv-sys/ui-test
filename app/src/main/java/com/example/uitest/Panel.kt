package com.example.uitest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val CODE = """# addon1.py
import re
from mitmproxy import http, ctx

BLOQUEIO = re.compile(r"(adtrack|pixel-hub|appcore)\.")

class Addon1:
    def __init__(self):
        self.total = 0
        self.bloqueadas = 0

    def request(self, flow: http.HTTPFlow):
        host = flow.request.pretty_host
        self.total += 1
        if BLOQUEIO.search(host):
            self.bloqueadas += 1
            flow.response = http.Response.make(
                403, b"bloqueado", {"Content-Type": "text/plain"}
            )
            ctx.log.warn(f"[addon1] bloqueado {host}")

    def response(self, flow: http.HTTPFlow):
        tam = len(flow.response.content or b"")
        ctx.log.info(f"{flow.request.method} {flow.request.pretty_url} {tam}")

    def done(self):
        ctx.log.info(f"[addon1] {self.bloqueadas}/{self.total} bloqueadas")

addons = [Addon1()]"""

private val FILES = listOf(
    Triple("addon1.py", "/opt/proxy/addons/addon1.py", "script"),
    Triple("bloqueios.json", "/opt/proxy/config/bloqueios.json", "config"),
    Triple("regras.yaml", "/opt/proxy/config/regras.yaml", "config"),
    Triple("mitmproxy-ca-cert.pem", "~/.mitmproxy/mitmproxy-ca-cert.pem", "certificado"),
    Triple("captura.log", "/var/log/proxy/captura.log", "saída")
)

private fun highlight(code: String): AnnotatedString = buildAnnotatedString {
    append(code)
    val regex = Regex(
        """(#.*$)|("(?:[^"\\]|\\.)*")|\b(def|class|import|from|if|return|self|None|True|False|or)\b|\b(\d+)\b""",
        RegexOption.MULTILINE
    )
    for (m in regex.findAll(code)) {
        val style = when {
            m.groups[1] != null -> SpanStyle(color = C.comment, fontStyle = FontStyle.Italic)
            m.groups[2] != null -> SpanStyle(color = C.gr)
            m.groups[3] != null -> SpanStyle(color = C.vi)
            else -> SpanStyle(color = C.am)
        }
        addStyle(style, m.range.first, m.range.last + 1)
    }
}

@Composable
fun PanelContent(cap: Capture, closeFocus: FocusRequester, scroll: androidx.compose.foundation.ScrollState, onClose: () -> Unit, onToast: (String) -> Unit, modifier: Modifier) {
    val clipboard = LocalClipboardManager.current
    Column(modifier.padding(1.dp).semantics { paneTitle = "Addon 1" }) {
        Row(
            Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                BasicText("Addon 1", style = ts(18f, weight = FontWeight.SemiBold))
                BasicText("mitmproxy · Python", style = ts(12f, C.mu, line = 19.6f / 12f))
            }
            Tag(cap.st.tag, true)
            Close(closeFocus, onClose)
        }
        SelectionContainer(Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 14.dp, end = 14.dp, bottom = 16.dp)) {
                Section("Dados")
                Card {
                    listOf(
                        "Nome" to "addon1", "Versão" to "1.0.2", "Runtime" to "Python 3.11",
                        "Hooks" to "request, response, done", "Estado" to cap.st.state
                    ).forEachIndexed { i, (k, v) ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BasicText(k, style = ts(13.5f, C.mu))
                            BasicText(
                                v, Modifier.weight(1f),
                                ts(12.5f, mono = true, line = 18.9f / 12.5f).copy(textAlign = TextAlign.End)
                            )
                        }
                    }
                }
                Section("Arquivos referenciados")
                Card {
                    FILES.forEachIndexed { i, (name, path, tag) ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                BasicText(name, style = ts(13.5f, weight = FontWeight.Medium))
                                BasicText(path.breakAll(), style = ts(11.5f, C.mu, mono = true, line = 19.6f / 11.5f))
                            }
                            Tag(tag, false)
                        }
                    }
                }
                Section("Código", "Copiar") {
                    try {
                        clipboard.setText(AnnotatedString(CODE))
                        onToast("Código copiado")
                    } catch (e: Exception) {
                        onToast("Não foi possível copiar")
                    }
                }
                val code = remember { highlight(CODE) }
                Box(
                    Modifier.fillMaxWidth().box(C.bg, 12.dp).padding(1.dp)
                        .horizontalScroll(rememberScrollState()).padding(12.dp)
                ) {
                    BasicText(code, style = ts(12f, mono = true, line = 1.6f), softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(title.uppercase(), Modifier.weight(1f), ts(11.5f, C.mu, FontWeight.SemiBold, spacing = .06f))
        if (action != null) {
            val src = remember { MutableInteractionSource() }
            BasicText(
                action,
                Modifier.tap(src, 7.dp, onClick = onAction)
                    .box(Color.Transparent, 7.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                ts(11.5f, C.mu, FontWeight.Medium)
            )
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().box(C.bg, 12.dp).padding(horizontal = 13.dp, vertical = 5.dp)) { content() }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.ln))
}

@Composable
private fun Tag(text: String, active: Boolean) {
    BasicText(
        text,
        Modifier.background(if (active) Color(0xFF2C3A32) else C.sf2, RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        ts(11f, if (active) C.gr else C.mu)
    )
}

@Composable
private fun Close(focus: FocusRequester, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    Box(
        Modifier.focusRequester(focus)
            .tap(src, 9.dp, onClick = onClick)
            .background(if (hovered) C.sf2 else Color.Transparent, RoundedCornerShape(9.dp))
            .size(32.dp)
            .semantics { contentDescription = "Fechar" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(18.dp)) {
            scale(size.width / 24f, Offset.Zero) {
                drawLine(C.mu, Offset(6f, 6f), Offset(18f, 18f), 1.8f, StrokeCap.Round)
                drawLine(C.mu, Offset(18f, 6f), Offset(6f, 18f), 1.8f, StrokeCap.Round)
            }
        }
    }
}
