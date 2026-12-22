package app.friz.guardian.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.friz.guardian.R
import app.friz.guardian.catalog.application_t
import app.friz.guardian.scanner.value_type

private const val visible_matches = 100

@Composable
fun frizguardian_screen(
    authorized: Boolean?,
    applications: List<application_t>,
    selected: application_t?,
    snapshot_size: Int?,
    matches: IntArray?,
    value: String,
    selected_type: value_type,
    message: String?,
    reading: Boolean,
    refresh: () -> Unit,
    select_application: (application_t) -> Unit,
    clear_selection: () -> Unit,
    read_snapshot: () -> Unit,
    scan: () -> Unit,
    pick_image: () -> Unit,
    set_type: (value_type) -> Unit,
    update_value: (String) -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.ic_frizguardian), contentDescription = null, modifier = Modifier.size(44.dp))
                Text(stringResource(R.string.guardian_title), modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

                TextButton(onClick = if (selected == null) refresh else clear_selection) {
                    Text(stringResource(if (selected == null) R.string.refresh else R.string.back))
                }
            }

            when {
                authorized == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                authorized != true -> Text(message ?: stringResource(R.string.only_frizspace), color = MaterialTheme.colorScheme.onSurfaceVariant)
                selected == null -> catalog_list(applications, select_application, selected_type, set_type)
                else -> diagnostic_screen(selected, snapshot_size, matches, value, selected_type, message, reading, read_snapshot, scan, pick_image, set_type, update_value)
            }
        }
    }
}

@Composable
private fun catalog_list(applications: List<application_t>, select_application: (application_t) -> Unit, selected_type: value_type, set_type: (value_type) -> Unit) {
    var show_types by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Text(stringResource(R.string.catalog_title), style = MaterialTheme.typography.titleLarge)
        }

        item {
            TextButton(onClick = { show_types = !show_types }) {
                Text(stringResource(if (show_types) R.string.close else R.string.data_types))
            }

            if (show_types)
                data_type_picker(selected_type, set_type)
        }

        if (applications.isEmpty())
            item { Text(stringResource(R.string.no_apps), color = MaterialTheme.colorScheme.onSurfaceVariant) }

        items(applications, key = { it.package_name }) { application ->
            Card(
                onClick = { select_application(application) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(application.display_name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(application.package_name, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun diagnostic_screen(
    selected: application_t,
    snapshot_size: Int?,
    matches: IntArray?,
    value: String,
    selected_type: value_type,
    message: String?,
    reading: Boolean,
    read_snapshot: () -> Unit,
    scan: () -> Unit,
    pick_image: () -> Unit,
    set_type: (value_type) -> Unit,
    update_value: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(selected.display_name, style = MaterialTheme.typography.headlineSmall)
                    Text(selected.package_name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.version, selected.version_name), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.diagnostics_title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.diagnostics_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = read_snapshot, enabled = !reading, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.read_snapshot))
                }

                OutlinedButton(onClick = pick_image, enabled = !reading, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.screen_reader))
                }

                Text(stringResource(R.string.screen_reader_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

                data_type_picker(selected_type, set_type, !reading)

                OutlinedTextField(value = value, onValueChange = update_value, enabled = !reading, modifier = Modifier.fillMaxWidth(),
                    label = { Text(selected_type.label) }, placeholder = { Text(stringResource(R.string.search_value)) }, singleLine = true)

                if (snapshot_size != null) {
                    Text(stringResource(R.string.snapshot_size, snapshot_size))
                    Button(onClick = scan, enabled = !reading, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.search))
                    }
                }

                if (reading)
                    LinearProgressIndicator(Modifier.fillMaxWidth())

                if (message != null)
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (matches != null) {
            item {
                Text(stringResource(R.string.match_count, matches.size), style = MaterialTheme.typography.titleMedium)

                if (matches.size > visible_matches)
                    Text(stringResource(R.string.showing_first, visible_matches), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            items(minOf(matches.size, visible_matches)) { index ->
                Text(stringResource(R.string.match_value, matches[index]), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
