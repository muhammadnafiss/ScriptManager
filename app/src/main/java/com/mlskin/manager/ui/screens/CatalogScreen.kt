package com.mlskin.manager.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.mlskin.manager.data.ActiveDownload
import com.mlskin.manager.data.AcquisitionMode
import com.mlskin.manager.data.DownloadedScript
import com.mlskin.manager.data.HeroIconRepository
import com.mlskin.manager.data.LocalSkinRecipe
import com.mlskin.manager.data.SFileDetail
import com.mlskin.manager.data.SFileItem
import com.mlskin.manager.data.SFileRepository
import com.mlskin.manager.data.SFileSource
import com.mlskin.manager.data.SortOption
import com.mlskin.manager.ui.CatalogSubTab
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.SFileUiState
import com.mlskin.manager.ui.SFileViewModel
import com.mlskin.manager.ui.components.AcquisitionModeSwitch
import com.mlskin.manager.ui.components.VaultTopBar
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.BgObsidian
import com.mlskin.manager.ui.theme.CrimsonError
import com.mlskin.manager.ui.theme.EmeraldSuccess
import com.mlskin.manager.ui.theme.GoldOnPrimary
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.OutlineSubtle
import com.mlskin.manager.ui.theme.PrimaryBlue
import com.mlskin.manager.ui.theme.PrimaryCyan
import com.mlskin.manager.ui.theme.SurfaceCard
import com.mlskin.manager.ui.theme.SurfaceElevated
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    viewModel: SFileViewModel,
    installerState: MainUiState,
    onSelectAcquisitionMode: (AcquisitionMode) -> Unit,
    onRefreshAccess: () -> Unit,
    onLaunchMlbb: () -> Unit,
    onScanLocalMlbb: () -> Unit,
    onInspectZipUri: (android.net.Uri) -> Unit,
    onInspectDownloadedScript: (DownloadedScript) -> Unit,
    onLocalSearchChange: (String) -> Unit,
    onSaveLocalRecipe: (LocalSkinRecipe) -> Unit,
    onDeleteLocalRecipe: (String) -> Unit,
    onInstallLocalRecipe: (LocalSkinRecipe) -> Unit,
    onDismissInspectionReport: () -> Unit,
    mirrorDownloadsToPublic: Boolean = false,
    autoQueueAfterDownload: Boolean = false,
    onInstallDownloadedScript: (DownloadedScript) -> Unit,
    onAutoQueueDownloadedScript: ((DownloadedScript) -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()
    var showAddSourceDialog by remember { mutableStateOf(false) }
    val activeMode = installerState.settings.preferredAcquisitionMode

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            VaultTopBar(
                title = "Sumber Script",
                backend = installerState.settings.executionBackend,
                rootStatus = installerState.rootStatus,
                isCheckingRoot = installerState.isCheckingRoot,
                onRefreshAccess = onRefreshAccess,
                onLaunchMlbb = onLaunchMlbb,
                bottomContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AcquisitionModeSwitch(
                            selectedMode = activeMode,
                            onSelectMode = onSelectAcquisitionMode
                        )

                        if (activeMode == AcquisitionMode.CLOUD_SFILE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BgObsidian)
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    val subTabs = listOf(
                                        CatalogSubTab.BROWSE to "Katalog",
                                        CatalogSubTab.SOURCES to "Sumber (${state.sources.size})",
                                        CatalogSubTab.DOWNLOADS to if (state.activeDownloads.isNotEmpty()) {
                                            "Unduhan (${state.activeDownloads.size}↓)"
                                        } else {
                                            "Unduhan (${state.downloadedScripts.size})"
                                        }
                                    )
                                    subTabs.forEach { (tab, label) ->
                                        val selected = state.activeTab == tab
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { viewModel.selectTab(tab) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) SurfaceElevated else Color.Transparent,
                                            border = if (selected) BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)) else null
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    color = if (selected) TextPrimary else TextSecondary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }

                                if (state.activeTab == CatalogSubTab.SOURCES) {
                                    Surface(
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { showAddSourceDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = GoldPrimary
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = GoldOnPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Sumber",
                                                color = GoldOnPrimary,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SurfaceElevated,
                                        border = BorderStroke(1.dp, OutlineSubtle)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                when {
                                                    state.activeTab == CatalogSubTab.DOWNLOADS -> viewModel.refreshDownloads()
                                                    state.isSyncing -> viewModel.stopSync()
                                                    else -> viewModel.startQuickUpdate()
                                                }
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (state.isSyncing && state.activeTab == CatalogSubTab.BROWSE) {
                                                    Icons.Rounded.Stop
                                                } else {
                                                    Icons.Rounded.Refresh
                                                },
                                                contentDescription = "Muat ulang",
                                                tint = if (state.isSyncing && state.activeTab == CatalogSubTab.BROWSE) {
                                                    CrimsonError
                                                } else {
                                                    GoldPrimary
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                if (activeMode == AcquisitionMode.LOCAL_GENERATOR) {
                    LocalGeneratorPane(
                        uiState = installerState,
                        onScanLocalMlbb = onScanLocalMlbb,
                        onInspectZipUri = onInspectZipUri,
                        onSearchChange = onLocalSearchChange,
                        onSaveRecipe = onSaveLocalRecipe,
                        onDeleteSavedRecipe = onDeleteLocalRecipe,
                        onInstallRecipe = onInstallLocalRecipe,
                        onDismissInspectionReport = onDismissInspectionReport
                    )
                } else {
                    when (state.activeTab) {
                        CatalogSubTab.BROWSE -> BrowseTab(
                            state = state,
                            onSearchChange = viewModel::onSearchQueryChange,
                            onTagSelect = viewModel::onQuickTagSelect,
                            onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onSourceFilterSelect = viewModel::selectSourceFilter,
                            onSortSelect = viewModel::selectSortOption,
                            onFullSync = viewModel::startFullSync,
                            onStopSync = viewModel::stopSync,
                            onLoadPage = viewModel::loadPage,
                            onItemClick = viewModel::openFileDetail,
                            onDirectDownload = viewModel::openInAppDownloader
                        )

                        CatalogSubTab.SOURCES -> SourcesTab(
                            sources = state.sources,
                            selectedFilterId = state.selectedSourceFilter,
                            onSelectFilter = viewModel::selectSourceFilter,
                            onDeleteSource = viewModel::deleteSource,
                            onOpenAddDialog = { showAddSourceDialog = true }
                        )

                        CatalogSubTab.DOWNLOADS -> DownloadsTab(
                            activeDownloads = state.activeDownloads,
                            downloads = state.downloadedScripts,
                            onCancelDownload = viewModel::cancelDownload,
                            onInstallScript = onInstallDownloadedScript,
                            onConvertScriptToRecipe = onInspectDownloadedScript,
                            onDeleteScript = viewModel::deleteDownloadedScript,
                            onDeleteAllScripts = viewModel::deleteAllDownloadedScripts
                        )
                    }
                }
            }
        }

        // Floating top in-app notification pill (drops from top, auto-dismisses)
        val bannerText = state.errorMessage ?: state.statusBanner
        val isError = state.errorMessage != null
        LaunchedEffect(bannerText, isError) {
            if (bannerText != null) {
                delay(if (isError) 4500L else 3500L)
                viewModel.clearBanner()
            }
        }
        AnimatedVisibility(
            visible = bannerText != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth()
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = if (isError) Color(0xFF3B151D) else Color(0xFF102A22),
                border = BorderStroke(
                    1.dp,
                    if (isError) CrimsonError.copy(alpha = 0.55f) else EmeraldSuccess.copy(alpha = 0.5f)
                ),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bannerText.orEmpty(),
                        color = if (isError) Color(0xFFFFB4BE) else Color(0xFF86EFAC),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = viewModel::clearBanner,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }

    // File Detail Bottom Sheet
    val detailItem = state.detailItem
    if (detailItem != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissFileDetail,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = Color(0xFF121826),
            contentColor = TextPrimary
        ) {
            FileDetailSheetContent(
                item = detailItem,
                detail = state.detailData,
                isLoading = state.isLoadingDetail,
                error = state.detailError,
                onRetry = { viewModel.openFileDetail(detailItem) },
                onDownloadClick = { viewModel.openInAppDownloader(detailItem) }
            )
        }
    }

    // In-App WebView Downloader Dialog
    val downloadItem = state.downloadWebViewItem
    if (downloadItem != null) {
        WebViewDownloadDialog(
            item = downloadItem,
            onDismiss = viewModel::dismissInAppDownloader,
            onStartDirectDownload = { url, fileName, userAgent, referer, cookies ->
                viewModel.startDirectDownload(
                    url = url,
                    fileName = fileName,
                    userAgent = userAgent,
                    referer = referer,
                    cookies = cookies,
                    mirrorToPublic = mirrorDownloadsToPublic,
                    onCompleted = if (autoQueueAfterDownload) onAutoQueueDownloadedScript else null
                )
            }
        )
    }

    // Add SFile Source Dialog
    if (showAddSourceDialog) {
        AddSourceDialog(
            onDismiss = { showAddSourceDialog = false },
            onAdd = { url, name ->
                val error = viewModel.addSource(url, name)
                if (error == null) {
                    showAddSourceDialog = false
                }
                error
            }
        )
    }
}

