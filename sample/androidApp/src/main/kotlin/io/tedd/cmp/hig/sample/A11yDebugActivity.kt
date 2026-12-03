package io.tedd.cmp.hig.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tedd.cmp.hig.tokens.a11y.rememberHigAccessibility

class A11yDebugActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val a = rememberHigAccessibility()
            Column(Modifier.padding(24.dp, 96.dp)) {
                BasicText("reduceMotion=${a.reduceMotion}", style = TextStyle(fontSize = 22.sp))
                BasicText("increaseContrast=${a.increaseContrast}", style = TextStyle(fontSize = 22.sp))
                BasicText("boldText=${a.boldText}", style = TextStyle(fontSize = 22.sp))
                BasicText("contentSize=${a.contentSize}", style = TextStyle(fontSize = 22.sp))
                BasicText("reduceTransparency=${a.reduceTransparency}", style = TextStyle(fontSize = 22.sp))
            }
        }
    }
}
