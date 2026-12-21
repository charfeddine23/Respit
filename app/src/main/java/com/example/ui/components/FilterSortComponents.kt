package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.liquidGlassPanel

internal data class StatusFilterItem(
    val code: String,
    val label: String,
    val count: Int?,
    val icon: ImageVector,
    val accent: Color
)

internal fun cleanFilterLabel(raw: String): String {
    return raw.replace(Regex("[\\p{So}\\p{Cn}]+"), "").trim()
}

@Composable
internal fun SectionHeaderRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    isDark: Boolean,
    textPrimary: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .liquidGlassPanel(
                    shape = RoundedCornerShape(9.dp),
                    cornerRadius = 9.dp,
                    isDark = isDark,
                    accent = accent,
                    secondaryAccent = accent,
                    isSelected = true,
                    softTintWhenSelected = true
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary
        )
    }
}

@Composable
internal fun StatusFilterTile(
    item: StatusFilterItem,
    isSelected: Boolean,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.015f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
        } else tween(0),
        label = "statusTileScale"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassPanel(
                shape = RoundedCornerShape(16.dp),
                cornerRadius = 16.dp,
                isDark = isDark,
                accent = item.accent,
                secondaryAccent = item.accent,
                isSelected = isSelected,
                softTintWhenSelected = true
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(9.dp),
                        cornerRadius = 9.dp,
                        isDark = isDark,
                        accent = item.accent,
                        secondaryAccent = item.accent,
                        isSelected = true,
                        softTintWhenSelected = !isSelected
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else item.accent,
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = item.label,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (isSelected) item.accent else textPrimary,
                maxLines = 2,
                lineHeight = 14.sp,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (item.count != null) {
                Box(
                    modifier = Modifier.liquidGlassPanel(
                        shape = RoundedCornerShape(50.dp),
                        cornerRadius = 50.dp,
                        isDark = isDark,
                        accent = item.accent,
                        secondaryAccent = item.accent,
                        isSelected = isSelected,
                        softTintWhenSelected = true
                    )
                ) {
                    Text(
                        text = "${item.count}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) item.accent else textSecondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SortOptionRow(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    accent: Color,
    secondaryAccent: Color,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val rowModifier = if (isSelected) {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                        secondaryAccent.copy(alpha = if (isDark) 0.12f else 0.06f),
                        Color.Transparent
                    )
                )
            )
    } else {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
    }

    Row(
        modifier = rowModifier
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) accent else textSecondary,
            modifier = Modifier.size(20.dp)
        )

        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (isSelected) accent else textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    if (isSelected) {
                        Brush.linearGradient(listOf(accent, secondaryAccent))
                    } else {
                        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .border(
                    width = 1.5.dp,
                    color = if (isSelected) Color.White.copy(alpha = 0.75f) else textSecondary.copy(alpha = 0.5f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
