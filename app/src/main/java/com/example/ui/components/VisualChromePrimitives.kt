package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AiSurfaceEnd
import com.example.ui.theme.AiSurfaceStart
import com.example.ui.theme.HeroEmeraldEnd
import com.example.ui.theme.HeroEmeraldMid
import com.example.ui.theme.HeroEmeraldStart
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassFill
import com.example.ui.theme.HeroGlowMint
import com.example.ui.theme.MintFixed

fun emeraldHeroBrush(): Brush = Brush.linearGradient(
    colors = listOf(HeroEmeraldStart, HeroEmeraldMid, HeroEmeraldEnd)
)

fun aiSurfaceBrush(): Brush = Brush.linearGradient(
    colors = listOf(AiSurfaceStart, AiSurfaceEnd)
)

@Composable
fun AtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val topTint = MintFixed.copy(alpha = 0.28f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topTint, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.34f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(HeroGlowMint.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.06f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.92f, size.height * 0.06f),
                radius = size.width * 0.65f
            )
        }
        content()
    }
}

@Composable
fun EmeraldHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(emeraldHeroBrush())
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val anchor = Offset(size.width * 0.94f, size.height * 0.10f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(HeroGlowMint.copy(alpha = 0.22f), Color.Transparent),
                        center = anchor,
                        radius = size.width * 0.55f
                    ),
                    center = anchor,
                    radius = size.width * 0.55f
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.width * 0.32f,
                    center = anchor,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.width * 0.48f,
                    center = anchor,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = HeroGlowMint.copy(alpha = 0.07f),
                    radius = size.width * 0.24f,
                    center = Offset(size.width * 0.08f, size.height * 0.96f)
                )
            }
            content()
        }
    }
}

@Composable
fun FrostedHeroStatTile(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val clickableMod = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.then(clickableMod),
        shape = RoundedCornerShape(14.dp),
        color = HeroGlassFill,
        border = BorderStroke(1.dp, HeroGlassBorder)
    ) {
        Box(content = content)
    }
}

@Composable
fun ElevatedLedgerCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val clickMod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(clickMod),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (accentColor != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(accentColor, accentColor.copy(alpha = 0.25f))
                            )
                        )
                )
            }
            content()
        }
    }
}

@Composable
fun AnimatedGradientProgressBar(
    targetFraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 9.dp,
    trackColor: Color = Color.White.copy(alpha = 0.18f),
    fillBrush: Brush = Brush.horizontalGradient(listOf(HeroGlowMint, MintFixed))
) {
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "progress_bar_anim"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        if (animatedFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .height(height)
                    .clip(CircleShape)
                    .background(fillBrush)
            )
        }
    }
}
