package com.example.ui.auth

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.AuthAmber200
import com.example.ui.theme.AuthAmber300
import com.example.ui.theme.AuthAmber400
import com.example.ui.theme.AuthAmber500
import com.example.ui.theme.AuthAmber700
import com.example.ui.theme.AuthDiscBottom
import com.example.ui.theme.AuthDiscMid
import com.example.ui.theme.AuthDiscTop
import com.example.ui.theme.AuthEmerald300
import com.example.ui.theme.AuthEmerald400
import com.example.ui.theme.AuthEmerald500
import com.example.ui.theme.AuthEmerald600
import com.example.ui.theme.AuthEmerald950
import com.example.ui.theme.AuthGlassPillBg
import com.example.ui.theme.AuthGoogleBlue
import com.example.ui.theme.AuthGoogleGreen
import com.example.ui.theme.AuthGoogleRed
import com.example.ui.theme.AuthGoogleYellow
import com.example.ui.theme.AuthKeyholeFill
import com.example.ui.theme.AuthObsidian
import com.example.ui.theme.AuthPillText
import com.example.ui.theme.AuthScrimBottom
import com.example.ui.theme.AuthScrimMid
import com.example.ui.theme.AuthScrimTop
import com.example.ui.theme.AuthSkylineBuildingDark
import com.example.ui.theme.AuthSkylineBuildingMid
import com.example.ui.theme.AuthWindowStroke
import com.example.ui.theme.PlusJakartaSansFontFamily

private const val TWILIGHT_SKYLINE_IMAGE_URL =
    "https://lh3.googleusercontent.com/aida-public/AB6AXuDaaWjkFl7agIaJlzPZFPQ5YwCpJedP-QFpUEiIvZyBXPXrt6Ig-cDnGlbxFUWUyClDdI35utrPEllrSeVLDbksB7QOWo80Z-K5eutKV6YeZVMaf2s5mTbiXppg1diMcgRV6K5IDBhdI5szSGcRnXRvgknGVtUIdoEZ_UkL7faWGlFqyeNNOeqMaa7bE4O_VSlW8qd5EMcOO460B06mxZdZevEVFvrwZlZx5bBTGDQ"

/**
 * Full-bleed twilight architectural cityscape backdrop with obsidian/emerald scrims,
 * pulsing emerald halo, amber horizon flare, and fine dot-grid texture.
 */
