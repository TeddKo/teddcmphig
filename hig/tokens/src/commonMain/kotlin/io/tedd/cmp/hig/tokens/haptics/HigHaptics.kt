package io.tedd.cmp.hig.tokens.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

enum class HigImpact { Light, Medium, Heavy, Soft, Rigid }

enum class HigNotification { Success, Warning, Error }

@Stable
interface HigHaptics {
    fun selection()
    fun impact(style: HigImpact = HigImpact.Medium, intensity: Float = 1f)
    fun notification(type: HigNotification)
    fun toggle(on: Boolean) = selection()
}

object HigHapticsNone : HigHaptics {
    override fun selection() {}
    override fun impact(style: HigImpact, intensity: Float) {}
    override fun notification(type: HigNotification) {}
}

@Composable
internal expect fun rememberPlatformHaptics(): HigHaptics

@Composable
fun rememberHigHaptics(enabled: Boolean = true): HigHaptics =
    if (enabled) rememberPlatformHaptics() else HigHapticsNone
