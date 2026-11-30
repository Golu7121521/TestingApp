package com.advanced.calculator.ui.util

import android.content.Context
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.View

object FeedbackHelper {
    fun performKeyFeedback(
        view: View,
        context: Context,
        hapticEnabled: Boolean,
        soundEnabled: Boolean
    ) {
        if (hapticEnabled) {
            view.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            )
        }
        if (soundEnabled) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.7f)
        }
    }
}
