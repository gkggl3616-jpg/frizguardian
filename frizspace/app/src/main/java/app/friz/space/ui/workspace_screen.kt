package app.friz.space.ui

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.text.format.Formatter
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.friz.space.R
import app.friz.space.packages.guest_package_t
import app.friz.space.packages.installed_package_t
import app.friz.space.vm.vm_probe_t

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun workspace_screen(
    packages: List<guest_package_t>,
    guardian_bundled: Boolean,
    probe: vm_probe_t?,
    installed: List<installed_package_t>?,
    busy: Boolean,
    message: String?,
    choose_apk: () -> Unit,
    load_installed: () -> Unit,
    add_installed: (String) -> Unit,
    remove_package: (String) -> Unit,
    inspect_device: () -> Unit,
    open_guardian: () -> Unit,
    clear_message: () -> Unit
) {
    val snackbar = remember { SnackbarHostState() }
    var add_sheet by rememberSaveable { mutableStateOf(false) }
    var installed_sheet by rememberSaveable { mutableStateOf(false) }
    var check_dialog by remember { mutableStateOf(false) }
    var selected_package by remember { mutableStateOf<guest_package_t?>(null) }

    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            clear_message()
        }
    }

    val add_label = stringResource(R.string.add_application)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (!busy && packages.isEmpty())
                        add_sheet = true
                    else if (!busy)
                        selected_package = packages.first()
                },
                containerColor = if (busy) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                contentColor = if (busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.size(64.dp).semantics { contentDescription = if (packages.isEmpty()) add_label else "Tek uygulama yuvası dolu. Paketi yönet" }
            ) {
                Text(if (packages.isEmpty()) "+" else "1/1", fontSize = if (packages.isEmpty()) 34.sp else 17.sp, fontWeight = FontWeight.Light)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 22.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.ic_frizspace), contentDescription = null, modifier = Modifier.size(45.dp))

                Column {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.workspace), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }

            vm_status_card(packages.isNotEmpty()) {
                inspect_device()
                check_dialog = true
            }

            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                Text(stringResource(R.string.importing), modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }

            Row(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.applications), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.count_of_packages, packages.size + if (guardian_bundled) 1 else 0), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                item {
                    application_tile(stringResource(R.string.guardian_name), stringResource(if (guardian_bundled) R.string.guardian_bundled else R.string.guardian_not_bundled), open_guardian) {
                        Image(painterResource(R.drawable.ic_frizguardian), contentDescription = null, modifier = Modifier.size(58.dp))
                    }
                }

                items(packages, key = { it.package_name }) { application ->
                    application_tile(application.display_name, stringResource(R.string.queued_status), { selected_package = application }) {
                        package_icon(application.icon, Modifier.size(58.dp))
                    }
                }
                if (packages.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.empty_packages), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }

    if (add_sheet) {
        ModalBottomSheet(onDismissRequest = { add_sheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tek uygulama ekleyebilirsin. Değiştirmek için önce mevcut paketi kaldır.")
                Text(stringResource(R.string.add_application), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

                option_row(R.string.add_installed, R.string.add_installed_description) {
                    add_sheet = false
                    installed_sheet = true
                    load_installed()
                }

                option_row(R.string.add_apk, R.string.add_apk_description) {
                    add_sheet = false
                    choose_apk()
                }
            }
        }
    }

    if (installed_sheet) {
        ModalBottomSheet(onDismissRequest = { installed_sheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            installed_picker(installed) { package_name ->
                installed_sheet = false
                add_installed(package_name)
            }
        }
    }

    if (check_dialog) {
        AlertDialog(
            onDismissRequest = { check_dialog = false },
            title = { Text(stringResource(R.string.device_check)) },
            text = { device_details(probe) },
            confirmButton = { TextButton(onClick = { check_dialog = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    selected_package?.let { application ->
        package_details(application, { selected_package = null }) {
            remove_package(application.package_name)
            selected_package = null
        }
    }
}

@Composable
private fun vm_status_card(has_package: Boolean, inspect: () -> Unit) {
    val context = LocalContext.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)))).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.engine_unavailable), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.engine_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { context.startActivity(android.content.Intent(context, app.friz.space.c_machine_activity::class.java).putExtra("share_package", has_package)) }) {
                    Text("Android’i aç")
                }
                OutlinedButton(onClick = inspect, shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.device_check))
                }
            }
        }
    }
}