@Composable
internal fun TwilightSkylineBackground(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val infiniteTransition = rememberInfiniteTransition(label = "auth_backdrop")

    val glowScaleState = infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val glowAlphaState = infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )
    val skylineImageRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(TWILIGHT_SKYLINE_IMAGE_URL)
            .crossfade(true)
            .build()
    }

    // Brightness 0.88 + Contrast 1.10 filter matching reference HTML backdrop
    val skylineColorFilter = remember {
        val contrast = 1.10f
        val brightness = 0.88f
        val scale = contrast * brightness
        val translate = (-0.5f * contrast + 0.5f) * 255f * brightness
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    Box(modifier = modifier.background(AuthObsidian)) {
        // Offline-resilient architectural twilight skyline silhouette behind the photo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle twilight horizon glow
            drawRect(
                brush = Brush.verticalGradient(
                    0f to AuthObsidian,
                    0.55f to AuthEmerald950.copy(alpha = 0.45f),
                    1f to AuthObsidian
                )
            )

            // Stylized high-rise tower silhouettes
            val towers = listOf(
                Triple(0.03f, 0.14f, 0.42f),
                Triple(0.16f, 0.12f, 0.56f),
                Triple(0.29f, 0.16f, 0.34f),
                Triple(0.47f, 0.14f, 0.48f),
                Triple(0.63f, 0.15f, 0.38f),
                Triple(0.79f, 0.17f, 0.50f)
            )
            towers.forEachIndexed { idx, (leftFrac, widthFrac, topFrac) ->
                val left = w * leftFrac
                val tw = w * widthFrac
                val top = h * topFrac
                drawRoundRect(
                    color = if (idx % 2 == 0) AuthSkylineBuildingDark else AuthSkylineBuildingMid,
                    topLeft = Offset(left, top),
                    size = Size(tw, h - top),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                // Illuminated twilight window specks
                val cols = 3
                val rows = 10
                val padX = tw * 0.2f
                val stepX = (tw - padX * 2) / cols.coerceAtLeast(1)
                val stepY = (h - top) / (rows + 2)
                for (r in 1..rows) {
                    for (c in 0 until cols) {
                        if ((r * 7 + c * 3 + idx) % 3 == 0) {
                            drawRect(
                                color = if ((r + idx) % 4 == 0) {
                                    AuthAmber400.copy(alpha = 0.22f)
                                } else {
                                    AuthEmerald400.copy(alpha = 0.14f)
                                },
                                topLeft = Offset(left + padX + c * stepX, top + r * stepY),
                                size = Size(stepX * 0.42f, 4f)
                            )
                        }
                    }
                }
            }
        }

        // High-resolution twilight luxury architectural cityscape photo
        AsyncImage(
            model = skylineImageRequest,
            contentDescription = stringResource(R.string.auth_cd_skyline_bg),
            contentScale = ContentScale.Crop,
            colorFilter = skylineColorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.05f
                    scaleY = 1.05f
                }
        )

        // Obsidian & Deep Emerald multi-stop vertical gradient scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to AuthScrimTop.copy(alpha = 0.90f),
                        0.48f to AuthScrimMid.copy(alpha = 0.65f),
                        1.0f to AuthScrimBottom.copy(alpha = 0.95f)
                    )
                )
        )

        // Animated radial Emerald Glow Halo around upper-center brand showcase (draw-phase only)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowAlphaState.value }
        ) {
            val haloCenter = Offset(size.width * 0.5f, size.height * 0.26f)
            val haloRadius = 210.dp.toPx() * glowScaleState.value
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuthEmerald500.copy(alpha = 0.26f),
                        AuthEmerald500.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = haloCenter,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = haloCenter
            )
        }

        // Subtle Golden Amber Horizon Flare around mid-screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .align(Alignment.Center)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AuthAmber500.copy(alpha = 0.11f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Lightweight architectural dot-grid mesh overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 40.dp.toPx()
            val dotRadius = 0.9.dp.toPx()
            val dotColor = Color.White.copy(alpha = 0.04f)
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    x += step
                }
                y += step
            }
        }
    }
}

/**
 * Animated floating 3D Glass Monogram Emblem with dual counter-rotating orbital rings,
 * ambient emerald/gold glow, shimmer sweep, architectural skyscraper key vector,
 * and pulsing golden satellite dot.
 */
