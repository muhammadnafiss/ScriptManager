package com.mlskin.manager

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mlskin.manager.ui.MainViewModel
import com.mlskin.manager.ui.components.UpdateAvailableDialog
import com.mlskin.manager.ui.screens.HistoryScreen
import com.mlskin.manager.ui.screens.InstallScreen
import com.mlskin.manager.ui.screens.SettingsScreen
import com.mlskin.manager.ui.theme.MLSkinManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MLSkinManagerTheme {
                MLSkinManagerApp()
            }
        }
    }
}

@Composable
private fun MLSkinManagerApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val availableUpdate = uiState.availableUpdate
    if (availableUpdate != null) {
        UpdateAvailableDialog(
            updateInfo = availableUpdate,
            onDismiss = viewModel::dismissUpdateDialog,
            onUpdateClick = {
                viewModel.dismissUpdateDialog()
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(availableUpdate.releaseUrl))
                    context.startActivity(intent)
                }
            }
        )
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Install"
                        )
                    },
                    label = { Text("Install") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.history.isNotEmpty()) {
                                    Badge { Text("${uiState.history.size}") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Terpasang"
                            )
                        }
                    },
                    label = { Text("Terpasang") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Pengaturan"
                        )
                    },
                    label = { Text("Pengaturan") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> InstallScreen(
                    uiState = uiState,
                    onRefreshRoot = viewModel::refreshRootStatus,
                    onAddZips = viewModel::addZipFiles,
                    onRemoveQueueItem = viewModel::removeQueueItem,
                    onClearQueue = viewModel::clearQueue,
                    onStartInstall = viewModel::startBatchInstall
                )
                1 -> HistoryScreen(
                    uiState = uiState,
                    onRestoreSkin = viewModel::restoreSkin,
                    onRestoreAll = viewModel::restoreAllSkins
                )
                2 -> SettingsScreen(
                    uiState = uiState,
                    onUpdateTargetPath = viewModel::updateTargetPath,
                    onToggleAutoBackup = viewModel::toggleAutoBackup,
                    onToggleGlobalMount = viewModel::toggleGlobalMountNamespace,
                    onClearCache = viewModel::clearStagingCache,
                    onRefreshRoot = viewModel::refreshRootStatus,
                    onCheckUpdate = { viewModel.checkForUpdates(silent = false) }
                )
            }
        }
    }
}
