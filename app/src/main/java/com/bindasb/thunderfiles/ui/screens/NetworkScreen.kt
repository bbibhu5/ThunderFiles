package com.bindasb.thunderfiles.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bindasb.thunderfiles.ui.components.AddConnectionDialog
import com.bindasb.thunderfiles.viewmodel.ThunderViewModel

@Composable
fun NetworkScreen(
    vm: ThunderViewModel,
    onOpenRemoteInExplorer: () -> Unit
) {
    val connections by vm.connections.collectAsState()
    val ftpUrl by vm.ftpServerUrl.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Network & Servers", style = MaterialTheme.typography.headlineMedium)
                Button(onClick = { showAdd = true }, shape = CircleShape) {
                    Icon(Icons.Rounded.Add, null)
                    Text("Add")
                }
            }
        }

        // Built-in Wi-Fi FTP Server Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Wifi, null)
                        Text("Built-in Wi-Fi FTP Server", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = ftpUrl ?: "Share your phone's storage wirelessly over local Wi-Fi (Port 2121).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.toggleFtpServer() }, shape = CircleShape) {
                        Text(if (ftpUrl != null) "Stop FTP Server" else "Start FTP Server")
                    }
                }
            }
        }

        item {
            Text("Saved Remote Connections (SMB / FTP / SFTP / WebDAV)", style = MaterialTheme.typography.titleMedium)
        }

        if (connections.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No connections saved yet. Tap Add to connect to a LAN SMB share, FTP, SFTP, or WebDAV server.",
                        modifier = Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(connections, key = { it.id }) { conn ->
                Surface(
                    onClick = {
                        vm.connectRemote(conn)
                        onOpenRemoteInExplorer()
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Cloud, null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(conn.name, style = MaterialTheme.typography.titleMedium)
                            Text("${conn.protocol.label} • ${conn.host}:${conn.port}", style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { vm.removeConnection(conn.id) }) {
                            Icon(Icons.Rounded.Delete, "Delete")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddConnectionDialog(
            onDismiss = { showAdd = false },
            onSave = {
                showAdd = false
                vm.addConnection(it)
            }
        )
    }
}
