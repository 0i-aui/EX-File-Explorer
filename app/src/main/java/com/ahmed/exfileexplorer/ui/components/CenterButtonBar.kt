package com.ahmed.exfileexplorer.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.exfileexplorer.data.model.CenterAction
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors

/**
 * Classic flat utility center action bar:
 * - Vertical graphite strip between panes (landscape/tablet) or right edge (portrait single)
 * - Horizontal strip between stacked panes (portrait split mode)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CenterButtonBar(
    actions: List<CenterAction>,
    isActionEnabled: (CenterAction) -> Boolean,
    onActionTap: (CenterAction) -> Unit,
    onActionLongPress: (CenterAction) -> Unit,
    horizontal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    val haptic = LocalHapticFeedback.current

    if (horizontal) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(colors.ribbonBg)
                .border(width = 0.5.dp, color = colors.border)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            actions.forEachIndexed { idx, action ->
                ActionRibbonButton(
                    action = action,
                    enabled = isActionEnabled(action),
                    onTap = { onActionTap(action) },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onActionLongPress(action)
                    },
                    modifier = Modifier.width(54.dp).height(48.dp)
                )
                if (idx < actions.lastIndex) {
                    VerticalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .width(52.dp)
                .fillMaxHeight()
                .background(colors.ribbonBg)
                .border(width = 0.5.dp, color = colors.border)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            actions.forEachIndexed { idx, action ->
                ActionRibbonButton(
                    action = action,
                    enabled = isActionEnabled(action),
                    onTap = { onActionTap(action) },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onActionLongPress(action)
                    },
                    modifier = Modifier.width(52.dp).height(50.dp)
                )
                if (idx < actions.lastIndex) {
                    HorizontalDivider(color = colors.border.copy(alpha = 0.45f), thickness = 0.5.dp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionRibbonButton(
    action: CenterAction,
    enabled: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    val contentTint = if (enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f)
    val labelTint = if (enabled) colors.textSecondary else colors.textSecondary.copy(alpha = 0.35f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .combinedClickable(
                enabled = enabled,
                onClick = onTap,
                onLongClick = onLongPress
            )
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .testTag("ribbon_${action.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = action.label,
            tint = contentTint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Normal
            ),
            color = labelTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
