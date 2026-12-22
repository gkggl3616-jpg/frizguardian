package app.friz.guardian.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.friz.guardian.R
import app.friz.guardian.scanner.value_type

@Composable
fun data_type_picker(selected: value_type, on_select: (value_type) -> Unit, enabled: Boolean = true) {
    var help_type by remember { mutableStateOf<value_type?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        Text(stringResource(R.string.data_types), style = MaterialTheme.typography.titleLarge)

        for (pair in value_type.entries.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (type in pair) {
                    Surface(
                        color = if (selected == type) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).selectable(selected == type, enabled = enabled, role = Role.RadioButton) { on_select(type) }
                                    .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(type.label, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.data_type_size, type.bytes), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }

                            val help_label = stringResource(R.string.type_help_label, type.label)
                            IconButton(onClick = { help_type = type }, modifier = Modifier.semantics { contentDescription = help_label }) {
                                Text("?", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Text(stringResource(R.string.types_notice), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }

    val current_help = help_type
    if (current_help != null) {
        AlertDialog(
            onDismissRequest = { help_type = null },
            title = { Text(current_help.label) },
            text = { Text(stringResource(current_help.explanation)) },
            confirmButton = { TextButton(onClick = { help_type = null }) { Text(stringResource(R.string.close)) } }
        )
    }
}
