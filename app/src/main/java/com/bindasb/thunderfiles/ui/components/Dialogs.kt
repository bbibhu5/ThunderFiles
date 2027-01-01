package com.bindasb.thunderfiles.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bindasb.thunderfiles.model.FileItem
import com.bindasb.thunderfiles.model.RemoteConnection
import com.bindasb.thunderfiles.model.RemoteProtocol
import java.util.UUID

@Composable
fun CreateItemDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, isFolder: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isFolder by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Create New") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isFolder, onClick = { isFolder = true }, label = { Text("Folder") })
                    FilterChip(selected = !isFolder, onClick = { isFolder = false }, label = { Text("File") })
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isFolder) "Folder name" else "File name (e.g. notes.txt)") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name, isFolder) }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BatchRenameDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: (prefix: String, suffix: String, find: String, replace: String, sequence: Boolean) -> Unit
) {
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var addSeq by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Batch Rename ($count items)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Prefix") }, singleLine = true)
                OutlinedTextField(value = suffix, onValueChange = { suffix = it }, label = { Text("Suffix") }, singleLine = true)
                OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find text") }, singleLine = true)
                OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace with") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = addSeq, onCheckedChange = { addSeq = it })
                    Text("Append sequential numbers (_001, _002)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(prefix, suffix, findText, replaceText, addSeq) }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ArchivePasswordDialog(
    title: String,
    defaultName: String = "archive.zip",
    showNameField: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (name: String, password: String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showNameField) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Archive name") }, singleLine = true)
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (optional AES-256)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, password) }) { Text("Proceed") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PropertiesDialog(
    item: FileItem,
    computeChecksums: suspend (String) -> Map<String, String>,
    onDismiss: () -> Unit
) {
    var checksums by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(item.path) {
        if (!item.isDirectory) checksums = computeChecksums(item.path)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Properties & Checksums") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Name: ${item.name}", style = MaterialTheme.typography.titleMedium)
                Text("Path: ${item.path}", style = MaterialTheme.typography.bodyMedium)
                Text("Size: ${formatFileSize(item.size)}", style = MaterialTheme.typography.bodyMedium)
                Text("Modified: ${formatTimestamp(item.lastModified)}", style = MaterialTheme.typography.bodyMedium)
                if (item.permissions.isNotEmpty()) {
                    Text("Permissions: ${item.permissions}", style = MaterialTheme.typography.bodyMedium)
                }
                if (checksums.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    checksums.forEach { (algo, hash) ->
                        Text(algo, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(hash, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun AddConnectionDialog(
    onDismiss: () -> Unit,
    onSave: (RemoteConnection) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(RemoteProtocol.SMB) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf(protocol.defaultPort.toString()) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var share by remember { mutableStateOf("/") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("New Network Connection") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemoteProtocol.entries.take(3).forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p; port = p.defaultPort.toString() },
                            label = { Text(p.name) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemoteProtocol.entries.drop(3).forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p; port = p.defaultPort.toString() },
                            label = { Text(p.name) }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP Address") }, singleLine = true)
                OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, singleLine = true)
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(value = share, onValueChange = { share = it }, label = { Text("Share / Remote Path") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (host.isNotBlank()) {
                    onSave(
                        RemoteConnection(
                            id = UUID.randomUUID().toString(),
                            name = name.ifBlank { "${protocol.name} ($host)" },
                            protocol = protocol,
                            host = host.trim(),
                            port = port.toIntOrNull() ?: protocol.defaultPort,
                            username = username.trim(),
                            password = password,
                            shareOrPath = share.ifBlank { "/" }
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
