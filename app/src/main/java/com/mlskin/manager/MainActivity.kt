package com.mlskin.manager

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mlskin.manager.ui.MainViewModel
import com.mlskin.manager.ui.SFileViewModel
import com.mlskin.manager.ui.components.UpdateAvailableDialog
import com.mlskin.manager.ui.screens.CatalogScreen
import com.mlskin.manager.ui.screens.HistoryScreen
import com.mlskin.manager.ui.screens.InstallScreen
import com.mlskin.manager.ui.screens.SettingsScreen
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.MLSkinManagerTheme
import com.mlskin.manager.ui.theme.OutlineSubtle
import com.mlskin.manager.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        System.setProperty("java.net.preferIPv4Stack", "true")
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MLSkinManagerTheme {
                ScriptManagerApp()
            }
        }
    }
}

@Composable
private fun ScriptManagerApp(
    installerViewModel: MainViewModel = viewModel(),
    catalogViewModel: SFileViewModel = viewModel()
) {
    val uiState by installerViewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val availableUpdate = uiState.availableUpdate
    if (availableUpdate != null) {
        UpdateAvailableDialog(
            updateInfo = availableUpdate,
            onDismiss = installerViewModel::dismissUpdateDialog,
            onUpdateClick = {
                installerViewModel.dismissUpdateDialog()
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
            installerViewModel.consumeSnackbar()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = GoldPrimary,
                    selectedTextColor = GoldPrimary,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                    indicatorColor = GoldPrimary.copy(alpha = 0.14f)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = "Katalog"
                            )
                        },
                        label = { Text("Katalog", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (uiState.queue.isNotEmpty()) {
                                        Badge { Text("${uiState.queue.size}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Pasang"
                                )
                            }
                        },
                        label = { Text("Pasang", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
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
                        label = { Text("Terpasang", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Setelan"
                            )
                        },
                        label = { Text("Setelan", fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = navColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> CatalogScreen(
                    viewModel = catalogViewModel,
                    onInstallDownloadedScript = { script ->
                        installerViewModel.addLocalZipFile(script.filePath, script.name)
                        selectedTab = 1
                    }
                )
                1 -> InstallScreen(
                    uiState = uiState,
                    onRefreshRoot = installerViewModel::refreshRootStatus,
                    onAddZips = installerViewModel::addZipFiles,
                    onRemoveQueueItem = installerViewModel::removeQueueItem,
                    onClearQueue = installerViewModel::clearQueue,
                    onStartInstall = installerViewModel::startBatchInstall
                )
                2 -> HistoryScreen(
                    uiState = uiState,
                    onRestoreSkin = installerViewModel::restoreSkin,
                    onRestoreAll = installerViewModel::restoreAllSkins
                )
                3 -> SettingsScreen(
                    uiState = uiState,
                    onUpdateTargetPath = installerViewModel::updateTargetPath,
                    onToggleAutoBackup = installerViewModel::toggleAutoBackup,
                    onToggleGlobalMount = installerViewModel::toggleGlobalMountNamespace,
                    onClearCache = installerViewModel::clearStagingCache,
                    onRefreshRoot = installerViewModel::refreshRootStatus,
                    onCheckUpdate = { installerViewModel.checkForUpdates(silent = false) }
                )
            }
        }
    }
}
