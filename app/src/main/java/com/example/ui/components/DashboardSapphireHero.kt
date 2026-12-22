package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AuroraCyanTop
import com.example.ui.theme.AuroraPurpleBottom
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
fun DashboardSapphireAtmosphereBackground(
    isDarkMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) Color(0xFF818CF8) else Color(0xFF6F63C8)
    val secondaryAccent = if (effectiveDark) Color(0xFFA5B4FC) else Color(0xFF7B7CAE)
    val bgTop = preset?.backgroundTop ?: if (effectiveDark) Color(0xFF0B1220) else AuroraCyanTop
    val bgBottom = preset?.backgroundBottom ?: if (effectiveDark) Color(0xFF111B2E) else AuroraPurpleBottom

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to bgTop,
                    0.50f to bgTop.copy(alpha = 0.85f),
                    1.00f to bgBottom
                )
            )
        )

        // Central soft radial aura right behind the circular avatar hero using previous theme accent
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f),
                    secondaryAccent.copy(alpha = if (effectiveDark) 0.10f else 0.06f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.21f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.5f, h * 0.21f)
        )

        // Upper-left sweeping translucent ribbon keeping the new design's geometry
        val leftRibbon = Path().apply {
            moveTo(-w * 0.18f, h * 0.30f)
            cubicTo(w * 0.08f, h * 0.12f, w * 0.42f, h * 0.05f, w * 0.85f, -h * 0.04f)
            lineTo(w * 1.1f, h * 0.08f)
            cubicTo(w * 0.52f, h * 0.17f, w * 0.16f, h * 0.27f, -w * 0.12f, h * 0.44f)
            close()
        }
        drawPath(
            path = leftRibbon,
            brush = Brush.linearGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = if (effectiveDark) 0.20f else 0.10f),
                    secondaryAccent.copy(alpha = if (effectiveDark) 0.10f else 0.05f),
                    Color.Transparent
                ),
                start = Offset(0f, h * 0.28f),
                end = Offset(w * 0.9f, 0f)
            )
        )

        // Crisp subtle curved edge highlight
        val primaryArc = Path().apply {
            moveTo(-w * 0.05f, h * 0.30f)
            cubicTo(w * 0.22f, h * 0.16f, w * 0.55f, h * 0.13f, w * 1.08f, h * 0.05f)
        }
        drawPath(
            path = primaryArc,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = if (effectiveDark) 0.42f else 0.24f),
                    secondaryAccent.copy(alpha = if (effectiveDark) 0.20f else 0.12f),
                    primaryAccent.copy(alpha = if (effectiveDark) 0.12f else 0.08f)
                )
            ),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // Overlapping soft translucent lens curve on the left side behind avatar
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.08f),
                    Color.Transparent
                ),
                center = Offset(w * 0.12f, h * 0.20f),
                radius = w * 0.44f
            ),
            radius = w * 0.44f,
            center = Offset(w * 0.12f, h * 0.20f)
        )
        drawCircle(
            color = primaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.10f),
            radius = w * 0.32f,
            center = Offset(w * 0.06f, h * 0.21f),
            style = Stroke(width = 1.dp.toPx())
        )

        // Lower-right sweeping curve
        val rightCurve = Path().apply {
            moveTo(w * 1.06f, h * 0.06f)
            cubicTo(w * 0.68f, h * 0.16f, w * 0.32f, h * 0.26f, -w * 0.08f, h * 0.38f)
            lineTo(-w * 0.08f, h * 0.52f)
            cubicTo(w * 0.36f, h * 0.44f, w * 0.72f, h * 0.38f, w * 1.08f, h * 0.24f)
            close()
        }
        drawPath(
            path = rightCurve,
            brush = Brush.verticalGradient(
                colors = listOf(
                    secondaryAccent.copy(alpha = if (effectiveDark) 0.14f else 0.07f),
                    Color.Transparent
                )
            )
        )
    }
}

@Composable
fun DashboardSapphireHeroProfile(
    greetingText: String,
    userName: String,
    accountPhotoUrl: String?,
    currentLang: AppLanguage,
    resolvedUserPersonnel: Personnel?,
    cloudSyncPhase: CloudSyncPhase,
    hasCloudBadge: Boolean,
    isDarkMode: Boolean = false,
    onOpenAccountProfile: () -> Unit,
    onTriggerCloudSync: () -> Unit,
    onOpenPersonDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val directoryLavender = preset?.primary ?: if (effectiveDark) Color(0xFFA5B4FC) else Color(0xFF6F63C8)
    val lavenderSoftBg = if (effectiveDark) Color(0xFF272B54) else Color(0xFFF0EEFE)
    val spacerRingColor = preset?.backgroundTop ?: if (effectiveDark) Color(0xFF0B1220) else AuroraCyanTop

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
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
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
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

        if (resolvedUserPersonnel != null) {
            val statusTint = if (resolvedUserPersonnel.isReturnedToDuty) EmeraldSuccess else AmberWarning
            val rankLabel = formatRank(resolvedUserPersonnel.rank, currentLang)

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onOpenPersonDetail(resolvedUserPersonnel.id) },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusTint.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, statusTint.copy(alpha = if (effectiveDark) 0.55f else 0.42f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = rankLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = statusTint,
                            modifier = Modifier.size(15.dp)
                        )
                    }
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
