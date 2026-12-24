package com.syndicatian.stundenblume.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Isolated, swappable artwork layer for Stundenblume.
 *
 * [progress] is normalized across the Momo lifecycle:
 *  - 0.0f : Blooming Stundenblume Lily (Protected)
 *  - 0.5f : Folding Bud (Timed block closing soon)
 *  - 1.0f : Rolled Cigar with cold-blue ember (Unwatched / Paused)
 *
 * FUTURE HUMAN ART SWAP:
 * Replace the Canvas body below with:
 *   val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.momo_morph))
 *   LottieAnimation(composition = composition, progress = { progress }, modifier = modifier)
 */
@Composable
fun MomoHeroEmblem(
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Shared subtle clock-dial ring
        drawCircle(
            color = accent.copy(alpha = 0.18f),
            radius = w * 0.45f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )

        val lilyAlpha = (1f - (p * 1.6f)).coerceIn(0f, 1f)
        val cigarAlpha = ((p - 0.4f) / 0.6f).coerceIn(0f, 1f)

        // Phase 1 & 2: Blooming Lily → Folding Bud (petals pull inward as p moves 0f → 0.5f)
        if (lilyAlpha > 0.01f) {
            val fold = (p * 2f).coerceIn(0f, 1f)
            val spread = 1f - fold * 0.68f
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)

            // Stem
            drawLine(
                color = accent.copy(alpha = 0.8f * lilyAlpha),
                start = Offset(cx, cy + h * 0.14f),
                end = Offset(cx, h * 0.88f),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Center petal
            val centerPetal = Path().apply {
                moveTo(cx, cy + h * 0.14f)
                quadraticTo(cx - w * 0.14f * spread, cy - h * 0.08f, cx, h * 0.14f)
                quadraticTo(cx + w * 0.14f * spread, cy - h * 0.08f, cx, cy + h * 0.14f)
            }
            drawPath(centerPetal, color = accent.copy(alpha = 0.22f * lilyAlpha))
            drawPath(centerPetal, color = accent.copy(alpha = lilyAlpha), style = stroke)

            // Left outer petal (folds inward toward center)
            val leftPetal = Path().apply {
                moveTo(cx, cy + h * 0.14f)
                quadraticTo(cx - w * 0.28f * spread, cy + h * 0.04f, cx - w * 0.34f * spread, cy - h * 0.14f)
                quadraticTo(cx - w * 0.14f * spread, cy - h * 0.10f, cx, cy + h * 0.14f)
            }
            drawPath(leftPetal, color = accent.copy(alpha = 0.16f * lilyAlpha))
            drawPath(leftPetal, color = accent.copy(alpha = lilyAlpha), style = stroke)

            // Right outer petal
            val rightPetal = Path().apply {
                moveTo(cx, cy + h * 0.14f)
                quadraticTo(cx + w * 0.28f * spread, cy + h * 0.04f, cx + w * 0.34f * spread, cy - h * 0.14f)
                quadraticTo(cx + w * 0.14f * spread, cy - h * 0.10f, cx, cy + h * 0.14f)
            }
            drawPath(rightPetal, color = accent.copy(alpha = 0.16f * lilyAlpha))
            drawPath(rightPetal, color = accent.copy(alpha = lilyAlpha), style = stroke)

            // Core anchor
            drawCircle(
                color = accent.copy(alpha = lilyAlpha),
                radius = w * 0.05f,
                center = Offset(cx, cy + h * 0.08f)
            )
        }

        // Phase 3: Rolled Cigar with cold-blue ember
        if (cigarAlpha > 0.01f) {
            val cigarW = w * 0.22f
            val cigarH = h * 0.56f
            val left = cx - cigarW / 2f
            val top = cy - cigarH * 0.36f
            val ashColor = Color(0xFF9CA3AF).copy(alpha = 0.65f * cigarAlpha)
            val bodyColor = Color(0xFF4B5563).copy(alpha = cigarAlpha)

            // Cold-blue smoke wisp
            val smoke = Path().apply {
                moveTo(cx, top - h * 0.04f)
                quadraticTo(cx - w * 0.08f, top - h * 0.12f, cx + w * 0.04f, top - h * 0.19f)
            }
            drawPath(
                smoke,
                color = accent.copy(alpha = 0.75f * cigarAlpha),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Cigar body
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(left, top),
                size = Size(cigarW, cigarH),
                cornerRadius = CornerRadius(cigarW * 0.45f, cigarW * 0.45f)
            )
            drawRoundRect(
                color = ashColor,
                topLeft = Offset(left, top),
                size = Size(cigarW, cigarH),
                cornerRadius = CornerRadius(cigarW * 0.45f, cigarW * 0.45f),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Diagonal petal-wrap seams
            for (i in 1..3) {
                val y = top + cigarH * (0.25f + i * 0.17f)
                drawLine(
                    color = Color(0xFF1F2937).copy(alpha = cigarAlpha),
                    start = Offset(left + 2f, y + 6f),
                    end = Offset(left + cigarW - 2f, y - 6f),
                    strokeWidth = 1.5.dp.toPx()
                )
            }

            // Glowing cold-blue ember tip
            drawRoundRect(
                color = accent.copy(alpha = cigarAlpha),
                topLeft = Offset(left + 2f, top),
                size = Size(cigarW - 4f, h * 0.065f),
                cornerRadius = CornerRadius(cigarW * 0.4f, cigarW * 0.4f)
            )
        }
    }
}

/**
 * Swappable target glyph for YouTube Shorts.
 * Replace with Image(painterResource(R.drawable.ic_art_shorts), ...) when custom art is ready.
 */
@Composable
fun ShortsGlyph(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = null,
        tint = tint,
        modifier = modifier
    )
}

/**
 * Swappable target glyph for Instagram Reels.
 * Replace with Image(painterResource(R.drawable.ic_art_reels), ...) when custom art is ready.
 */
@Composable
fun ReelsGlyph(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = Icons.Rounded.Movie,
        contentDescription = null,
        tint = tint,
        modifier = modifier
    )
}
