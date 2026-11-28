package com.sherif.localagent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// ألوان ميدو — داكنة وهادية (زي ما اتفق في المعاينات).
private val MidoDarkColors = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    secondary = Color(0xFF66BB6A),
    background = Color(0xFF0F2027),
    surface = Color(0xFF1B2A33),
    onPrimary = Color(0xFF0F2027),
    onBackground = Color(0xFFECEFF1),
    onSurface = Color(0xFFECEFF1)
)

private val MidoLightColors = lightColorScheme(
    primary = Color(0xFF0277BD),
    secondary = Color(0xFF2E7D32),
    background = Color(0xFFF5F7F8),
    surface = Color(0xFFFFFFFF),
    onPrimary = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1B2A33),
    onSurface = Color(0xFF1B2A33)
)

/** ثيم ميدو — داكن افتراضيًا (مريح على M30s، وزي المعاينة المعتمدة). */
@Composable
fun MidoTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // الواجهة عربي — الاتجاه من اليمين للشمال دايمًا، مش حسب لغة الجهاز.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (darkTheme) MidoDarkColors else MidoLightColors,
            content = content
        )
    }
}
