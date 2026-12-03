package io.tedd.cmp.hig.glass.snapshot

import android.os.Trace
import android.util.Log

private const val PerfTag = "cmphig-perf"

/**
 * 스냅샷 경로(API 23~28) 비용 계측. 기본은 꺼짐이며 `adb shell setprop log.tag.cmphig-perf VERBOSE` 후 앱을 다시 띄울 때만 켜진다.
 * 구간마다 시작 시각(ms)과 소요 시간(ms)을 한 줄로 남기고 Trace 구간을 함께 남긴다.
 */
internal object SnapPerf {
    val enabled: Boolean = try {
        Log.isLoggable(PerfTag, Log.VERBOSE)
    } catch (e: RuntimeException) {
        false
    }

    fun begin(name: String): Long {
        if (!enabled) return 0L
        Trace.beginSection(name)
        return System.nanoTime()
    }

    fun end(name: String, start: Long, detail: String = "") {
        if (!enabled) return
        val now = System.nanoTime()
        Trace.endSection()
        Log.i(PerfTag, "sp t=${start / 10000L / 100f} d=${(now - start) / 10000L / 100f} $name $detail")
    }
}
