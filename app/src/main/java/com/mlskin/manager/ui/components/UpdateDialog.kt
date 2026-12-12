package com.mlskin.manager.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mlskin.manager.data.AppUpdateInfo
import com.mlskin.manager.ui.screens.formatBytes
import com.mlskin.manager.ui.theme.CrimsonError
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.PrimaryCyan
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@Composable
fun UpdateAvailableDialog(
    updateInfo: AppUpdateInfo,
    hazeState: HazeState,
    isDownloading: Boolean,
    downloadProgress: Float,
    downloadedBytes: Long,
    totalBytes: Long,
    downloadError: String?,
    onDismiss: () -> Unit,
    onUpdateClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onManualGithubClick: () -> Unit
) {
    BackHandler {
        if (isDownloading) onCancelDownload() else onDismiss()
    }

    val shape = RoundedCornerShape(24.dp)
    val subtitle = if (updateInfo.apkSizeBytes > 0L) {
        "${updateInfo.versionName} · ${formatBytes(updateInfo.apkSizeBytes)}"
    } else {
        "v${updateInfo.versionName}"
    }

    val bodyText = updateInfo.changelog.ifBlank {
        "Versi terbaru Script Manager sudah tersedia di halaman GitHub Releases."
    }

    val modalGlassStyle = remember {
        HazeStyle(
            backgroundColor = Color(0xFF141822),
            tint = HazeTint(Color(0xFF141822).copy(alpha = 0.56f)),
            blurRadius = 28.dp,
            noiseFactor = 0.08f
        )
    }

    val modalSpecularBorder = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    }

    val modalTopSheen = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.10f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.16f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!isDownloading) onDismiss() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .shadow(
                    elevation = 28.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.75f)
                )
                .clip(shape)
                .hazeEffect(state = hazeState, style = modalGlassStyle)
                .background(modalTopSheen)
                .border(width = 1.dp, brush = modalSpecularBorder, shape = shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Update available",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Yang baru:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        val lines = bodyText
                            .lines()
                            .map { it.trim() }
                            .filter { it.isNotBlank() }

                        lines.forEach { rawLine ->
                            val isBullet = rawLine.startsWith("•") ||
                                rawLine.startsWith("- ") ||
                                rawLine.startsWith("* ")

                            if (isBullet) {
                                val itemText = rawLine
                                    .removePrefix("•")
                                    .removePrefix("-")
                                    .removePrefix("*")
                                    .trim()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = GoldPrimary,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.width(14.dp)
                                    )
                                    Text(
                                        text = itemText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary.copy(alpha = 0.92f),
                                        lineHeight = 20.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Text(
                                    text = rawLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary.copy(alpha = 0.92f),
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }

                    if (isDownloading) {
                        Spacer(Modifier.height(14.dp))
                        val percent = (downloadProgress * 100).toInt().coerceIn(0, 100)
                        val progressLabel = if (totalBytes > 0L) {
                            "Mengunduh APK... $percent% (${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)})"
                        } else {
                            "Mengunduh APK... ${formatBytes(downloadedBytes)}"
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = PrimaryCyan,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    strokeCap = StrokeCap.Round
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = PrimaryCyan,
                                    trackColor = Color.White.copy(alpha = 0.14f),
                                    strokeCap = StrokeCap.Round
                                )
                            }
                            Text(
                                text = progressLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryCyan,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (downloadError != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = downloadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    val manualHint = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.62f))) {
                            append("Jika server bermasalah, ")
                        }
                        withStyle(
                            SpanStyle(
                                color = PrimaryCyan,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        ) {
                            append("unduh manual lewat GitHub")
                        }
                    }
                    Text(
                        text = manualHint,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onManualGithubClick)
                            .padding(vertical = 4.dp)
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(Color.White.copy(alpha = 0.04f))
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(onClick = if (isDownloading) onCancelDownload else onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isDownloading) "Batal" else "Later",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary.copy(alpha = 0.95f)
                        )
                    }

                    VerticalDivider(color = Color.White.copy(alpha = 0.12f))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = !isDownloading, onClick = onUpdateClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isDownloading) "Mengunduh..." else "Update",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDownloading) Color.White.copy(alpha = 0.45f) else Color.White
                        )
                    }
                }
            }
        }
    }
}