@Composable
private fun application_tile(name: String, status: String, open: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = open).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.size(82.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                icon()
            }
        }

        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun package_icon(drawable: Drawable?, modifier: Modifier) {
    AndroidView(
        factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        modifier = modifier,
        update = { image -> image.setImageDrawable(drawable ?: image.context.packageManager.defaultActivityIcon) }
    )
}

@Composable
private fun option_row(title: Int, description: Int, click: () -> Unit) {
    Card(
        onClick = click,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(stringResource(description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun installed_picker(installed: List<installed_package_t>?, add: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = installed?.filter { it.display_name.contains(query.trim(), true) || it.package_name.contains(query.trim(), true) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.add_installed), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_applications)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        if (filtered == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (filtered.isEmpty()) {
            Text(stringResource(if (query.isBlank()) R.string.no_installed else R.string.no_search_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(filtered, key = { it.package_name }) { application ->
                    Row(
                        Modifier.fillMaxWidth().semantics { contentDescription = "Ekle: ${application.package_name}" }.clickable { add(application.package_name) }.padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AndroidView(
                            factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
                            modifier = Modifier.size(42.dp),
                            update = { image ->
                                val manager = image.context.packageManager
                                val drawable = try {
                                    manager.getApplicationIcon(application.package_name)
                                } catch (exception: PackageManager.NameNotFoundException) {
                                    manager.defaultActivityIcon
                                }

                                image.setImageDrawable(drawable)
                            }
                        )

                        Column(Modifier.weight(1f)) {
                            Text(application.display_name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            Text(application.package_name, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }

                        Text("+", color = MaterialTheme.colorScheme.primary, fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun package_details(application: guest_package_t, close: () -> Unit, remove: () -> Unit) {
    val context = LocalContext.current
    var confirm_remove by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(application.display_name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(application.package_name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.version, application.version_name))
                Text(stringResource(R.string.size, Formatter.formatShortFileSize(context, application.byte_count)))
                Text(stringResource(R.string.apk_count, application.apk_count))
                Text(stringResource(if (confirm_remove) R.string.remove_description else R.string.queued_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { if (confirm_remove) remove() else confirm_remove = true }) { Text(stringResource(R.string.remove_package)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(if (confirm_remove) R.string.cancel else R.string.close)) } }
    )
}

@Composable
private fun device_details(probe: vm_probe_t?) {
    val context = LocalContext.current

    if (probe == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        device_row(stringResource(R.string.android_version), stringResource(R.string.android_sdk, probe.android_version, probe.sdk_version))
        device_row(stringResource(R.string.architecture), probe.architecture)
        device_row(stringResource(R.string.processor_count), probe.processors.toString())
        device_row(stringResource(R.string.memory_total), Formatter.formatShortFileSize(context, probe.memory_total))
        device_row(stringResource(R.string.memory_free), Formatter.formatShortFileSize(context, probe.memory_available))
        device_row(stringResource(R.string.storage_free), Formatter.formatShortFileSize(context, probe.storage_available))

        device_row("GPU", probe.gpu)
        device_row("Grafik", probe.graphics)
        val thermal = listOf("Normal", "Hafif", "Orta", "Yüksek", "Kritik", "Acil", "Kapanma")
        device_row("Isı durumu", thermal.getOrElse(probe.thermal) { "Bilinmiyor" })
        val status = if (probe.kvm_api == null)
            stringResource(R.string.kvm_unknown)
        else if (probe.kvm_api == 12)
            stringResource(R.string.kvm_available, probe.kvm_api)
        else
            stringResource(R.string.kvm_unavailable)

        device_row(stringResource(R.string.kvm_status), status)
        Text(stringResource(R.string.kvm_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun device_row(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, modifier = Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
