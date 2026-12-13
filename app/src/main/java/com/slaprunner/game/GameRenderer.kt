package com.slaprunner.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class GameState {
    MENU,
    PLAYING,
    PAUSED,
    BEATDOWN,
    GAME_OVER
}

interface GameEventListener {
    fun onHudUpdate(score: Int, slaps: Int, chasers: Int, combo: Int)
    fun onSlapPopup(text: String)
    fun onGameOver(score: Int, slaps: Int, chasers: Int)
    fun onBeatdownStarted()
    fun onVibrate(ms: Long)
}

class GameRenderer(
    private val sound: SoundEngine,
    private val listener: GameEventListener
) : GLSurfaceView.Renderer {

    @Volatile
    var state: GameState = GameState.MENU
        private set

    // OpenGL handles
    private var program = 0
    private var posHandle = 0
    private var normHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var colorHandle = 0
    private var lightDirHandle = 0

    private lateinit var cubeVertexBuffer: FloatBuffer
    private lateinit var cubeNormalBuffer: FloatBuffer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Timing
    private var lastTimeNs = System.nanoTime()
    private var animTime = 0f

    // Player state
    private val lanes = floatArrayOf(-2.4f, 0f, 2.4f)
    private var currentLane = 1
    private var playerX = 0f
    private var playerY = 0f
    private var playerVelY = 0f
    private var isJumping = false
    private var runSpeed = 14f
    private var slapAnimTimer = 0f
    private var slapSide = 1f // 1 = right arm, -1 = left arm
    private var cameraShake = 0f

    // Stats
    private var distanceScore = 0f
    private var bonusScore = 0
    private var slapsCount = 0
    private var combo = 1
    private var comboTimer = 0f
    private var hudSyncTimer = 0f

    // Beatdown sequence
    private var beatdownTimer = 0f
    private var punchSoundTimer = 0f

    // World entities
    data class Npc(
        var x: Float,
        var z: Float,
        var lane: Int,
        var isTalking: Boolean,
        var faceAngle: Float,
        var shirtR: Float,
        var shirtG: Float,
        var shirtB: Float,
        var slapped: Boolean = false,
        var spinTimer: Float = 0f,
        var walkPhase: Float = Random.nextFloat() * 6.28f
    )

    data class Chaser(
        var x: Float,
        var z: Float,
        var offsetX: Float,
        var offsetZ: Float,
        var shirtR: Float,
        var shirtG: Float,
        var shirtB: Float,
        var phase: Float,
        var beatAngle: Float = 0f
    )

    data class Obstacle(
        var lane: Int,
        var x: Float,
        var z: Float,
        var type: Int // 0 = barrier (jumpable), 1 = crate (tall), 2 = cone (jumpable)
    )

    data class Coin(
        var x: Float,
        var z: Float,
        var collected: Boolean = false
    )

    data class Particle(
        var x: Float,
        var y: Float,
        var z: Float,
        var vx: Float,
        var vy: Float,
        var vz: Float,
        var r: Float,
        var g: Float,
        var b: Float,
        var life: Float,
        var size: Float
    )

    private val npcs = mutableListOf<Npc>()
    private val chasers = mutableListOf<Chaser>()
    private val obstacles = mutableListOf<Obstacle>()
    private val coins = mutableListOf<Coin>()
    private val particles = mutableListOf<Particle>()

    private var roadOffset = 0f
    private var spawnNpcTimer = 0f
    private var spawnObstacleTimer = 0f
    private var spawnCoinTimer = 0f

    // Input queue (thread-safe)
    @Volatile private var pendingLaneDelta = 0
    @Volatile private var pendingJump = false

    fun moveLeft() {
        if (state == GameState.PLAYING) pendingLaneDelta -= 1
    }

    fun moveRight() {
        if (state == GameState.PLAYING) pendingLaneDelta += 1
    }

    fun jump() {
        if (state == GameState.PLAYING) pendingJump = true
    }

    fun startNewGame() {
        synchronized(this) {
            currentLane = 1
            playerX = 0f
            playerY = 0f
            playerVelY = 0f
            isJumping = false
            runSpeed = 14f
            slapAnimTimer = 0f
            cameraShake = 0f
            distanceScore = 0f
            bonusScore = 0
            slapsCount = 0
            combo = 1
            comboTimer = 0f
            beatdownTimer = 0f
            punchSoundTimer = 0f
            pendingLaneDelta = 0
            pendingJump = false

            npcs.clear()
            chasers.clear()
            obstacles.clear()
            coins.clear()
            particles.clear()

            // Pre-populate road ahead
            for (i in 1..6) {
                spawnNpcGroup(-18f - i * 11f)
            }
            for (i in 1..4) {
                spawnObstacleAt(-28f - i * 16f)
            }

            state = GameState.PLAYING
            listener.onHudUpdate(0, 0, 0, 1)
        }
    }

    fun pauseGame() {
        if (state == GameState.PLAYING) state = GameState.PAUSED
    }

    fun resumeGame() {
        if (state == GameState.PAUSED) {
            lastTimeNs = System.nanoTime()
            state = GameState.PLAYING
        }
    }

    fun returnToMenu() {
        synchronized(this) {
            state = GameState.MENU
            npcs.clear()
            chasers.clear()
            obstacles.clear()
            coins.clear()
            particles.clear()
            playerX = 0f
            playerY = 0f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.53f, 0.78f, 0.96f, 1.0f) // Bright sky blue
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        initCubeGeometry()
        initShaderProgram()
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 55f, ratio, 0.5f, 140f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        var dt = (now - lastTimeNs) / 1_000_000_000f
        lastTimeNs = now
        if (dt > 0.05f) dt = 0.05f

        synchronized(this) {
            update(dt)
            render()
        }
    }

    private fun update(dt: Float) {
        animTime += dt

        if (state == GameState.MENU) {
            roadOffset = (roadOffset + 8f * dt) % 10f
            return
        }

        if (state == GameState.PAUSED) return

        // Update particles always
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIter.remove()
            } else {
                p.vy -= 18f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                if (p.y < 0.05f) {
                    p.y = 0.05f
                    p.vy *= -0.4f
                }
            }
        }

        if (cameraShake > 0f) {
            cameraShake = max(0f, cameraShake - dt * 2.5f)
        }

        if (state == GameState.BEATDOWN) {
            beatdownTimer += dt
            punchSoundTimer -= dt
            if (punchSoundTimer <= 0f && beatdownTimer > 0.45f) {
                punchSoundTimer = 0.24f
                sound.playPunch()
                cameraShake = 0.22f
                listener.onVibrate(35)
                spawnParticles(playerX, 0.5f, 0f, 1f, 0.85f, 0.2f, 6)
            }

            // Chasers swarm around the fallen player and jump/slam on them
            val total = max(1, chasers.size)
            for (i in chasers.indices) {
                val c = chasers[i]
                val angle = c.beatAngle + beatdownTimer * 0.8f
                val radius = 1.15f + (i % 3) * 0.45f
                val targetX = playerX + cos(angle) * radius
                val targetZ = 0f + sin(angle) * radius
                c.x += (targetX - c.x) * min(1f, dt * 6f)
                c.z += (targetZ - c.z) * min(1f, dt * 6f)
                c.phase += dt * 16f
            }

            if (beatdownTimer >= 2.7f) {
                state = GameState.GAME_OVER
                val finalScore = distanceScore.toInt() + bonusScore
                listener.onGameOver(finalScore, slapsCount, chasers.size)
            }
            return
        }

        if (state == GameState.GAME_OVER) return

        // PLAYING state
        // Process inputs
        if (pendingLaneDelta != 0) {
            currentLane = (currentLane + pendingLaneDelta).coerceIn(0, 2)
            pendingLaneDelta = 0
        }
        if (pendingJump) {
            pendingJump = false
            if (!isJumping) {
                isJumping = true
                playerVelY = 12.2f
                sound.playJump()
            }
        }

        // Smooth lane movement
        val targetX = lanes[currentLane]
        playerX += (targetX - playerX) * min(1f, dt * 14f)

        // Jump physics
        if (isJumping) {
            playerY += playerVelY * dt
            playerVelY -= 32f * dt
            if (playerY <= 0f) {
                playerY = 0f
                playerVelY = 0f
                isJumping = false
            }
        }

        if (slapAnimTimer > 0f) {
            slapAnimTimer = max(0f, slapAnimTimer - dt)
        }

        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) combo = 1
        }

        // Speed gradually increases
        runSpeed = min(28f, runSpeed + dt * 0.25f)
        roadOffset = (roadOffset + runSpeed * dt) % 10f
        distanceScore += runSpeed * dt * 1.2f

        // Spawning
        spawnNpcTimer -= dt
        if (spawnNpcTimer <= 0f) {
            spawnNpcTimer = Random.nextFloat() * 0.7f + 0.55f
            spawnNpcGroup(-85f)
        }

        spawnObstacleTimer -= dt
        if (spawnObstacleTimer <= 0f) {
            spawnObstacleTimer = max(0.75f, 1.85f - (runSpeed - 14f) * 0.05f)
            spawnObstacleAt(-90f)
        }

        spawnCoinTimer -= dt
        if (spawnCoinTimer <= 0f) {
            spawnCoinTimer = Random.nextFloat() * 1.2f + 0.9f
            val cLane = Random.nextInt(3)
            for (k in 0..2) {
                coins.add(Coin(lanes[cLane], -85f - k * 2.5f))
            }
        }

        // Update NPCs & Slap detection
        val npcIter = npcs.iterator()
        while (npcIter.hasNext()) {
            val n = npcIter.next()
            n.z += runSpeed * dt
            n.walkPhase += dt * (if (n.isTalking) 3f else 7f)
            if (n.spinTimer > 0f) {
                n.spinTimer = max(0f, n.spinTimer - dt)
            }

            // Check slap range
            if (!n.slapped && abs(n.z - 0f) < 1.65f && abs(n.x - playerX) < 1.6f && playerY < 1.8f) {
                n.slapped = true
                n.spinTimer = 0.45f
                slapAnimTimer = 0.28f
                slapSide = if (n.x >= playerX) 1f else -1f
                slapsCount++
                combo = min(10, combo + 1)
                comboTimer = 3.2f
                bonusScore += 50 * combo
                cameraShake = 0.16f

                sound.playSlap()
                listener.onVibrate(25)
                val popText = when {
                    combo >= 5 -> "MEGA SLAP x$combo!"
                    combo >= 3 -> "SUPER SLAP x$combo!"
                    else -> "SLAP! +${50 * combo}"
                }
                listener.onSlapPopup(popText)
                spawnParticles(n.x, 1.4f, n.z, 1f, 0.85f, 0.15f, 10)

                // Add to angry chasing crowd (cap at 24 for smooth FPS)
                if (chasers.size < 24) {
                    val idx = chasers.size
                    val row = idx / 4
                    val col = (idx % 4) - 1.5f
                    chasers.add(
                        Chaser(
                            x = n.x,
                            z = 2.5f + row * 1.1f,
                            offsetX = col * 0.95f + (Random.nextFloat() - 0.5f) * 0.3f,
                            offsetZ = 3.2f + row * 1.15f + Random.nextFloat() * 0.4f,
                            shirtR = n.shirtR,
                            shirtG = n.shirtG,
                            shirtB = n.shirtB,
                            phase = Random.nextFloat() * 6.28f,
                            beatAngle = (idx * 2.399f) // golden angle spread
                        )
                    )
                }
            }

            if (n.z > 12f) {
                npcIter.remove()
            }
        }

        // Update chasing crowd
        for (c in chasers) {
            val targetCx = (playerX + c.offsetX).coerceIn(-3.5f, 3.5f)
            c.x += (targetCx - c.x) * min(1f, dt * 4.5f)
            c.z += (c.offsetZ - c.z) * min(1f, dt * 3.5f)
            c.phase += dt * 14f
        }

        // Update coins
        val coinIter = coins.iterator()
        while (coinIter.hasNext()) {
            val coin = coinIter.next()
            coin.z += runSpeed * dt
            if (!coin.collected && abs(coin.z) < 1.1f && abs(coin.x - playerX) < 1.1f && playerY < 1.8f) {
                coin.collected = true
                bonusScore += 25
                sound.playCoin()
                spawnParticles(coin.x, 1.0f, 0f, 1f, 0.9f, 0.1f, 6)
            }
            if (coin.z > 10f || coin.collected) {
                coinIter.remove()
            }
        }

        // Update obstacles & collision
        val obsIter = obstacles.iterator()
        while (obsIter.hasNext()) {
            val o = obsIter.next()
            o.z += runSpeed * dt

            val hitZ = abs(o.z) < 0.95f
            val hitX = abs(o.x - playerX) < 1.05f
            val jumpClear = (o.type == 0 || o.type == 2) && playerY > 1.15f

            if (hitZ && hitX && !jumpClear) {
                triggerBeatdown()
                return
            }

            if (o.z > 12f) {
                obsIter.remove()
            }
        }

        // Sync HUD every ~100ms
        hudSyncTimer += dt
        if (hudSyncTimer >= 0.1f) {
            hudSyncTimer = 0f
            listener.onHudUpdate(distanceScore.toInt() + bonusScore, slapsCount, chasers.size, combo)
        }
    }

    private fun triggerBeatdown() {
        state = GameState.BEATDOWN
        beatdownTimer = 0f
        punchSoundTimer = 0.45f
        cameraShake = 0.45f
        sound.playCrash()
        listener.onVibrate(120)
        listener.onBeatdownStarted()
        spawnParticles(playerX, 0.8f, 0f, 0.95f, 0.2f, 0.2f, 16)

        // Ensure at least 4 angry people jump in even if player crashed early
        while (chasers.size < 4) {
            val idx = chasers.size
            chasers.add(
                Chaser(
                    x = playerX + (idx - 1.5f) * 1.4f,
                    z = 5.5f + idx * 0.6f,
                    offsetX = 0f,
                    offsetZ = 3f,
                    shirtR = 0.25f + Random.nextFloat() * 0.6f,
                    shirtG = 0.25f + Random.nextFloat() * 0.6f,
                    shirtB = 0.25f + Random.nextFloat() * 0.6f,
                    phase = Random.nextFloat() * 6.28f,
                    beatAngle = idx * 1.57f
                )
            )
        }
    }

    private fun spawnNpcGroup(zPos: Float) {
        val lane = Random.nextInt(3)
        val talkingPair = Random.nextFloat() < 0.55f
        val r1 = 0.2f + Random.nextFloat() * 0.7f
        val g1 = 0.2f + Random.nextFloat() * 0.7f
        val b1 = 0.2f + Random.nextFloat() * 0.7f

        if (talkingPair) {
            val baseX = lanes[lane]
            npcs.add(Npc(baseX - 0.35f, zPos, lane, true, 90f, r1, g1, b1))
            npcs.add(Npc(baseX + 0.35f, zPos, lane, true, -90f, b1, r1, g1))
        } else {
            npcs.add(Npc(lanes[lane], zPos, lane, false, 0f, r1, g1, b1))
        }
    }

    private fun spawnObstacleAt(zPos: Float) {
        val lane = Random.nextInt(3)
        val type = Random.nextInt(3)
        obstacles.add(Obstacle(lane, lanes[lane], zPos, type))
    }

    private fun spawnParticles(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int) {
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    z = z,
                    vx = (Random.nextFloat() - 0.5f) * 7f,
                    vy = Random.nextFloat() * 6f + 2f,
                    vz = (Random.nextFloat() - 0.5f) * 7f,
                    r = r,
                    g = g,
                    b = b,
                    life = 0.45f + Random.nextFloat() * 0.3f,
                    size = 0.14f + Random.nextFloat() * 0.12f
                )
            )
        }
    }

    private fun render() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        // Camera setup
        val shakeX = if (cameraShake > 0f) (Random.nextFloat() - 0.5f) * cameraShake else 0f
        val shakeY = if (cameraShake > 0f) (Random.nextFloat() - 0.5f) * cameraShake else 0f

        when (state) {
            GameState.MENU -> {
                Matrix.setLookAtM(viewMatrix, 0, 2.8f, 3.6f, 6.2f, 0f, 1.2f, -4f, 0f, 1f, 0f)
            }
            GameState.BEATDOWN, GameState.GAME_OVER -> {
                val orbit = beatdownTimer * 0.7f
                val camX = playerX + sin(orbit) * 5.8f + shakeX
                val camZ = cos(orbit) * 5.8f
                Matrix.setLookAtM(viewMatrix, 0, camX, 4.2f + shakeY, camZ, playerX, 0.7f, 0f, 0f, 1f, 0f)
            }
            else -> {
                val camX = playerX * 0.55f + shakeX
                Matrix.setLookAtM(viewMatrix, 0, camX, 4.8f + shakeY, 8.2f, playerX * 0.45f, 1.3f, -10f, 0f, 1f, 0f)
            }
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Directional light
        GLES20.glUniform3f(lightDirHandle, 0.45f, 0.85f, 0.35f)

        // Bind cube buffers once
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 0, cubeVertexBuffer)
        GLES20.glEnableVertexAttribArray(normHandle)
        GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, 0, cubeNormalBuffer)

        drawEnvironment()
        drawCoins()
        drawObstacles()
        drawNpcs()
        drawChasers()
        drawPlayer()
        drawParticles()

        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(normHandle)
    }

    private fun drawEnvironment() {
        // Main road
        drawBox(0f, -0.1f, -45f, 8.4f, 0.2f, 130f, 0.22f, 0.24f, 0.28f)
        // Sidewalks
        drawBox(-5.4f, 0.05f, -45f, 2.4f, 0.3f, 130f, 0.58f, 0.60f, 0.63f)
        drawBox(5.4f, 0.05f, -45f, 2.4f, 0.3f, 130f, 0.58f, 0.60f, 0.63f)
        // Grass beyond sidewalks
        drawBox(-18f, -0.15f, -45f, 24f, 0.1f, 130f, 0.28f, 0.62f, 0.29f)
        drawBox(18f, -0.15f, -45f, 24f, 0.1f, 130f, 0.28f, 0.62f, 0.29f)

        // Dashed lane dividers & simple low-poly buildings
        for (i in -1..11) {
            val z = -i * 10f + roadOffset
            drawBox(-1.2f, 0.02f, z, 0.16f, 0.02f, 3.8f, 0.95f, 0.95f, 0.95f)
            drawBox(1.2f, 0.02f, z, 0.16f, 0.02f, 3.8f, 0.95f, 0.95f, 0.95f)

            // Low-poly roadside buildings (alternating heights & muted colors)
            val hLeft = 5f + ((i + 3) % 4) * 2.5f
            val hRight = 6f + ((i + 1) % 3) * 3.0f
            drawBox(-9.5f, hLeft / 2f, z, 4.2f, hLeft, 6.5f, 0.72f, 0.75f, 0.80f)
            drawBox(9.5f, hRight / 2f, z, 4.2f, hRight, 6.5f, 0.78f, 0.74f, 0.70f)
        }
    }

    private fun drawPlayer() {
        val isDown = (state == GameState.BEATDOWN || state == GameState.GAME_OVER)
        if (isDown) {
            // Fallen red body structure on the road
            drawBox(playerX, 0.22f, 0f, 0.75f, 0.35f, 1.15f, 0.92f, 0.14f, 0.14f) // torso
            drawBox(playerX, 0.28f, -0.78f, 0.45f, 0.45f, 0.45f, 0.98f, 0.22f, 0.22f) // head
            drawBox(playerX - 0.55f, 0.2f, -0.1f, 0.5f, 0.22f, 0.22f, 0.85f, 0.12f, 0.12f) // left arm
            drawBox(playerX + 0.55f, 0.2f, 0.1f, 0.5f, 0.22f, 0.22f, 0.85f, 0.12f, 0.12f) // right arm
            drawBox(playerX - 0.22f, 0.2f, 0.85f, 0.24f, 0.24f, 0.75f, 0.72f, 0.08f, 0.08f) // legs
            drawBox(playerX + 0.22f, 0.2f, 0.85f, 0.24f, 0.24f, 0.75f, 0.72f, 0.08f, 0.08f)
            return
        }

        val runCycle = animTime * 15f
        val legSwing = if (isJumping) 0.3f else sin(runCycle) * 0.45f
        val armSwing = sin(runCycle) * 0.45f
        val bob = if (isJumping) 0f else abs(cos(runCycle)) * 0.12f
        val baseY = playerY + bob

        // Red body structure character
        // Head
        drawBox(playerX, baseY + 1.85f, 0f, 0.48f, 0.48f, 0.48f, 0.98f, 0.18f, 0.18f)
        // Torso
        drawBox(playerX, baseY + 1.15f, 0f, 0.68f, 0.85f, 0.42f, 0.88f, 0.10f, 0.10f)

        // Arms (with wide slap swing when slapping!)
        val slapBoost = if (slapAnimTimer > 0f) sin((slapAnimTimer / 0.28f) * PI).toFloat() else 0f
        val rightArmX = playerX + 0.48f + (if (slapSide > 0f) slapBoost * 0.75f else 0f)
        val rightArmZ = -armSwing * 0.4f - (if (slapSide > 0f) slapBoost * 0.5f else 0f)
        val leftArmX = playerX - 0.48f - (if (slapSide < 0f) slapBoost * 0.75f else 0f)
        val leftArmZ = armSwing * 0.4f - (if (slapSide < 0f) slapBoost * 0.5f else 0f)

        drawBox(rightArmX, baseY + 1.18f, rightArmZ, 0.22f, 0.68f, 0.22f, 0.95f, 0.22f, 0.22f)
        drawBox(leftArmX, baseY + 1.18f, leftArmZ, 0.22f, 0.68f, 0.22f, 0.95f, 0.22f, 0.22f)

        // Legs
        drawBox(playerX - 0.19f, baseY + 0.40f, legSwing * 0.45f, 0.25f, 0.72f, 0.25f, 0.70f, 0.08f, 0.08f)
        drawBox(playerX + 0.19f, baseY + 0.40f, -legSwing * 0.45f, 0.25f, 0.72f, 0.25f, 0.70f, 0.08f, 0.08f)
    }

    private fun drawNpcs() {
        for (n in npcs) {
            if (n.slapped && n.spinTimer <= 0f) continue
            val bob = abs(sin(n.walkPhase)) * 0.08f
            val spinOffset = if (n.spinTimer > 0f) sin(n.spinTimer * 35f) * 0.35f else 0f
            val r = if (n.slapped) 1.0f else n.shirtR
            val g = if (n.slapped) 0.35f else n.shirtG
            val b = if (n.slapped) 0.15f else n.shirtB

            // Head
            drawBox(n.x + spinOffset, 1.72f + bob, n.z, 0.42f, 0.42f, 0.42f, 0.94f, 0.78f, 0.64f)
            // Shirt/Torso
            drawBox(n.x, 1.08f + bob, n.z, 0.58f, 0.78f, 0.36f, r, g, b)
            // Arms (raised slightly if talking)
            val talkLift = if (n.isTalking) sin(n.walkPhase * 2f) * 0.18f else 0f
            drawBox(n.x - 0.38f, 1.08f + bob + talkLift, n.z, 0.18f, 0.6f, 0.18f, r * 0.9f, g * 0.9f, b * 0.9f)
            drawBox(n.x + 0.38f, 1.08f + bob - talkLift, n.z, 0.18f, 0.6f, 0.18f, r * 0.9f, g * 0.9f, b * 0.9f)
            // Pants/Legs
            drawBox(n.x - 0.15f, 0.36f, n.z, 0.21f, 0.68f, 0.21f, 0.22f, 0.26f, 0.36f)
            drawBox(n.x + 0.15f, 0.36f, n.z, 0.21f, 0.68f, 0.21f, 0.22f, 0.26f, 0.36f)
        }
    }

    private fun drawChasers() {
        val beating = (state == GameState.BEATDOWN || state == GameState.GAME_OVER)
        for (c in chasers) {
            val jump = if (beating) abs(sin(c.phase)) * 0.65f else abs(sin(c.phase)) * 0.14f
            val armRaise = if (beating) 0.35f + sin(c.phase * 1.5f) * 0.35f else 0.32f

            // Angry red-tinted head
            drawBox(c.x, 1.72f + jump, c.z, 0.42f, 0.42f, 0.42f, 0.96f, 0.42f, 0.36f)
            // Torso
            drawBox(c.x, 1.08f + jump, c.z, 0.58f, 0.78f, 0.36f, c.shirtR, c.shirtG, c.shirtB)
            // Raised angry arms
            drawBox(c.x - 0.40f, 1.25f + jump + armRaise, c.z - 0.15f, 0.18f, 0.62f, 0.18f, c.shirtR, c.shirtG, c.shirtB)
            drawBox(c.x + 0.40f, 1.25f + jump - (if (beating) armRaise * 0.5f else -armRaise), c.z - 0.15f, 0.18f, 0.62f, 0.18f, c.shirtR, c.shirtG, c.shirtB)
            // Legs
            val legMove = sin(c.phase) * 0.35f
            drawBox(c.x - 0.15f, 0.36f + jump * 0.3f, c.z + legMove, 0.21f, 0.68f, 0.21f, 0.18f, 0.20f, 0.28f)
            drawBox(c.x + 0.15f, 0.36f + jump * 0.3f, c.z - legMove, 0.21f, 0.68f, 0.21f, 0.18f, 0.20f, 0.28f)
        }
    }

    private fun drawObstacles() {
        for (o in obstacles) {
            when (o.type) {
                0 -> { // Road barrier (jumpable)
                    drawBox(o.x, 0.55f, o.z, 1.9f, 0.45f, 0.32f, 0.95f, 0.25f, 0.18f)
                    drawBox(o.x - 0.75f, 0.22f, o.z, 0.22f, 0.45f, 0.35f, 0.85f, 0.85f, 0.85f)
                    drawBox(o.x + 0.75f, 0.22f, o.z, 0.22f, 0.45f, 0.35f, 0.85f, 0.85f, 0.85f)
                }
                1 -> { // Tall wooden crate (must dodge)
                    drawBox(o.x, 0.95f, o.z, 1.65f, 1.9f, 1.5f, 0.66f, 0.44f, 0.22f)
                }
                else -> { // Traffic cone cluster (jumpable)
                    drawBox(o.x, 0.42f, o.z, 0.85f, 0.85f, 0.85f, 1.0f, 0.52f, 0.08f)
                    drawBox(o.x, 0.48f, o.z, 0.90f, 0.18f, 0.90f, 0.96f, 0.96f, 0.96f)
                }
            }
        }
    }

    private fun drawCoins() {
        val hover = sin(animTime * 6f) * 0.15f
        for (c in coins) {
            if (!c.collected) {
                drawBox(c.x, 1.0f + hover, c.z, 0.45f, 0.45f, 0.18f, 1.0f, 0.84f, 0.12f)
            }
        }
    }

    private fun drawParticles() {
        for (p in particles) {
            drawBox(p.x, p.y, p.z, p.size, p.size, p.size, p.r, p.g, p.b)
        }
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(colorHandle, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun initShaderProgram() {
        val vShaderCode = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            void main() {
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val fShaderCode = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            varying vec3 vNormal;
            void main() {
                float diff = max(dot(normalize(vNormal), normalize(uLightDir)), 0.0);
                float shade = 0.48 + 0.52 * diff;
                gl_FragColor = vec4(uColor.rgb * shade, uColor.a);
            }
        """.trimIndent()

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vShaderCode)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fShaderCode)

        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vShader)
        GLES20.glAttachShader(program, fShader)
        GLES20.glLinkProgram(program)

        posHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normHandle = GLES20.glGetAttribLocation(program, "aNormal")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        modelHandle = GLES20.glGetUniformLocation(program, "uModelMatrix")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        lightDirHandle = GLES20.glGetUniformLocation(program, "uLightDir")
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun initCubeGeometry() {
        val v = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,
             0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f, -0.5f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f, -0.5f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,  0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,
             0.5f, -0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,
            -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f, -0.5f,  0.5f, -0.5f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,  0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f, -0.5f, -0.5f,  0.5f
        )

        val n = floatArrayOf(
            // Front
            0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
            // Back
            0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f,
            // Left
            -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f,
            // Right
            1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f,
            // Top
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
            // Bottom
            0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f
        )

        cubeVertexBuffer = ByteBuffer.allocateDirect(v.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(v); position(0) }
        cubeNormalBuffer = ByteBuffer.allocateDirect(n.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(n); position(0) }
    }
}
