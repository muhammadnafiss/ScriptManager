package com.mlskin.manager

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mlskin.manager.ui.MainViewModel
import com.mlskin.manager.ui.SFileViewModel
import com.mlskin.manager.ui.components.GlassBottomNavBar
import com.mlskin.manager.ui.components.GlassSnackbar
import com.mlskin.manager.ui.components.UpdateAvailableDialog
import com.mlskin.manager.ui.screens.CatalogScreen
import com.mlskin.manager.ui.screens.HistoryScreen
import com.mlskin.manager.ui.screens.InstallScreen
import com.mlskin.manager.ui.screens.SettingsScreen
import com.mlskin.manager.ui.theme.MLSkinManagerTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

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
    val hazeState = remember { HazeState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
            installerViewModel.consumeSnackbar()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .hazeSource(state = hazeState)
            ) {
                when (selectedTab) {
                    0 -> CatalogScreen(
                        viewModel = catalogViewModel,
                        installerState = uiState,
                        onSelectAcquisitionMode = installerViewModel::selectAcquisitionMode,
                        onRefreshAccess = installerViewModel::refreshRootStatus,
                        onLaunchMlbb = {
                            launchMlbbApp(context, uiState.settings.resolveMlbbPackageName())
                        },
                        onScanLocalMlbb = installerViewModel::scanLocalMlbbSkins,
                        onInspectZipUri = { uri -> installerViewModel.inspectZipAndBuildRecipe(uri) },
                        onInspectDownloadedScript = { script ->
                            installerViewModel.inspectLocalZipPath(script.filePath, script.name)
                        },
                        onLocalSearchChange = installerViewModel::onLocalSearchQueryChange,
                        onSaveLocalRecipe = installerViewModel::saveScannedRecipe,
                        onDeleteLocalRecipe = installerViewModel::deleteSavedRecipe,
                        onInstallLocalRecipe = installerViewModel::installLocalRecipe,
                        onDismissInspectionReport = installerViewModel::dismissInspectionReport,
                        mirrorDownloadsToPublic = uiState.settings.mirrorDownloadsToPublic,
                        autoQueueAfterDownload = uiState.settings.autoQueueAfterDownload,
                        onInstallDownloadedScript = { script ->
                            installerViewModel.addLocalZipFile(script.filePath, script.name)
                            selectedTab = 1
                        },
                        onAutoQueueDownloadedScript = { script ->
                            installerViewModel.addLocalZipFile(script.filePath, script.name)
                        }
                    )
                    1 -> InstallScreen(
                        uiState = uiState,
                        onRefreshRoot = installerViewModel::refreshRootStatus,
                        onToggleSkipUi = installerViewModel::toggleSkipUiFolder,
                        onAddZips = installerViewModel::addZipFiles,
                        onRemoveQueueItem = installerViewModel::removeQueueItem,
                        onClearQueue = installerViewModel::clearQueue,
                        onStartInstall = installerViewModel::startBatchInstall,
                        onLaunchMlbb = {
                            launchMlbbApp(context, uiState.settings.resolveMlbbPackageName())
                        }
                    )
                    2 -> HistoryScreen(
                        uiState = uiState,
                        onRefreshRoot = installerViewModel::refreshRootStatus,
                        onLaunchMlbb = {
                            launchMlbbApp(context, uiState.settings.resolveMlbbPackageName())
                        },
                        onRestoreSkin = installerViewModel::restoreSkin,
                        onRestoreAll = installerViewModel::restoreAllSkins,
                        onDeleteBackup = installerViewModel::deleteSkinBackup,
                        onDeleteAllBackups = installerViewModel::deleteAllBackups
                    )
                    3 -> SettingsScreen(
                        uiState = uiState,
                        onUpdateTargetPath = installerViewModel::updateTargetPath,
                        onSelectExecutionBackend = installerViewModel::selectExecutionBackend,
                        onToggleAutoBackup = installerViewModel::toggleAutoBackup,
                        onToggleSkipUi = installerViewModel::toggleSkipUiFolder,
                        onToggleGlobalMount = installerViewModel::toggleGlobalMountNamespace,
                        onToggleMirrorDownloads = installerViewModel::toggleMirrorDownloads,
                        onToggleAutoQueue = installerViewModel::toggleAutoQueueAfterDownload,
                        onToggleSilentRootUpdate = installerViewModel::toggleSilentRootUpdate,
                        onClearCache = installerViewModel::clearStagingCache,
                        onRefreshRoot = installerViewModel::refreshRootStatus,
                        onLaunchMlbb = {
                            launchMlbbApp(context, uiState.settings.resolveMlbbPackageName())
                        },
                        onCheckUpdate = { installerViewModel.checkForUpdates(silent = false) }
                    )
                }
            }

            GlassBottomNavBar(
                selectedTab = selectedTab,
                queueCount = uiState.queue.size,
                historyCount = uiState.history.size,
                hazeState = hazeState,
                onSelectTab = { selectedTab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp)
            ) { data ->
                GlassSnackbar(
                    snackbarData = data,
                    hazeState = hazeState
                )
            }

            val availableUpdate = uiState.availableUpdate
            if (availableUpdate != null) {
                UpdateAvailableDialog(
                    updateInfo = availableUpdate,
                    hazeState = hazeState,
                    isDownloading = uiState.isDownloadingUpdate,
                    downloadProgress = uiState.updateDownloadProgress,
                    downloadedBytes = uiState.updateDownloadedBytes,
                    totalBytes = uiState.updateTotalBytes,
                    downloadError = uiState.updateDownloadError,
                    onDismiss = installerViewModel::dismissUpdateDialog,
                    onUpdateClick = {
                        installerViewModel.startUpdateDownload { apkFile ->
                            installerViewModel.installApkWithRootFallback(apkFile) { file ->
                                installApkFile(context, file)
                            }
                        }
                    },
                    onCancelDownload = installerViewModel::cancelUpdateDownload,
                    onManualGithubClick = {
                        installerViewModel.dismissUpdateDialog()
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(availableUpdate.releaseUrl))
                            context.startActivity(intent)
                        }
                    }
                )
            }
        }
    }
}

private fun launchMlbbApp(context: Context, packageName: String) {
    runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } else {
            android.widget.Toast.makeText(
                context,
                "Aplikasi $packageName tidak ditemukan di perangkat.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }.onFailure {
        android.widget.Toast.makeText(
            context,
            "Gagal membuka $packageName: ${it.message}",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}

private fun installApkFile(context: Context, apkFile: File) {
    runCatching {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
