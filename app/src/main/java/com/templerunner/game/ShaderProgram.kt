package com.templerunner.game

import android.opengl.GLES20

class ShaderProgram {
    val programId: Int

    val uMVPMatrix: Int
    val uModelMatrix: Int
    val uTexture: Int
    val uColor: Int
    val uUseTexture: Int
    val uEmissive: Int
    val uLightDir: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uFogStart: Int
    val uFogEnd: Int

    val aPosition: Int
    val aNormal: Int
    val aTexCoord: Int

    init {
        val vertexShaderCode = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;

            varying vec3 vNormal;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vTexCoord = aTexCoord;
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val fragmentShaderCode = """
            precision mediump float;

            uniform sampler2D uTexture;
            uniform vec4 uColor;
            uniform float uUseTexture;
            uniform float uEmissive;
            uniform vec3 uLightDir;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;

            varying vec3 vNormal;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;

            void main() {
                vec4 baseColor = uColor;
                if (uUseTexture > 0.5) {
                    vec4 texColor = texture2D(uTexture, vTexCoord);
                    baseColor = baseColor * texColor;
                }

                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                float diff = max(dot(n, l), 0.0);
                float hemi = 0.5 + 0.5 * n.y;
                vec3 ambient = mix(vec3(0.24, 0.19, 0.16), vec3(0.45, 0.40, 0.34), hemi);
                vec3 litColor = baseColor.rgb * (ambient + vec3(0.85, 0.78, 0.66) * diff);

                // Emissive blend for flames, coins, power-ups, and glowing eyes
                vec3 finalRgb = mix(litColor, baseColor.rgb * 1.25, clamp(uEmissive, 0.0, 1.0));

                // Distance fog for atmospheric depth
                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp((uFogEnd - dist) / max(uFogEnd - uFogStart, 0.001), 0.0, 1.0);
                finalRgb = mix(uFogColor, finalRgb, fogFactor);

                gl_FragColor = vec4(finalRgb, baseColor.a);
            }
        """.trimIndent()

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vShader)
        GLES20.glAttachShader(programId, fShader)
        GLES20.glLinkProgram(programId)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(programId)
            GLES20.glDeleteProgram(programId)
            throw RuntimeException("Shader link error: $log")
        }

        uMVPMatrix = GLES20.glGetUniformLocation(programId, "uMVPMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uUseTexture = GLES20.glGetUniformLocation(programId, "uUseTexture")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile error: $log")
        }
        return shader
    }
}
