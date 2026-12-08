package dev.phonetaskmanager.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Graph colours chosen to echo Windows Task Manager. */
object Accent {
    val Cpu = Color(0xFF2E8BE6)
    val Memory = Color(0xFF9B59D0)
    val Storage = Color(0xFF4CAF50)
    val Network = Color(0xFFE0883A)
    val NetworkUp = Color(0xFFC0392B)
    val Battery = Color(0xFF26A69A)
    val Thermal = Color(0xFFE5534B)
    val Gpu = Color(0xFF1E88E5)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Accent.Cpu)
        else -> lightColorScheme(primary = Accent.Cpu)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
