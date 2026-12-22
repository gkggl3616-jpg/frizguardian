package app.friz.space.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val frizspace_colors = darkColorScheme(
    primary = Color(0xff8be0c9),
    onPrimary = Color(0xff00382e),
    primaryContainer = Color(0xff18493f),
    onPrimaryContainer = Color(0xffb0f5e3),
    background = Color(0xff101217),
    onBackground = Color(0xffe2e5ed),
    surface = Color(0xff181b22),
    onSurface = Color(0xffe2e5ed),
    surfaceVariant = Color(0xff242832),
    onSurfaceVariant = Color(0xffaeb6c4),
    outline = Color(0xff404752),
    error = Color(0xffffb4ab)
)

@Composable
fun frizspace_theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = frizspace_colors, content = content)
}
