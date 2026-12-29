package com.abood.buds4pro.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.R
import com.abood.buds4pro.protocol.NoiseControlMode
import com.abood.buds4pro.ui.theme.LocalOneUiColors

/**
 * Pixel-faithful One UI 7 4-button Noise Control bar:
 * Off | Ambient sound | Adaptive | Active noise canceling
 * with horizontal connecting bar and active solid-white circular highlight.
 */
@Composable
fun OneUiNoiseControlBar(
    selectedMode: NoiseControlMode,
    onSelectMode: (NoiseControlMode) -> Unit
) {
    val c = LocalOneUiColors.current
    val items = listOf(
        Triple(NoiseControlMode.OFF, stringResource(R.string.noise_off), Icons.Rounded.Person),
        Triple(NoiseControlMode.AMBIENT, stringResource(R.string.noise_ambient), Icons.Rounded.Hearing),
        Triple(NoiseControlMode.ADAPTIVE, stringResource(R.string.noise_adaptive), Icons.Rounded.AutoAwesome),
        Triple(NoiseControlMode.ANC, stringResource(R.string.noise_anc), Icons.Rounded.GraphicEq)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 18.dp)
    ) {
        // Horizontal connecting line behind the 4 circles
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 42.dp, vertical = 25.dp)
                .height(4.dp)
                .background(c.inactiveCircleBg)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            items.forEach { (mode, label, icon) ->
                NoiseModeCircleItem(
                    label = label,
                    icon = icon,
                    selected = mode == selectedMode,
                    onClick = { onSelectMode(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NoiseModeCircleItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalOneUiColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) c.activeCircleBg else c.inactiveCircleBg,
        label = "circle_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) c.activeCircleIcon else c.inactiveCircleIcon,
        label = "circle_fg"
    )

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            color = if (selected) c.textPrimary else c.textSecondary,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}
