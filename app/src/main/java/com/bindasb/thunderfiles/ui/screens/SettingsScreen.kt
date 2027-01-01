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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bindasb.thunderfiles.model.ExpressiveAccent
import com.bindasb.thunderfiles.model.ThemeMode
import com.bindasb.thunderfiles.viewmodel.ThunderViewModel

@Composable
fun SettingsScreen(vm: ThunderViewModel) {
    val settings by vm.settings.collectAsState()
    val rootAvailable by vm.rootAvailable.collectAsState()
    val trash by vm.trashEntries.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
        }

        // Material 3 Expressive & Monet Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Material 3 Expressive & Monet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    SettingSwitchRow(
                        title = "Monet Dynamic Color",
                        subtitle = "Match app palette to your Android wallpaper",
                        checked = settings.useMonet,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(useMonet = v) } }
                    )
                    SettingSwitchRow(
                        title = "AMOLED Pure Black",
                        subtitle = "Use true #000000 surfaces in dark theme",
                        checked = settings.amoledDark,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(amoledDark = v) } }
                    )
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { vm.updateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text("Expressive Accent (when Monet is off)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveAccent.entries.forEach { accent ->
                            FilterChip(
                                selected = settings.accent == accent,
                                onClick = { vm.updateSettings { it.copy(accent = accent) } },
                                label = { Text(accent.label.substringBefore(" ")) }
                            )
                        }
                    }
                }
            }
        }

        // Explorer & Security Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Explorer & Security", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    SettingSwitchRow(
                        title = "Dual-Pane Explorer",
                        subtitle = "Enable independent Pane A & Pane B browsing",
                        checked = settings.dualPaneEnabled,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(dualPaneEnabled = v) } }
                    )
                    SettingSwitchRow(
                        title = "Show Hidden Files",
                        subtitle = "Display dotfiles and hidden system folders",
                        checked = settings.showHiddenFiles,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(showHiddenFiles = v) } }
                    )
                    SettingSwitchRow(
                        title = "Root Explorer (Magisk / KernelSU / APatch)",
                        subtitle = if (rootAvailable) "su binary detected" else "No su binary detected on device",
                        checked = settings.rootEnabled,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(rootEnabled = v) } }
                    )
                    SettingSwitchRow(
                        title = "Recycle Bin Protection",
                        subtitle = "Move deleted files to .ThunderTrash instead of erasing",
                        checked = settings.useRecycleBin,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(useRecycleBin = v) } }
                    )
                    SettingSwitchRow(
                        title = "Biometric Vault Lock",
                        subtitle = "Require fingerprint/face unlock for encrypted .tfe files",
                        checked = settings.biometricVaultEnabled,
                        onCheckedChange = { v -> vm.updateSettings { it.copy(biometricVaultEnabled = v) } }
                    )
                }
            }
        }

        // Recycle Bin Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Recycle Bin", style = MaterialTheme.typography.titleMedium)
                        Text("${trash.size} item(s) in trash", style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = { vm.emptyTrash() }, shape = CircleShape, enabled = trash.isNotEmpty()) {
                        Text("Empty")
                    }
                }
            }
        }

        // Attribution Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("⚡ Thunder Files v1.0.0", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Material 3 Expressive • Monet Dynamic Color • Dual-Pane File Manager", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Crafted by Bhupati Sahu (Bindas B)", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
