// Fixed-height Safari-inspired bottom capsule that collapses smoothly on the GPU without resizing the WebView.
package com.example.ui.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DataSaverMode
import com.example.ui.components.Formatters
import com.example.ui.theme.LocalStudioColors

@Composable
fun SafariBottomBar(
    host: String,
    savedBytes: Long,
    showSavedBadge: Boolean,
    saverMode: DataSaverMode,
    canGoBack: Boolean,
    isLoading: Boolean,
    isCollapsed: Boolean,
    onBack: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenPageMenu: () -> Unit,
    onOpenTraffic: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalStudioColors.current
    // Keep outer slot height constant so collapsing never resizes the WebView mid-scroll.
    val capsuleScale by animateFloatAsState(
        targetValue = if (isCollapsed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "safari_capsule_scale",
    )
    val capsuleColor = if (ext.isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
    } else {
        Color.White.copy(alpha = 0.98f)
    }
    val rimColor = if (ext.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .height(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .height(54.dp)
                .graphicsLayer {
                    scaleX = capsuleScale
                    scaleY = capsuleScale
                }
                .border(0.5.dp, rimColor, CircleShape),
            shape = CircleShape,
            color = capsuleColor,
            tonalElevation = 0.dp,
            shadowElevation = 2.dp,
        ) {
            AnimatedContent(
                targetState = isCollapsed,
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                label = "safari_bar_content",
            ) { collapsed ->
                if (collapsed) {
                    // Slim minimized domain pill shown while scrolling down
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onExpand)
                            .padding(horizontal = 16.dp)
                            .testTag("safari_collapsed_pill"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.cd_secure_lock),
                            tint = if (saverMode == DataSaverMode.OFF) ext.textTertiary else ext.savingsAccent,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = host,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showSavedBadge && savedBytes > 0L) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(ext.savingsAccent),
                            )
                        }
                    }
                } else {
                    // Full Safari address capsule
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            enabled = canGoBack,
                            modifier = Modifier.testTag("browser_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else ext.textTertiary.copy(alpha = 0.45f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        // Center Privacy Shield + Address Pill
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    if (ext.isDark) Color.White.copy(alpha = 0.06f)
                                    else Color.Black.copy(alpha = 0.04f),
                                )
                                .clickable(onClick = onOpenPageMenu)
                                .padding(start = 2.dp, end = 6.dp)
                                .testTag("address_pill"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onOpenTraffic,
                                modifier = Modifier.testTag("live_savings_badge"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = stringResource(R.string.cd_savings_badge),
                                    tint = if (saverMode == DataSaverMode.OFF) ext.textTertiary else ext.savingsAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )

                            AnimatedVisibility(
                                visible = showSavedBadge && savedBytes > 0L,
                                enter = fadeIn(tween(150)) + scaleIn(tween(150)),
                                exit = fadeOut(tween(100)) + scaleOut(tween(100)),
                            ) {
                                Text(
                                    text = "↓${Formatters.formatCompactBytes(savedBytes)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.savingsAccent,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .clip(CircleShape)
                                        .background(ext.savingsContainer)
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = onReloadOrStop,
                            modifier = Modifier.testTag("browser_reload_button"),
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = stringResource(
                                    if (isLoading) R.string.action_stop else R.string.action_reload,
                                ),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
