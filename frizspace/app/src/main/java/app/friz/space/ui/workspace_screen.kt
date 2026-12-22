package app.friz.space.ui

import android.content.pm.PackageManager
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.friz.space.R
import app.friz.space.profile.application_t
import app.friz.space.profile.workspace_mode
import app.friz.space.profile.workspace_t

@Composable
fun frizspace_screen(
    workspace: workspace_t,
    message: String?,
    installing: Boolean,
    create_profile: () -> Unit,
    open_profile: () -> Unit,
    import_apk: () -> Unit,
    open_guardian: () -> Unit,
    launch_application: (application_t) -> Unit,
    refresh_workspace: () -> Unit,
    clear_message: () -> Unit
) {
    val snackbar_host = remember { SnackbarHostState() }
    var search_query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(message) {
        if (message != null) {
            snackbar_host.showSnackbar(message)
            clear_message()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar_host) },
        containerColor = MaterialTheme.colorScheme.background
    ) { content_padding ->
        Column(Modifier.fillMaxSize().padding(content_padding).padding(horizontal = 20.dp)) {
            workspace_header(workspace.mode, refresh_workspace)
            when (workspace.mode) {
                workspace_mode.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                workspace_mode.setup -> workspace_panel(
                    R.string.profile_setup_title,
                    R.string.profile_setup_description,
                    R.string.profile_setup,
                    create_profile
                )
                workspace_mode.personal -> workspace_panel(
                    R.string.profile_open_title,
                    R.string.profile_open_description,
                    R.string.profile_open,
                    open_profile,
                    R.string.profile_paused_hint
                )
                workspace_mode.unavailable -> workspace_panel(
                    R.string.profile_unavailable,
                    R.string.profile_unavailable_description,
                    R.string.refresh,
                    refresh_workspace,
                    R.string.profile_paused_hint
                )
                workspace_mode.managed -> application_list(
                    workspace,
                    search_query,
                    { search_query = it },
                    installing,
                    import_apk,
                    open_guardian,
                    launch_application
                )
            }
        }
    }
}

@Composable
private fun workspace_header(mode: workspace_mode, refresh_workspace: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(R.drawable.ic_frizspace), contentDescription = null, modifier = Modifier.size(44.dp))

        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(if (mode == workspace_mode.managed) R.string.profile_work else R.string.profile_personal),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }

        TextButton(onClick = refresh_workspace) {
            Text(stringResource(R.string.refresh))
        }
    }
}

@Composable
private fun workspace_panel(title: Int, description: Int, action_label: Int, action: () -> Unit, hint: Int? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)

                Button(onClick = action, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(action_label))
                }

                if (hint != null)
                    Text(stringResource(hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }

        Text(stringResource(R.string.isolation_notice), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun application_list(
    workspace: workspace_t,
    search_query: String,
    update_query: (String) -> Unit,
    installing: Boolean,
    import_apk: () -> Unit,
    open_guardian: () -> Unit,
    launch_application: (application_t) -> Unit
) {
    val visible_applications = remember(workspace.applications, search_query) {
        val query = search_query.trim()

        if (query.isEmpty())
            workspace.applications
        else
            workspace.applications.filter { it.display_name.contains(query, ignoreCase = true) || it.package_name.contains(query, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.profile_work), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            stringResource(R.string.profile_owned_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FrizGuardian", style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.guardian_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

                        Button(onClick = open_guardian, enabled = !installing && !workspace.guardian_pending, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(when {
                                workspace.guardian_pending -> R.string.guardian_installing
                                workspace.guardian_update_available -> R.string.guardian_update
                                workspace.guardian_installed -> R.string.guardian_open
                                else -> R.string.guardian_install
                            }))
                        }
                    }
                }

                Button(onClick = import_apk, enabled = !installing, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (installing) R.string.import_installing else R.string.import_apk))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.applications), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.application_count, workspace.applications.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                OutlinedTextField(
                    value = search_query,
                    onValueChange = update_query,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.search_applications)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }

        if (visible_applications.isEmpty()) {
            item {
                Text(
                    stringResource(if (workspace.applications.isEmpty()) R.string.no_applications else R.string.no_search_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            }
        }

        items(visible_applications, key = { it.component_name.flattenToString() }) { application ->
            application_row(application) { launch_application(application) }
        }
    }
}

@Composable
private fun application_row(application: application_t, open: () -> Unit) {
    Card(
        onClick = open,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AndroidView(
                factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
                modifier = Modifier.size(40.dp),
                update = { image ->
                    val package_manager = image.context.packageManager
                    val drawable = try {
                        package_manager.getActivityIcon(application.component_name)
                    } catch (exception: PackageManager.NameNotFoundException) {
                        package_manager.defaultActivityIcon
                    }

                    image.setImageDrawable(drawable)
                }
            )

            Column(Modifier.weight(1f)) {
                Text(application.display_name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    application.package_name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
