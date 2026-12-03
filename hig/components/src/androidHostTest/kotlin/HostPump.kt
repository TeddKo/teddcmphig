package io.tedd.cmp.hig.components.glassshot

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/**
 * 호스트 시험의 프레임 구동. 일시정지 루퍼를 한 프레임 간격만큼 전진시킨 뒤 데코 뷰를 소프트웨어 캔버스에 그린다.
 * Robolectric 은 ViewRootImpl 의 실제 렌더 스레드 그리기를 수행하지 않으므로 그리기 패스를 여기서 명시적으로 1회 일으킨다.
 */
internal fun pumpFrame(activity: Activity) {
    ShadowLooper.idleMainLooper(FRAME_MS, TimeUnit.MILLISECONDS)
    activity.runOnUiThread {
        val v = activity.window.decorView
        if (v.width > 0 && v.height > 0) v.draw(Canvas(Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)))
    }
}

/** 호스트 시험의 유휴 구간. 실시간 슬립 대신 루퍼 시계를 [Tol.IDLE_WINDOW_MS] 만큼 프레임 단위로 전진시킨다. */
internal fun idleWindow(activity: Activity) = repeat((Tol.IDLE_WINDOW_MS / FRAME_MS).toInt()) { pumpFrame(activity) }

private const val FRAME_MS = 16L
