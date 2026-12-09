package com.gloscai.bongo_cat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gloscai.bongo_cat.data.AppStrings
import com.gloscai.bongo_cat.nativebridge.BehaviorInfo
import com.gloscai.bongo_cat.nativebridge.BehaviorKind

@Composable
fun QuickBehaviorBar(
    behaviors: List<BehaviorInfo>,
    activeExpression: Int,
    strings: AppStrings,
    onTrigger: (BehaviorInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (behaviors.isEmpty()) return

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(behaviors, key = { it.id }) { item ->
            val selected = item.kind == BehaviorKind.EXPRESSION && item.index == activeExpression
            val icon = when (item.kind) {
                BehaviorKind.EXPRESSION -> Icons.Outlined.EmojiEmotions
                BehaviorKind.MOTION -> if (item.hasSound) Icons.Outlined.MusicNote else Icons.Outlined.PlayCircleOutline
                BehaviorKind.SOUND -> Icons.Outlined.MusicNote
                BehaviorKind.EFFECT -> Icons.Outlined.AutoAwesome
            }
            val prefix = when (item.kind) {
                BehaviorKind.EXPRESSION -> strings.expressions
                BehaviorKind.MOTION -> strings.motions
                BehaviorKind.SOUND -> strings.sounds
                BehaviorKind.EFFECT -> strings.effects
            }
            val labelText = item.label.ifBlank { "$prefix ${item.index + 1}" }
                .removeSuffix(".exp3.json")

            Surface(
                onClick = { onTrigger(item) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
