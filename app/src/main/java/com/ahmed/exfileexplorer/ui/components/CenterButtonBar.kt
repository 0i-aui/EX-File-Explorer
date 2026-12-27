package com.ahmed.exfileexplorer.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
 * Signature vertical center button ribbon sitting between panes in landscape
 * or on the outer edge in portrait.
 * Tap runs primary action; long-press triggers alternate action with haptic feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CenterButtonBar(
    actions: List<CenterAction>,
    isActionEnabled: (CenterAction) -> Boolean,
    onActionTap: (CenterAction) -> Unit,
    onActionLongPress: (CenterAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .width(56.dp)
            .fillMaxHeight()
            .background(colors.ribbonBg)
            .border(width = 0.5.dp, color = colors.border)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        actions.forEach { action ->
            val enabled = isActionEnabled(action)
            Column(
                modifier = Modifier
                    .width(50.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(
                        enabled = enabled,
                        onClick = { onActionTap(action) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onActionLongPress(action)
                        }
                    )
                    .alpha(if (enabled) 1f else 0.34f)
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .testTag("ribbon_${action.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = if (enabled) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (enabled) colors.textSecondary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
