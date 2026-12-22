package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object SapphireHomePalette {
    val DeepVoid = Color(0xFF01040B)
    val MidnightNavy = Color(0xFF040D1E)
    val SapphireDark = Color(0xFF071630)
    val CardTop = Color(0xFF0D2347)
    val CardMid = Color(0xFF07152B)
    val CardBottom = Color(0xFF040A17)
    val TileTop = Color(0xFF0F2544)
    val TileBottom = Color(0xFF050E1E)

    val ElectricBlue = Color(0xFF38BDF8)
    val ElectricBlueDeep = Color(0xFF1D4ED8)
    val CyanNeon = Color(0xFF22D3EE)
    val SkyHighlight = Color(0xFF7DD3FC)
    val EmeraldVerified = Color(0xFF10E5A0)
    val EmeraldBorder = Color(0xFF10B981)
    val EmeraldText = Color(0xFF34D399)
    val EmeraldPillBg = Color(0xFF053B2E)
    val AmberGlow = Color(0xFFFBBF24)
    val AmberBorder = Color(0xFFF59E0B)
    val AmberBg = Color(0xFF422905)
    val SlateCool = Color(0xFF9EB2CE)
    val SlateMuted = Color(0xFF7E95B3)
    val PureWhite = Color(0xFFFFFFFF)

    val CardBorderBrush = Brush.verticalGradient(
        listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.62f),
            Color(0xFF2563EB).copy(alpha = 0.42f),
            Color(0xFF1E3A8A).copy(alpha = 0.30f)
        )
    )

    val TileBorderBrush = Brush.verticalGradient(
        listOf(
            Color(0xFF93C5FD).copy(alpha = 0.56f),
            Color(0xFF38BDF8).copy(alpha = 0.22f),
            Color(0xFF1E3A5F).copy(alpha = 0.36f)
        )
    )

    val CardFillBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFF113163),
            0.38f to CardMid,
            1.0f to CardBottom
        ),
        start = Offset(0f, 0f),
        end = Offset(900f, 360f)
    )
}

