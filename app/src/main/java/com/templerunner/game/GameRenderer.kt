package com.templerunner.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class GameRenderer(
    private val engine: GameEngine
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private val textures = TextureFactory()

    private lateinit var boxMesh: Mesh
    private lateinit var floorBoxMesh: Mesh
    private lateinit var cylinderMesh: Mesh
    private lateinit var pyramidMesh: Mesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var lastFrameNanos: Long = 0L
    private var elapsedTime: Float = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        shader = ShaderProgram()
        textures.initTextures()

        boxMesh = Mesh.createBox(1f, 1f)
        floorBoxMesh = Mesh.createBox(1f, 2f)
        cylinderMesh = Mesh.createCylinder(12)
        pyramidMesh = Mesh.createPyramid()

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.2f, 155f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        elapsedTime += dt

        engine.update(dt)

        // Subtle sky/fog shift between warm jungle sunset and golden dusk as distance grows
        val cycle = (sin(engine.distance * 0.0025f) * 0.5f + 0.5f)
        val fogR = 0.22f + 0.14f * cycle
        val fogG = 0.18f + 0.11f * cycle
        val fogB = 0.14f + 0.05f * (1f - cycle)

        GLES20.glClearColor(fogR, fogG, fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        shader.use()

        // Dynamic chase camera
        val shake = engine.cameraShake
        val shakeX = if (shake > 0f) sin(elapsedTime * 58f) * shake * 0.35f else 0f
        val shakeY = if (shake > 0f) cos(elapsedTime * 49f) * shake * 0.25f else 0f

        val camX = engine.playerX * 0.58f + shakeX
        val camY = 4.6f + engine.playerY * 0.35f + shakeY
        val camZ = engine.playerZ + 7.2f

        val lookX = engine.playerX * 0.65f
        val lookY = 1.6f + engine.playerY * 0.28f
        val lookZ = engine.playerZ - 14.0f

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUniform3f(shader.uLightDir, 0.35f, 0.85f, 0.40f)
        GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(shader.uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(shader.uFogStart, 42f)
        GLES20.glUniform1f(shader.uFogEnd, 138f)

        synchronized(engine) {
            renderTrack()
            renderObstacles()
            renderCoins()
            renderPowerUps()
            renderPlayer()
            renderGuardian()
        }
    }

    private fun renderTrack() {
        val segLen = GameEngine.SEGMENT_LENGTH
        val trackW = 7.4f

        for (seg in engine.segments) {
            val midZ = seg.zStart - segLen * 0.5f

            if (!seg.isGap) {
                // Stone temple floor causeway
                drawMesh(
                    floorBoxMesh,
                    0f, -0.5f, midZ,
                    trackW, 1.0f, segLen,
                    0f, 0f, 0f,
                    1f, 1f, 1f, 1f,
                    textures.stoneFloorTex, 0f
                )
            } else {
                // Broken bridge edge lips + glowing dark abyss underneath
                drawMesh(
                    boxMesh,
                    0f, -0.5f, seg.zStart - 0.55f,
                    trackW, 1.0f, 1.1f,
                    0f, 0f, 0f,
                    0.82f, 0.74f, 0.62f, 1f,
                    textures.stoneFloorTex, 0f
                )
                drawMesh(
                    boxMesh,
                    0f, -0.5f, seg.zStart - segLen + 0.55f,
                    trackW, 1.0f, 1.1f,
                    0f, 0f, 0f,
                    0.82f, 0.74f, 0.62f, 1f,
                    textures.stoneFloorTex, 0f
                )
                // Glowing magma floor deep below chasm
                drawMesh(
                    boxMesh,
                    0f, -6.5f, midZ,
                    trackW + 2f, 0.5f, segLen,
                    0f, 0f, 0f,
                    0.55f, 0.14f, 0.05f, 1f,
                    0, 0.85f
                )
            }

            // Left & right temple stone curb walls
            for (side in intArrayOf(-1, 1)) {
                val wallX = side * (trackW * 0.5f + 0.45f)
                drawMesh(
                    boxMesh,
                    wallX, 0.55f, midZ,
                    0.9f, 2.2f, segLen,
                    0f, 0f, 0f,
                    0.92f, 0.88f, 0.80f, 1f,
                    textures.templeWallTex, 0f
                )

                // Ancient temple pillars + flickering torches
                if (seg.hasTorches) {
                    val pillarX = side * (trackW * 0.5f + 0.65f)
                    drawMesh(
                        cylinderMesh,
                        pillarX, 2.8f, midZ,
                        0.72f, 5.6f, 0.72f,
                        0f, 0f, 0f,
                        0.86f, 0.80f, 0.70f, 1f,
                        textures.templeWallTex, 0f
                    )
                    // Pillar stone cap
                    drawMesh(
                        boxMesh,
                        pillarX, 5.75f, midZ,
                        1.05f, 0.4f, 1.05f,
                        0f, 0f, 0f,
                        0.76f, 0.68f, 0.56f, 1f,
                        textures.templeWallTex, 0f
                    )
                    // Torch bowl & animated flickering flame
                    val flicker = 0.85f + 0.25f * sin(elapsedTime * 16f + seg.index * 1.7f + side)
                    drawMesh(
                        pyramidMesh,
                        pillarX - side * 0.35f, 3.6f + 0.12f * flicker, midZ,
                        0.42f * flicker, 0.85f * flicker, 0.42f * flicker,
                        0f, elapsedTime * 120f, 0f,
                        1.0f, 0.56f, 0.10f, 1f,
                        0, 1.0f
                    )
                }
            }

            // Grand overhead ruined temple gateway every few segments
            if (seg.hasOverheadArch) {
                drawMesh(
                    boxMesh,
                    0f, 6.2f, midZ,
                    trackW + 2.4f, 1.1f, 1.25f,
                    0f, 0f, 0f,
                    0.82f, 0.74f, 0.60f, 1f,
                    textures.templeWallTex, 0f
                )
            }
        }
    }

    private fun renderObstacles() {
        for (obs in engine.obstacles) {
            if (obs.hit) continue
            val x = obs.lane * GameEngine.LANE_WIDTH
            when (obs.type) {
                ObstacleType.LOW_BARRIER -> {
                    // Carved stone/timber low barrier (jump over)
                    drawMesh(
                        boxMesh,
                        x, 0.58f, obs.z,
                        1.95f, 1.15f, 0.75f,
                        0f, 0f, 0f,
                        1f, 0.92f, 0.82f, 1f,
                        textures.obstacleTex, 0f
                    )
                }
                ObstacleType.HIGH_ARCH -> {
                    // Overhead carved beam supported by two narrow posts (slide under)
                    drawMesh(
                        boxMesh,
                        x, 2.25f, obs.z,
                        2.05f, 1.85f, 0.85f,
                        0f, 0f, 0f,
                        1f, 0.88f, 0.76f, 1f,
                        textures.obstacleTex, 0f
                    )
                    // Side support struts
                    drawMesh(
                        boxMesh,
                        x - 0.95f, 1.1f, obs.z,
                        0.22f, 2.2f, 0.35f,
                        0f, 0f, 0f,
                        0.68f, 0.55f, 0.42f, 1f,
                        textures.templeWallTex, 0f
                    )
                    drawMesh(
                        boxMesh,
                        x + 0.95f, 1.1f, obs.z,
                        0.22f, 2.2f, 0.35f,
                        0f, 0f, 0f,
                        0.68f, 0.55f, 0.42f, 1f,
                        textures.templeWallTex, 0f
                    )
                }
                ObstacleType.PILLAR_BLOCK -> {
                    // Tall carved temple totem pillar (dodge left/right)
                    drawMesh(
                        boxMesh,
                        x, 1.75f, obs.z,
                        1.65f, 3.5f, 1.35f,
                        0f, 0f, 0f,
                        0.95f, 0.82f, 0.68f, 1f,
                        textures.templeWallTex, 0f
                    )
                    // Glowing warning rune on front of pillar
                    drawMesh(
                        boxMesh,
                        x, 1.85f, obs.z + 0.70f,
                        0.72f, 0.72f, 0.08f,
                        0f, 0f, 45f,
                        0.95f, 0.28f, 0.14f, 1f,
                        0, 0.75f
                    )
                }
            }
        }
    }

    private fun renderCoins() {
        val spin = elapsedTime * 190f
        for (coin in engine.coins) {
            if (coin.collected) continue
            val bob = sin(elapsedTime * 5f + coin.z * 0.4f) * 0.12f
            drawMesh(
                cylinderMesh,
                coin.x, coin.y + bob, coin.z,
                0.72f, 0.14f, 0.72f,
                90f, spin + coin.z * 12f, 0f,
                1.0f, 0.85f, 0.20f, 1f,
                textures.goldTex, 0.45f
            )
        }
    }

    private fun renderPowerUps() {
        val spin = elapsedTime * 140f
        for (pu in engine.powerUps) {
            if (pu.collected) continue
            val x = pu.lane * GameEngine.LANE_WIDTH
            val bob = sin(elapsedTime * 4.5f) * 0.18f
            when (pu.type) {
                PowerUpType.MAGNET -> {
                    // Glowing crimson-gold magnet core
                    drawMesh(
                        boxMesh,
                        x, pu.y + bob, pu.z,
                        0.85f, 0.85f, 0.85f,
                        spin * 0.5f, spin, 25f,
                        0.96f, 0.22f, 0.26f, 1f,
                        0, 0.85f
                    )
                }
                PowerUpType.SHIELD -> {
                    // Glowing cyan energy crystal shield
                    drawMesh(
                        pyramidMesh,
                        x, pu.y + bob, pu.z,
                        0.95f, 1.15f, 0.95f,
                        0f, spin, 0f,
                        0.20f, 0.84f, 1.0f, 1f,
                        0, 0.92f
                    )
                }
            }
        }
    }

    private fun renderPlayer() {
        // Blink briefly when invincible after shield shatter
        if (engine.invincibilityTimer > 0f && ((elapsedTime * 18f).toInt() % 2 == 0)) {
            return
        }

        val px = engine.playerX
        val py = engine.playerY
        val pz = engine.playerZ
        val swing = sin(engine.runAnimTime)
        val bob = if (!engine.isJumping && !engine.isSliding) kotlin.math.abs(cos(engine.runAnimTime)) * 0.12f else 0f

        val slideScaleY = if (engine.isSliding) 0.52f else 1.0f
        val leanX = if (engine.isSliding) -52f else if (engine.isJumping) 14f else 8f
        val baseY = py + bob

        // Legs
        val legSwing = if (engine.isJumping) 28f else if (engine.isSliding) -10f else swing * 38f
        drawMesh(
            boxMesh,
            px - 0.18f, baseY + 0.42f * slideScaleY, pz,
            0.22f, 0.78f * slideScaleY, 0.24f,
            legSwing, 0f, engine.laneTilt * 0.4f,
            0.22f, 0.28f, 0.36f, 1f,
            0, 0f
        )
        drawMesh(
            boxMesh,
            px + 0.18f, baseY + 0.42f * slideScaleY, pz,
            0.22f, 0.78f * slideScaleY, 0.24f,
            -legSwing, 0f, engine.laneTilt * 0.4f,
            0.22f, 0.28f, 0.36f, 1f,
            0, 0f
        )

        // Torso (explorer khaki jacket)
        val torsoY = baseY + (if (engine.isSliding) 0.65f else 1.15f)
        drawMesh(
            boxMesh,
            px, torsoY, pz,
            0.58f, 0.76f * slideScaleY, 0.34f,
            leanX, 0f, engine.laneTilt,
            0.84f, 0.68f, 0.44f, 1f,
            0, 0f
        )

        // Explorer backpack
        drawMesh(
            boxMesh,
            px, torsoY + 0.04f, pz + 0.24f,
            0.42f, 0.52f * slideScaleY, 0.20f,
            leanX, 0f, engine.laneTilt,
            0.46f, 0.28f, 0.14f, 1f,
            0, 0f
        )

        // Arms
        val armSwing = if (engine.isJumping) -45f else -swing * 40f
        drawMesh(
            boxMesh,
            px - 0.42f, torsoY, pz,
            0.18f, 0.64f * slideScaleY, 0.20f,
            armSwing, 0f, engine.laneTilt,
            0.88f, 0.72f, 0.54f, 1f,
            0, 0f
        )
        drawMesh(
            boxMesh,
            px + 0.42f, torsoY, pz,
            0.18f, 0.64f * slideScaleY, 0.20f,
            -armSwing, 0f, engine.laneTilt,
            0.88f, 0.72f, 0.54f, 1f,
            0, 0f
        )

        // Head
        val headY = baseY + (if (engine.isSliding) 0.98f else 1.76f)
        drawMesh(
            boxMesh,
            px, headY, pz,
            0.42f, 0.42f, 0.42f,
            0f, 0f, engine.laneTilt * 0.5f,
            0.92f, 0.76f, 0.60f, 1f,
            0, 0f
        )

        // Explorer Hat brim & crown
        drawMesh(
            boxMesh,
            px, headY + 0.22f, pz,
            0.66f, 0.08f, 0.66f,
            0f, 0f, engine.laneTilt * 0.5f,
            0.38f, 0.24f, 0.12f, 1f,
            0, 0f
        )
        drawMesh(
            boxMesh,
            px, headY + 0.34f, pz,
            0.44f, 0.22f, 0.44f,
            0f, 0f, engine.laneTilt * 0.5f,
            0.34f, 0.20f, 0.10f, 1f,
            0, 0f
        )

        // Active Shield Energy Ring
        if (engine.shieldTimer > 0f) {
            drawMesh(
                cylinderMesh,
                px, baseY + 1.0f, pz,
                1.45f, 0.12f, 1.45f,
                20f, elapsedTime * 220f, 15f,
                0.22f, 0.86f, 1.0f, 1f,
                0, 0.95f
            )
        }

        // Active Magnet Halo
        if (engine.magnetTimer > 0f) {
            drawMesh(
                boxMesh,
                px, headY + 0.62f, pz,
                0.32f, 0.32f, 0.32f,
                elapsedTime * 150f, elapsedTime * 200f, 0f,
                1.0f, 0.25f, 0.28f, 1f,
                0, 0.95f
            )
        }
    }

    private fun renderGuardian() {
        if (engine.guardianDistance > 11.5f) return
        val gx = engine.playerX * 0.85f
        val gz = engine.playerZ + engine.guardianDistance
        val stride = kotlin.math.abs(sin(engine.runAnimTime * 0.9f)) * 0.3f

        // Dark temple guardian body
        drawMesh(
            boxMesh,
            gx, 1.35f + stride, gz,
            1.45f, 1.95f, 1.15f,
            10f, 0f, 0f,
            0.12f, 0.10f, 0.12f, 1f,
            0, 0.05f
        )
        // Glowing red demon eyes
        drawMesh(
            boxMesh,
            gx - 0.32f, 1.95f + stride, gz - 0.58f,
            0.22f, 0.16f, 0.10f,
            0f, 0f, 0f,
            1.0f, 0.12f, 0.08f, 1f,
            0, 1.0f
        )
        drawMesh(
            boxMesh,
            gx + 0.32f, 1.95f + stride, gz - 0.58f,
            0.22f, 0.16f, 0.10f,
            0f, 0f, 0f,
            1.0f, 0.12f, 0.08f, 1f,
            0, 1.0f
        )
    }

    private fun drawMesh(
        mesh: Mesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        r: Float, g: Float, b: Float, a: Float,
        textureId: Int,
        emissive: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uMVPMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uColor, r, g, b, a)
        GLES20.glUniform1f(shader.uEmissive, emissive)

        if (textureId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1i(shader.uTexture, 0)
            GLES20.glUniform1f(shader.uUseTexture, 1f)
        } else {
            GLES20.glUniform1f(shader.uUseTexture, 0f)
        }

        mesh.draw(shader)
    }
}
