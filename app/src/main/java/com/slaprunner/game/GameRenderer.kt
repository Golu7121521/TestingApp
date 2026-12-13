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
    fun onHudUpdate(level: Int, progress: Float, coins: Int, power: Float, slaps: Int, chasers: Int)
    fun onSlapPopup(badgeText: String, plusText: String)
    fun onGameOver(score: Int, slaps: Int, coins: Int, level: Int)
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

    // Player state (smooth horizontal drag + jump)
    private var targetPlayerX = 0f
    private var playerX = 0f
    private var playerY = 0f
    private var playerVelY = 0f
    private var isJumping = false
    private var runSpeed = 14.5f
    private var slapAnimTimer = 0f
    private var slapSide = 1f
    private var cameraShake = 0f

    // Stats & Level progress
    private var level = 1
    private var levelDistance = 0f
    private val levelLength = 260f
    private var totalCoins = 0
    private var slapsCount = 0
    private var slapPower = 0.25f // 0..1 vertical bar on left
    private var hudSyncTimer = 0f
    private var dustTimer = 0f

    // Beatdown sequence
    private var beatdownTimer = 0f
    private var punchSoundTimer = 0f

    // World entities
    data class Npc(
        var x: Float,
        var z: Float,
        var isTalking: Boolean,
        var r: Float,
        var g: Float,
        var b: Float,
        var slapped: Boolean = false,
        var spinTimer: Float = 0f,
        var walkPhase: Float = Random.nextFloat() * 6.28f
    )

    data class Chaser(
        var x: Float,
        var z: Float,
        var offsetX: Float,
        var offsetZ: Float,
        var r: Float,
        var g: Float,
        var b: Float,
        var phase: Float,
        var beatAngle: Float = 0f
    )

    data class Obstacle(
        var x: Float,
        var z: Float,
        var type: Int // 0 = red cone/bump (jumpable), 1 = red barrier (jumpable), 2 = tall crate (dodge)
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

    private var pierOffset = 0f
    private var spawnNpcTimer = 0f
    private var spawnObstacleTimer = 0f
    private var spawnCoinTimer = 0f

    @Volatile private var pendingJump = false

    fun dragHorizontal(deltaNormalized: Float) {
        if (state == GameState.PLAYING) {
            targetPlayerX = (targetPlayerX + deltaNormalized * 6.4f).coerceIn(-3.1f, 3.1f)
        }
    }

    fun jump() {
        if (state == GameState.PLAYING) pendingJump = true
    }

    fun startNewGame() {
        synchronized(this) {
            targetPlayerX = 0f
            playerX = 0f
            playerY = 0f
            playerVelY = 0f
            isJumping = false
            runSpeed = 14.5f
            slapAnimTimer = 0f
            cameraShake = 0f
            level = 1
            levelDistance = 0f
            totalCoins = 0
            slapsCount = 0
            slapPower = 0.25f
            beatdownTimer = 0f
            punchSoundTimer = 0f
            pendingJump = false

            npcs.clear()
            chasers.clear()
            obstacles.clear()
            coins.clear()
            particles.clear()

            for (i in 1..6) {
                spawnNpcLine(-16f - i * 11f)
            }
            for (i in 1..4) {
                spawnObstacleAt(-28f - i * 17f)
            }

            state = GameState.PLAYING
            listener.onHudUpdate(level, 0f, totalCoins, slapPower, slapsCount, 0)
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
            targetPlayerX = 0f
            playerY = 0f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Bright tropical turquoise sky/horizon matching pier water aesthetic
        GLES20.glClearColor(0.55f, 0.87f, 0.98f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        initCubeGeometry()
        initShaderProgram()
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 52f, ratio, 0.5f, 150f)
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
            pierOffset = (pierOffset + 8f * dt) % 10f
            return
        }

        if (state == GameState.PAUSED) return

        // Update particles
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIter.remove()
            } else {
                p.vy -= 14f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                if (p.y < 0.06f) {
                    p.y = 0.06f
                    p.vy *= -0.3f
                }
            }
        }

        if (cameraShake > 0f) {
            cameraShake = max(0f, cameraShake - dt * 2.6f)
        }

        if (state == GameState.BEATDOWN) {
            beatdownTimer += dt
            punchSoundTimer -= dt
            if (punchSoundTimer <= 0f && beatdownTimer > 0.4f) {
                punchSoundTimer = 0.22f
                sound.playPunch()
                cameraShake = 0.24f
                listener.onVibrate(35)
                spawnParticles(playerX, 0.5f, 0f, 1f, 0.85f, 0.2f, 6)
            }

            for (i in chasers.indices) {
                val c = chasers[i]
                val angle = c.beatAngle + beatdownTimer * 0.9f
                val radius = 1.05f + (i % 3) * 0.42f
                val tx = playerX + cos(angle) * radius
                val tz = sin(angle) * radius
                c.x += (tx - c.x) * min(1f, dt * 6.5f)
                c.z += (tz - c.z) * min(1f, dt * 6.5f)
                c.phase += dt * 16f
            }

            if (beatdownTimer >= 2.6f) {
                state = GameState.GAME_OVER
                val finalScore = (level - 1) * 500 + levelDistance.toInt() + slapsCount * 25
                listener.onGameOver(finalScore, slapsCount, totalCoins, level)
            }
            return
        }

        if (state == GameState.GAME_OVER) return

        // PLAYING
        if (pendingJump) {
            pendingJump = false
            if (!isJumping) {
                isJumping = true
                playerVelY = 12.2f
                sound.playJump()
            }
        }

        playerX += (targetPlayerX - playerX) * min(1f, dt * 16f)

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

        // White running dust trail behind player (like screenshot)
        dustTimer -= dt
        if (dustTimer <= 0f && !isJumping) {
            dustTimer = 0.06f
            particles.add(
                Particle(
                    x = playerX + (Random.nextFloat() - 0.5f) * 0.25f,
                    y = 0.14f,
                    z = 0.55f,
                    vx = (Random.nextFloat() - 0.5f) * 0.4f,
                    vy = 0.6f,
                    vz = runSpeed * 0.55f,
                    r = 0.95f,
                    g = 0.95f,
                    b = 0.98f,
                    life = 0.35f,
                    size = 0.22f
                )
            )
        }

        // Speed & Level progression
        runSpeed = min(26f, 14.5f + (level - 1) * 1.2f + (levelDistance / levelLength) * 3f)
        pierOffset = (pierOffset + runSpeed * dt) % 10f
        levelDistance += runSpeed * dt
        if (levelDistance >= levelLength) {
            levelDistance -= levelLength
            level++
            totalCoins += 50
            sound.playCoin()
        }

        // Gradually drain slap power bar
        slapPower = max(0.08f, slapPower - dt * 0.04f)

        // Spawning
        spawnNpcTimer -= dt
        if (spawnNpcTimer <= 0f) {
            spawnNpcTimer = Random.nextFloat() * 0.65f + 0.50f
            spawnNpcLine(-82f)
        }

        spawnObstacleTimer -= dt
        if (spawnObstacleTimer <= 0f) {
            spawnObstacleTimer = max(0.85f, 1.95f - level * 0.08f)
            spawnObstacleAt(-88f)
        }

        spawnCoinTimer -= dt
        if (spawnCoinTimer <= 0f) {
            spawnCoinTimer = Random.nextFloat() * 1.3f + 0.9f
            val cx = (Random.nextInt(3) - 1) * 2.0f
            for (k in 0..2) {
                coins.add(Coin(cx, -84f - k * 2.4f))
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

            if (!n.slapped && abs(n.z) < 1.65f && abs(n.x - playerX) < 1.65f && playerY < 1.8f) {
                n.slapped = true
                n.spinTimer = 0.42f
                slapAnimTimer = 0.28f
                slapSide = if (n.x >= playerX) 1f else -1f
                slapsCount++
                val gain = if (slapPower > 0.7f) 2 else 1
                totalCoins += gain * 10
                slapPower = min(1f, slapPower + 0.14f)
                cameraShake = 0.15f

                sound.playSlap()
                listener.onVibrate(25)
                listener.onSlapPopup("SLAP!", "+$gain")
                spawnParticles(n.x, 1.35f, n.z, 1f, 0.95f, 0.85f, 10)

                if (chasers.size < 22) {
                    val idx = chasers.size
                    val row = idx / 4
                    val col = (idx % 4) - 1.5f
                    chasers.add(
                        Chaser(
                            x = n.x,
                            z = 2.6f + row * 1.1f,
                            offsetX = col * 0.95f + (Random.nextFloat() - 0.5f) * 0.35f,
                            offsetZ = 3.2f + row * 1.15f + Random.nextFloat() * 0.4f,
                            r = n.r,
                            g = n.g,
                            b = n.b,
                            phase = Random.nextFloat() * 6.28f,
                            beatAngle = idx * 2.399f
                        )
                    )
                }
            }

            if (n.z > 12f) npcIter.remove()
        }

        // Update chasers
        for (c in chasers) {
            val targetCx = (playerX + c.offsetX).coerceIn(-3.2f, 3.2f)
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
                totalCoins += 5
                sound.playCoin()
                spawnParticles(coin.x, 1.0f, 0f, 1f, 0.88f, 0.15f, 5)
            }
            if (coin.z > 10f || coin.collected) coinIter.remove()
        }

        // Update obstacles
        val obsIter = obstacles.iterator()
        while (obsIter.hasNext()) {
            val o = obsIter.next()
            o.z += runSpeed * dt
            val hitZ = abs(o.z) < 0.92f
            val hitX = abs(o.x - playerX) < 1.0f
            val jumpClear = (o.type == 0 || o.type == 1) && playerY > 1.1f

            if (hitZ && hitX && !jumpClear) {
                triggerBeatdown()
                return
            }
            if (o.z > 12f) obsIter.remove()
        }

        hudSyncTimer += dt
        if (hudSyncTimer >= 0.09f) {
            hudSyncTimer = 0f
            listener.onHudUpdate(level, levelDistance / levelLength, totalCoins, slapPower, slapsCount, chasers.size)
        }
    }

    private fun triggerBeatdown() {
        state = GameState.BEATDOWN
        beatdownTimer = 0f
        punchSoundTimer = 0.4f
        cameraShake = 0.45f
        sound.playCrash()
        listener.onVibrate(120)
        listener.onBeatdownStarted()
        spawnParticles(playerX, 0.8f, 0f, 0.95f, 0.2f, 0.2f, 14)

        while (chasers.size < 5) {
            val idx = chasers.size
            chasers.add(
                Chaser(
                    x = playerX + (idx - 2f) * 1.2f,
                    z = 5.2f + idx * 0.5f,
                    offsetX = 0f,
                    offsetZ = 3f,
                    r = 0.98f,
                    g = 0.78f,
                    b = 0.12f,
                    phase = Random.nextFloat() * 6.28f,
                    beatAngle = idx * 1.25f
                )
            )
        }
    }

    private fun spawnNpcLine(zPos: Float) {
        val baseX = (Random.nextInt(5) - 2) * 1.25f
        val style = Random.nextInt(3)
        when (style) {
            0 -> { // Yellow walking line (like screenshot)
                val count = Random.nextInt(2, 5)
                for (i in 0 until count) {
                    val x = (baseX + (i % 2) * 0.35f).coerceIn(-2.8f, 2.8f)
                    npcs.add(Npc(x, zPos - i * 1.9f, false, 0.98f, 0.76f, 0.12f))
                }
            }
            1 -> { // Talking pair (purple & yellow)
                val x1 = (baseX - 0.38f).coerceIn(-2.8f, 2.8f)
                val x2 = (baseX + 0.38f).coerceIn(-2.8f, 2.8f)
                npcs.add(Npc(x1, zPos, true, 0.85f, 0.36f, 0.92f))
                npcs.add(Npc(x2, zPos, true, 0.98f, 0.76f, 0.12f))
            }
            else -> { // Single purple/yellow runner
                val purple = Random.nextBoolean()
                if (purple) {
                    npcs.add(Npc(baseX, zPos, false, 0.85f, 0.36f, 0.92f))
                } else {
                    npcs.add(Npc(baseX, zPos, false, 0.98f, 0.76f, 0.12f))
                }
            }
        }
    }

    private fun spawnObstacleAt(zPos: Float) {
        val x = (Random.nextInt(3) - 1) * 2.1f
        val type = Random.nextInt(3)
        obstacles.add(Obstacle(x, zPos, type))
    }

    private fun spawnParticles(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int) {
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    z = z,
                    vx = (Random.nextFloat() - 0.5f) * 7f,
                    vy = Random.nextFloat() * 5.5f + 1.8f,
                    vz = (Random.nextFloat() - 0.5f) * 7f,
                    r = r,
                    g = g,
                    b = b,
                    life = 0.42f + Random.nextFloat() * 0.25f,
                    size = 0.14f + Random.nextFloat() * 0.12f
                )
            )
        }
    }

    private fun render() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        val shakeX = if (cameraShake > 0f) (Random.nextFloat() - 0.5f) * cameraShake else 0f
        val shakeY = if (cameraShake > 0f) (Random.nextFloat() - 0.5f) * cameraShake else 0f

        when (state) {
            GameState.MENU -> {
                Matrix.setLookAtM(viewMatrix, 0, 2.5f, 5.2f, 7.2f, 0f, 1.0f, -6f, 0f, 1f, 0f)
            }
            GameState.BEATDOWN, GameState.GAME_OVER -> {
                val orbit = beatdownTimer * 0.75f
                val camX = playerX + sin(orbit) * 5.6f + shakeX
                val camZ = cos(orbit) * 5.6f
                Matrix.setLookAtM(viewMatrix, 0, camX, 4.6f + shakeY, camZ, playerX, 0.7f, 0f, 0f, 1f, 0f)
            }
            else -> {
                // High-angle camera over the pier just like the screenshot
                val camX = playerX * 0.4f + shakeX
                Matrix.setLookAtM(viewMatrix, 0, camX, 6.8f + shakeY, 8.6f, playerX * 0.35f, 0.8f, -10f, 0f, 1f, 0f)
            }
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES20.glUniform3f(lightDirHandle, 0.35f, 0.90f, 0.28f)

        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 0, cubeVertexBuffer)
        GLES20.glEnableVertexAttribArray(normHandle)
        GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, 0, cubeNormalBuffer)

        drawPierAndWater()
        drawCoins()
        drawObstacles()
        drawNpcs()
        drawChasers()
        drawPlayer()
        drawParticles()

        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(normHandle)
    }

    private fun drawPierAndWater() {
        // Turquoise ocean water plane below the pier
        drawBox(0f, -1.35f, -50f, 90f, 0.2f, 160f, 0.18f, 0.82f, 0.88f)

        // Elevated Lavender/Purple Pier Walkway (exact color from screenshot)
        drawBox(0f, -0.15f, -50f, 7.6f, 0.3f, 150f, 0.84f, 0.77f, 0.94f)

        // Dark grey side borders / curbs along the pier
        drawBox(-4.0f, 0.08f, -50f, 0.45f, 0.45f, 150f, 0.26f, 0.28f, 0.32f)
        drawBox(4.0f, 0.08f, -50f, 0.45f, 0.45f, 150f, 0.26f, 0.28f, 0.32f)

        // Subtle horizontal tile lines on pier + wooden side docks & boats in water
        for (i in -1..12) {
            val z = -i * 10f + pierOffset
            drawBox(0f, 0.01f, z, 7.5f, 0.01f, 0.12f, 0.76f, 0.69f, 0.87f)

            // Occasional wooden dock on the right water side
            if ((i + 10) % 4 == 0) {
                drawBox(9.5f, -0.6f, z, 9.5f, 0.22f, 2.2f, 0.62f, 0.44f, 0.26f)
                drawBox(6.8f, -1.0f, z, 0.35f, 1.0f, 0.35f, 0.48f, 0.32f, 0.18f)
                drawBox(11.2f, -1.0f, z, 0.35f, 1.0f, 0.35f, 0.48f, 0.32f, 0.18f)
            }
            // Occasional simple boat on the left water side
            if ((i + 10) % 5 == 0) {
                drawBox(-10.5f, -0.85f, z, 3.2f, 0.9f, 5.2f, 0.86f, 0.86f, 0.88f)
                drawBox(-10.5f, -0.2f, z - 0.5f, 1.8f, 1.0f, 2.0f, 0.95f, 0.95f, 0.98f)
            }
        }
    }

    private fun drawPlayer() {
        val isDown = (state == GameState.BEATDOWN || state == GameState.GAME_OVER)
        if (isDown) {
            drawBox(playerX, 0.22f, 0f, 0.72f, 0.35f, 1.1f, 0.92f, 0.14f, 0.14f)
            drawBox(playerX, 0.28f, -0.75f, 0.44f, 0.44f, 0.44f, 0.96f, 0.18f, 0.18f)
            drawBox(playerX - 0.55f, 0.2f, -0.1f, 0.5f, 0.22f, 0.22f, 0.98f, 0.98f, 0.98f)
            drawBox(playerX + 0.55f, 0.2f, 0.1f, 0.5f, 0.22f, 0.22f, 0.98f, 0.98f, 0.98f)
            drawBox(playerX - 0.2f, 0.2f, 0.82f, 0.24f, 0.24f, 0.72f, 0.78f, 0.10f, 0.10f)
            drawBox(playerX + 0.2f, 0.2f, 0.82f, 0.24f, 0.24f, 0.72f, 0.78f, 0.10f, 0.10f)
            return
        }

        val runCycle = animTime * 15f
        val legSwing = if (isJumping) 0.3f else sin(runCycle) * 0.45f
        val armSwing = sin(runCycle) * 0.45f
        val bob = if (isJumping) 0f else abs(cos(runCycle)) * 0.12f
        val baseY = playerY + bob

        // Red body structure with white slapping hands (matching image)
        drawBox(playerX, baseY + 1.82f, 0f, 0.46f, 0.46f, 0.46f, 0.96f, 0.16f, 0.16f) // Head
        drawBox(playerX, baseY + 1.14f, 0f, 0.62f, 0.82f, 0.38f, 0.88f, 0.12f, 0.12f) // Torso

        val slapBoost = if (slapAnimTimer > 0f) sin((slapAnimTimer / 0.28f) * PI).toFloat() else 0f
        val rArmX = playerX + 0.44f + (if (slapSide > 0f) slapBoost * 0.85f else 0f)
        val rArmZ = -armSwing * 0.4f - (if (slapSide > 0f) slapBoost * 0.5f else 0f)
        val lArmX = playerX - 0.44f - (if (slapSide < 0f) slapBoost * 0.85f else 0f)
        val lArmZ = armSwing * 0.4f - (if (slapSide < 0f) slapBoost * 0.5f else 0f)

        // Arms
        drawBox(rArmX, baseY + 1.18f, rArmZ, 0.20f, 0.58f, 0.20f, 0.92f, 0.16f, 0.16f)
        drawBox(lArmX, baseY + 1.18f, lArmZ, 0.20f, 0.58f, 0.20f, 0.92f, 0.16f, 0.16f)
        // White slapping gloves/hands
        drawBox(rArmX + (if (slapSide > 0f) slapBoost * 0.2f else 0f), baseY + 0.86f, rArmZ - 0.08f, 0.28f, 0.26f, 0.28f, 0.98f, 0.98f, 0.98f)
        drawBox(lArmX - (if (slapSide < 0f) slapBoost * 0.2f else 0f), baseY + 0.86f, lArmZ - 0.08f, 0.28f, 0.26f, 0.28f, 0.98f, 0.98f, 0.98f)

        // Legs
        drawBox(playerX - 0.17f, baseY + 0.38f, legSwing * 0.45f, 0.23f, 0.70f, 0.23f, 0.78f, 0.10f, 0.10f)
        drawBox(playerX + 0.17f, baseY + 0.38f, -legSwing * 0.45f, 0.23f, 0.70f, 0.23f, 0.78f, 0.10f, 0.10f)
    }

    private fun drawNpcs() {
        for (n in npcs) {
            if (n.slapped && n.spinTimer <= 0f) continue
            val bob = abs(sin(n.walkPhase)) * 0.08f
            val spinOffset = if (n.spinTimer > 0f) sin(n.spinTimer * 35f) * 0.35f else 0f
            val r = n.r
            val g = n.g
            val b = n.b

            // Full solid-color stickman/low-poly look (yellow / purple like screenshot)
            drawBox(n.x + spinOffset, 1.72f + bob, n.z, 0.42f, 0.42f, 0.42f, r, g, b)
            drawBox(n.x, 1.08f + bob, n.z, 0.54f, 0.78f, 0.34f, r * 0.95f, g * 0.95f, b * 0.95f)
            val talkLift = if (n.isTalking) sin(n.walkPhase * 2f) * 0.18f else 0f
            drawBox(n.x - 0.36f, 1.08f + bob + talkLift, n.z, 0.17f, 0.60f, 0.17f, r, g, b)
            drawBox(n.x + 0.36f, 1.08f + bob - talkLift, n.z, 0.17f, 0.60f, 0.17f, r, g, b)
            drawBox(n.x - 0.14f, 0.36f, n.z, 0.20f, 0.68f, 0.20f, r * 0.88f, g * 0.88f, b * 0.88f)
            drawBox(n.x + 0.14f, 0.36f, n.z, 0.20f, 0.68f, 0.20f, r * 0.88f, g * 0.88f, b * 0.88f)
        }
    }

    private fun drawChasers() {
        val beating = (state == GameState.BEATDOWN || state == GameState.GAME_OVER)
        for (c in chasers) {
            val jump = if (beating) abs(sin(c.phase)) * 0.65f else abs(sin(c.phase)) * 0.14f
            val armRaise = if (beating) 0.35f + sin(c.phase * 1.5f) * 0.35f else 0.34f

            drawBox(c.x, 1.72f + jump, c.z, 0.42f, 0.42f, 0.42f, c.r, c.g, c.b)
            drawBox(c.x, 1.08f + jump, c.z, 0.54f, 0.78f, 0.34f, c.r * 0.95f, c.g * 0.95f, c.b * 0.95f)
            // Raised angry arms chasing player
            drawBox(c.x - 0.38f, 1.25f + jump + armRaise, c.z - 0.14f, 0.17f, 0.62f, 0.17f, c.r, c.g, c.b)
            drawBox(c.x + 0.38f, 1.25f + jump + armRaise, c.z - 0.14f, 0.17f, 0.62f, 0.17f, c.r, c.g, c.b)
            val legMove = sin(c.phase) * 0.35f
            drawBox(c.x - 0.14f, 0.36f + jump * 0.3f, c.z + legMove, 0.20f, 0.68f, 0.20f, c.r * 0.88f, c.g * 0.88f, c.b * 0.88f)
            drawBox(c.x + 0.14f, 0.36f + jump * 0.3f, c.z - legMove, 0.20f, 0.68f, 0.20f, c.r * 0.88f, c.g * 0.88f, c.b * 0.88f)
        }
    }

    private fun drawObstacles() {
        for (o in obstacles) {
            when (o.type) {
                0 -> { // Red bump / cone (like top of screenshot)
                    drawBox(o.x, 0.42f, o.z, 1.15f, 0.84f, 1.0f, 0.96f, 0.32f, 0.28f)
                    drawBox(o.x, 0.75f, o.z, 0.65f, 0.35f, 0.65f, 0.98f, 0.44f, 0.38f)
                }
                1 -> { // Red road barrier (jumpable)
                    drawBox(o.x, 0.55f, o.z, 1.95f, 0.45f, 0.32f, 0.95f, 0.26f, 0.22f)
                    drawBox(o.x - 0.75f, 0.22f, o.z, 0.22f, 0.45f, 0.34f, 0.94f, 0.94f, 0.96f)
                    drawBox(o.x + 0.75f, 0.22f, o.z, 0.22f, 0.45f, 0.34f, 0.94f, 0.94f, 0.96f)
                }
                else -> { // Tall wooden crate (must dodge)
                    drawBox(o.x, 0.92f, o.z, 1.55f, 1.85f, 1.45f, 0.72f, 0.48f, 0.24f)
                }
            }
        }
    }

    private fun drawCoins() {
        val hover = sin(animTime * 6f) * 0.15f
        for (c in coins) {
            if (!c.collected) {
                drawBox(c.x, 1.0f + hover, c.z, 0.46f, 0.46f, 0.16f, 1.0f, 0.84f, 0.10f)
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
                float shade = 0.56 + 0.44 * diff;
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
            -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
             0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,
             0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f, -0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f, -0.5f,
             0.5f, -0.5f,  0.5f,  0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,
             0.5f, -0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,
            -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,
            -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f, -0.5f,  0.5f, -0.5f,
            -0.5f, -0.5f, -0.5f,  0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f, -0.5f, -0.5f,  0.5f
        )

        val n = floatArrayOf(
            0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
            0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f,
            -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f,
            1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f,
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
            0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f
        )

        cubeVertexBuffer = ByteBuffer.allocateDirect(v.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(v); position(0) }
        cubeNormalBuffer = ByteBuffer.allocateDirect(n.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(n); position(0) }
    }
}
