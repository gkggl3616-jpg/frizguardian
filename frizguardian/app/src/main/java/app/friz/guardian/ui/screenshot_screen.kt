package app.friz.guardian.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.friz.guardian.R
import app.friz.guardian.ocr.c_screen_ocr
import app.friz.guardian.ocr.ocr_result_t
import app.friz.guardian.scanner.value_type
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun screenshot_screen(
    bitmap: Bitmap,
    result: ocr_result_t?,
    reading: Boolean,
    message: String?,
    change_image: () -> Unit,
    read_area: (android.graphics.Rect) -> Unit,
    region_changed: () -> Unit,
    use_value: (String) -> Unit
) {
    var start by remember(bitmap) { mutableStateOf(Offset.Zero) }
    var end by remember(bitmap) { mutableStateOf(Offset(1f, 1f)) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val tint = MaterialTheme.colorScheme.primary
    val selection = pixel_selection(start, end, bitmap.width, bitmap.height)

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.select_region), style = MaterialTheme.typography.titleMedium)

        Canvas(
            Modifier.fillMaxWidth().weight(1f).onSizeChanged { viewport = it }
                .pointerInput(bitmap, viewport, reading) {
                    if (!reading && viewport.width > 0 && viewport.height > 0) {
                        val image_rect = fit_image(bitmap.width, bitmap.height, viewport.width.toFloat(), viewport.height.toFloat())

                        detectDragGestures(
                            onDragStart = { position ->
                                start = normalize(position, image_rect)
                                end = start
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                end = normalize(change.position, image_rect)
                            },
                            onDragEnd = region_changed,
                            onDragCancel = region_changed
                        )
                    }
                }
        ) {
            val image_rect = fit_image(bitmap.width, bitmap.height, size.width, size.height)

            drawImage(image,
                dstOffset = IntOffset(image_rect.left.roundToInt(), image_rect.top.roundToInt()),
                dstSize = IntSize(image_rect.width.roundToInt().coerceAtLeast(1), image_rect.height.roundToInt().coerceAtLeast(1)))

            val selected_left = image_rect.left + minOf(start.x, end.x) * image_rect.width
            val selected_top = image_rect.top + minOf(start.y, end.y) * image_rect.height
            val selected_width = kotlin.math.abs(start.x - end.x) * image_rect.width
            val selected_height = kotlin.math.abs(start.y - end.y) * image_rect.height
            val top_left = Offset(selected_left, selected_top)
            val selected_size = Size(selected_width, selected_height)

            drawRect(tint.copy(alpha = 0.16f), topLeft = top_left, size = selected_size)
            drawRect(tint, topLeft = top_left, size = selected_size, style = Stroke(2.dp.toPx()))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = change_image, enabled = !reading, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.new_image))
            }

            Button(
                onClick = { read_area(selection) },
                enabled = !reading && selection.width() >= c_screen_ocr.minimum_region && selection.height() >= c_screen_ocr.minimum_region,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.scan_region))
            }
        }

        if (reading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(stringResource(R.string.reading_image), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (message != null)
            Text(message, color = MaterialTheme.colorScheme.error)

        if (result != null) {
            TextButton(onClick = {
                start = Offset.Zero
                end = Offset(1f, 1f)
                region_changed()
            }) {
                Text(stringResource(R.string.select_new_region))
            }

            Column(
                Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.recognized_text), style = MaterialTheme.typography.titleMedium)

                for (text in result.recognized_text)
                    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text(stringResource(R.string.numeric_candidates), style = MaterialTheme.typography.titleMedium)

                if (result.candidates.isEmpty())
                    Text(stringResource(R.string.no_numbers), color = MaterialTheme.colorScheme.onSurfaceVariant)

                for (candidate in result.candidates) {
                    val types = value_type.entries.filter { it.encode(candidate.value) != null }.joinToString { it.label }

                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(candidate.value, style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.ocr_agreement, candidate.agreement, result.passes), style = MaterialTheme.typography.bodySmall)

                            if (candidate.approximate)
                                Text(stringResource(R.string.ocr_approximate), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

                            if (types.isNotEmpty())
                                Text(stringResource(R.string.ocr_compatible, types), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

                            TextButton(onClick = { use_value(candidate.value) }, enabled = !reading) {
                                Text(stringResource(R.string.use_value))
                            }
                        }
                    }
                }

                Text(stringResource(R.string.ocr_notice), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

private fun fit_image(image_width: Int, image_height: Int, view_width: Float, view_height: Float): Rect {
    val scale = minOf(view_width / image_width, view_height / image_height)
    val width = image_width * scale
    val height = image_height * scale
    val left = (view_width - width) / 2f
    val top = (view_height - height) / 2f

    return Rect(left, top, left + width, top + height)
}

private fun normalize(position: Offset, image_rect: Rect): Offset =
    Offset(((position.x - image_rect.left) / image_rect.width).coerceIn(0f, 1f),
        ((position.y - image_rect.top) / image_rect.height).coerceIn(0f, 1f))

private fun pixel_selection(start: Offset, end: Offset, width: Int, height: Int): android.graphics.Rect =
    android.graphics.Rect(
        floor(minOf(start.x, end.x) * width).toInt().coerceIn(0, width),
        floor(minOf(start.y, end.y) * height).toInt().coerceIn(0, height),
        ceil(maxOf(start.x, end.x) * width).toInt().coerceIn(0, width),
        ceil(maxOf(start.y, end.y) * height).toInt().coerceIn(0, height)
    )
