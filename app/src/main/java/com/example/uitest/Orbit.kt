package com.example.uitest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

typealias M3 = Array<DoubleArray>

fun mul(a: M3, b: M3): M3 = Array(3) { i -> DoubleArray(3) { j -> a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j] } }
fun apply(m: M3, x: Double, y: Double, z: Double) = DoubleArray(3) { m[it][0] * x + m[it][1] * y + m[it][2] * z }
private fun rx(a: Double): M3 = arrayOf(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, cos(a), -sin(a)), doubleArrayOf(0.0, sin(a), cos(a)))
private fun ry(a: Double): M3 = arrayOf(doubleArrayOf(cos(a), 0.0, sin(a)), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(-sin(a), 0.0, cos(a)))
private fun transpose(a: M3): M3 = Array(3) { i -> DoubleArray(3) { j -> a[j][i] } }

private fun angle(a: M3, t: M3): Double {
    val r = mul(t, transpose(a))
    return acos(((r[0][0] + r[1][1] + r[2][2] - 1) / 2).coerceIn(-1.0, 1.0))
}

private fun step(a: M3, target: M3, k: Double): M3 {
    val r = mul(target, transpose(a))
    val th = angle(a, target)
    if (th < 1e-3) return target
    var u = doubleArrayOf(r[2][1] - r[1][2], r[0][2] - r[2][0], r[1][0] - r[0][1])
    val n = sqrt(u[0] * u[0] + u[1] * u[1] + u[2] * u[2])
    u = if (n < 1e-4) doubleArrayOf(0.0, 1.0, 0.0) else doubleArrayOf(u[0] / n, u[1] / n, u[2] / n)
    val c = cos(th * k)
    val s = sin(th * k)
    val t = 1 - c
    val (x, y, z) = u
    return mul(
        arrayOf(
            doubleArrayOf(t * x * x + c, t * x * y - s * z, t * x * z + s * y),
            doubleArrayOf(t * x * y + s * z, t * y * y + c, t * y * z - s * x),
            doubleArrayOf(t * x * z - s * y, t * y * z + s * x, t * z * z + c)
        ), a
    )
}

val M0: M3 = mul(rx(.4), ry(.6))
private val I3: M3 = arrayOf(doubleArrayOf(1.0, 0.0, 0.0), doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0))

/** Coordenadas em dp, relativas ao palco. */
class Frame(
    val m: M3, val mt: M3,
    val qx: Float, val qy: Float, val x: Float, val y: Float,
    val ax: Float, val ay: Float, val front: Boolean, val scale: Float
)

private class P(val x: Double, val y: Double, val z: Double, val s: Double)

class Orbit {
    var frame by mutableStateOf<Frame?>(null)
        private set
    var off by mutableStateOf(false)
        private set
    var hover = false
    var dragging = false
    var vx = 0.0
    var vy = 0.0
    var reset = false
    private var ph = 0.0
    private var spd = .2
    private var last = -1L
    private var m = M0
    private var mo = I3
    private var mt = M0

    fun turn(ax: Double, ay: Double) {
        val d = mul(rx(-ay), ry(ax))
        m = mul(d, m)
        mo = mul(d, mo)
        mt = mul(d, mt)
    }

    fun tick(now: Long, w: Double, h: Double, st: St, reduced: Boolean) {
        val dt = if (last < 0) 0.0 else min(.05, (now - last) / 1e9)
        last = now
        val tg = if (reduced || hover) 0.0 else when (st) {
            St.Stopped -> .2
            St.Starting -> .35
            St.Running -> .5
            St.Stopping -> .35
        }
        spd += (tg - spd) * min(1.0, dt * 3)
        ph += spd * dt * 1.6
        if (reset) {
            val k = 1 - exp(-5 * dt)
            m = step(m, M0, k)
            mt = step(mt, M0, k)
            mo = step(mo, I3, k)
            vx = 0.0
            vy = 0.0
            if (angle(m, M0) + angle(mt, M0) + angle(mo, I3) < .02) {
                m = M0
                mt = M0
                mo = I3
                reset = false
            }
        } else if (!dragging && !reduced) {
            turn(vx * dt, vy * dt)
            val f = exp(-2.5 * dt)
            vx *= f
            vy *= f
            m = mul(m, ry(dt * (.25 + spd * .6)))
        }
        off = angle(mt, M0) + angle(mo, I3) > .03

        val sz = min(w * .62, h * .72)
        val rs = sz * .425
        val cx = w / 2
        val cy = h / 2
        val ro = min(w / 2 - 50, h / 2 - 22) / 1.15
        fun pos(a: Double, k: Double): P {
            val r = ro * k * (1 + .14 * sin(ph * .9)) * (1 + .08 * sin(2.3 * a))
            val x = r * cos(a)
            val y0 = r * sin(a)
            val i = .95 + .4 * sin(ph * .31)
            val y1 = y0 * cos(i)
            val z = y0 * sin(i)
            val p = ph * .23
            val v = apply(mo, x * cos(p) - y1 * sin(p), x * sin(p) + y1 * cos(p), z)
            val s = 1 + v[2] / 520
            return P(cx + v[0] * s, cy + v[1] * s, v[2], s)
        }
        val a = ph * 1.3
        val p = pos(a, 1.0)
        val q = pos(a - .55, .6)
        val x = max(48.0, min(w - 48, p.x))
        val y = max(18.0, min(h - 18, p.y))
        var ax = cx
        var ay = cy
        var u = 0.0
        while (u <= 1.0) {
            val v = 1 - u
            val bx = v * v * cx + 2 * v * u * q.x + u * u * x
            val by = v * v * cy + 2 * v * u * q.y + u * u * y
            if (hypot(bx - cx, by - cy) > rs + 2) {
                ax = bx
                ay = by
                break
            }
            u += .02
        }
        frame = Frame(
            m, mt, q.x.toFloat(), q.y.toFloat(), x.toFloat(), y.toFloat(),
            ax.toFloat(), ay.toFloat(), p.z > 0, p.s.coerceIn(.8, 1.2).toFloat()
        )
    }
}

val Lines: List<List<Pair<Double, Double>>> =
    List(12) { l -> List(41) { i -> (-PI / 2 + i * PI / 40) to (l * PI / 6) } } +
        listOf(-60, -30, 0, 30, 60).map { la -> List(73) { i -> (la * PI / 180) to (i * PI / 36) } }

val Dots: List<Pair<Double, Double>> = List(36) { i -> kotlin.math.asin(1 - 2 * (i + .5) / 36) to i * 2.399963 }

fun project(m: M3, la: Double, lo: Double): DoubleArray {
    val c = cos(la)
    val v = apply(m, c * sin(lo), -sin(la), c * cos(lo))
    return doubleArrayOf(80 + 68 * v[0], 80 + 68 * v[1], v[2])
}
