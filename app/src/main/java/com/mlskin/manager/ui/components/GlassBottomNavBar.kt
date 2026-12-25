package com.mlskin.manager.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.AccentOnAmber
import com.mlskin.manager.ui.theme.BorderHairline
import com.mlskin.manager.ui.theme.SurfaceShell
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private data class VaultNavItem(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun GlassBottomNavBar(
    selectedTab: Int,
    queueCount: Int,
    historyCount: Int,
    hazeState: HazeState,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        VaultNavItem(0, "Sumber", Icons.Rounded.Explore),
        VaultNavItem(1, "Pasang", Icons.Rounded.AutoAwesome, queueCount),
        VaultNavItem(2, "Koleksi", Icons.Rounded.Inventory2, historyCount),
        VaultNavItem(3, "Setelan", Icons.Rounded.Tune)
    )

    val dockGlassStyle = remember {
        HazeStyle(
            backgroundColor = SurfaceShell,
            tint = HazeTint(SurfaceShell.copy(alpha = 0.88f)),
            blurRadius = 20.dp,
            noiseFactor = 0.04f
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .hazeEffect(state = hazeState, style = dockGlassStyle)
    ) {
        HorizontalDivider(thickness = 1.dp, color = BorderHairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(58.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { item ->
                val isSelected = selectedTab == item.index
                val indicatorColor by animateColorAsState(
                    targetValue = if (isSelected) AccentAmber.copy(alpha = 0.18f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "dockIndicator"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) AccentAmber else TextSecondary,
                    animationSpec = tween(180),
                    label = "dockIconTint"
                )
                val labelTint by animateColorAsState(
                    targetValue = if (isSelected) TextPrimary else TextSecondary,
                    animationSpec = tween(180),
                    label = "dockLabelTint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(item.index) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(54.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(indicatorColor),
                        contentAlignment = Alignment.Center
                    ) {
                        BadgedBox(
                            badge = {
                                if (item.badgeCount > 0) {
                                    Badge(
                                        containerColor = AccentAmber,
                                        contentColor = AccentOnAmber
                                    ) {
                                        Text(
                                            text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        color = labelTint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
