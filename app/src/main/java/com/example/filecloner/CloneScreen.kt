package com.example.filecloner

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloneApp(vm: CloneViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val snack = remember { SnackbarHostState() }
    var pendingIndex by remember { mutableStateOf<Int?>(null) }

    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pickSource(uri)
    }
    val saveZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.saveZip(uri)
    }
    val saveOne = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val i = pendingIndex
        if (uri != null && i != null) vm.saveOne(i, uri)
        pendingIndex = null
    }

    LaunchedEffect(Unit) { vm.events.collect { launchShare(ctx, it) } }
    LaunchedEffect(state.message) {
        state.message?.let {
            snack.showSnackbar(it)
            vm.dismissMessage()
        }
    }

    val busy = state.busy != null
    val hasSelection = state.selected.isNotEmpty()
    val scope = if (hasSelection) "${state.selected.size} selected" else "all ${state.names.size}"

    Scaffold(
        topBar = { TopAppBar(title = { Text("File Cloner") }) },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            state.busy?.let { label ->
                Text(label, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
                val p = state.progress
                if (p == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Pick any file, choose how many copies you want (up to ${CloneEngine.MAX_COPIES}), then download them as a ZIP or send them to your cloud storage.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = { pickFile.launch(arrayOf("*/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.source == null) "Choose a file" else "Choose a different file")
                        }
                        state.source?.let { s ->
                            Text(
                                "${s.displayName} · ${Formatter.formatFileSize(ctx, s.size)}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            OutlinedTextField(
                                value = state.countText,
                                onValueChange = vm::setCount,
                                label = { Text("Number of copies (1–${CloneEngine.MAX_COPIES})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = state.prefix,
                                onValueChange = vm::setPrefix,
                                label = { Text("File name prefix (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(onClick = vm::generate, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                Text("Create copies")
                            }
                        }
                    }
                }

                if (state.names.isNotEmpty() && state.source != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${state.names.size} copies ready", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = vm::selectAll, enabled = !busy) { Text("Select all") }
                                TextButton(onClick = vm::clearSelection, enabled = hasSelection && !busy) { Text("Clear") }
                            }
                            Text("ZIP actions use $scope.", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { saveZip.launch(CloneEngine.zipName(state.source!!)) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Download ZIP") }
                                CloudMenuButton("Upload ZIP ▾", !busy, Modifier.weight(1f), vm::shareZip)
                            }
                            CloudMenuButton(
                                "Send selected files (${state.selected.size}) ▾",
                                !busy && hasSelection,
                                Modifier.fillMaxWidth(),
                                vm::shareSelected,
                            )
                        }
                    }
                    itemsIndexed(state.names) { i, name ->
                        CloneRow(
                            name = name,
                            checked = i in state.selected,
                            enabled = !busy,
                            onToggle = { vm.toggle(i) },
                            onSave = {
                                pendingIndex = i
                                saveOne.launch(name)
                            },
                            onShare = { vm.shareOne(i, it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudMenuButton(label: String, enabled: Boolean, modifier: Modifier, onPick: (CloudTarget) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CloudTarget.values().forEach { t ->
                DropdownMenuItem(text = { Text(t.label) }, onClick = { open = false; onPick(t) })
            }
        }
    }
}

@Composable
private fun CloneRow(
    name: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onSave: () -> Unit,
    onShare: (CloudTarget) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box {
            IconButton(
                onClick = { menu = true },
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = "Options for $name" },
            ) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Download to device…") }, onClick = { menu = false; onSave() })
                CloudTarget.values().forEach { t ->
                    DropdownMenuItem(text = { Text("Upload to ${t.label}") }, onClick = { menu = false; onShare(t) })
                }
            }
        }
    }
}
