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
 * Full 3D Endless Runner Renderer (OpenGL ES 2.0):
 * - Phase 1 (INTRO_POOP): Main character squats doing cartoon poop animation with stink particles;
 *   Chaser runs in from behind, plays his custom 5s MP3 voice, and starts chasing.
 * - Phase 2 (RUNNING): 3-lane track (Left, Center, Right). Main character sprints forward,
 *   delivers hard slaps to people in his lane, plays 1 of 4-5 custom 3s MP3 voices,
 *   and launches slapped people spinning far away through the 3D air.
 */
class GameRenderer(
    private val listener: GameEventListener
) : GLSurfaceView.Renderer {

    interface GameEventListener {
        fun onIntroPoopStarted()
        fun onChaserShout()
        fun onSlapHit(totalSlaps: Int, distanceMeters: Int)
        fun onHudUpdate(totalSlaps: Int, distanceMeters: Int)
    }

    enum class GamePhase {
        INTRO_POOP,
        RUNNING
    }

    companion object {
        val LANE_X = floatArrayOf(-2.2f, 0.0f, 2.2f)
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

    private var phase = GamePhase.INTRO_POOP
    private var lastFrameNs = 0L
    private var introTimer = 0f
    private var chaserShoutTriggeredInIntro = false
    private var chaserPeriodicShoutTimer = 0f

    @Volatile
    private var targetLane = 1 // 0=Left, 1=Center, 2=Right
    private var playerX = 0f
    private var playerY = 0f
    private var runCycle = 0f
    private var slapAnimTimer = 0f
    private var runSpeed = 13.5f
    private var distanceMeters = 0f
    private var slapCount = 0
    private var hudUpdateAccumulator = 0f

    private var chaserX = 0f
    private var chaserZ = 10.5f
    private var chaserRunCycle = 0f

    private var shakeTimer = 0f

    private var roadScrollZ = 0f
    private var nextPedestrianZ = -18f

    private val pedestrians = mutableListOf<Pedestrian>()
    private val particles = mutableListOf<Particle>()
    private val scenery = mutableListOf<SceneryProp>()

    private val shirtColors = arrayOf(
        floatArrayOf(0.15f, 0.72f, 0.35f),
        floatArrayOf(0.65f, 0.25f, 0.85f),
        floatArrayOf(0.10f, 0.68f, 0.88f),
        floatArrayOf(0.95f, 0.32f, 0.55f),
        floatArrayOf(0.92f, 0.92f, 0.94f),
        floatArrayOf(0.18f, 0.80f, 0.65f)
    )

    fun moveLeft() {
        if (phase == GamePhase.RUNNING && targetLane > 0) {
            targetLane--
        }
    }

    fun moveRight() {
        if (phase == GamePhase.RUNNING && targetLane < 2) {
            targetLane++
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.52f, 0.78f, 0.96f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)

        shader = ShaderProgram()
        cube = CubeMesh()

        resetGame()
    }

    private fun resetGame() {
        phase = GamePhase.INTRO_POOP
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
        roadScrollZ = 0f
        nextPedestrianZ = -20f
        lastFrameNs = System.nanoTime()

        pedestrians.clear()
        particles.clear()
        scenery.clear()

        for (i in 0 until 24) {
            val z = -i * 6.5f + 12f
            spawnSceneryPair(z)
        }

        for (i in 0 until 8) {
            spawnPedestrianWave(nextPedestrianZ)
            nextPedestrianZ -= Random.nextFloat() * 5.5f + 8.5f
        }

        listener.onIntroPoopStarted()
    }

    private fun spawnSceneryPair(z: Float) {
        val leftTree = Random.nextFloat() < 0.35f
        val rightTree = Random.nextFloat() < 0.35f
        scenery.add(
            if (leftTree) {
                SceneryProp(-6.2f, z, 1.2f, 3.2f, 1.2f, 0.18f, 0.65f, 0.25f, isTree = true)
            } else {
                val h = Random.nextFloat() * 5.5f + 3.5f
                SceneryProp(
                    -8.2f, z, 3.6f, h, 4.6f,
                    0.75f + Random.nextFloat() * 0.2f,
                    0.55f + Random.nextFloat() * 0.3f,
                    0.45f + Random.nextFloat() * 0.35f
                )
            }
        )
        scenery.add(
            if (rightTree) {
                SceneryProp(6.2f, z, 1.2f, 3.2f, 1.2f, 0.18f, 0.65f, 0.25f, isTree = true)
            } else {
                val h = Random.nextFloat() * 5.5f + 3.5f
                SceneryProp(
                    8.2f, z, 3.6f, h, 4.6f,
                    0.55f + Random.nextFloat() * 0.35f,
                    0.65f + Random.nextFloat() * 0.25f,
                    0.75f + Random.nextFloat() * 0.2f
                )
            }
        )
    }

    private fun spawnPedestrianWave(z: Float) {
        val count = if (Random.nextFloat() < 0.45f) 2 else 1
        val lanes = mutableListOf(0, 1, 2).shuffled()
        for (i in 0 until count) {
            val lane = lanes[i]
            val c = shirtColors[Random.nextInt(shirtColors.size)]
            pedestrians.add(
                Pedestrian(
                    lane = lane,
                    x = LANE_X[lane],
                    y = 0f,
                    z = z - i * 1.4f,
                    shirtR = c[0],
                    shirtG = c[1],
                    shirtB = c[2],
                    pantsR = 0.18f,
                    pantsG = 0.22f,
                    pantsB = 0.32f,
                    bobPhase = Random.nextFloat() * 6.28f
                )
            )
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
        if (shakeTimer > 0f) {
            shakeTimer = maxOf(0f, shakeTimer - dt)
        }

        when (phase) {
            GamePhase.INTRO_POOP -> updateIntro(dt)
            GamePhase.RUNNING -> updateRunning(dt)
        }

        updateParticles(dt)
    }

    private fun updateIntro(dt: Float) {
        introTimer += dt

        if (introTimer < 2.2f && Random.nextFloat() < dt * 10f) {
            particles.add(
                Particle(
                    x = playerX + (Random.nextFloat() - 0.5f) * 0.45f,
                    y = 0.35f,
                    z = 0.35f + (Random.nextFloat() - 0.5f) * 0.25f,
                    vx = (Random.nextFloat() - 0.5f) * 0.6f,
                    vy = 1.2f + Random.nextFloat() * 0.8f,
                    vz = (Random.nextFloat() - 0.5f) * 0.5f,
                    r = 0.65f, g = 0.82f, b = 0.22f,
                    size = 0.22f,
                    life = 0.9f,
                    maxLife = 0.9f
                )
            )
        }

        if (introTimer >= 0.85f && !chaserShoutTriggeredInIntro) {
            chaserShoutTriggeredInIntro = true
            listener.onChaserShout()
        }

        if (introTimer >= 0.85f) {
            chaserRunCycle += dt * 13f
            chaserZ = maxOf(3.8f, chaserZ - dt * 6.5f)
        }

        if (introTimer >= 2.25f && introTimer < 2.65f) {
            val jumpT = (introTimer - 2.25f) / 0.40f
            playerY = sin(jumpT * PI).toFloat() * 0.95f
        } else {
            playerY = 0f
        }

        if (introTimer >= 2.65f) {
            phase = GamePhase.RUNNING
            chaserZ = 4.2f
            chaserPeriodicShoutTimer = 0f
        }
    }

    private fun updateRunning(dt: Float) {
        runSpeed = minOf(23.0f, runSpeed + dt * 0.14f)
        val dz = runSpeed * dt
        distanceMeters += dz * 0.5f
        roadScrollZ = (roadScrollZ + dz) % 6.0f

        runCycle += dt * (runSpeed * 0.95f)
        chaserRunCycle += dt * (runSpeed * 1.05f)

        val targetX = LANE_X[targetLane]
        playerX += (targetX - playerX) * minOf(1f, dt * 14f)
        playerY = abs(sin(runCycle.toDouble())).toFloat() * 0.14f

        chaserX += (playerX - chaserX) * minOf(1f, dt * 4.5f)
        chaserZ = 4.1f + sin(runCycle * 0.25f) * 0.45f

        chaserPeriodicShoutTimer += dt
        if (chaserPeriodicShoutTimer >= 14.0f) {
            chaserPeriodicShoutTimer = 0f
            listener.onChaserShout()
        }

        if (slapAnimTimer > 0f) {
            slapAnimTimer = maxOf(0f, slapAnimTimer - dt)
        }

        for (prop in scenery) {
            prop.z += dz
            if (prop.z > 14f) {
                prop.z -= 24 * 6.5f
            }
        }

        val iterator = pedestrians.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            if (!p.isSlapped) {
                p.z += dz
                p.bobPhase += dt * 4.5f

                if (abs(p.z - 0.0f) < 1.35f && abs(p.x - playerX) < 1.15f) {
                    triggerSlap(p)
                }

                if (p.z > 12f) {
                    iterator.remove()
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
                    iterator.remove()
                }
            }
        }

        val farthestZ = pedestrians.filter { !it.isSlapped }.minOfOrNull { it.z } ?: -10f
        if (farthestZ > -72f) {
            spawnPedestrianWave(farthestZ - (Random.nextFloat() * 4.5f + 8.0f))
        }

        hudUpdateAccumulator += dt
        if (hudUpdateAccumulator >= 0.15f) {
            hudUpdateAccumulator = 0f
            listener.onHudUpdate(slapCount, distanceMeters.toInt())
        }
    }

    private fun triggerSlap(p: Pedestrian) {
        p.isSlapped = true
        slapAnimTimer = 0.34f
        shakeTimer = 0.22f
        slapCount++

        val sideDir = if (p.lane == 0) -1f else if (p.lane == 2) 1f else if (Random.nextBoolean()) 1f else -1f
        p.vx = sideDir * (12f + Random.nextFloat() * 8f)
        p.vy = 11.5f + Random.nextFloat() * 5.0f
        p.vz = -22f - Random.nextFloat() * 10f
        p.vRotX = 480f + Random.nextFloat() * 300f
        p.vRotY = 520f + Random.nextFloat() * 320f
        p.vRotZ = sideDir * (600f + Random.nextFloat() * 300f)

        for (i in 0 until 14) {
            val angle = Random.nextFloat() * 6.283f
            val spd = 3.5f + Random.nextFloat() * 6.0f
            particles.add(
                Particle(
                    x = p.x,
                    y = 1.25f,
                    z = p.z,
                    vx = cos(angle) * spd,
                    vy = 2.0f + Random.nextFloat() * 5.5f,
                    vz = sin(angle) * spd - 3.0f,
                    r = 1.0f,
                    g = if (i % 2 == 0) 0.85f else 0.35f,
                    b = 0.08f,
                    size = 0.22f + Random.nextFloat() * 0.14f,
                    life = 0.55f,
                    maxLife = 0.55f
                )
            )
        }

        listener.onSlapHit(slapCount, distanceMeters.toInt())
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val pt = it.next()
            pt.life -= dt
            if (pt.life <= 0f) {
                it.remove()
            } else {
                pt.x += pt.vx * dt
                pt.y += pt.vy * dt
                pt.z += pt.vz * dt
                pt.vy -= 4.5f * dt
            }
        }
    }

    private fun render() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        shader.use()
        cube.bind(shader)

        GLES20.glUniform3f(shader.uLightDir, 0.45f, 0.85f, 0.35f)
        GLES20.glUniform3f(shader.uFogColor, 0.52f, 0.78f, 0.96f)

        val shakeX = if (shakeTimer > 0f) (Random.nextFloat() - 0.5f) * 0.28f else 0f
        val shakeY = if (shakeTimer > 0f) (Random.nextFloat() - 0.5f) * 0.24f else 0f

        if (phase == GamePhase.INTRO_POOP) {
            val t = (introTimer / 2.65f).coerceIn(0f, 1f)
            val camX = (3.4f * (1f - t)) + shakeX
            val camY = (2.3f + 2.1f * t) + shakeY
            val camZ = (3.2f + 4.3f * t)
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, playerX, 0.9f, -1.5f * t, 0f, 1f, 0f)
        } else {
            val camX = playerX * 0.45f + shakeX
            val camY = 4.4f + shakeY
            val camZ = 7.6f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, playerX * 0.6f, 1.3f, -8.0f, 0f, 1f, 0f)
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawRoadAndGround()
        drawScenery()

        if (phase == GamePhase.INTRO_POOP || distanceMeters < 8f) {
            val poopZ = if (phase == GamePhase.INTRO_POOP) 0.42f else 0.42f + distanceMeters * 2f
            drawCartoonPoop(0f, poopZ)
        }

        drawCharacter(
            x = playerX,
            y = playerY,
            z = 0f,
            shirtR = 1.0f, shirtG = 0.62f, shirtB = 0.05f,
            pantsR = 0.12f, pantsG = 0.36f, pantsB = 0.88f,
            runPhase = runCycle,
            isSquatting = (phase == GamePhase.INTRO_POOP && introTimer < 2.25f),
            slapProgress = if (slapAnimTimer > 0f) 1f - (slapAnimTimer / 0.34f) else 0f
        )

        if (phase == GamePhase.RUNNING || introTimer >= 0.65f) {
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

        for (p in pedestrians) {
            drawPedestrian(p)
        }

        for (pt in particles) {
            val scale = pt.size * (pt.life / pt.maxLife)
            drawBox(pt.x, pt.y, pt.z, scale, scale, scale, pt.r, pt.g, pt.b)
        }
    }

    private fun drawRoadAndGround() {
        drawBox(0f, -0.16f, -35f, 80f, 0.1f, 120f, 0.28f, 0.66f, 0.28f)
        drawBox(0f, -0.08f, -35f, 7.6f, 0.12f, 120f, 0.22f, 0.24f, 0.28f)
        drawBox(-4.5f, 0.02f, -35f, 1.4f, 0.18f, 120f, 0.72f, 0.72f, 0.74f)
        drawBox(4.5f, 0.02f, -35f, 1.4f, 0.18f, 120f, 0.72f, 0.72f, 0.74f)

        for (i in -3..18) {
            val z = -i * 6.0f + roadScrollZ
            drawBox(-1.1f, 0.0f, z, 0.14f, 0.03f, 2.4f, 0.96f, 0.92f, 0.35f)
            drawBox(1.1f, 0.0f, z, 0.14f, 0.03f, 2.4f, 0.96f, 0.92f, 0.35f)
        }
    }

    private fun drawScenery() {
        for (prop in scenery) {
            if (prop.isTree) {
                drawBox(prop.x, 0.9f, prop.z, 0.42f, 1.8f, 0.42f, 0.45f, 0.28f, 0.14f)
                drawBox(prop.x, 2.3f, prop.z, 1.7f, 1.6f, 1.7f, prop.r, prop.g, prop.b)
            } else {
                drawBox(prop.x, prop.height / 2f, prop.z, prop.width, prop.height, prop.depth, prop.r, prop.g, prop.b)
                drawBox(prop.x, prop.height + 0.15f, prop.z, prop.width + 0.2f, 0.3f, prop.depth + 0.2f, 0.25f, 0.28f, 0.34f)
            }
        }
    }

    private fun drawCartoonPoop(x: Float, z: Float) {
        drawBox(x, 0.12f, z, 0.56f, 0.22f, 0.56f, 0.42f, 0.24f, 0.10f)
        drawBox(x, 0.30f, z, 0.38f, 0.18f, 0.38f, 0.46f, 0.27f, 0.12f)
        drawBox(x, 0.45f, z, 0.20f, 0.15f, 0.20f, 0.50f, 0.30f, 0.14f)
    }

    private fun drawCharacter(
        x: Float,
        y: Float,
        z: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        pantsR: Float, pantsG: Float, pantsB: Float,
        runPhase: Float,
        isSquatting: Boolean,
        slapProgress: Float,
        isChaser: Boolean = false
    ) {
        val legSwing = if (isSquatting) 0f else sin(runPhase.toDouble()).toFloat() * 38f
        val armSwing = if (isSquatting) 0f else -legSwing * 0.9f
        val bodyDrop = if (isSquatting) -0.45f else 0f

        drawBox(x, y + 1.15f + bodyDrop, z, 0.68f, 0.76f, 0.40f, shirtR, shirtG, shirtB)
        drawBox(x, y + 1.82f + bodyDrop, z, 0.52f, 0.52f, 0.52f, 0.95f, 0.76f, 0.60f)
        drawBox(x, y + 2.08f + bodyDrop, z, 0.55f, 0.16f, 0.55f, 0.12f, 0.10f, 0.10f)

        val leftArmAngle = if (isChaser) -125f + sin(runPhase * 1.5f) * 20f else armSwing
        drawLimb(x - 0.46f, y + 1.42f + bodyDrop, z, 0.22f, 0.64f, 0.22f, leftArmAngle, 0f, 0.95f, 0.76f, 0.60f)

        if (slapProgress > 0f) {
            val swingY = -70f + slapProgress * 165f
            drawLimb(x + 0.48f, y + 1.42f + bodyDrop, z - 0.15f, 0.26f, 0.85f, 0.26f, -85f, swingY, 1.0f, 0.80f, 0.55f)
        } else {
            val rightArmAngle = if (isChaser) -125f - sin(runPhase * 1.5f) * 20f else -armSwing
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

    private fun drawPedestrian(p: Pedestrian) {
        if (!p.isSlapped) {
            val bob = abs(sin(p.bobPhase.toDouble())).toFloat() * 0.06f
            drawCharacter(
                x = p.x,
                y = p.y + bob,
                z = p.z,
                shirtR = p.shirtR, shirtG = p.shirtG, shirtB = p.shirtB,
                pantsR = p.pantsR, pantsG = p.pantsG, pantsB = p.pantsB,
                runPhase = p.bobPhase * 0.5f,
                isSquatting = false,
                slapProgress = 0f
            )
        } else {
            drawRotatedBox(p.x, p.y + 1.1f, p.z, 0.68f, 0.80f, 0.42f, p.rotX, p.rotY, p.rotZ, p.shirtR, p.shirtG, p.shirtB)
            drawRotatedBox(p.x, p.y + 1.7f, p.z, 0.50f, 0.50f, 0.50f, p.rotX, p.rotY, p.rotZ, 0.95f, 0.76f, 0.60f)
            drawRotatedBox(p.x, p.y + 0.5f, p.z, 0.56f, 0.65f, 0.34f, p.rotX, p.rotY, p.rotZ, p.pantsR, p.pantsG, p.pantsB)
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
