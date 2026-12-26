package com.templerunner.game

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(vertices: FloatArray) {
    private val vertexBuffer: FloatBuffer
    private val vertexCount: Int = vertices.size / 8

    init {
        val bb = ByteBuffer.allocateDirect(vertices.size * 4)
        bb.order(ByteOrder.nativeOrder())
        vertexBuffer = bb.asFloatBuffer()
        vertexBuffer.put(vertices)
        vertexBuffer.position(0)
    }

    fun draw(shader: ShaderProgram) {
        val stride = 8 * 4

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        vertexBuffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.aTexCoord)
        GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    companion object {
        fun createBox(uTile: Float = 1f, vTile: Float = 1f): Mesh {
            val h = 0.5f
            val data = floatArrayOf(
                // Front (+Z)
                -h, -h,  h,   0f,  0f,  1f,   0f, vTile,
                 h, -h,  h,   0f,  0f,  1f,   uTile, vTile,
                 h,  h,  h,   0f,  0f,  1f,   uTile, 0f,
                -h, -h,  h,   0f,  0f,  1f,   0f, vTile,
                 h,  h,  h,   0f,  0f,  1f,   uTile, 0f,
                -h,  h,  h,   0f,  0f,  1f,   0f, 0f,

                // Back (-Z)
                 h, -h, -h,   0f,  0f, -1f,   0f, vTile,
                -h, -h, -h,   0f,  0f, -1f,   uTile, vTile,
                -h,  h, -h,   0f,  0f, -1f,   uTile, 0f,
                 h, -h, -h,   0f,  0f, -1f,   0f, vTile,
                -h,  h, -h,   0f,  0f, -1f,   uTile, 0f,
                 h,  h, -h,   0f,  0f, -1f,   0f, 0f,

                // Left (-X)
                -h, -h, -h,  -1f,  0f,  0f,   0f, vTile,
                -h, -h,  h,  -1f,  0f,  0f,   uTile, vTile,
                -h,  h,  h,  -1f,  0f,  0f,   uTile, 0f,
                -h, -h, -h,  -1f,  0f,  0f,   0f, vTile,
                -h,  h,  h,  -1f,  0f,  0f,   uTile, 0f,
                -h,  h, -h,  -1f,  0f,  0f,   0f, 0f,

                // Right (+X)
                 h, -h,  h,   1f,  0f,  0f,   0f, vTile,
                 h, -h, -h,   1f,  0f,  0f,   uTile, vTile,
                 h,  h, -h,   1f,  0f,  0f,   uTile, 0f,
                 h, -h,  h,   1f,  0f,  0f,   0f, vTile,
                 h,  h, -h,   1f,  0f,  0f,   uTile, 0f,
                 h,  h,  h,   1f,  0f,  0f,   0f, 0f,

                // Top (+Y)
                -h,  h,  h,   0f,  1f,  0f,   0f, vTile,
                 h,  h,  h,   0f,  1f,  0f,   uTile, vTile,
                 h,  h, -h,   0f,  1f,  0f,   uTile, 0f,
                -h,  h,  h,   0f,  1f,  0f,   0f, vTile,
                 h,  h, -h,   0f,  1f,  0f,   uTile, 0f,
                -h,  h, -h,   0f,  1f,  0f,   0f, 0f,

                // Bottom (-Y)
                -h, -h, -h,   0f, -1f,  0f,   0f, vTile,
                 h, -h, -h,   0f, -1f,  0f,   uTile, vTile,
                 h, -h,  h,   0f, -1f,  0f,   uTile, 0f,
                -h, -h, -h,   0f, -1f,  0f,   0f, vTile,
                 h, -h,  h,   0f, -1f,  0f,   uTile, 0f,
                -h, -h,  h,   0f, -1f,  0f,   0f, 0f
            )
            return Mesh(data)
        }

        fun createCylinder(segments: Int = 12): Mesh {
            val list = ArrayList<Float>(segments * 12 * 8)
            val r = 0.5f
            val h = 0.5f

            fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
                list.add(x); list.add(y); list.add(z)
                list.add(nx); list.add(ny); list.add(nz)
                list.add(u); list.add(v)
            }

            for (i in 0 until segments) {
                val a0 = (2.0 * PI * i / segments).toFloat()
                val a1 = (2.0 * PI * (i + 1) / segments).toFloat()
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val u0 = i.toFloat() / segments
                val u1 = (i + 1).toFloat() / segments

                // Side quad
                addVertex(r * c0, -h, r * s0, c0, 0f, s0, u0, 1f)
                addVertex(r * c1, -h, r * s1, c1, 0f, s1, u1, 1f)
                addVertex(r * c1,  h, r * s1, c1, 0f, s1, u1, 0f)

                addVertex(r * c0, -h, r * s0, c0, 0f, s0, u0, 1f)
                addVertex(r * c1,  h, r * s1, c1, 0f, s1, u1, 0f)
                addVertex(r * c0,  h, r * s0, c0, 0f, s0, u0, 0f)

                // Top cap
                addVertex(0f, h, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
                addVertex(r * c0, h, r * s0, 0f, 1f, 0f, 0.5f + 0.5f * c0, 0.5f + 0.5f * s0)
                addVertex(r * c1, h, r * s1, 0f, 1f, 0f, 0.5f + 0.5f * c1, 0.5f + 0.5f * s1)

                // Bottom cap
                addVertex(0f, -h, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
                addVertex(r * c1, -h, r * s1, 0f, -1f, 0f, 0.5f + 0.5f * c1, 0.5f + 0.5f * s1)
                addVertex(r * c0, -h, r * s0, 0f, -1f, 0f, 0.5f + 0.5f * c0, 0.5f + 0.5f * s0)
            }
            return Mesh(list.toFloatArray())
        }

        fun createPyramid(): Mesh {
            val h = 0.5f
            val data = floatArrayOf(
                // Front
                -h, -h,  h,  0f, 0.45f, 0.89f,  0f, 1f,
                 h, -h,  h,  0f, 0.45f, 0.89f,  1f, 1f,
                 0f, h, 0f,  0f, 0.45f, 0.89f,  0.5f, 0f,
                // Right
                 h, -h,  h,  0.89f, 0.45f, 0f,  0f, 1f,
                 h, -h, -h,  0.89f, 0.45f, 0f,  1f, 1f,
                 0f, h, 0f,  0.89f, 0.45f, 0f,  0.5f, 0f,
                // Back
                 h, -h, -h,  0f, 0.45f, -0.89f, 0f, 1f,
                -h, -h, -h,  0f, 0.45f, -0.89f, 1f, 1f,
                 0f, h, 0f,  0f, 0.45f, -0.89f, 0.5f, 0f,
                // Left
                -h, -h, -h, -0.89f, 0.45f, 0f,  0f, 1f,
                -h, -h,  h, -0.89f, 0.45f, 0f,  1f, 1f,
                 0f, h, 0f, -0.89f, 0.45f, 0f,  0.5f, 0f
            )
            return Mesh(data)
        }
    }
}
