package app.friz.space.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val frizspace_colors = darkColorScheme(
    primary = Color(0xff6ce5d4),
    onPrimary = Color(0xff042b28),
    primaryContainer = Color(0xff163b3e),
    onPrimaryContainer = Color(0xffbcf6e9),
    background = Color(0xff090e17),
    onBackground = Color(0xffedf2fa),
    surface = Color(0xff121b29),
    onSurface = Color(0xffedf2fa),
    surfaceVariant = Color(0xff192536),
    onSurfaceVariant = Color(0xffa6b7cb),
    outline = Color(0xff35485f),
    error = Color(0xffffb4ab)
)

@Composable
fun frizspace_theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = frizspace_colors, content = content)
}