@Composable
internal fun LuxuryTowerEmblem(
    modifier: Modifier = Modifier
) {
    val emblemDescription = stringResource(R.string.auth_cd_brand_emblem)
    val infiniteTransition = rememberInfiniteTransition(label = "emblem_motion")

    val floatOffsetY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emblem_float"
    )
    val clockwiseRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_cw"
    )
    val counterRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_ccw"
    )
    val pingScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 2.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "satellite_ping_scale"
    )
    val pingAlpha by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "satellite_ping_alpha"
    )

    Box(
        modifier = modifier
            .size(176.dp)
            .offset { IntOffset(0, floatOffsetY.dp.roundToPx()) }
            .semantics { contentDescription = emblemDescription },
        contentAlignment = Alignment.Center
    ) {
        // Soft ambient radial emerald + subtle gold glow halo behind emblem
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuthEmerald500.copy(alpha = 0.34f),
                        AuthAmber400.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )
        }

        // Counter-rotating outer amber orbit ring (176.dp)
        Canvas(
            modifier = Modifier
                .size(176.dp)
                .rotate(counterRotation)
        ) {
            val strokePx = 1.dp.toPx()
            drawCircle(
                color = AuthAmber400.copy(alpha = 0.20f),
                radius = (size.minDimension - strokePx) / 2f,
                style = Stroke(width = strokePx)
            )
            // Subtle golden highlight arc so reverse orbit motion reads gracefully
            drawArc(
                color = AuthAmber300.copy(alpha = 0.45f),
                startAngle = -30f,
                sweepAngle = 55f,
                useCenter = false,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Clockwise rotating dashed emerald orbit ring (156.dp)
        Canvas(
            modifier = Modifier
                .size(156.dp)
                .rotate(clockwiseRotation)
        ) {
            val strokePx = 1.dp.toPx()
            drawCircle(
                color = AuthEmerald400.copy(alpha = 0.42f),
                radius = (size.minDimension - strokePx) / 2f,
                style = Stroke(
                    width = strokePx,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
        }

        // Center 3D Glass Emblem Outer Shell (112.dp)
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            AuthAmber500.copy(alpha = 0.45f),
                            AuthEmerald500.copy(alpha = 0.65f),
                            AuthEmerald300.copy(alpha = 0.85f)
                        ),
                        start = Offset(0f, Float.POSITIVE_INFINITY),
                        end = Offset(Float.POSITIVE_INFINITY, 0f)
                    )
                )
                .padding(3.5.dp),
            contentAlignment = Alignment.Center
        ) {
            // Inner Deep Emerald Disc
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                AuthDiscTop,
                                AuthDiscMid,
                                AuthDiscBottom
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = AuthEmerald300.copy(alpha = 0.30f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Diagonal translucent glass shimmer sheen
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(degrees = 45f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.11f),
                                    Color.Transparent
                                ),
                                startX = size.width * 0.25f,
                                endX = size.width * 0.75f
                            ),
                            topLeft = Offset(-size.width * 0.2f, -size.height * 0.2f),
                            size = Size(size.width * 1.4f, size.height * 1.4f)
                        )
                    }
                }

                // Stylized Luxury High-Rise Architectural Key Emblem
                LuxuryTowerKeyCanvas(
                    modifier = Modifier
                        .size(56.dp)
                        .offset(y = (-4).dp)
                )

                // Tiny "PRO-EDITION" label at the bottom of the disc
                Text(
                    text = stringResource(R.string.auth_pro_edition),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 7.5.sp,
                    letterSpacing = 1.4.sp,
                    color = AuthEmerald300.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }
        }

        // Orbiting golden satellite dot with expanding ping halo at top-right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 18.dp)
                .size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .scale(pingScale)
                    .alpha(pingAlpha)
                    .clip(CircleShape)
                    .background(AuthAmber400)
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(AuthAmber400)
            )
        }
    }
}

/**
 * Exact Compose Canvas translation of the 64x64 Luxury High-Rise Architectural Key SVG.
 */
