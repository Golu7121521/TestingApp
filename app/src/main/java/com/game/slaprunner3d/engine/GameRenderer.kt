package com.game.slaprunner3d.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Complete 3D OpenGL ES 2.0 Game Engine with:
 * - Animated 3D Main Menu showcase (idle character + lively city road)
 * - Comedic intro sequence + Chaser activation
 * - 3-lane endless runner (LEFT, CENTER, RIGHT) with strict lane clamping & smooth interpolation
 * - Object-pooled pedestrians, road barriers, scenery props, and cartoon impact particles
 * - Cartoon slap knockback physics & chase-distance game-over mechanic
 */
class GameRenderer(
    private val listener: GameEventListener
) : GLSurfaceView.Renderer {

    interface GameEventListener {
        fun onIntroStarted()
        fun onChaserShout()
        fun onFootstep()
        fun onSlapHit(score: Int, totalSlaps: Int, distanceMeters: Int)
        fun onObstacleStumble()
        fun onHudUpdate(score: Int, totalSlaps: Int, distanceMeters: Int)
        fun onGameOver(finalScore: Int, totalSlaps: Int, distanceMeters: Int)
    }

    enum class GamePhase {
        MENU_SHOWCASE,
        INTRO_POOP,
        RUNNING,
        GAME_OVER
    }

    companion object {
        val LANE_X = floatArrayOf(-2.2f, 0.0f, 2.2f)
        private const val PEDESTRIAN_POOL_SIZE = 24
        private const val OBSTACLE_POOL_SIZE = 12
        private const val PARTICLE_POOL_SIZE = 96
        private const val SCENERY_PAIR_COUNT = 22
        private const val SCENERY_SPACING = 6.5f
    }

    private lateinit var shader: ShaderProgram
    private lateinit var cube: CubeMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    @Volatile
    var isPaused: Boolean = false

    @Volatile
    private var phase: GamePhase = GamePhase.MENU_SHOWCASE

    private var lastFrameNs = 0L
    private var menuAnimTime = 0f
    private var introTimer = 0f
    private var chaserShoutTriggeredInIntro = false
    private var chaserPeriodicShoutTimer = 0f

    // Player state
    @Volatile
    private var targetLane = 1 // 0=Left, 1=Center, 2=Right
    private var laneSwitchCooldown = 0f
    private var playerX = 0f
    private var playerY = 0f
    private var runCycle = 0f
    private var lastStepHalfCycle = 0
    private var slapAnimTimer = 0f
    private var runSpeed = 13.5f
    private var distanceMeters = 0f
    private var slapCount = 0
    private var hudUpdateAccumulator = 0f

    // Chase-distance danger state (hit 1 obstacle -> chaser closes in; hit 2nd before recovery -> caught!)
    private var chaseDanger = 0
    private var chaseRecoveryTimer = 0f
    private var stumbleFlashTimer = 0f

    // Chaser state
    private var chaserX = 0f
    private var chaserZ = 10.5f
    private var chaserRunCycle = 0f

    // Camera shake
    private var shakeTimer = 0f

    // Road scrolling
    private var roadScrollZ = 0f
    private var spawnDistanceCounter = 0f
    private var obstacleCooldownWaves = 2

    // Pre-allocated Object Pools (zero per-frame allocations)
    private val pedestrianPool = Array(PEDESTRIAN_POOL_SIZE) { PooledPedestrian() }
    private val obstaclePool = Array(OBSTACLE_POOL_SIZE) { PooledObstacle() }
    private val particlePool = Array(PARTICLE_POOL_SIZE) { PooledParticle() }
    private val sceneryPool = mutableListOf<PooledSceneryProp>()

    private val shirtPalette = arrayOf(
        floatArrayOf(0.15f, 0.72f, 0.35f),
        floatArrayOf(0.65f, 0.25f, 0.85f),
        floatArrayOf(0.10f, 0.68f, 0.88f),
        floatArrayOf(0.95f, 0.32f, 0.55f),
        floatArrayOf(0.92f, 0.92f, 0.94f),
        floatArrayOf(0.18f, 0.80f, 0.65f)
    )

    fun startMenuMode() {
        phase = GamePhase.MENU_SHOWCASE
        isPaused = false
        clearActivePools()
        targetLane = 1
        playerX = 0f
        playerY = 0f
        chaserZ = 12f
        lastFrameNs = System.nanoTime()
    }

    fun startNewRun() {
        phase = GamePhase.INTRO_POOP
        isPaused = false
        introTimer = 0f
        chaserShoutTriggeredInIntro = false
        chaserPeriodicShoutTimer = 0f
        targetLane = 1
        playerX = LANE_X[1]
        playerY = 0f
        chaserX = 0f
        chaserZ = 11.0f
        slapAnimTimer = 0f
        runSpeed = 13.5f
        distanceMeters = 0f
        slapCount = 0
        chaseDanger = 0
        chaseRecoveryTimer = 0f
        stumbleFlashTimer = 0f
        roadScrollZ = 0f
        spawnDistanceCounter = 0f
        obstacleCooldownWaves = 2
        lastStepHalfCycle = 0
        lastFrameNs = System.nanoTime()

        clearActivePools()

        // Pre-spawn initial waves of pedestrians down the 3 lanes
        var z = -20f
        for (i in 0 until 6) {
            spawnWave(z, allowObstacle = (i >= 3))
            z -= 11.5f
        }

        listener.onIntroStarted()
    }

    fun moveLeft() {
        if (phase == GamePhase.RUNNING && !isPaused && laneSwitchCooldown <= 0f && targetLane > 0) {
            targetLane--
            laneSwitchCooldown = 0.08f
        }
    }

    fun moveRight() {
        if (phase == GamePhase.RUNNING && !isPaused && laneSwitchCooldown <= 0f && targetLane < 2) {
            targetLane++
            laneSwitchCooldown = 0.08f
        }
    }

    /**
     * Manual slap button/tap: swings slap arm immediately and slaps any pedestrian within generous reach.
     */
    fun triggerManualSlap() {
        if (phase != GamePhase.RUNNING || isPaused) return
        slapAnimTimer = 0.34f
        for (p in pedestrianPool) {
            if (p.active && !p.isSlapped && abs(p.x - playerX) < 1.25f && p.z in -3.4f..1.6f) {
                executeSlap(p)
                break
            }
        }
    }

    private fun clearActivePools() {
        for (p in pedestrianPool) p.active = false
        for (o in obstaclePool) o.active = false
        for (pt in particlePool) pt.active = false
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.50f, 0.78f, 0.97f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        shader = ShaderProgram()
        cube = CubeMesh()

        initSceneryPool()
        lastFrameNs = System.nanoTime()
    }

    private fun initSceneryPool() {
        sceneryPool.clear()
        for (i in 0 until SCENERY_PAIR_COUNT) {
            val z = -i * SCENERY_SPACING + 12f
            val leftType = if (i % 4 == 0) 2 else if (i % 3 == 0) 1 else 0
            val rightType = if ((i + 2) % 4 == 0) 2 else if ((i + 1) % 3 == 0) 1 else 0

            sceneryPool.add(makeSceneryProp(isLeft = true, z = z, type = leftType))
            sceneryPool.add(makeSceneryProp(isLeft = false, z = z, type = rightType))
        }
    }

    private fun makeSceneryProp(isLeft: Boolean, z: Float, type: Int): PooledSceneryProp {
        val side = if (isLeft) -1f else 1f
        return when (type) {
            1 -> PooledSceneryProp(side * 6.0f, z, 1.2f, 3.2f, 1.2f, 0.18f, 0.66f, 0.25f, 1)
            2 -> PooledSceneryProp(side * 4.9f, z, 0.18f, 4.4f, 0.18f, 0.30f, 0.34f, 0.40f, 2)
            else -> {
                val h = Random.nextFloat() * 5.0f + 3.8f
                PooledSceneryProp(
                    side * 8.4f, z, 3.6f, h, 4.6f,
                    0.55f + Random.nextFloat() * 0.35f,
                    0.52f + Random.nextFloat() * 0.32f,
                    0.50f + Random.nextFloat() * 0.35f,
                    0
                )
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / maxOf(height, 1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, ratio, 0.3f, 110f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        var dt = (nowNs - lastFrameNs) / 1_000_000_000f
        lastFrameNs = nowNs
        if (dt > 0.05f) dt = 0.05f

        if (!isPaused) {
            update(dt)
        }
        render()
    }

    private fun update(dt: Float) {
        if (shakeTimer > 0f) shakeTimer = maxOf(0f, shakeTimer - dt)
        if (laneSwitchCooldown > 0f) laneSwitchCooldown = maxOf(0f, laneSwitchCooldown - dt)
        if (stumbleFlashTimer > 0f) stumbleFlashTimer = maxOf(0f, stumbleFlashTimer - dt)

        when (phase) {
            GamePhase.MENU_SHOWCASE -> {
                menuAnimTime += dt
                scrollScenery(dt * 3.0f)
            }
            GamePhase.INTRO_POOP -> updateIntro(dt)
            GamePhase.RUNNING -> updateRunning(dt)
            GamePhase.GAME_OVER -> {
                // Keep subtle chaser celebration bounce
                menuAnimTime += dt
            }
        }
        updateParticles(dt)
    }

    private fun updateIntro(dt: Float) {
        introTimer += dt

        if (introTimer < 2.0f && Random.nextFloat() < dt * 10f) {
            spawnParticle(
                x = playerX + (Random.nextFloat() - 0.5f) * 0.45f,
                y = 0.35f,
                z = 0.35f + (Random.nextFloat() - 0.5f) * 0.25f,
                vx = (Random.nextFloat() - 0.5f) * 0.6f,
                vy = 1.2f + Random.nextFloat() * 0.8f,
                vz = (Random.nextFloat() - 0.5f) * 0.5f,
                r = 0.65f, g = 0.82f, b = 0.22f,
                size = 0.22f,
                life = 0.85f
            )
        }

        if (introTimer >= 0.80f && !chaserShoutTriggeredInIntro) {
            chaserShoutTriggeredInIntro = true
            listener.onChaserShout()
        }

        if (introTimer >= 0.80f) {
            chaserRunCycle += dt * 13f
            chaserZ = maxOf(4.2f, chaserZ - dt * 6.5f)
        }

        if (introTimer >= 2.15f && introTimer < 2.55f) {
            val jumpT = (introTimer - 2.15f) / 0.40f
            playerY = sin(jumpT * PI).toFloat() * 0.95f
        } else {
            playerY = 0f
        }

        if (introTimer >= 2.55f) {
            phase = GamePhase.RUNNING
            chaserZ = 4.6f
            chaserPeriodicShoutTimer = 0f
        }
    }

    private fun updateRunning(dt: Float) {
        runSpeed = minOf(23.5f, runSpeed + dt * 0.14f)
        val dz = runSpeed * dt
        distanceMeters += dz * 0.5f
        scrollScenery(dz)

        runCycle += dt * (runSpeed * 0.95f)
        chaserRunCycle += dt * (runSpeed * 1.05f)

        // Trigger footstep SFX on each stride
        val halfCycle = (runCycle / PI.toFloat()).toInt()
        if (halfCycle != lastStepHalfCycle) {
            lastStepHalfCycle = halfCycle
            listener.onFootstep()
        }

        // Smooth lane interpolation
        val targetX = LANE_X[targetLane]
        playerX += (targetX - playerX) * minOf(1f, dt * 14f)
        playerY = abs(sin(runCycle.toDouble())).toFloat() * 0.14f

        // Recover chase distance after 8 seconds of clean running
        if (chaseDanger > 0) {
            chaseRecoveryTimer += dt
            if (chaseRecoveryTimer >= 8.0f) {
                chaseDanger = 0
                chaseRecoveryTimer = 0f
            }
        }

        // Chaser smoothly follows behind player (closer when chaseDanger == 1)
        val desiredChaserZ = if (chaseDanger > 0) 2.15f else 4.6f
        chaserX += (playerX - chaserX) * minOf(1f, dt * 5.0f)
        chaserZ += (desiredChaserZ - chaserZ) * minOf(1f, dt * 3.5f)

        // Periodic chaser shout
        chaserPeriodicShoutTimer += dt
        if (chaserPeriodicShoutTimer >= 15.0f) {
            chaserPeriodicShoutTimer = 0f
            listener.onChaserShout()
        }

        if (slapAnimTimer > 0f) {
            slapAnimTimer = maxOf(0f, slapAnimTimer - dt)
        }

        // Update pooled pedestrians
        for (p in pedestrianPool) {
            if (!p.active) continue
            if (!p.isSlapped) {
                p.z += dz
                p.bobPhase += dt * 4.5f

                // Auto-slap on close approach in same lane
                if (abs(p.z - 0.0f) < 1.35f && abs(p.x - playerX) < 1.10f) {
                    executeSlap(p)
                }

                if (p.z > 12f) {
                    p.active = false
                }
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                p.vy -= 18.0f * dt
                p.rotX += p.vRotX * dt
                p.rotY += p.vRotY * dt
                p.rotZ += p.vRotZ * dt

                if (p.y < -8f || p.z < -95f || abs(p.x) > 50f) {
                    p.active = false
                }
            }
        }

        // Update pooled obstacles (Road Barriers -> stumble / game over)
        for (o in obstaclePool) {
            if (!o.active) continue
            o.z += dz
            if (!o.hit && abs(o.z - 0.0f) < 1.05f && abs(o.x - playerX) < 0.95f) {
                o.hit = true
                handleObstacleHit()
            }
            if (o.z > 12f) {
                o.active = false
            }
        }

        // Spawn new waves continuously without overlapping
        spawnDistanceCounter += dz
        if (spawnDistanceCounter >= 10.5f) {
            spawnDistanceCounter = 0f
            obstacleCooldownWaves--
            val allowObs = obstacleCooldownWaves <= 0
            if (allowObs) obstacleCooldownWaves = Random.nextInt(2, 4)
            spawnWave(-76f, allowObstacle = allowObs)
        }

        hudUpdateAccumulator += dt
        if (hudUpdateAccumulator >= 0.12f) {
            hudUpdateAccumulator = 0f
            listener.onHudUpdate(currentScore(), slapCount, distanceMeters.toInt())
        }
    }

    private fun handleObstacleHit() {
        shakeTimer = 0.35f
        stumbleFlashTimer = 0.45f

        if (chaseDanger == 0) {
            chaseDanger = 1
            chaseRecoveryTimer = 0f
            listener.onObstacleStumble()
        } else {
            // Caught by the chaser -> Game Over!
            phase = GamePhase.GAME_OVER
            chaserZ = 1.15f
            listener.onGameOver(currentScore(), slapCount, distanceMeters.toInt())
        }
    }

    private fun currentScore(): Int = distanceMeters.toInt() + slapCount * 25

    private fun spawnWave(z: Float, allowObstacle: Boolean) {
        val lanes = mutableListOf(0, 1, 2).shuffled()
        var usedLanes = 0

        // Optional single road barrier (never blocks all 3 lanes, never overlaps pedestrian)
        if (allowObstacle) {
            val obsLane = lanes[usedLanes]
            usedLanes++
            val obs = obstaclePool.firstOrNull { !it.active }
            if (obs != null) {
                obs.active = true
                obs.lane = obsLane
                obs.x = LANE_X[obsLane]
                obs.z = z
                obs.hit = false
            }
        }

        // Spawn 1 or 2 pedestrians on remaining open lanes
        val pedCount = if (usedLanes == 0 && Random.nextFloat() < 0.45f) 2 else 1
        for (i in 0 until pedCount) {
            if (usedLanes >= 3) break
            val lane = lanes[usedLanes]
            usedLanes++
            val p = pedestrianPool.firstOrNull { !it.active } ?: break
            val color = shirtPalette[Random.nextInt(shirtPalette.size)]
            p.active = true
            p.lane = lane
            p.x = LANE_X[lane]
            p.y = 0f
            p.z = z - i * 1.6f
            p.shirtR = color[0]
            p.shirtG = color[1]
            p.shirtB = color[2]
            p.pantsR = 0.16f + Random.nextFloat() * 0.12f
            p.pantsG = 0.18f + Random.nextFloat() * 0.14f
            p.pantsB = 0.28f + Random.nextFloat() * 0.18f
            p.hasHat = Random.nextFloat() < 0.45f
            p.hatR = 0.85f
            p.hatG = 0.25f + Random.nextFloat() * 0.5f
            p.hatB = 0.15f
            p.isSlapped = false
            p.vx = 0f; p.vy = 0f; p.vz = 0f
            p.rotX = 0f; p.rotY = 0f; p.rotZ = 0f
            p.bobPhase = Random.nextFloat() * 6.28f
        }
    }

    private fun executeSlap(p: PooledPedestrian) {
        p.isSlapped = true
        slapAnimTimer = 0.34f
        shakeTimer = 0.22f
        slapCount++

        val sideDir = if (p.lane == 0) -1f else if (p.lane == 2) 1f else if (Random.nextBoolean()) 1f else -1f
        p.vx = sideDir * (12f + Random.nextFloat() * 7.5f)
        p.vy = 11.5f + Random.nextFloat() * 4.5f
        p.vz = -22f - Random.nextFloat() * 9f
        p.vRotX = 480f + Random.nextFloat() * 280f
        p.vRotY = 520f + Random.nextFloat() * 300f
        p.vRotZ = sideDir * (580f + Random.nextFloat() * 280f)

        // Cartoon impact starburst particles
        for (i in 0 until 14) {
            val angle = Random.nextFloat() * 6.283f
            val spd = 3.5f + Random.nextFloat() * 5.8f
            spawnParticle(
                x = p.x,
                y = 1.25f,
                z = p.z,
                vx = cos(angle) * spd,
                vy = 2.0f + Random.nextFloat() * 5.2f,
                vz = sin(angle) * spd - 3.0f,
                r = 1.0f,
                g = if (i % 2 == 0) 0.86f else 0.36f,
                b = 0.08f,
                size = 0.22f + Random.nextFloat() * 0.14f,
                life = 0.55f
            )
        }

        listener.onSlapHit(currentScore(), slapCount, distanceMeters.toInt())
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        r: Float, g: Float, b: Float,
        size: Float, life: Float
    ) {
        val pt = particlePool.firstOrNull { !it.active } ?: return
        pt.active = true
        pt.x = x; pt.y = y; pt.z = z
        pt.vx = vx; pt.vy = vy; pt.vz = vz
        pt.r = r; pt.g = g; pt.b = b
        pt.size = size
        pt.life = life
        pt.maxLife = life
    }

    private fun updateParticles(dt: Float) {
        for (pt in particlePool) {
            if (!pt.active) continue
            pt.life -= dt
            if (pt.life <= 0f) {
                pt.active = false
            } else {
                pt.x += pt.vx * dt
                pt.y += pt.vy * dt
                pt.z += pt.vz * dt
                pt.vy -= 4.5f * dt
            }
        }
    }

    private fun scrollScenery(dz: Float) {
        roadScrollZ = (roadScrollZ + dz) % 6.0f
        val totalSpan = SCENERY_PAIR_COUNT * SCENERY_SPACING
        for (prop in sceneryPool) {
            prop.z += dz
            if (prop.z > 14f) {
                prop.z -= totalSpan
            }
        }
    }

    private fun render() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.use()
        cube.bind(shader)

        GLES20.glUniform3f(shader.uLightDir, 0.45f, 0.85f, 0.35f)
        GLES20.glUniform3f(shader.uFogColor, 0.50f, 0.78f, 0.97f)

        val shakeX = if (shakeTimer > 0f) (Random.nextFloat() - 0.5f) * 0.28f else 0f
        val shakeY = if (shakeTimer > 0f) (Random.nextFloat() - 0.5f) * 0.24f else 0f

        when (phase) {
            GamePhase.MENU_SHOWCASE -> {
                val orbit = sin(menuAnimTime * 0.55f) * 1.1f
                Matrix.setLookAtM(viewMatrix, 0, orbit, 2.35f, 4.6f, 0f, 1.15f, 0f, 0f, 1f, 0f)
            }
            GamePhase.INTRO_POOP -> {
                val t = (introTimer / 2.55f).coerceIn(0f, 1f)
                val camX = (3.4f * (1f - t)) + shakeX
                val camY = (2.3f + 2.1f * t) + shakeY
                val camZ = (3.2f + 4.4f * t)
                Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, playerX, 0.9f, -1.5f * t, 0f, 1f, 0f)
            }
            GamePhase.RUNNING, GamePhase.GAME_OVER -> {
                val camX = playerX * 0.45f + shakeX
                val camY = 4.4f + shakeY
                val camZ = 7.6f
                Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, playerX * 0.6f, 1.3f, -8.0f, 0f, 1f, 0f)
            }
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawRoadAndGround()
        drawScenery()

        if (phase == GamePhase.MENU_SHOWCASE) {
            // Animated cartoon idle main character facing the camera
            val idleBob = sin(menuAnimTime * 3.5f) * 0.06f
            drawShadow(0f, 0f, 0.95f)
            drawCharacter(
                x = 0f, y = idleBob, z = 0f,
                shirtR = 1.0f, shirtG = 0.62f, shirtB = 0.05f,
                pantsR = 0.12f, pantsG = 0.36f, pantsB = 0.88f,
                runPhase = menuAnimTime * 1.6f,
                isSquatting = false,
                slapProgress = 0f,
                isIdleWave = true
            )
            return
        }

        if (phase == GamePhase.INTRO_POOP || distanceMeters < 8f) {
            val poopZ = if (phase == GamePhase.INTRO_POOP) 0.42f else 0.42f + distanceMeters * 2f
            drawCartoonPoop(0f, poopZ)
        }

        // Main Character + ground shadow
        drawShadow(playerX, 0f, 0.95f)
        val flashRed = stumbleFlashTimer > 0f && ((stumbleFlashTimer * 18f).toInt() % 2 == 0)
        drawCharacter(
            x = playerX,
            y = playerY,
            z = 0f,
            shirtR = if (flashRed) 1.0f else 1.0f,
            shirtG = if (flashRed) 0.2f else 0.62f,
            shirtB = if (flashRed) 0.2f else 0.05f,
            pantsR = 0.12f, pantsG = 0.36f, pantsB = 0.88f,
            runPhase = runCycle,
            isSquatting = (phase == GamePhase.INTRO_POOP && introTimer < 2.15f),
            slapProgress = if (slapAnimTimer > 0f) 1f - (slapAnimTimer / 0.34f) else 0f
        )

        // Chasing Male NPC + ground shadow
        if (phase != GamePhase.INTRO_POOP || introTimer >= 0.60f) {
            drawShadow(chaserX, chaserZ, 0.95f)
            drawCharacter(
                x = chaserX,
                y = abs(sin(chaserRunCycle.toDouble())).toFloat() * 0.14f,
                z = chaserZ,
                shirtR = 0.88f, shirtG = 0.14f, shirtB = 0.14f,
                pantsR = 0.15f, pantsG = 0.15f, pantsB = 0.18f,
                runPhase = chaserRunCycle,
                isSquatting = false,
                slapProgress = 0f,
                isChaser = true
            )
        }

        // Pooled Obstacles (Red/White striped road barriers)
        for (o in obstaclePool) {
            if (!o.active) continue
            drawShadow(o.x, o.z, 1.4f)
            drawBox(o.x, 0.42f, o.z, 1.55f, 0.72f, 0.45f, 0.92f, 0.18f, 0.14f)
            drawBox(o.x, 0.56f, o.z, 1.60f, 0.18f, 0.48f, 0.96f, 0.96f, 0.96f)
        }

        // Pooled Pedestrians
        for (p in pedestrianPool) {
            if (!p.active) continue
            if (!p.isSlapped) {
                drawShadow(p.x, p.z, 0.9f)
                val bob = abs(sin(p.bobPhase.toDouble())).toFloat() * 0.06f
                drawCharacter(
                    x = p.x, y = p.y + bob, z = p.z,
                    shirtR = p.shirtR, shirtG = p.shirtG, shirtB = p.shirtB,
                    pantsR = p.pantsR, pantsG = p.pantsG, pantsB = p.pantsB,
                    runPhase = p.bobPhase * 0.5f,
                    isSquatting = false,
                    slapProgress = 0f,
                    hasHat = p.hasHat, hatR = p.hatR, hatG = p.hatG, hatB = p.hatB
                )
            } else {
                drawRotatedBox(p.x, p.y + 1.1f, p.z, 0.68f, 0.80f, 0.42f, p.rotX, p.rotY, p.rotZ, p.shirtR, p.shirtG, p.shirtB)
                drawRotatedBox(p.x, p.y + 1.7f, p.z, 0.50f, 0.50f, 0.50f, p.rotX, p.rotY, p.rotZ, 0.95f, 0.76f, 0.60f)
                drawRotatedBox(p.x, p.y + 0.5f, p.z, 0.56f, 0.65f, 0.34f, p.rotX, p.rotY, p.rotZ, p.pantsR, p.pantsG, p.pantsB)
            }
        }

        // Pooled Particles
        for (pt in particlePool) {
            if (!pt.active) continue
            val scale = pt.size * (pt.life / pt.maxLife)
            drawBox(pt.x, pt.y, pt.z, scale, scale, scale, pt.r, pt.g, pt.b)
        }
    }

    private fun drawShadow(x: Float, z: Float, size: Float) {
        drawBox(x, 0.005f, z, size, 0.01f, size, 0.12f, 0.13f, 0.16f)
    }

    private fun drawRoadAndGround() {
        drawBox(0f, -0.16f, -35f, 80f, 0.1f, 120f, 0.26f, 0.68f, 0.28f)
        drawBox(0f, -0.08f, -35f, 7.6f, 0.12f, 120f, 0.22f, 0.24f, 0.28f)
        drawBox(-4.5f, 0.02f, -35f, 1.4f, 0.18f, 120f, 0.74f, 0.74f, 0.76f)
        drawBox(4.5f, 0.02f, -35f, 1.4f, 0.18f, 120f, 0.74f, 0.74f, 0.76f)

        for (i in -3..18) {
            val z = -i * 6.0f + roadScrollZ
            drawBox(-1.1f, 0.0f, z, 0.14f, 0.03f, 2.4f, 0.98f, 0.92f, 0.34f)
            drawBox(1.1f, 0.0f, z, 0.14f, 0.03f, 2.4f, 0.98f, 0.92f, 0.34f)
        }
    }

    private fun drawScenery() {
        for (prop in sceneryPool) {
            when (prop.type) {
                1 -> {
                    drawBox(prop.x, 0.9f, prop.z, 0.42f, 1.8f, 0.42f, 0.45f, 0.28f, 0.14f)
                    drawBox(prop.x, 2.35f, prop.z, 1.75f, 1.65f, 1.75f, prop.r, prop.g, prop.b)
                }
                2 -> {
                    drawBox(prop.x, 2.2f, prop.z, 0.16f, 4.4f, 0.16f, 0.32f, 0.35f, 0.42f)
                    val armX = if (prop.x < 0) prop.x + 0.45f else prop.x - 0.45f
                    drawBox(armX, 4.35f, prop.z, 0.95f, 0.14f, 0.18f, 0.32f, 0.35f, 0.42f)
                    drawBox(armX, 4.20f, prop.z, 0.35f, 0.16f, 0.25f, 1.0f, 0.95f, 0.65f)
                }
                else -> {
                    drawBox(prop.x, prop.height / 2f, prop.z, prop.width, prop.height, prop.depth, prop.r, prop.g, prop.b)
                    drawBox(prop.x, prop.height + 0.15f, prop.z, prop.width + 0.2f, 0.3f, prop.depth + 0.2f, 0.24f, 0.27f, 0.34f)
                }
            }
        }
    }

    private fun drawCartoonPoop(x: Float, z: Float) {
        drawBox(x, 0.12f, z, 0.56f, 0.22f, 0.56f, 0.42f, 0.24f, 0.10f)
        drawBox(x, 0.30f, z, 0.38f, 0.18f, 0.38f, 0.46f, 0.27f, 0.12f)
        drawBox(x, 0.45f, z, 0.20f, 0.15f, 0.20f, 0.50f, 0.30f, 0.14f)
    }

    private fun drawCharacter(
        x: Float, y: Float, z: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        pantsR: Float, pantsG: Float, pantsB: Float,
        runPhase: Float,
        isSquatting: Boolean,
        slapProgress: Float,
        isChaser: Boolean = false,
        isIdleWave: Boolean = false,
        hasHat: Boolean = false,
        hatR: Float = 0.9f, hatG: Float = 0.2f, hatB: Float = 0.2f
    ) {
        val legSwing = if (isSquatting || isIdleWave) 0f else sin(runPhase.toDouble()).toFloat() * 38f
        val armSwing = if (isSquatting || isIdleWave) 0f else -legSwing * 0.9f
        val bodyDrop = if (isSquatting) -0.45f else 0f

        drawBox(x, y + 1.15f + bodyDrop, z, 0.68f, 0.76f, 0.40f, shirtR, shirtG, shirtB)
        drawBox(x, y + 1.82f + bodyDrop, z, 0.52f, 0.52f, 0.52f, 0.95f, 0.76f, 0.60f)
        if (hasHat) {
            drawBox(x, y + 2.12f + bodyDrop, z, 0.62f, 0.22f, 0.62f, hatR, hatG, hatB)
        } else {
            drawBox(x, y + 2.08f + bodyDrop, z, 0.55f, 0.16f, 0.55f, 0.12f, 0.10f, 0.10f)
        }

        val leftArmAngle = when {
            isIdleWave -> 10f
            isChaser -> -125f + sin(runPhase * 1.5f) * 20f
            else -> armSwing
        }
        drawLimb(x - 0.46f, y + 1.42f + bodyDrop, z, 0.22f, 0.64f, 0.22f, leftArmAngle, 0f, 0.95f, 0.76f, 0.60f)

        if (slapProgress > 0f) {
            val swingY = -70f + slapProgress * 165f
            drawLimb(x + 0.48f, y + 1.42f + bodyDrop, z - 0.15f, 0.26f, 0.85f, 0.26f, -85f, swingY, 1.0f, 0.80f, 0.55f)
        } else {
            val rightArmAngle = when {
                isIdleWave -> -145f + sin(runPhase * 3.5f) * 22f
                isChaser -> -125f - sin(runPhase * 1.5f) * 20f
                else -> -armSwing
            }
            drawLimb(x + 0.46f, y + 1.42f + bodyDrop, z, 0.22f, 0.64f, 0.22f, rightArmAngle, 0f, 0.95f, 0.76f, 0.60f)
        }

        if (isSquatting) {
            drawLimb(x - 0.24f, y + 0.52f, z - 0.12f, 0.26f, 0.55f, 0.26f, -55f, 0f, pantsR, pantsG, pantsB)
            drawLimb(x + 0.24f, y + 0.52f, z - 0.12f, 0.26f, 0.55f, 0.26f, -55f, 0f, pantsR, pantsG, pantsB)
        } else {
            drawLimb(x - 0.20f, y + 0.76f, z, 0.26f, 0.76f, 0.26f, legSwing, 0f, pantsR, pantsG, pantsB)
            drawLimb(x + 0.20f, y + 0.76f, z, 0.26f, 0.76f, 0.26f, -legSwing, 0f, pantsR, pantsG, pantsB)
        }
    }

    private fun drawLimb(
        pivotX: Float, pivotY: Float, pivotZ: Float,
        sx: Float, sy: Float, sz: Float,
        rotX: Float, rotY: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pivotX, pivotY, pivotZ)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, -sy * 0.5f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(r, g, b)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(r, g, b)
    }

    private fun drawRotatedBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        r: Float, g: Float, b: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        commitDraw(r, g, b)
    }

    private fun commitDraw(r: Float, g: Float, b: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uColor, r, g, b, 1.0f)
        cube.draw()
    }
}
