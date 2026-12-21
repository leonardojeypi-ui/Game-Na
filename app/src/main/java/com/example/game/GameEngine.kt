package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class GamePhase {
    READY,
    PLAYING,
    GAME_OVER,
}

enum class PowerUpKind {
    SHIELD,
    DOUBLE_CLOUT,
}

data class PipeObstacle(
    val id: Long,
    var x: Float,          // Normalized or world px (we use virtual 1.0 width logic scaled inside engine)
    var baseGapCenterY: Float,
    var gapCenterY: Float,
    val gapHeight: Float,
    val width: Float,
    val movingPhase: Float,
    val movingAmp: Float,
    var scored: Boolean = false,
)

data class PowerUpOrb(
    val id: Long,
    var x: Float,
    var y: Float,
    val kind: PowerUpKind,
    val bobPhase: Float,
    var collected: Boolean = false,
)

data class SparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float,
    val color: Color,
)

data class FloatingCallout(
    var x: Float,
    var y: Float,
    val text: String,
    val color: Color,
    var life: Float,
    val maxLife: Float,
)

data class TrailPoint(
    var x: Float,
    val y: Float,
    var alpha: Float,
)

data class GameSnapshot(
    val phase: GamePhase = GamePhase.READY,
    val score: Int = 0,
    val pipesCleared: Int = 0,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val birdX: Float = 0.28f,
    val birdY: Float = 0.44f,
    val birdVelY: Float = 0f,
    val birdTiltDeg: Float = 0f,
    val wingPhase: Float = 0f,
    val hasShield: Boolean = false,
    val doubleCloutRemainingSec: Float = 0f,
    val elapsedSec: Float = 0f,
    val scrollOffset: Float = 0f,
    val shakeMagnitude: Float = 0f,
    val flashAlpha: Float = 0f,
    val pipes: List<PipeObstacle> = emptyList(),
    val orbs: List<PowerUpOrb> = emptyList(),
    val particles: List<SparkParticle> = emptyList(),
    val callouts: List<FloatingCallout> = emptyList(),
    val trail: List<TrailPoint> = emptyList(),
)

/**
 * Pure normalized-coordinate 60fps arcade engine (world X: 0..1, world Y: 0..1; floor at 0.87).
 * Using normalized space ensures identical fairness across phones, foldables, and tablets.
 */
class CloutGameEngine {
    companion object {
        const val BIRD_X = 0.26f
        const val BIRD_RADIUS_Y = 0.030f
        const val FLOOR_Y = 0.88f
        const val CEILING_Y = 0.03f
        private const val BASE_GRAVITY = 2.08f
        private const val BASE_FLAP_IMPULSE = -0.66f
        private const val BASE_SPEED = 0.44f
        private const val BASE_GAP = 0.25f
        private const val PIPE_WIDTH = 0.14f
        private const val PIPE_SPAWN_INTERVAL_X = 0.62f
    }

    private var phase: GamePhase = GamePhase.READY
    private var score = 0
    private var pipesCleared = 0
    private var combo = 0
    private var maxCombo = 0
    private var birdY = 0.44f
    private var birdVelY = 0f
    private var birdTiltDeg = 0f
    private var wingPhase = 0f
    private var hasShield = false
    private var doubleCloutRemainingSec = 0f
    private var elapsedSec = 0f
    private var scrollOffset = 0f
    private var shakeMagnitude = 0f
    private var flashAlpha = 0f
    private var nextId = 1L
    private var spawnAccumulator = 0f
    private var orbCooldown = 4

    private val pipes = mutableListOf<PipeObstacle>()
    private val orbs = mutableListOf<PowerUpOrb>()
    private val particles = mutableListOf<SparkParticle>()
    private val callouts = mutableListOf<FloatingCallout>()
    private val trail = mutableListOf<TrailPoint>()

