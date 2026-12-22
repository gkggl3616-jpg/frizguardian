package app.friz.space.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object c_guardian_colors {
    val panel = Color(0xf5111a26)
    val well = Color(0xff0b131e)
    val tile = Color(0xff223143)
    val rule = Color(0xff344558)
    val accent = Color(0xff63efcf)
    val active = Color(0xff163e41)
    val text = Color(0xfff1f6fc)
    val muted = Color(0xffb3c4d8)
    val amber = Color(0xffffcc75)
    val header = Brush.horizontalGradient(listOf(Color(0xff133e42), Color(0xff162536), Color(0xff192434)))
}

internal enum class tool_t(data: String) {
    search("M16 16L21 21 M18 10.5A7.5 7.5 0 1 1 3 10.5A7.5 7.5 0 1 1 18 10.5Z"),
    area("M3 8V3H8 M16 3H21V8 M21 16V21H16 M8 21H3V16 M7 8H17V16H7Z"),
    results("M8 5H21 M8 12H21 M8 19H21 M3 5H4 M3 12H4 M3 19H4"),
    save("M5 4Q5 3 6 3H18Q19 3 19 4V21L12 16L5 21Z"),
    saved("M5 4Q5 3 6 3H18Q19 3 19 4V21L12 16L5 21Z M9 9L11 11L15 7"),
    help("M22 12A10 10 0 1 1 2 12A10 10 0 1 1 22 12Z M9 9C9 5 15 5 15 9C15 12 12 11 12 14 M12 17V17.3"),
    minimize("M4 16H20"),
    close("M5 5L19 19 M5 19L19 5"),
    check("M5 12L10 17L20 6"),
    all("M5 3H19Q21 3 21 5V19Q21 21 19 21H5Q3 21 3 19V5Q3 3 5 3Z M7 12L11 16L17 8"),
    sort("M3 6H15 M3 12H12 M3 18H9 M18 9V21 M14 17L18 21L22 17"),
    trash("M3 6H21 M9 6V3H15V6 M6 6L7 21H17L18 6 M10 10V17 M14 10V17"),
    history("M3 4V10H9 M3 10A9 9 0 1 1 5 18 M12 7V12L15 14"),
    erase("M9 5H21V19H9L2 12Z M11 9L17 15 M11 15L17 9"),
    down("M6 9L12 15L18 9"),
    pause("M8 5V19 M16 5V19"),
    play("M6 4L20 12L6 20Z"),
    grip("M4 9H20 M4 15H20"),
    file("M6 3H14L19 8V21H5V3Z M14 3V8H19 M9 12H15 M9 16H15");

    val path = PathParser().parsePathString(data).toPath()
}

@Composable
internal fun glyph(icon: tool_t, color: Color = c_guardian_colors.text, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(icon.path, color, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun tool(icon: tool_t, label: String, color: Color = c_guardian_colors.text, size: Dp = 40.dp, action: () -> Unit) {
    Box(Modifier.size(size).clip(RoundedCornerShape(6.dp)).semantics { contentDescription = label }
        .clickable(role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
        glyph(icon, color)
    }
}

@Composable
internal fun action_key(label: String, modifier: Modifier, primary: Boolean = false, enabled: Boolean = true, action: () -> Unit) {
    val palette = c_guardian_colors
    val background = if (primary && enabled) palette.accent else palette.tile
    val foreground = when {
        !enabled -> palette.muted
        primary -> palette.well
        else -> palette.text
    }
    Box(modifier.height(42.dp).clip(RoundedCornerShape(6.dp)).background(background)
        .clickable(enabled = enabled, role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
        Text(label, color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
