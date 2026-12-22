package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AuroraCyanTop
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DashboardSapphireHeroProfile(
    greetingText: String,
    userName: String,
    accountPhotoUrl: String?,
    currentLang: AppLanguage,
    cloudSyncPhase: CloudSyncPhase,
    hasCloudBadge: Boolean,
    isDarkMode: Boolean = false,
    onOpenAccountProfile: () -> Unit,
    onTriggerCloudSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val directoryLavender = if (effectiveDark) Color(0xFF818CF8) else Color(0xFF6F63C8)
    val lavenderSoftBg = if (effectiveDark) Color(0xFF272B54) else Color(0xFFF0EEFE)
    val spacerRingColor = preset?.backgroundTop ?: if (effectiveDark) Color(0xFF0B1220) else AuroraCyanTop

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 0.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Double glowing halo circular avatar with emerald verified seal badge
        Box(
            modifier = Modifier.size(134.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                // Soft ambient aura around ring using theme primary color
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            directoryLavender.copy(alpha = if (effectiveDark) 0.34f else 0.22f),
                            directoryLavender.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = c,
                        radius = size.minDimension * 0.56f
                    ),
                    radius = size.minDimension * 0.56f,
                    center = c
                )
                // Outer bright halo ring
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            directoryLavender.copy(alpha = 0.95f),
                            directoryLavender.copy(alpha = 0.55f),
                            directoryLavender.copy(alpha = 0.85f),
                            directoryLavender.copy(alpha = 0.65f),
                            directoryLavender.copy(alpha = 0.95f)
                        ),
                        center = c
                    ),
                    radius = size.minDimension * 0.445f,
                    center = c,
                    style = Stroke(width = 2.6.dp.toPx())
                )
                // Spacer ring matching background
                drawCircle(
                    color = spacerRingColor,
                    radius = size.minDimension * 0.415f,
                    center = c,
                    style = Stroke(width = 4.dp.toPx())
                )
                // Inner crisp ring
                drawCircle(
                    color = directoryLavender.copy(alpha = if (effectiveDark) 0.80f else 0.65f),
                    radius = size.minDimension * 0.398f,
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(lavenderSoftBg)
                    .clickable(onClick = onOpenAccountProfile)
                    .testTag("home_account_avatar_btn"),
                contentAlignment = Alignment.Center
            ) {
                GoogleAccountAvatar(
                    photoUrl = accountPhotoUrl,
                    contentDescription = AppStrings.get("account_profile_title", currentLang),
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    fallbackIconSize = 48.dp,
                    backgroundColor = directoryLavender
                )
            }

            // Emerald verified seal badge overlapping bottom-end with cutout matching theme bg
            VerifiedEmeraldSealBadge(
                cutoutColor = spacerRingColor,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 10.dp)
                    .size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = greetingText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = textSecondary.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("dashboard_greeting_text")
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = userName,
                fontSize = 21.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag("dashboard_user_name_text")
            )

            if (hasCloudBadge) {
                val syncIcon = when (cloudSyncPhase) {
                    CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
                    CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
                    CloudSyncPhase.OFFLINE_PENDING,
                    CloudSyncPhase.ERROR,
                    CloudSyncPhase.IDLE,
                    CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                }
                val syncTint = when (cloudSyncPhase) {
                    CloudSyncPhase.SYNCED -> EmeraldSuccess
                    CloudSyncPhase.SYNCING -> directoryLavender
                    CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
                    CloudSyncPhase.ERROR -> RedDanger
                    CloudSyncPhase.IDLE,
                    CloudSyncPhase.LOCAL_ONLY_GUEST -> textSecondary
                }
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTriggerCloudSync)
                        .testTag("dashboard_cloud_sync_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = AppStrings.get("cloud_sync_title", currentLang),
                        tint = syncTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VerifiedEmeraldSealBadge(
    cutoutColor: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.48f
            val innerR = size.minDimension * 0.39f
            val points = 8
            val sealPath = Path()
            val totalSteps = points * 2
            for (i in 0 until totalSteps) {
                val r = if (i % 2 == 0) outerR else innerR
                val angle = (i * 2.0 * PI / totalSteps) - PI / 2.0
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) sealPath.moveTo(x, y) else sealPath.lineTo(x, y)
            }
            sealPath.close()

            drawCircle(
                color = cutoutColor,
                radius = size.minDimension * 0.52f,
                center = Offset(cx, cy)
            )
            drawPath(
                path = sealPath,
                brush = Brush.linearGradient(
                    listOf(EmeraldSuccess, Color(0xFF059669))
                )
            )
        }
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}