@Composable
fun DashboardSapphireAtmosphereBackground(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF020816),
                    0.22f to Color(0xFF05132B),
                    0.50f to Color(0xFF030B1B),
                    0.82f to Color(0xFF020611),
                    1.00f to SapphireHomePalette.DeepVoid
                )
            )
        )

        // Central radial glow right behind the avatar hero
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF0EA5E9).copy(alpha = 0.28f),
                    Color(0xFF1D4ED8).copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.21f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(w * 0.5f, h * 0.21f)
        )

        // Upper-left sweeping translucent sapphire ribbon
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
                    Color(0xFF0284C7).copy(alpha = 0.26f),
                    Color(0xFF1E40AF).copy(alpha = 0.12f),
                    Color.Transparent
                ),
                start = Offset(0f, h * 0.28f),
                end = Offset(w * 0.9f, 0f)
            )
        )

        // Crisp curved edge highlight sweeping from bottom-left to top-right
        val primaryArc = Path().apply {
            moveTo(-w * 0.05f, h * 0.30f)
            cubicTo(w * 0.22f, h * 0.16f, w * 0.55f, h * 0.13f, w * 1.08f, h * 0.05f)
        }
        drawPath(
            path = primaryArc,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = 0.55f),
                    Color(0xFF0EA5E9).copy(alpha = 0.28f),
                    Color(0xFF60A5FA).copy(alpha = 0.18f)
                )
            ),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )

        // Translucent dark-cyan overlapping lens curve on the left side behind avatar
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF0284C7).copy(alpha = 0.20f),
                    Color(0xFF0B254B).copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = Offset(w * 0.12f, h * 0.20f),
                radius = w * 0.44f
            ),
            radius = w * 0.44f,
            center = Offset(w * 0.12f, h * 0.20f)
        )
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.18f),
            radius = w * 0.32f,
            center = Offset(w * 0.06f, h * 0.21f),
            style = Stroke(width = 1.dp.toPx())
        )

        // Lower-right sweeping deep sapphire curve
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
                    Color(0xFF0C4A6E).copy(alpha = 0.22f),
                    Color(0xFF061B3A).copy(alpha = 0.10f),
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
    onOpenAccountProfile: () -> Unit,
    onTriggerCloudSync: () -> Unit,
    onOpenPersonDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Double glowing electric-blue halo circular avatar with emerald verified seal badge
        Box(
            modifier = Modifier.size(134.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                // Soft ambient neon-blue aura around ring
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.40f),
                            Color(0xFF0284C7).copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = c,
                        radius = size.minDimension * 0.56f
                    ),
                    radius = size.minDimension * 0.56f,
                    center = c
                )
                // Outer bright electric-blue ring
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFF7DD3FC),
                            Color(0xFF0EA5E9),
                            Color(0xFF3B82F6),
                            Color(0xFF38BDF8),
                            Color(0xFF7DD3FC)
                        ),
                        center = c
                    ),
                    radius = size.minDimension * 0.445f,
                    center = c,
                    style = Stroke(width = 2.6.dp.toPx())
                )
                // Crisp dark spacer ring
                drawCircle(
                    color = Color(0xFF030A18),
                    radius = size.minDimension * 0.415f,
                    center = c,
                    style = Stroke(width = 4.dp.toPx())
                )
                // Inner ice-blue crisp ring
                drawCircle(
                    color = Color(0xFF60A5FA).copy(alpha = 0.85f),
                    radius = size.minDimension * 0.398f,
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0B192E))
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
                    backgroundColor = Color(0xFF0F294A)
                )
            }

            // Emerald verified seal badge overlapping bottom-end
            VerifiedEmeraldSealBadge(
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
            color = SapphireHomePalette.SlateCool,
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
                color = SapphireHomePalette.PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag("dashboard_user_name_text")
            )

            if (hasCloudBadge) {
                val syncIcon = when (cloudSyncPhase) {
                    CloudSyncPhase.SYNCED -> Icons.Default.VerifiedUser
                    CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
                    CloudSyncPhase.OFFLINE_PENDING,
                    CloudSyncPhase.ERROR,
                    CloudSyncPhase.IDLE,
                    CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                }
                val syncTint = when (cloudSyncPhase) {
                    CloudSyncPhase.SYNCED -> SapphireHomePalette.EmeraldVerified
                    CloudSyncPhase.SYNCING -> SapphireHomePalette.ElectricBlue
                    CloudSyncPhase.OFFLINE_PENDING -> SapphireHomePalette.AmberGlow
                    CloudSyncPhase.ERROR -> Color(0xFFF87171)
                    CloudSyncPhase.IDLE,
                    CloudSyncPhase.LOCAL_ONLY_GUEST -> SapphireHomePalette.SlateMuted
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
            val statusLabel = AppStrings.get(
                if (resolvedUserPersonnel.isReturnedToDuty) "stat_active" else "stat_on_leave",
                currentLang
            )
            val pillLabel = "${formatRank(resolvedUserPersonnel.rank, currentLang)} • $statusLabel"

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onOpenPersonDetail(resolvedUserPersonnel.id) },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = SapphireHomePalette.EmeraldPillBg.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SapphireHomePalette.EmeraldBorder.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = pillLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SapphireHomePalette.EmeraldText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SapphireHomePalette.EmeraldText,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedEmeraldSealBadge(modifier: Modifier = Modifier) {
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
                color = Color(0xFF020816),
                radius = size.minDimension * 0.52f,
                center = Offset(cx, cy)
            )
            drawPath(
                path = sealPath,
                brush = Brush.linearGradient(
                    listOf(Color(0xFF34F5B5), Color(0xFF00C98D))
                )
            )
        }
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = Color(0xFF032318),
            modifier = Modifier.size(16.dp)
        )
    }
}
