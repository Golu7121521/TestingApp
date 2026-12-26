package com.templerunner.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.random.Random

class TextureFactory {
    var stoneFloorTex: Int = 0
    var templeWallTex: Int = 0
    var obstacleTex: Int = 0
    var goldTex: Int = 0

    fun initTextures() {
        stoneFloorTex = uploadBitmap(createStoneFloorBitmap())
        templeWallTex = uploadBitmap(createTempleWallBitmap())
        obstacleTex = uploadBitmap(createObstacleBitmap())
        goldTex = uploadBitmap(createGoldBitmap())
    }

    private fun uploadBitmap(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return ids[0]
    }

    private fun createStoneFloorBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(42)

        // Base sandstone color
        c.drawColor(Color.rgb(154, 134, 102))

        // Stone slabs in 3-lane rhythm
        val rows = 4
        val cols = 3
        val rw = size / cols
        val rh = size / rows
        for (r in 0 until rows) {
            for (col in 0 until cols) {
                val shade = rng.nextInt(-18, 18)
                p.color = Color.rgb(
                    (156 + shade).coerceIn(90, 210),
                    (136 + shade).coerceIn(80, 195),
                    (104 + shade).coerceIn(60, 165)
                )
                c.drawRect(
                    (col * rw + 4).toFloat(),
                    (r * rh + 4).toFloat(),
                    ((col + 1) * rw - 4).toFloat(),
                    ((r + 1) * rh - 4).toFloat(),
                    p
                )
            }
        }

        // Mortar lines & lane guides
        p.color = Color.rgb(74, 62, 46)
        p.strokeWidth = 5f
        for (i in 0..cols) {
            val x = (i * rw).toFloat()
            c.drawLine(x, 0f, x, size.toFloat(), p)
        }
        for (j in 0..rows) {
            val y = (j * rh).toFloat()
            c.drawLine(0f, y, size.toFloat(), y, p)
        }

        // Subtle moss specks and weathered grain
        for (i in 0 until 260) {
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            p.color = if (i % 6 == 0) {
                Color.argb(110, 68, 108, 52)
            } else {
                Color.argb(65, 92, 78, 56)
            }
            c.drawCircle(x, y, rng.nextFloat() * 3.5f + 1f, p)
        }
        return bmp
    }

    private fun createTempleWallBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(99)

        c.drawColor(Color.rgb(82, 72, 58))
        val rows = 8
        val rh = size / rows
        for (r in 0 until rows) {
            val offset = if (r % 2 == 0) 0 else 32
            for (x in -32 until size step 64) {
                val shade = rng.nextInt(-16, 16)
                p.color = Color.rgb(
                    (118 + shade).coerceIn(70, 170),
                    (104 + shade).coerceIn(60, 155),
                    (82 + shade).coerceIn(50, 130)
                )
                c.drawRect(
                    (x + offset + 3).toFloat(),
                    (r * rh + 3).toFloat(),
                    (x + offset + 61).toFloat(),
                    ((r + 1) * rh - 3).toFloat(),
                    p
                )
            }
        }
        // Jungle moss patches along crevices
        for (i in 0 until 120) {
            p.color = Color.argb(120, 56, 98, 44)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 5f + 1.5f, p)
        }
        return bmp
    }

    private fun createObstacleBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(123)

        // Carved dark temple timber / basalt
        c.drawColor(Color.rgb(112, 66, 36))
        for (y in 0 until size step 8) {
            val d = rng.nextInt(-14, 14)
            p.color = Color.rgb((116 + d).coerceIn(60, 165), (68 + d).coerceIn(35, 110), (36 + d).coerceIn(20, 70))
            c.drawRect(0f, y.toFloat(), size.toFloat(), (y + 8).toFloat(), p)
        }

        // Ancient gold-red carved bands for clear high-speed visibility
        p.color = Color.rgb(218, 164, 48)
        c.drawRect(0f, 18f, size.toFloat(), 36f, p)
        c.drawRect(0f, (size - 36).toFloat(), size.toFloat(), (size - 18).toFloat(), p)

        p.color = Color.rgb(176, 48, 34)
        for (x in 16 until size step 48) {
            c.drawRect(x.toFloat(), 96f, (x + 24).toFloat(), 160f, p)
        }
        return bmp
    }

    private fun createGoldBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()

        c.drawColor(Color.rgb(245, 198, 52))
        p.color = Color.rgb(255, 232, 128)
        c.drawCircle(size * 0.42f, size * 0.42f, size * 0.28f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 8f
        p.color = Color.rgb(198, 140, 22)
        c.drawCircle(size * 0.5f, size * 0.5f, size * 0.42f, p)
        return bmp
    }
}
