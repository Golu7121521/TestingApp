package com.templerunner.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class GameState {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class ObstacleType {
    LOW_BARRIER,   // Jump over
    HIGH_ARCH,     // Slide under
    PILLAR_BLOCK   // Dodge left/right
}

enum class PowerUpType {
    MAGNET,
    SHIELD
}

data class Obstacle(
    val lane: Int, // -1, 0, +1
    val z: Float,
    val type: ObstacleType,
    var hit: Boolean = false
)

data class Coin(
    var x: Float,
    var y: Float,
    var z: Float,
    var collected: Boolean = false
)

data class PowerUp(
    val lane: Int,
    var y: Float,
    val z: Float,
    val type: PowerUpType,
    var collected: Boolean = false
)

data class TrackSegment(
    var index: Int,
    var zStart: Float,
    var isGap: Boolean = false,
    var hasOverheadArch: Boolean = false,
    var hasTorches: Boolean = true
)

data class HudSnapshot(
    val state: GameState,
    val score: Int,
    val distanceMeters: Int,
    val runCoins: Int,
    val speedMultiplier: Float,
    val magnetTimeLeft: Float,
    val shieldTimeLeft: Float,
    val isNewBest: Boolean
)

class GameEngine(
    private val sound: SoundEngine,
    private val onRunEnded: (finalScore: Int, runCoins: Int) -> Boolean
) {
    companion object {
        const val LANE_WIDTH = 2.25f
        const val SEGMENT_LENGTH = 8.0f
        const val SEGMENT_COUNT = 22
        const val BASE_SPEED = 18.5f
        const val MAX_SPEED = 39.0f
        const val GRAVITY = -44.0f
        const val JUMP_VELOCITY = 16.0f
        const val SLIDE_DURATION = 0.65f
    }

    @Volatile
    var state: GameState = GameState.MENU

    // Player state
    var targetLane: Int = 0
    var playerX: Float = 0f
    var playerY: Float = 0f
    var playerZ: Float = 0f
    var velY: Float = 0f
    var isJumping: Boolean = false
    var isSliding: Boolean = false
    var slideTimer: Float = 0f
    var laneTilt: Float = 0f
    var runAnimTime: Float = 0f
    var invincibilityTimer: Float = 0f

    // Speed & progression
    var speed: Float = BASE_SPEED
    var distance: Float = 0f
    var score: Int = 0
    var runCoins: Int = 0
    var coinStreak: Int = 0
    var coinStreakTimer: Float = 0f
    var isNewBest: Boolean = false

    // Power-ups
    var magnetTimer: Float = 0f
    var shieldTimer: Float = 0f

    // Chasing Shadow Guardian
    var guardianDistance: Float = 4.2f
    var cameraShake: Float = 0f

    // World entities
    val segments = ArrayList<TrackSegment>()
    val obstacles = ArrayList<Obstacle>()
    val coins = ArrayList<Coin>()
    val powerUps = ArrayList<PowerUp>()

    private var nextSegmentIndex: Int = 0
    private var lastGapIndex: Int = -10
    private val rng = Random(System.currentTimeMillis())

    init {
        resetWorldForMenu()
    }

    fun resetWorldForMenu() {
        synchronized(this) {
            state = GameState.MENU
            clearAndBuildInitialTrack()
        }
    }

    fun startNewRun() {
        synchronized(this) {
            clearAndBuildInitialTrack()
            state = GameState.PLAYING
        }
    }

    fun pause() {
        synchronized(this) {
            if (state == GameState.PLAYING) {
                state = GameState.PAUSED
            }
        }
    }

    fun resume() {
        synchronized(this) {
            if (state == GameState.PAUSED) {
                state = GameState.PLAYING
            }
        }
    }

    private fun clearAndBuildInitialTrack() {
        targetLane = 0
        playerX = 0f
        playerY = 0f
        playerZ = 0f
        velY = 0f
        isJumping = false
        isSliding = false
        slideTimer = 0f
        laneTilt = 0f
        runAnimTime = 0f
        invincibilityTimer = 0f

        speed = BASE_SPEED
        distance = 0f
        score = 0
        runCoins = 0
        coinStreak = 0
        coinStreakTimer = 0f
        isNewBest = false

        magnetTimer = 0f
        shieldTimer = 0f
        guardianDistance = 4.5f
        cameraShake = 0f

        segments.clear()
        obstacles.clear()
        coins.clear()
        powerUps.clear()
        nextSegmentIndex = 0
        lastGapIndex = -10

        for (i in 0 until SEGMENT_COUNT) {
            spawnNextSegment(safeZone = i < 5)
        }
    }

    fun onSwipeLeft() {
        synchronized(this) {
            if (state != GameState.PLAYING) return
            if (targetLane > -1) {
                targetLane--
                laneTilt = 16f
            }
        }
    }

    fun onSwipeRight() {
        synchronized(this) {
            if (state != GameState.PLAYING) return
            if (targetLane < 1) {
                targetLane++
                laneTilt = -16f
            }
        }
    }

    fun onSwipeUp() {
        synchronized(this) {
            if (state != GameState.PLAYING) return
            if (!isJumping) {
                isJumping = true
                isSliding = false
                slideTimer = 0f
                velY = JUMP_VELOCITY
                sound.playJump()
            }
        }
    }

    fun onSwipeDown() {
        synchronized(this) {
            if (state != GameState.PLAYING) return
            if (isJumping) {
                // Fast-drop straight into slide
                velY = -30f
                isSliding = true
                slideTimer = SLIDE_DURATION
                sound.playSlide()
            } else {
                isSliding = true
                slideTimer = SLIDE_DURATION
                sound.playSlide()
            }
        }
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(this) {
            if (state == GameState.MENU) {
                // Gentle idle preview animation on menu screen
                runAnimTime += dt * 4.5f
                return
            }
            if (state != GameState.PLAYING) {
                cameraShake = max(0f, cameraShake - dt * 2.5f)
                return
            }

            // Ramp up speed smoothly with distance
            speed = min(MAX_SPEED, BASE_SPEED + distance * 0.0115f)
            val dz = speed * dt
            playerZ -= dz
            distance += dz
            runAnimTime += dt * (speed * 0.55f)
            score = (distance * 2.2f).toInt() + runCoins * 25

            // Smooth lateral lane interpolation
            val desiredX = targetLane * LANE_WIDTH
            val diffX = desiredX - playerX
            playerX += diffX * min(1f, dt * 15f)
            laneTilt *= max(0f, 1f - dt * 9f)

            // Vertical jump & gravity
            if (isJumping || playerY > 0f) {
                playerY += velY * dt
                velY += GRAVITY * dt
                if (playerY <= 0f) {
                    playerY = 0f
                    velY = 0f
                    isJumping = false
                }
            }

            // Slide timer
            if (isSliding) {
                slideTimer -= dt
                if (slideTimer <= 0f) {
                    isSliding = false
                    slideTimer = 0f
                }
            }

            // Timers
            if (invincibilityTimer > 0f) invincibilityTimer = max(0f, invincibilityTimer - dt)
            if (magnetTimer > 0f) magnetTimer = max(0f, magnetTimer - dt)
            if (shieldTimer > 0f) shieldTimer = max(0f, shieldTimer - dt)
            if (cameraShake > 0f) cameraShake = max(0f, cameraShake - dt * 2.4f)
            if (coinStreakTimer > 0f) {
                coinStreakTimer -= dt
                if (coinStreakTimer <= 0f) coinStreak = 0
            }

            // Shadow Guardian gradually drops back during clean running
            guardianDistance = min(13.5f, guardianDistance + dt * 0.65f)

            // Recycle segments behind camera and spawn ahead
            while (segments.isNotEmpty() && segments[0].zStart > playerZ + SEGMENT_LENGTH * 2.2f) {
                segments.removeAt(0)
                spawnNextSegment(safeZone = false)
            }

            // Prune old entities behind player
            val cullZ = playerZ + 12f
            obstacles.removeAll { it.z > cullZ }
            coins.removeAll { it.collected || it.z > cullZ }
            powerUps.removeAll { it.collected || it.z > cullZ }

            // Check gap collision (falling into broken bridge chasm)
            checkGapCollision()
            if (state != GameState.PLAYING) return

            // Check obstacle collisions
            checkObstacleCollisions()
            if (state != GameState.PLAYING) return

            // Collect coins (with magnet pull)
            updateAndCollectCoins(dt)

            // Collect power-ups
            collectPowerUps()
        }
    }

    private fun checkGapCollision() {
        if (playerY > 0.25f) return
        for (seg in segments) {
            if (!seg.isGap) continue
            // Gap spans [seg.zStart - SEGMENT_LENGTH + 1.4f, seg.zStart - 1.4f]
            val gapFront = seg.zStart - 1.3f
            val gapBack = seg.zStart - SEGMENT_LENGTH + 1.3f
            if (playerZ < gapFront && playerZ > gapBack) {
                if (shieldTimer > 0f) {
                    // Shield launches player safely across the gap!
                    shieldTimer = 0f
                    invincibilityTimer = 1.2f
                    isJumping = true
                    velY = JUMP_VELOCITY * 1.05f
                    cameraShake = 0.55f
                    guardianDistance = 4.2f
                    sound.playShieldBreak()
                } else if (invincibilityTimer <= 0f) {
                    triggerGameOver()
                }
                return
            }
        }
    }

    private fun checkObstacleCollisions() {
        val playerHalfW = 0.42f
        val playerHeight = if (isSliding) 0.85f else 1.85f

        for (obs in obstacles) {
            if (obs.hit) continue
            val dz = abs(obs.z - playerZ)
            if (dz > 0.85f) continue

            val obsX = obs.lane * LANE_WIDTH
            if (abs(obsX - playerX) > (0.72f + playerHalfW)) continue

            val collided = when (obs.type) {
                ObstacleType.LOW_BARRIER -> playerY < 1.05f
                ObstacleType.HIGH_ARCH -> (playerY + playerHeight) > 1.25f
                ObstacleType.PILLAR_BLOCK -> playerY < 3.1f
            }

            if (collided) {
                obs.hit = true
                if (shieldTimer > 0f) {
                    shieldTimer = 0f
                    invincibilityTimer = 1.3f
                    cameraShake = 0.65f
                    guardianDistance = 3.8f
                    sound.playShieldBreak()
                } else if (invincibilityTimer <= 0f) {
                    triggerGameOver()
                    return
                }
            }
        }
    }

    private fun updateAndCollectCoins(dt: Float) {
        val magnetActive = magnetTimer > 0f
        for (coin in coins) {
            if (coin.collected) continue
            val dx = playerX - coin.x
            val dy = (playerY + 1.0f) - coin.y
            val dz = playerZ - coin.z
            val distSq = dx * dx + dy * dy + dz * dz

            if (magnetActive && distSq < 150f && coin.z < playerZ + 2f) {
                val pull = min(1f, dt * 11f)
                coin.x += dx * pull
                coin.y += dy * pull
                coin.z += dz * pull
            }

            if (distSq < 1.45f) {
                coin.collected = true
                runCoins++
                coinStreak++
                coinStreakTimer = 1.1f
                sound.playCoin(coinStreak)
            }
        }
    }

    private fun collectPowerUps() {
        for (pu in powerUps) {
            if (pu.collected) continue
            val dx = abs(pu.lane * LANE_WIDTH - playerX)
            val dy = abs((playerY + 1.0f) - pu.y)
            val dz = abs(pu.z - playerZ)
            if (dx < 1.1f && dy < 1.3f && dz < 1.2f) {
                pu.collected = true
                when (pu.type) {
                    PowerUpType.MAGNET -> magnetTimer = 10.0f
                    PowerUpType.SHIELD -> shieldTimer = 12.0f
                }
                sound.playPowerUp()
            }
        }
    }

    private fun triggerGameOver() {
        state = GameState.GAME_OVER
        cameraShake = 0.9f
        guardianDistance = 1.8f
        sound.playCrash()
        isNewBest = onRunEnded(score, runCoins)
    }

    private fun spawnNextSegment(safeZone: Boolean) {
        val idx = nextSegmentIndex++
        val zStart = -idx * SEGMENT_LENGTH
        val segMidZ = zStart - SEGMENT_LENGTH * 0.5f

        val allowGap = !safeZone && (idx - lastGapIndex >= 5) && rng.nextFloat() < 0.14f
        val seg = TrackSegment(
            index = idx,
            zStart = zStart,
            isGap = allowGap,
            hasOverheadArch = (idx % 5 == 0),
            hasTorches = (idx % 2 == 0)
        )
        segments.add(seg)

        if (allowGap) {
            lastGapIndex = idx
            // Place a guiding coin arc right over the broken bridge gap!
            val lane = rng.nextInt(-1, 2)
            for (k in 0..3) {
                val frac = k / 3f
                val cz = zStart - 1.5f - frac * (SEGMENT_LENGTH - 3.0f)
                val cy = 1.4f + kotlin.math.sin(frac * Math.PI).toFloat() * 1.9f
                coins.add(Coin(lane * LANE_WIDTH, cy, cz))
            }
            return
        }

        if (safeZone) {
            if (idx in 2..4) {
                for (k in 0..2) {
                    coins.add(Coin(0f, 1.0f, zStart - 1.5f - k * 2.2f))
                }
            }
            return
        }

        // Spawn obstacles on non-gap segments
        val pattern = rng.nextInt(100)
        val openLane = rng.nextInt(-1, 2)

        when {
            pattern < 28 -> {
                // Single low barrier to jump over, with coin arc
                val lane = rng.nextInt(-1, 2)
                obstacles.add(Obstacle(lane, segMidZ, ObstacleType.LOW_BARRIER))
                for (k in -1..1) {
                    val cy = if (k == 0) 2.5f else 1.5f
                    coins.add(Coin(lane * LANE_WIDTH, cy, segMidZ + k * 1.8f))
                }
            }
            pattern < 52 -> {
                // Overhead beam to slide under, with low coin line
                val lane = rng.nextInt(-1, 2)
                obstacles.add(Obstacle(lane, segMidZ, ObstacleType.HIGH_ARCH))
                for (k in -1..1) {
                    coins.add(Coin(lane * LANE_WIDTH, 0.7f, segMidZ + k * 1.8f))
                }
            }
            pattern < 78 -> {
                // 1 or 2 tall temple pillars leaving at least 1 guaranteed open lane
                for (lane in -1..1) {
                    if (lane != openLane && rng.nextFloat() < 0.78f) {
                        obstacles.add(Obstacle(lane, segMidZ, ObstacleType.PILLAR_BLOCK))
                    }
                }
                // Coins down the open lane
                for (k in 0..2) {
                    coins.add(Coin(openLane * LANE_WIDTH, 1.0f, zStart - 1.5f - k * 2.2f))
                }
            }
            else -> {
                // Combo: pillar in one lane + low barrier or high arch in another
                val blockedLane = rng.nextInt(-1, 2)
                obstacles.add(Obstacle(blockedLane, segMidZ, ObstacleType.PILLAR_BLOCK))
                val otherLane = if (blockedLane == 0) (if (rng.nextBoolean()) -1 else 1) else 0
                val otherType = if (rng.nextBoolean()) ObstacleType.LOW_BARRIER else ObstacleType.HIGH_ARCH
                obstacles.add(Obstacle(otherLane, segMidZ, otherType))
            }
        }

        // Occasional power-up spawn in a clear lane
        if (idx % 14 == 7) {
            val puType = if (rng.nextBoolean()) PowerUpType.MAGNET else PowerUpType.SHIELD
            powerUps.add(PowerUp(openLane, 1.3f, segMidZ - 2.4f, puType))
        }
    }

    fun getHudSnapshot(): HudSnapshot {
        synchronized(this) {
            return HudSnapshot(
                state = state,
                score = score,
                distanceMeters = (distance * 0.5f).toInt(),
                runCoins = runCoins,
                speedMultiplier = speed / BASE_SPEED,
                magnetTimeLeft = magnetTimer,
                shieldTimeLeft = shieldTimer,
                isNewBest = isNewBest
            )
        }
    }
}