    val currentPhase: GamePhase get() = phase
    val currentScore: Int get() = score
    val currentPipesCleared: Int get() = pipesCleared
    val currentCombo: Int get() = combo
    val currentMaxCombo: Int get() = maxCombo
    val currentBirdX: Float get() = BIRD_X
    val currentBirdY: Float get() = birdY
    val currentBirdTiltDeg: Float get() = birdTiltDeg
    val currentWingPhase: Float get() = wingPhase
    val currentHasShield: Boolean get() = hasShield
    val currentDoubleCloutRemainingSec: Float get() = doubleCloutRemainingSec
    val currentElapsedSec: Float get() = elapsedSec
    val currentScrollOffset: Float get() = scrollOffset
    val currentShakeMagnitude: Float get() = shakeMagnitude
    val currentFlashAlpha: Float get() = flashAlpha

    val activePipes: List<PipeObstacle> get() = pipes
    val activeOrbs: List<PowerUpOrb> get() = orbs
    val activeParticles: List<SparkParticle> get() = particles
    val activeCallouts: List<FloatingCallout> get() = callouts
    val activeTrail: List<TrailPoint> get() = trail

    private var rng = Random(System.currentTimeMillis())
    private var activeModifier: DailyChallengeSpec? = null

    fun configureMode(mode: GameMode, dailySpec: DailyChallengeSpec) {
        activeModifier = if (mode == GameMode.DAILY) dailySpec else null
        reset(mode, dailySpec)
    }

    fun reset(mode: GameMode, dailySpec: DailyChallengeSpec) {
        activeModifier = if (mode == GameMode.DAILY) dailySpec else null
        val seed = if (mode == GameMode.DAILY) {
            dailySpec.dateKey.hashCode().toLong() * 1337L
        } else {
            System.currentTimeMillis()
        }
        rng = Random(seed)
        phase = GamePhase.READY
        score = 0
        pipesCleared = 0
        combo = 0
        maxCombo = 0
        birdY = 0.44f
        birdVelY = 0f
        birdTiltDeg = 0f
        wingPhase = 0f
        hasShield = false
        doubleCloutRemainingSec = 0f
        elapsedSec = 0f
        shakeMagnitude = 0f
        flashAlpha = 0f
        spawnAccumulator = 0f
        orbCooldown = 3
        pipes.clear()
        orbs.clear()
        particles.clear()
        callouts.clear()
        trail.clear()
    }

    fun flap(
        primaryColor: Color,
        secondaryColor: Color,
        onStarted: () -> Unit = {},
        onFlap: () -> Unit = {},
    ): Boolean {
        if (phase == GamePhase.GAME_OVER) return false
        if (phase == GamePhase.READY) {
            phase = GamePhase.PLAYING
            onStarted()
        }
        val mod = activeModifier
        val gravFactor = mod?.gravityMultiplier ?: 1.0f
        birdVelY = BASE_FLAP_IMPULSE * (0.94f + 0.08f * gravFactor)
        wingPhase = 0f
        spawnBurst(BIRD_X - 0.02f, birdY + 0.02f, 7, secondaryColor, primaryColor, 0.25f)
        onFlap()
        return true
    }

    fun step(
        dtSecRaw: Float,
        primaryColor: Color,
        secondaryColor: Color,
        onScore: (newScore: Int, combo: Int) -> Unit,
        onPowerUp: (PowerUpKind) -> Unit,
        onShieldBreak: () -> Unit,
        onGameOver: (score: Int, pipesCleared: Int, maxCombo: Int) -> Unit,
    ): GameSnapshot {
        stepInPlace(
            dtSecRaw = dtSecRaw,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            onScore = onScore,
            onPowerUp = onPowerUp,
            onShieldBreak = onShieldBreak,
            onGameOver = onGameOver,
        )
        return snapshot()
    }

    /** Zero-allocation physics step intended for locked 60fps Choreographer loops. */
    fun stepInPlace(
        dtSecRaw: Float,
        primaryColor: Color,
        secondaryColor: Color,
        onScore: (newScore: Int, combo: Int) -> Unit,
        onPowerUp: (PowerUpKind) -> Unit,
        onShieldBreak: () -> Unit,
        onGameOver: (score: Int, pipesCleared: Int, maxCombo: Int) -> Unit,
    ) {
        val dt = dtSecRaw.coerceIn(0.001f, 0.033f)
        val mod = activeModifier

        wingPhase += dt * if (phase == GamePhase.PLAYING) 14f else 6f
        shakeMagnitude = (shakeMagnitude - dt * 42f).coerceAtLeast(0f)
        flashAlpha = (flashAlpha - dt * 3.0f).coerceAtLeast(0f)

        // Update particles
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 0.9f * dt
            p.life -= dt
            if (p.life <= 0f) pIter.remove()
        }

