package io.tedd.cmp.hig.components.foundation

/** 진단 로그 1줄(Android Logcat, 그 외 표준 출력). 디버그 플래그 뒤에서만 쓴다. */
internal expect fun higLog(message: String)
