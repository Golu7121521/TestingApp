package com.game.slaprunner3d.engine

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import kotlin.math.abs

class GameGLSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private var gameRenderer: GameRenderer? = null

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                triggerSlap()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                if (abs(diffX) > abs(diffY) && abs(diffX) > 75f) {
                    if (diffX > 0) moveRight() else moveLeft()
                    return true
                }
                return false
            }
        }
    )

    init {
        setEGLContextClientVersion(2)
    }

    fun initRenderer(listener: GameRenderer.GameEventListener) {
        val renderer = GameRenderer(listener)
        gameRenderer = renderer
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun startMenuMode() = queueEvent { gameRenderer?.startMenuMode() }
    fun startNewRun() = queueEvent { gameRenderer?.startNewRun() }
    fun moveLeft() = queueEvent { gameRenderer?.moveLeft() }
    fun moveRight() = queueEvent { gameRenderer?.moveRight() }
    fun triggerSlap() = queueEvent { gameRenderer?.triggerManualSlap() }
    fun setPaused(paused: Boolean) {
        gameRenderer?.isPaused = paused
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return gestureDetector.onTouchEvent(event) || super.onTouchEvent(event)
    }
}
