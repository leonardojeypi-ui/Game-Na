package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.game.CloutGameEngine
import com.example.game.MemeAvatar
import com.example.game.PowerUpKind
import com.example.game.SkinAura
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricMagenta
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SolarGold
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PillarDarkBase = Color(0xFF131832)
private val PillarMidHighlight = Color(0xFF232956)
private val PillarShadowEdge = Color(0xFF0E1126)
private val OrbCenterFill = Color(0xE60A0D20)
private val FloorDarkAr = Color(0xAA0C0F20)
private val FloorDark = Color(0xFF10142C)
private val FloorBottom = Color(0xFF06070F)
private val BuildingBody = Color(0xFF151936)
private val SkyColors = listOf(
    Color(0xFF070917),
    Color(0xFF10132E),
    Color(0xFF1C1036),
    Color(0xFF0B0E20),
)
private val ArScrimColors = listOf(Color(0x55060814), Color(0x22060814), Color(0x66060814))

/**
 * High-performance draw-phase game renderer.
 * Reads [frameTick] strictly inside [drawWithCache]'s `onDrawBehind` lambda so active gameplay
 * runs smoothly at 60fps+ without recomposing or re-measuring the surrounding Compose tree.
 */
@Composable
fun GameCanvas(
    engine: CloutGameEngine,
    frameTick: () -> Long,
    avatar: MemeAvatar,
    skin: SkinAura,
    arMode: Boolean,
    showSafeZoneGuides: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spriteBitmap = remember(avatar.spriteRes, context) {
        ImageBitmap.imageResource(context.resources, avatar.spriteRes)
    }
    val textMeasurer = rememberTextMeasurer()

    // Pre-measured orb badge text layouts (zero measurement per frame)
    val shieldBadgeLayout = remember(textMeasurer) {
        textMeasurer.measure(
            text = "S",
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = CyberCyan,
            ),
        )
    }
    val doubleBadgeLayout = remember(textMeasurer) {
        textMeasurer.measure(
            text = "2x",
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = SolarGold,
            ),
        )
    }
    val calloutLayoutCache = remember { HashMap<String, TextLayoutResult>() }
    val reusableStripePath = remember { Path() }
    val orbGlowStroke = remember { Stroke(width = 4f) }
    val pillarBorderStroke = remember { Stroke(width = 3.5f) }
    val guideStroke = remember { Stroke(width = 2f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val floorY = CloutGameEngine.FLOOR_Y * h
                val spriteSizePx = (h * 0.088f).coerceIn(88f, 154f)
                val aspect = spriteBitmap.width.toFloat() / spriteBitmap.height.coerceAtLeast(1)
                val drawW = if (aspect >= 1f) spriteSizePx else spriteSizePx * aspect
                val drawH = if (aspect >= 1f) spriteSizePx / aspect else spriteSizePx
                val srcSize = IntSize(spriteBitmap.width, spriteBitmap.height)

                // Cached brushes (rebuilt only on resize / skin / AR toggle, never per frame)
                val skyBrush = Brush.verticalGradient(SkyColors, startY = 0f, endY = h)
                val moonCenter = Offset(w * 0.76f, h * 0.21f)
                val moonGlowRadius = w * 0.38f
                val moonRadius = w * 0.13f
                val moonGlowBrush = Brush.radialGradient(
                    colors = listOf(skin.secondaryColor.copy(alpha = 0.34f), Color.Transparent),
                    center = moonCenter,
                    radius = moonGlowRadius,
                )
                val moonBodyBrush = Brush.verticalGradient(
                    colors = listOf(SolarGold.copy(alpha = 0.9f), ElectricMagenta.copy(alpha = 0.85f)),
                    startY = moonCenter.y - moonRadius,
                    endY = moonCenter.y + moonRadius,
                )
                val floorBrush = Brush.verticalGradient(
                    colors = listOf(if (arMode) FloorDarkAr else FloorDark, FloorBottom),
                    startY = floorY,
                    endY = h,
                )
                val arScrimBrush = Brush.verticalGradient(ArScrimColors, startY = 0f, endY = h)

                val bodyAlpha = if (arMode) 0.72f else 0.94f
                val pillarBaseColor = PillarDarkBase.copy(alpha = bodyAlpha)
                val pillarHighlightColor = PillarMidHighlight.copy(alpha = bodyAlpha)
                val pillarShadowColor = PillarShadowEdge.copy(alpha = bodyAlpha)

                val movingAccent = CyberCyan
                val movingSecondary = ElectricMagenta
                val staticAccent = skin.primaryColor
                val staticSecondary = skin.secondaryColor

                val stripeRailColor = skin.primaryColor.copy(alpha = 0.25f)
                val cyanWindowColor = CyberCyan.copy(alpha = 0.22f)
                val magentaWindowColor = ElectricMagenta.copy(alpha = 0.18f)
                val arBracketColor = skin.primaryColor.copy(alpha = 0.72f)
                val arScanColor = skin.primaryColor.copy(alpha = 0.18f)
                val auraOuterColor = skin.secondaryColor.copy(alpha = 0.16f)
                val auraInnerColor = skin.primaryColor.copy(alpha = 0.36f)
                val shieldFillColor = CyberCyan.copy(alpha = 0.16f)
                val safeRectColor = ElectricMagenta.copy(alpha = 0.25f)
                val safeRailColor = CyberCyan.copy(alpha = 0.25f)

                val starCount = 24
                val starYArr = FloatArray(starCount) { i -> ((i * 97f) % (h * 0.56f)) + 24f }
                val starBaseXArr = FloatArray(starCount) { i -> i * 173f }
                val starSpeedArr = FloatArray(starCount) { i -> 0.2f + (i % 3) * 0.15f }
                val starRadiusArr = FloatArray(starCount) { i -> if (i % 4 == 0) 3.2f else 1.8f }

                val calloutStyleBase = TextStyle(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                )

                onDrawBehind {
                    // Snapshot read happens ONLY here in the draw phase -> zero per-frame recomposition
                    val tick = frameTick()
                    if (tick < 0L) return@onDrawBehind

                    val elapsedSec = engine.currentElapsedSec
                    val scrollOffset = engine.currentScrollOffset
                    val shakeMagnitude = engine.currentShakeMagnitude
                    val shakeX = if (shakeMagnitude > 0.2f) sin(elapsedSec * 90f) * shakeMagnitude else 0f
                    val shakeY = if (shakeMagnitude > 0.2f) cos(elapsedSec * 77f) * shakeMagnitude * 0.7f else 0f

                    translate(left = shakeX, top = shakeY) {
                        if (!arMode) {
                            drawCyberNightBackdropCached(
                                w = w,
                                h = h,
                                floorY = floorY,
                                scrollOffset = scrollOffset,
                                skyBrush = skyBrush,
                                moonCenter = moonCenter,
                                moonGlowRadius = moonGlowRadius,
                                moonRadius = moonRadius,
                                moonGlowBrush = moonGlowBrush,
                                moonBodyBrush = moonBodyBrush,
                                cyanWindowColor = cyanWindowColor,
                                magentaWindowColor = magentaWindowColor,
                                starBaseXArr = starBaseXArr,
                                starYArr = starYArr,
                                starSpeedArr = starSpeedArr,
                                starRadiusArr = starRadiusArr,
                            )
                        } else {
                            drawArHudReticleCached(
                                w = w,
                                h = h,
                                floorY = floorY,
                                elapsedSec = elapsedSec,
                                scrimBrush = arScrimBrush,
                                bracketColor = arBracketColor,
                                scanColor = arScanColor,
                            )
                        }

                        // Neon pipe gates (layered fast fills — zero shader allocations per frame)
                        val pipes = engine.activePipes
                        for (i in pipes.indices) {
                            val pipe = pipes[i]
                            val px = pipe.x * w
                            val pw = pipe.width * w
                            val gapTopY = (pipe.gapCenterY - pipe.gapHeight / 2f) * h
                            val gapBottomY = (pipe.gapCenterY + pipe.gapHeight / 2f) * h
                            val isMoving = pipe.movingAmp > 0f
                            val gateAccent = if (isMoving) movingAccent else staticAccent
                            val gateSecondary = if (isMoving) movingSecondary else staticSecondary

                            if (gapTopY > 0f) {
                                drawNeonGatePillarFast(
                                    x = px,
                                    y = -12f,
                                    width = pw,
                                    height = gapTopY + 12f,
                                    isTop = true,
                                    baseColor = pillarBaseColor,
                                    highlightColor = pillarHighlightColor,
                                    shadowColor = pillarShadowColor,
                                    accent = gateAccent,
                                    secondary = gateSecondary,
                                    borderStroke = pillarBorderStroke,
                                )
                            }
                            val bottomH = (floorY - gapBottomY).coerceAtLeast(0f)
                            if (bottomH > 0f) {
                                drawNeonGatePillarFast(
                                    x = px,
                                    y = gapBottomY,
                                    width = pw,
                                    height = bottomH,
                                    isTop = false,
                                    baseColor = pillarBaseColor,
                                    highlightColor = pillarHighlightColor,
                                    shadowColor = pillarShadowColor,
                                    accent = gateAccent,
                                    secondary = gateSecondary,
                                    borderStroke = pillarBorderStroke,
                                )
                            }
                        }

                        // Power-up orbs
                        val orbs = engine.activeOrbs
                        val orbRadius = h * 0.025f
                        for (i in orbs.indices) {
                            val orb = orbs[i]
                            val ox = orb.x * w
                            val oy = (orb.y + sin(elapsedSec * 4.2f + orb.bobPhase) * 0.015f) * h
                            val isShield = orb.kind == PowerUpKind.SHIELD
                            val orbColor = if (isShield) CyberCyan else SolarGold
                            drawCircle(
                                color = orbColor.copy(alpha = 0.22f),
                                radius = orbRadius * 1.65f,
                                center = Offset(ox, oy),
                            )
                            drawCircle(
                                color = OrbCenterFill,
                                radius = orbRadius,
                                center = Offset(ox, oy),
                            )
                            drawCircle(
                                color = orbColor,
                                radius = orbRadius,
                                center = Offset(ox, oy),
                                style = orbGlowStroke,
                            )
                            val layout = if (isShield) shieldBadgeLayout else doubleBadgeLayout
                            drawText(
                                textLayoutResult = layout,
                                topLeft = Offset(ox - layout.size.width / 2f, oy - layout.size.height / 2f),
                            )
                        }

                        // Ground runway bar
                        drawRect(
                            brush = floorBrush,
                            topLeft = Offset(-24f, floorY),
                            size = Size(w + 48f, h - floorY + 24f),
                        )
                        drawLine(
                            color = staticAccent,
                            start = Offset(0f, floorY),
                            end = Offset(w, floorY),
                            strokeWidth = 5f,
                        )
                        val stripeSpacing = 68f
                        val stripeShift = (scrollOffset * w) % stripeSpacing
                        var sx = -stripeShift
                        while (sx < w + stripeSpacing) {
                            reusableStripePath.reset()
                            reusableStripePath.moveTo(sx, floorY + 6f)
                            reusableStripePath.lineTo(sx + 24f, floorY + 6f)
                            reusableStripePath.lineTo(sx + 8f, floorY + 26f)
                            reusableStripePath.lineTo(sx - 16f, floorY + 26f)
                            reusableStripePath.close()
                            drawPath(reusableStripePath, color = stripeRailColor)
                            sx += stripeSpacing
                        }

                        // Ribbon trail behind avatar (zero shader allocation)
                        val trail = engine.activeTrail
                        val trailSize = trail.size
                        if (trailSize >= 2) {
                            for (i in 1 until trailSize) {
                                val prev = trail[i - 1]
                                val curr = trail[i]
                                val t = i.toFloat() / trailSize
                                drawLine(
                                    color = (if (i < trailSize / 2) staticSecondary else staticAccent)
                                        .copy(alpha = curr.alpha * t * 0.72f),
                                    start = Offset(prev.x * w, prev.y * h),
                                    end = Offset(curr.x * w, curr.y * h),
                                    strokeWidth = 5f + t * 14f,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // Spark particles
                        val particles = engine.activeParticles
                        for (i in particles.indices) {
                            val p = particles[i]
                            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                            drawCircle(
                                color = p.color.copy(alpha = alpha),
                                radius = p.radius * h * (0.4f + alpha * 0.7f),
                                center = Offset(p.x * w, p.y * h),
                            )
                        }

                        // Player avatar sprite with dynamic tilt & soft aura
                        val bx = engine.currentBirdX * w
                        val by = engine.currentBirdY * h
                        val wingScaleY = 1f + sin(engine.currentWingPhase) * 0.05f

                        drawCircle(
                            color = auraOuterColor,
                            radius = spriteSizePx * 0.78f,
                            center = Offset(bx, by),
                        )
                        drawCircle(
                            color = auraInnerColor,
                            radius = spriteSizePx * 0.48f,
                            center = Offset(bx, by),
                        )

                        if (engine.currentHasShield) {
                            val pulse = 1f + sin(elapsedSec * 7f) * 0.06f
                            drawCircle(
                                color = shieldFillColor,
                                radius = spriteSizePx * 0.66f * pulse,
                                center = Offset(bx, by),
                            )
                            drawCircle(
                                color = CyberCyan,
                                radius = spriteSizePx * 0.66f * pulse,
                                center = Offset(bx, by),
                                style = orbGlowStroke,
                            )
                        }

                        rotate(degrees = engine.currentBirdTiltDeg, pivot = Offset(bx, by)) {
                            val scaledH = drawH * wingScaleY
                            drawImage(
                                image = spriteBitmap,
                                srcOffset = IntOffset.Zero,
                                srcSize = srcSize,
                                dstOffset = IntOffset(
                                    (bx - drawW / 2f).roundToInt(),
                                    (by - scaledH / 2f).roundToInt(),
                                ),
                                dstSize = IntSize(drawW.roundToInt(), scaledH.roundToInt()),
                                filterQuality = FilterQuality.Medium,
                            )
                        }

                        // Floating score/combo callouts (text layout cached by string)
                        val callouts = engine.activeCallouts
                        for (i in callouts.indices) {
                            val c = callouts[i]
                            val alpha = (c.life / c.maxLife).coerceIn(0f, 1f)
                            val layout = calloutLayoutCache.getOrPut(c.text) {
                                if (calloutLayoutCache.size > 32) calloutLayoutCache.clear()
                                textMeasurer.measure(
                                    text = c.text,
                                    style = calloutStyleBase.copy(color = c.color),
                                )
                            }
                            drawText(
                                textLayoutResult = layout,
                                color = c.color.copy(alpha = alpha),
                                topLeft = Offset(
                                    (c.x * w - layout.size.width / 2f).coerceIn(12f, w - layout.size.width - 12f),
                                    (c.y * h - layout.size.height / 2f).coerceIn(12f, h - 40f),
                                ),
                            )
                        }

                        // Stream 9:16 Safe Zone Guides
                        if (showSafeZoneGuides) {
                            val sidePad = w * 0.045f
                            val rightRailX = w * 0.84f
                            val topSafeY = h * 0.14f
                            val bottomSafeY = h * 0.78f
                            drawRect(
                                color = safeRectColor,
                                topLeft = Offset(sidePad, topSafeY),
                                size = Size(w - sidePad * 2f, bottomSafeY - topSafeY),
                                style = guideStroke,
                            )
                            drawLine(
                                color = safeRailColor,
                                start = Offset(rightRailX, h * 0.42f),
                                end = Offset(rightRailX, bottomSafeY),
                                strokeWidth = 2f,
                            )
                        }

                        // Hit flash
                        val flashAlpha = engine.currentFlashAlpha
                        if (flashAlpha > 0.01f) {
                            drawRect(
                                color = Color.White.copy(alpha = flashAlpha),
                                topLeft = Offset.Zero,
                                size = size,
                            )
                        }
                    }
                }
            }
    )
}

private fun DrawScope.drawCyberNightBackdropCached(
    w: Float,
    h: Float,
    floorY: Float,
    scrollOffset: Float,
    skyBrush: Brush,
    moonCenter: Offset,
    moonGlowRadius: Float,
    moonRadius: Float,
    moonGlowBrush: Brush,
    moonBodyBrush: Brush,
    cyanWindowColor: Color,
    magentaWindowColor: Color,
    starBaseXArr: FloatArray,
    starYArr: FloatArray,
    starSpeedArr: FloatArray,
    starRadiusArr: FloatArray,
) {
    drawRect(brush = skyBrush, size = Size(w, h))
    drawCircle(brush = moonGlowBrush, radius = moonGlowRadius, center = moonCenter)
    drawCircle(brush = moonBodyBrush, radius = moonRadius, center = moonCenter)

    val starShift = (scrollOffset * 90f) % w
    for (i in starBaseXArr.indices) {
        val sx = ((starBaseXArr[i] - starShift * starSpeedArr[i]) % w + w) % w
        val twinkle = 0.28f + 0.52f * abs(sin(scrollOffset * 3f + i))
        drawCircle(
            color = Color.White.copy(alpha = twinkle),
            radius = starRadiusArr[i],
            center = Offset(sx, starYArr[i]),
        )
    }

    val bWidth = w / 7f
    val farShift = (scrollOffset * w * 0.18f) % (bWidth * 7f)
    val shiftIdx = (farShift / bWidth).toInt()
    val shiftMod = farShift % bWidth
    for (i in -1..9) {
        val bx = i * bWidth - shiftMod
        val idx = ((i + shiftIdx) % 7 + 7) % 7
        val bh = (0.14f + (idx * 37 % 10) * 0.022f) * h
        drawRect(
            color = BuildingBody,
            topLeft = Offset(bx, floorY - bh),
            size = Size(bWidth - 6f, bh),
        )
        if (idx % 2 == 0) {
            drawRect(
                color = cyanWindowColor,
                topLeft = Offset(bx + bWidth * 0.22f, floorY - bh + 22f),
                size = Size(bWidth * 0.18f, bh * 0.45f),
            )
        } else {
            drawRect(
                color = magentaWindowColor,
                topLeft = Offset(bx + bWidth * 0.55f, floorY - bh + 18f),
                size = Size(bWidth * 0.14f, bh * 0.35f),
            )
        }
    }
}

private fun DrawScope.drawArHudReticleCached(
    w: Float,
    h: Float,
    floorY: Float,
    elapsedSec: Float,
    scrimBrush: Brush,
    bracketColor: Color,
    scanColor: Color,
) {
    drawRect(brush = scrimBrush, size = Size(w, h))
    val pad = 34f
    val len = 46f
    val stroke = 4f
    val topY = h * 0.13f
    val botY = floorY - 18f
    drawLine(bracketColor, Offset(pad, topY), Offset(pad + len, topY), stroke)
    drawLine(bracketColor, Offset(pad, topY), Offset(pad, topY + len), stroke)
    drawLine(bracketColor, Offset(w - pad, topY), Offset(w - pad - len, topY), stroke)
    drawLine(bracketColor, Offset(w - pad, topY), Offset(w - pad, topY + len), stroke)
    drawLine(bracketColor, Offset(pad, botY), Offset(pad + len, botY), stroke)
    drawLine(bracketColor, Offset(pad, botY), Offset(pad, botY - len), stroke)
    drawLine(bracketColor, Offset(w - pad, botY), Offset(w - pad - len, botY), stroke)
    drawLine(bracketColor, Offset(w - pad, botY), Offset(w - pad, botY - len), stroke)

    val scanT = (elapsedSec * 0.25f) % 1f
    val scanY = topY + (botY - topY) * scanT
    drawLine(
        color = scanColor,
        start = Offset(pad, scanY),
        end = Offset(w - pad, scanY),
        strokeWidth = 2f,
    )
}

private fun DrawScope.drawNeonGatePillarFast(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    isTop: Boolean,
    baseColor: Color,
    highlightColor: Color,
    shadowColor: Color,
    accent: Color,
    secondary: Color,
    borderStroke: Stroke,
) {
    // Base pillar body
    drawRoundRect(
        color = baseColor,
        topLeft = Offset(x, y),
        size = Size(width, height),
        cornerRadius = CornerRadius(14f, 14f),
    )
    // Center sheen strip
    drawRect(
        color = highlightColor,
        topLeft = Offset(x + width * 0.22f, y),
        size = Size(width * 0.42f, height),
    )
    // Right shadow edge
    drawRect(
        color = shadowColor,
        topLeft = Offset(x + width * 0.78f, y),
        size = Size(width * 0.20f, height),
    )
    // Inner glowing energy strip
    drawRect(
        color = accent.copy(alpha = 0.40f),
        topLeft = Offset(x + width * 0.16f, y),
        size = Size(width * 0.15f, height),
    )
    // Outer neon border
    drawRoundRect(
        color = accent.copy(alpha = 0.85f),
        topLeft = Offset(x, y),
        size = Size(width, height),
        cornerRadius = CornerRadius(14f, 14f),
        style = borderStroke,
    )
    // Bold glowing cap at the gap opening
    val capH = 26f.coerceAtMost(height)
    val capY = if (isTop) y + height - capH else y
    val capOverhang = 10f
    drawRoundRect(
        color = accent,
        topLeft = Offset(x - capOverhang, capY),
        size = Size(width + capOverhang * 2f, capH),
        cornerRadius = CornerRadius(10f, 10f),
    )
    drawRoundRect(
        color = secondary.copy(alpha = 0.65f),
        topLeft = Offset(x + width * 0.35f, capY),
        size = Size(width * 0.30f, capH),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.6f),
        topLeft = Offset(x - capOverhang + 4f, capY + 4f),
        size = Size(width + capOverhang * 2f - 8f, 4f),
        cornerRadius = CornerRadius(4f, 4f),
    )
}
