package io.tedd.cmp.hig.glass.gl

import android.os.Trace
import android.util.Log

private const val PerfTag = "cmphig-perf"

/**
 * GL 경로 프레임 비용 계측. 기본은 꺼짐이며 `adb shell setprop log.tag.cmphig-perf VERBOSE` 후 앱을 다시 띄울 때만 켜진다.
 * 창 그리기 프레임마다 소스 기록 시간과 글래스별 렌더·대기 시간을 한 줄로 모아 기록하고 Trace 구간을 함께 남긴다.
 */
internal object GlPerf {
    val enabled: Boolean = Log.isLoggable(PerfTag, Log.VERBOSE)

    private val line = StringBuilder()
    private var frame = 0

    fun now(): Long = if (enabled) System.nanoTime() else 0L

    fun begin(name: String) {
        if (enabled) Trace.beginSection(name)
    }

    fun end() {
        if (enabled) Trace.endSection()
    }

    fun nextFrame() {
        if (!enabled) return
        flush()
        frame++
    }

    fun record(source: Int, w: Int, h: Int, start: Long) {
        if (enabled) line.append(" rec[s").append(source).append(' ').append(w).append('x').append(h).append("]=").append(span(start, System.nanoTime()))
    }

    fun note(id: Int, reason: String) {
        if (enabled) line.append(" g").append(id).append(" rej=").append(reason)
    }

    fun glass(id: Int, w: Int, h: Int, outcome: String, renderStart: Long, renderEnd: Long, waitEnd: Long) {
        if (!enabled) return
        line.append(" g").append(id).append('[').append(w).append('x').append(h).append(' ').append(outcome)
        if (renderEnd != 0L) line.append(" r=").append(span(renderStart, renderEnd)).append(" w=").append(span(renderEnd, waitEnd))
        line.append(']')
    }

    private fun flush() {
        if (line.isEmpty()) return
        Log.i(PerfTag, "f$frame$line")
        line.setLength(0)
    }

    private fun span(a: Long, b: Long): String = ((b - a) / 10000L / 100f).toString()
}