        val cIter = callouts.iterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            c.y -= 0.14f * dt
            c.life -= dt
            if (c.life <= 0f) cIter.remove()
        }

        val tIter = trail.iterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            t.alpha -= dt * 2.8f
            if (t.alpha <= 0f) tIter.remove()
        }

        when (phase) {
            GamePhase.READY -> {
                elapsedSec += dt
                scrollOffset += dt * 0.18f
                birdY = 0.43f + sin(elapsedSec * 3.4f) * 0.025f
                birdVelY = cos(elapsedSec * 3.4f) * 0.08f
            }

            GamePhase.PLAYING -> {
                elapsedSec += dt
                val difficultyRamp = 1f + (pipesCleared.coerceAtMost(45) * 0.011f)
                val speed = BASE_SPEED * (mod?.speedMultiplier ?: 1f) * difficultyRamp
                val gravity = BASE_GRAVITY * (mod?.gravityMultiplier ?: 1f)

                scrollOffset += dt * speed
                birdVelY = (birdVelY + gravity * dt).coerceAtMost(1.35f)
                birdY += birdVelY * dt

                if (doubleCloutRemainingSec > 0f) {
                    doubleCloutRemainingSec = (doubleCloutRemainingSec - dt).coerceAtLeast(0f)
                }

                // Append neon trail
                if (trail.isEmpty() || abs(trail.last().y - birdY) > 0.008f || elapsedSec % 0.02f < dt) {
                    trail.add(TrailPoint(BIRD_X - 0.02f, birdY, 0.85f))
                }
                for (i in trail.indices) {
                    trail[i].x -= speed * dt
                }
                if (trail.size > 16) trail.removeAt(0)

                // Spawn pipes
                spawnAccumulator += speed * dt
                if (pipes.isEmpty() || spawnAccumulator >= PIPE_SPAWN_INTERVAL_X) {
                    spawnAccumulator = 0f
                    spawnPipe(mod, difficultyRamp)
                }

                // Move pipes & check score / collision
                val pipeIter = pipes.iterator()
                while (pipeIter.hasNext()) {
                    val pipe = pipeIter.next()
                    pipe.x -= speed * dt
                    if (pipe.movingAmp > 0f) {
                        val delta = sin(elapsedSec * 1.9f + pipe.movingPhase) * pipe.movingAmp
                        pipe.gapCenterY = (pipe.baseGapCenterY + delta).coerceIn(0.22f, FLOOR_Y - 0.22f)
                    }

                    // Scoring check
                    if (!pipe.scored && pipe.x + pipe.width < BIRD_X - 0.01f) {
                        pipe.scored = true
                        pipesCleared += 1
                        val centered = abs(birdY - pipe.gapCenterY) <= pipe.gapHeight * 0.26f
                        combo = if (centered) combo + 1 else 1
                        if (combo > maxCombo) maxCombo = combo

                        val basePoints = if (mod?.doubleScore == true) 2 else 1
                        val boostMult = if (doubleCloutRemainingSec > 0f) 2 else 1
                        val comboBonus = if (combo >= 3) 1 else 0
                        val gained = basePoints * boostMult + comboBonus
                        score += gained

                        val label = when {
                            combo >= 3 -> "+$gained • ${combo}x"
                            boostMult > 1 || basePoints > 1 -> "+$gained BOOST"
                            centered -> "CLEAN +$gained"
                            else -> "+$gained"
                        }
                        val callColor = if (centered || combo >= 3) Color(0xFFFFD600) else primaryColor
                        callouts.add(FloatingCallout(BIRD_X + 0.05f, birdY - 0.05f, label, callColor, 0.85f, 0.85f))
                        spawnBurst(BIRD_X + 0.02f, birdY, if (centered) 14 else 8, callColor, secondaryColor, 0.34f)
                        onScore(score, combo)
                    }

                    // Collision check (generous arcade inner hitbox)
                    val hitMarginX = 0.020f
                    val birdLeft = BIRD_X - hitMarginX
                    val birdRight = BIRD_X + hitMarginX
                    val hitRadiusY = BIRD_RADIUS_Y * 0.72f
                    val overlapsX = birdRight > pipe.x && birdLeft < pipe.x + pipe.width
                    if (overlapsX) {
                        val gapTop = pipe.gapCenterY - pipe.gapHeight / 2f
                        val gapBottom = pipe.gapCenterY + pipe.gapHeight / 2f
                        val hitsTop = birdY - hitRadiusY < gapTop
                        val hitsBottom = birdY + hitRadiusY > gapBottom
                        if (hitsTop || hitsBottom) {
                            if (hasShield) {
                                hasShield = false
                                birdY = pipe.gapCenterY
                                birdVelY = -0.25f
                                shakeMagnitude = 14f
                                flashAlpha = 0.4f
                                spawnBurst(BIRD_X, birdY, 20, Color(0xFF00E5FF), Color.White, 0.48f)
                                callouts.add(FloatingCallout(BIRD_X, birdY - 0.06f, "SHIELD SAVED!", Color(0xFF00E5FF), 1.0f, 1.0f))
                                pipe.scored = true
                                pipesCleared += 1
                                score += 1
                                onShieldBreak()
                                onScore(score, combo)
                            } else {
                                triggerGameOver(primaryColor, onGameOver)
                                break
                            }
                        }
                    }

                    if (pipe.x + pipe.width < -0.2f) {
                        pipeIter.remove()
                    }
                }

                // Update power-up orbs
                val orbIter = orbs.iterator()
                while (orbIter.hasNext()) {
                    val orb = orbIter.next()
                    orb.x -= speed * dt
                    val bobY = orb.y + sin(elapsedSec * 4.2f + orb.bobPhase) * 0.015f
                    val dx = orb.x - BIRD_X
                    val dy = bobY - birdY
                    if (!orb.collected && (dx * dx + dy * dy) < 0.0045f) {
                        orb.collected = true
                        if (orb.kind == PowerUpKind.SHIELD) {
                            hasShield = true
                            callouts.add(FloatingCallout(BIRD_X, birdY - 0.07f, "AURA SHIELD", Color(0xFF00E5FF), 1.0f, 1.0f))
                            spawnBurst(orb.x, bobY, 16, Color(0xFF00E5FF), Color.White, 0.4f)
                        } else {
                            doubleCloutRemainingSec = 8.0f
                            callouts.add(FloatingCallout(BIRD_X, birdY - 0.07f, "2x CLOUT 8s", Color(0xFFFFD600), 1.0f, 1.0f))
                            spawnBurst(orb.x, bobY, 16, Color(0xFFFFD600), Color(0xFFFF2E93), 0.4f)
                        }
                        onPowerUp(orb.kind)
                        orbIter.remove()
                    } else if (orb.x < -0.15f) {
                        orbIter.remove()
                    }
                }

                // Floor / ceiling bounds
                if (birdY <= CEILING_Y) {
                    birdY = CEILING_Y
                    birdVelY = 0.05f
                }
                if (birdY + BIRD_RADIUS_Y >= FLOOR_Y) {
                    if (hasShield) {
                        hasShield = false
                        birdY = FLOOR_Y - BIRD_RADIUS_Y - 0.04f
                        birdVelY = BASE_FLAP_IMPULSE * 0.9f
                        shakeMagnitude = 12f
                        callouts.add(FloatingCallout(BIRD_X, birdY - 0.06f, "BOUNCE SAVE!", Color(0xFF00E5FF), 0.9f, 0.9f))
                        onShieldBreak()
                    } else {
                        birdY = FLOOR_Y - BIRD_RADIUS_Y
                        triggerGameOver(primaryColor, onGameOver)
                    }
                }
            }

            GamePhase.GAME_OVER -> {
                if (birdY + BIRD_RADIUS_Y < FLOOR_Y) {
                    birdVelY = (birdVelY + BASE_GRAVITY * dt).coerceAtMost(1.5f)
                    birdY = (birdY + birdVelY * dt).coerceAtMost(FLOOR_Y - BIRD_RADIUS_Y)
                }
            }
        }

        birdTiltDeg = (birdVelY * 52f).coerceIn(-28f, 68f)
    }

    fun snapshot(): GameSnapshot = GameSnapshot(
        phase = phase,
        score = score,
        pipesCleared = pipesCleared,
        combo = combo,
        maxCombo = maxCombo,
        birdX = BIRD_X,
        birdY = birdY,
        birdVelY = birdVelY,
        birdTiltDeg = birdTiltDeg,
        wingPhase = wingPhase,
        hasShield = hasShield,
        doubleCloutRemainingSec = doubleCloutRemainingSec,
        elapsedSec = elapsedSec,
        scrollOffset = scrollOffset,
        shakeMagnitude = shakeMagnitude,
        flashAlpha = flashAlpha,
        pipes = pipes.map { it.copy() },
        orbs = orbs.map { it.copy() },
        particles = particles.map { it.copy() },
        callouts = callouts.map { it.copy() },
        trail = trail.map { it.copy() },
    )

    private fun spawnPipe(mod: DailyChallengeSpec?, difficultyRamp: Float) {
        val gapShrink = ((difficultyRamp - 1f) * 0.09f).coerceAtMost(0.055f)
        val gapHeight = ((BASE_GAP * (mod?.gapMultiplier ?: 1f)) - gapShrink).coerceIn(0.18f, 0.30f)
        val minCenter = 0.20f + gapHeight / 2f
        val maxCenter = FLOOR_Y - 0.14f - gapHeight / 2f
        val centerY = minCenter + rng.nextFloat() * (maxCenter - minCenter)
        val moving = mod?.movingPipes == true || pipesCleared >= 12
        val movingAmp = if (moving) {
            if (mod?.movingPipes == true) 0.085f else 0.045f
        } else 0f

        val pipe = PipeObstacle(
            id = nextId++,
            x = 1.12f,
            baseGapCenterY = centerY,
            gapCenterY = centerY,
            gapHeight = gapHeight,
            width = PIPE_WIDTH,
            movingPhase = rng.nextFloat() * (2f * PI.toFloat()),
            movingAmp = movingAmp,
        )
        pipes.add(pipe)

        orbCooldown -= 1
        if (orbCooldown <= 0) {
            orbCooldown = rng.nextInt(4, 7)
            val kind = if (rng.nextBoolean() && !hasShield) PowerUpKind.SHIELD else PowerUpKind.DOUBLE_CLOUT
            orbs.add(
                PowerUpOrb(
                    id = nextId++,
                    x = pipe.x + pipe.width + PIPE_SPAWN_INTERVAL_X * 0.45f,
                    y = (0.28f + rng.nextFloat() * 0.36f).coerceIn(0.24f, FLOOR_Y - 0.20f),
                    kind = kind,
                    bobPhase = rng.nextFloat() * 6.28f,
                )
            )
        }
    }

    private fun triggerGameOver(
        accent: Color,
        onGameOver: (score: Int, pipesCleared: Int, maxCombo: Int) -> Unit,
    ) {
        if (phase == GamePhase.GAME_OVER) return
        phase = GamePhase.GAME_OVER
        shakeMagnitude = 20f
        flashAlpha = 0.62f
        spawnBurst(BIRD_X, birdY, 26, accent, Color(0xFFFF4560), 0.56f)
        onGameOver(score, pipesCleared, maxCombo)
    }

    private fun spawnBurst(
        x: Float,
        y: Float,
        count: Int,
        c1: Color,
        c2: Color,
        maxSpeed: Float,
    ) {
        repeat(count) { i ->
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val speed = maxSpeed * (0.35f + rng.nextFloat() * 0.85f)
            val life = 0.28f + rng.nextFloat() * 0.36f
            particles.add(
                SparkParticle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 0.12f,
                    life = life,
                    maxLife = life,
                    radius = 0.006f + rng.nextFloat() * 0.008f,
                    color = if (i % 2 == 0) c1 else c2,
                )
            )
        }
        while (particles.size > 90) {
            particles.removeAt(0)
        }
    }
}
