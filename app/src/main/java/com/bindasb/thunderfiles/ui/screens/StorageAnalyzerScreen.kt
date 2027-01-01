package com.bindasb.thunderfiles.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bindasb.thunderfiles.ui.components.categoryTint
import com.bindasb.thunderfiles.ui.components.formatFileSize
import com.bindasb.thunderfiles.viewmodel.ThunderViewModel

@Composable
fun StorageAnalyzerScreen(vm: ThunderViewModel) {
    val stats by vm.storageStats.collectAsState()

    LaunchedEffect(Unit) {
        if (stats.totalBytes == 0L && !stats.isScanning) vm.runStorageAnalysis()
    }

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
                Text("Storage Analyzer", style = MaterialTheme.typography.headlineMedium)
                Button(onClick = { vm.runStorageAnalysis() }, shape = CircleShape) {
                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Scan")
                }
            }
        }

        if (stats.isScanning) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            item {
                val pct = if (stats.totalBytes > 0) stats.usedBytes.toFloat() / stats.totalBytes else 0f
                val primary = MaterialTheme.colorScheme.primary
                val track = MaterialTheme.colorScheme.surfaceContainerHigh

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(110.dp)) {
                            Canvas(modifier = Modifier.size(104.dp)) {
                                drawArc(track, 0f, 360f, false, style = Stroke(18f, cap = StrokeCap.Round))
                                drawArc(primary, -90f, pct * 360f, false, style = Stroke(18f, cap = StrokeCap.Round))
                            }
                            Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.titleLarge)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Internal Storage", style = MaterialTheme.typography.titleMedium)
                            Text("Used: ${formatFileSize(stats.usedBytes)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Free: ${formatFileSize(stats.freeBytes)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Total: ${formatFileSize(stats.totalBytes)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                Text("By Category", style = MaterialTheme.typography.titleMedium)
            }

            items(stats.categoryBreakdown.entries.sortedByDescending { it.value }) { (cat, size) ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(cat.label, style = MaterialTheme.typography.titleMedium, color = categoryTint(cat))
                        Text(formatFileSize(size), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Text("Large Files (>50 MB) • ${stats.largeFiles.size}", style = MaterialTheme.typography.titleMedium)
            }

            items(stats.largeFiles.take(15)) { file ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(file.name, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(formatFileSize(file.size), fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Cleanup Insights", style = MaterialTheme.typography.titleMedium)
                        Text("Duplicate groups detected: ${stats.duplicateGroups.size}")
                        Text("Empty folders found: ${stats.emptyFolders.size}")
                    }
                }
            }
        }
    }
}
