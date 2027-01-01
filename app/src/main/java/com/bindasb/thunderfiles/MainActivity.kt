package com.bindasb.thunderfiles

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.bindasb.thunderfiles.ui.screens.AppManagerScreen
import com.bindasb.thunderfiles.ui.screens.BuiltInViewerOverlay
import com.bindasb.thunderfiles.ui.screens.ExplorerScreen
import com.bindasb.thunderfiles.ui.screens.NetworkScreen
import com.bindasb.thunderfiles.ui.screens.SettingsScreen
import com.bindasb.thunderfiles.ui.screens.StorageAnalyzerScreen
import com.bindasb.thunderfiles.ui.theme.ThunderFilesTheme
import com.bindasb.thunderfiles.viewmodel.ThunderViewModel
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: ThunderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsState()
            var hasPermission by remember { mutableStateOf(checkStoragePermission()) }

            ThunderFilesTheme(settings = settings) {
                if (!hasPermission) {
                    StoragePermissionGate(
                        onRequest = {
                            requestAllFilesAccess()
                            hasPermission = checkStoragePermission()
                        },
                        onRecheck = {
                            hasPermission = checkStoragePermission()
                            if (hasPermission) {
                                viewModel.refreshPane(0)
                                viewModel.refreshPane(1)
                            }
                        }
                    )
                } else {
                    ThunderMainScaffold(vm = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (checkStoragePermission()) {
            viewModel.refreshPane(0)
            viewModel.refreshPane(1)
        }
    }

    private fun checkStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }
}

@Composable
private fun StoragePermissionGate(onRequest: () -> Unit, onRecheck: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("⚡ Thunder Files", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(
                "Grant All Files Access to unlock dual-pane storage management, archives, vault encryption, and storage analytics.",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onRequest, shape = CircleShape) {
                Text("Grant All Files Access")
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onRecheck, shape = CircleShape) {
                Text("I've Granted Permission")
            }
        }
    }
}

private data class DockTab(val label: String, val icon: ImageVector)

@Composable
private fun ThunderMainScaffold(vm: ThunderViewModel) {
    val tabs = remember {
        listOf(
            DockTab("Files", Icons.Rounded.Folder),
            DockTab("Network", Icons.Rounded.Cloud),
            DockTab("Analyzer", Icons.Rounded.PieChart),
            DockTab("Apps", Icons.Rounded.Apps),
            DockTab("Settings", Icons.Rounded.Settings)
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMessage by vm.statusMessage.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()
    val viewerFile by vm.viewerFile.collectAsState()
    val settings by vm.settings.collectAsState()

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatus()
        }
    }

    BackHandler(enabled = viewerFile != null || selectedTab == 0) {
        if (viewerFile != null) {
            vm.openViewer(null)
        } else if (!vm.navigateUp()) {
            // Allow system back when at storage root
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerShape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)) {
                Text(
                    "⚡ Thunder Files",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(20.dp)
                )
                val internal = vm.fileOps.internalStoragePath
                NavigationDrawerItem(
                    label = { Text("Internal Storage") },
                    selected = false,
                    icon = { Icon(Icons.Rounded.Smartphone, null) },
                    onClick = {
                        vm.navigateTo(internal)
                        selectedTab = 0
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Downloads") },
                    selected = false,
                    icon = { Icon(Icons.Rounded.Download, null) },
                    onClick = {
                        vm.navigateTo(File(internal, "Download").absolutePath)
                        selectedTab = 0
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("DCIM / Photos") },
                    selected = false,
                    icon = { Icon(Icons.Rounded.Image, null) },
                    onClick = {
                        vm.navigateTo(File(internal, "DCIM").absolutePath)
                        selectedTab = 0
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                if (settings.rootEnabled) {
                    NavigationDrawerItem(
                        label = { Text("Root Filesystem (/)") },
                        selected = false,
                        icon = { Icon(Icons.Rounded.Security, null) },
                        onClick = {
                            vm.navigateTo("/", rootMode = true)
                            selectedTab = 0
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                if (bookmarks.isNotEmpty()) {
                    Text(
                        "Bookmarks",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                    bookmarks.forEach { path ->
                        NavigationDrawerItem(
                            label = { Text(path.substringAfterLast('/').ifEmpty { path }) },
                            selected = false,
                            onClick = {
                                vm.navigateTo(path)
                                selectedTab = 0
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.padding(bottom = 84.dp)) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                when (selectedTab) {
                    0 -> ExplorerScreen(vm = vm, onOpenDrawer = { scope.launch { drawerState.open() } })
                    1 -> NetworkScreen(vm = vm, onOpenRemoteInExplorer = { selectedTab = 0 })
                    2 -> StorageAnalyzerScreen(vm = vm)
                    3 -> AppManagerScreen(vm = vm)
                    4 -> SettingsScreen(vm = vm)
                }

                // Floating Material 3 Expressive Pill Dock
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val isSelected = selectedTab == index
                            Surface(
                                onClick = { selectedTab = index },
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (isSelected) 14.dp else 10.dp,
                                        vertical = 10.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isSelected) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Built-in File Viewer Overlay
                viewerFile?.let { file ->
                    BuiltInViewerOverlay(
                        file = file,
                        onClose = { vm.openViewer(null) },
                        onSaved = { msg -> vm.postMessage(msg) }
                    )
                }
            }
        }
    }
}