@Composable
private fun LuxuryTowerKeyCanvas(modifier: Modifier = Modifier) {
    val centralTowerPath = remember {
        Path().apply {
            moveTo(26f, 12f)
            lineTo(32f, 7f)
            lineTo(38f, 12f)
            lineTo(38f, 52f)
            lineTo(26f, 52f)
            close()
        }
    }
    val leftTowerPath = remember {
        Path().apply {
            moveTo(16f, 22f)
            lineTo(23f, 17f)
            lineTo(23f, 52f)
            lineTo(16f, 52f)
            close()
        }
    }
    val rightTowerPath = remember {
        Path().apply {
            moveTo(41f, 20f)
            lineTo(48f, 25f)
            lineTo(48f, 52f)
            lineTo(41f, 52f)
            close()
        }
    }

    Canvas(modifier = modifier) {
        val sx = size.width / 64f
        val sy = size.height / 64f

        withTransform({
            scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
        }) {
            // Subtle warm golden glow behind the central tower
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AuthAmber400.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(32f, 31f),
                    radius = 24f
                ),
                radius = 24f,
                center = Offset(32f, 31f)
            )

            val towerGoldBrush = Brush.linearGradient(
                0.0f to AuthAmber200,
                0.45f to AuthAmber500,
                1.0f to AuthAmber700,
                start = Offset(26f, 7f),
                end = Offset(38f, 52f)
            )
            val towerEmeraldBrush = Brush.linearGradient(
                0.0f to AuthEmerald400,
                0.70f to AuthEmerald600,
                1.0f to AuthEmerald950,
                start = Offset(16f, 17f),
                end = Offset(48f, 52f)
            )

            // Flanking left emerald tower
            drawPath(path = leftTowerPath, brush = towerEmeraldBrush)
            drawPath(
                path = leftTowerPath,
                color = AuthEmerald400.copy(alpha = 0.8f),
                style = Stroke(width = 1.0f, join = StrokeJoin.Round)
            )

            // Flanking right emerald tower
            drawPath(path = rightTowerPath, brush = towerEmeraldBrush)
            drawPath(
                path = rightTowerPath,
                color = AuthEmerald400.copy(alpha = 0.8f),
                style = Stroke(width = 1.0f, join = StrokeJoin.Round)
            )

            // Central golden luxury skyscraper tower
            drawPath(path = centralTowerPath, brush = towerGoldBrush)
            drawPath(
                path = centralTowerPath,
                color = AuthAmber300,
                style = Stroke(width = 1.2f, join = StrokeJoin.Round)
            )

            // Architectural window grid lines
            listOf(18f, 24f, 30f).forEach { y ->
                drawLine(
                    color = AuthWindowStroke,
                    start = Offset(29f, y),
                    end = Offset(35f, y),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Golden Master Key / Ledger Monogram Notch
            drawCircle(
                color = AuthKeyholeFill,
                radius = 3.2f,
                center = Offset(32f, 40f)
            )
            drawCircle(
                color = AuthAmber300,
                radius = 3.2f,
                center = Offset(32f, 40f),
                style = Stroke(width = 1.5f)
            )
            drawLine(
                color = AuthAmber300,
                start = Offset(32f, 43.2f),
                end = Offset(32f, 48f),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = AuthAmber300,
                start = Offset(32f, 46f),
                end = Offset(34.5f, 46f),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Exact 4-color Google "G" mark drawn from the official 24x24 SVG paths.
 */
@Composable
internal fun GoogleGLogo(
    modifier: Modifier = Modifier
) {
    val googleCd = stringResource(R.string.auth_cd_google_logo)
    val bluePath = remember {
        PathParser().parsePathString(
            "M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"
        ).toPath()
    }
    val greenPath = remember {
        PathParser().parsePathString(
            "M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"
        ).toPath()
    }
    val yellowPath = remember {
        PathParser().parsePathString(
            "M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z"
        ).toPath()
    }
    val redPath = remember {
        PathParser().parsePathString(
            "M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"
        ).toPath()
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = googleCd }
    ) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        withTransform({
            scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
        }) {
            drawPath(path = bluePath, color = AuthGoogleBlue)
            drawPath(path = greenPath, color = AuthGoogleGreen)
            drawPath(path = yellowPath, color = AuthGoogleYellow)
            drawPath(path = redPath, color = AuthGoogleRed)
        }
    }
}

/**
 * Glassmorphic compliance / trust micro-capsule matching the HTML `.glass-pill` badges.
 */
@Composable
internal fun AuthTrustCapsule(
    dotColor: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(AuthGlassPillBg)
            .border(
                width = 1.dp,
                color = AuthEmerald400.copy(alpha = 0.22f),
                shape = CircleShape
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.5.sp,
            color = AuthPillText
        )
    }
}

/**
 * Staggered 3-dot bouncing vault sync status pill.
 */
@Composable
internal fun VaultSyncStatusPill(
    statusText: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sync_dots")
    val dot0 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_0"
    )
    val dot1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, delayMillis = 140, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_1"
    )
    val dot2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, delayMillis = 280, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_2"
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(AuthEmerald950.copy(alpha = 0.48f))
            .border(
                width = 1.dp,
                color = AuthEmerald500.copy(alpha = 0.22f),
                shape = CircleShape
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(dot0, dot1, dot2).forEach { yOffset ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .offset(y = yOffset.dp)
                        .clip(CircleShape)
                        .background(AuthEmerald400)
                )
            }
        }
        Text(
            text = statusText,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 0.3.sp,
            color = AuthEmerald300.copy(alpha = 0.85f)
        )
    }
}
