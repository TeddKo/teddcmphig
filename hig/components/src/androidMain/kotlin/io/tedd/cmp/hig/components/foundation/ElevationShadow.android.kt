package io.tedd.cmp.hig.components.foundation

import android.os.Build

internal actual val ElevationShadowHonorsColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
