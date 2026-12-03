package io.tedd.cmp.hig.components.glassshot

import android.app.Activity

/** 실기에서는 실제 vsync 가 프레임을 구동하므로 무연산. */
@Suppress("UNUSED_PARAMETER")
internal fun pumpFrame(activity: Activity) = Unit

/** 실기의 유휴 구간은 실시간 대기. */
@Suppress("UNUSED_PARAMETER")
internal fun idleWindow(activity: Activity) = Thread.sleep(Tol.IDLE_WINDOW_MS)
