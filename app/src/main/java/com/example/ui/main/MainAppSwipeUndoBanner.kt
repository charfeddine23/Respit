package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Personnel
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun MainAppSwipeUndoBanner(
    visible: Boolean,
    deletedPerson: Personnel?,
    bottomOffset: Dp,
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    onUndo: (Personnel) -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && deletedPerson != null,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f),
        modifier = modifier.padding(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = bottomOffset
        )
    ) {
        deletedPerson?.let { person ->
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        elevation = 14.dp,
                        isDark = isDarkMode,
                        primaryAccent = CoralRedAccent,
                        secondaryAccent = EmeraldSuccess
                    )
                    .testTag("swipe_delete_undo_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .liquidGlassPanel(
                                    shape = CircleShape,
                                    cornerRadius = 17.dp,
                                    isDark = isDarkMode,
                                    accent = CoralRedAccent,
                                    isSelected = true
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                tint = CoralRedAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${person.getLocalizedName(currentLang)} — ${AppStrings.get("trash_moved_toast", currentLang)}",
                            color = if (isDarkMode) Color.White else Color(0xFF0F172A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .liquidGlassPanel(
                                    shape = CircleShape,
                                    cornerRadius = 24.dp,
                                    isDark = isDarkMode,
                                    accent = EmeraldSuccess,
                                    isSelected = true
                                )
                                .clickable { onUndo(person) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("swipe_delete_undo_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = null,
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = AppStrings.get("undo_short", currentLang),
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .liquidGlassPanel(
                                    shape = CircleShape,
                                    cornerRadius = 24.dp,
                                    isDark = isDarkMode,
                                    accent = VibrantCyan,
                                    isSelected = false
                                )
                                .clickable { onOpenTrash() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("swipe_delete_open_trash_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = AppStrings.get("trash_bin_title", currentLang),
                                color = if (isDarkMode) CyanGlow else RoyalBlueAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
