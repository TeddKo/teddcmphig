package io.tedd.cmp.hig.components.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toComposeRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import io.tedd.cmp.hig.components.foundation.findActivity

internal fun WindowLayoutInfo.toHigFoldState(): HigFoldState {
    val fold = displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull() ?: return HigFoldState.None
    val bounds = fold.bounds.toComposeRect()
    return HigFoldState(
        posture = if (fold.state == FoldingFeature.State.HALF_OPENED) HigPosture.HalfOpened else HigPosture.Flat,
        occlusions = if (fold.occlusionType == FoldingFeature.OcclusionType.FULL) listOf(bounds) else emptyList(),
        divisions = if (fold.isSeparating) listOf(bounds) else emptyList(),
    )
}

@Composable
actual fun rememberHigFoldState(): HigFoldState {
    if (LocalView.current.isInEditMode) return HigFoldState.None
    val activity = LocalContext.current.findActivity() ?: return HigFoldState.None
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var state by remember { mutableStateOf(HigFoldState.None) }
    LaunchedEffect(activity, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { state = it.toHigFoldState() }
        }
    }
    return state
}
