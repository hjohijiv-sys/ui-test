package com.example.uitest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class St(
    val label: String, val sub: String, val button: String, val tag: String, val state: String
) {
    Stopped("Parado", "proxy desligado", "Iniciar", "Inativo", "carregado"),
    Starting("Iniciando", "aguarde…", "Iniciando…", "Carregando", "carregando"),
    Running("Iniciado", "00:00", "Parar", "Ativo", "ativo"),
    Stopping("Parando", "aguarde…", "Parando…", "Encerrando", "encerrando")
}

data class LogLine(val id: Int, val parts: List<Pair<String, Color>>)

class Capture(private val scope: CoroutineScope) {
    var st by mutableStateOf(St.Stopped)
        private set
    var sub by mutableStateOf(St.Stopped.sub)
        private set
    var req by mutableIntStateOf(0)
        private set
    var blk by mutableIntStateOf(0)
        private set
    var kb by mutableIntStateOf(0)
        private set
    var seq by mutableIntStateOf(0)
        private set
    val lines = mutableStateListOf<LogLine>()

    private var t0 = 0L
    private var capture: Job? = null

    private val requests = listOf(
        Triple("GET", "api.github.com/repos/anthropics", "200"),
        Triple("GET", "fonts.gstatic.com/s/inter.woff2", "200"),
        Triple("POST", "sync.service.io/v2/beacon", "204"),
        Triple("GET", "cdn.update-srv.io/pkg/4.2.1", "200"),
        Triple("GET", "stream.video-cdn.tv/seg/221", "206"),
        Triple("GET", "mail.provedor.com/imap/inbox", "200")
    )
    private val blocked = listOf("metrics.adtrack.net", "api.pixel-hub.io", "telemetry.appcore.dev")

    init {
        log(C.mu, "[sistema]", "pronto. addon1.py carregado (inativo)")
        scope.launch {
            while (true) {
                delay(1000)
                if (st == St.Running) {
                    val s = (System.currentTimeMillis() - t0) / 1000
                    sub = (s / 60).toString().padStart(2, '0') + ":" + (s % 60).toString().padStart(2, '0')
                }
            }
        }
    }

    private fun set(s: St) {
        st = s
        sub = s.sub
    }

    private fun log(color: Color, tag: String, msg: String) = log(color, tag, listOf(msg to C.tx))

    private fun log(color: Color, tag: String, msg: List<Pair<String, Color>>) {
        val time = SimpleDateFormat("HH:mm:ss", Locale("pt", "BR")).format(Date())
        seq++
        lines.add(LogLine(seq, listOf(time to C.time, " " to C.tx, tag to color, " " to C.tx) + msg))
        while (lines.size > 150) lines.removeAt(0)
    }

    fun clear() = lines.clear()

    fun toggle() {
        if (st == St.Stopped) {
            set(St.Starting)
            scope.launch {
                log(C.bl, "[proxy]", "iniciando em 127.0.0.1:8080")
                delay(500)
                log(C.bl, "[proxy]", "certificado CA verificado")
                delay(500)
                log(C.bl, "[addon1]", "carregando /opt/proxy/addons/addon1.py")
                delay(500)
                log(C.gr, "[addon1]", "hooks registrados: request, response, done")
                delay(500)
                set(St.Running)
                t0 = System.currentTimeMillis()
                log(C.gr, "[proxy]", "captura iniciada")
                capture = scope.launch {
                    while (true) {
                        delay(1100)
                        generate()
                    }
                }
            }
        } else if (st == St.Running) {
            set(St.Stopping)
            capture?.cancel()
            val summary = "$blk/$req bloqueadas"
            scope.launch {
                log(C.am, "[proxy]", "encerrando captura…")
                delay(600)
                log(C.bl, "[addon1]", summary)
                delay(600)
                log(C.bl, "[proxy]", "conexões encerradas")
                delay(500)
                set(St.Stopped)
                log(C.mu, "[proxy]", "captura encerrada")
            }
        }
    }

    private fun generate() {
        req++
        if (Math.random() < .24) {
            blk++
            log(C.rd, "[addon1]", "bloqueado " + blocked[(Math.random() * 3).toInt()])
        } else {
            val (method, url, status) = requests[(Math.random() * requests.size).toInt()]
            val k = (Math.random() * 180 + 2).toInt()
            kb += k
            val ms = (Math.random() * 90 + 8).toInt()
            log(
                if (method == "GET") C.bl else C.am, method.padEnd(4),
                listOf("$url " to C.tx, status to C.gr, " " to C.tx, "$k KB · ${ms}ms" to C.mu)
            )
        }
    }

    fun data(): String = if (kb > 1024) String.format(Locale.US, "%.1f MB", kb / 1024.0) else "$kb KB"
}
