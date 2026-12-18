package com.yadikhwa.app.audio

import android.content.Context
import android.media.AudioManager
import android.os.Build
import com.yadikhwa.app.data.model.UserSettings

class AudioSafeguardChecker(context: Context) {

    private val audioManager = context.applicationContext
        .getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun canPlayAudio(
        settings: UserSettings,
        isManualTest: Boolean,
        isOwnAudioPlaying: Boolean = false
    ): Boolean {
        if (settings.zikrVolume <= 0.01f) return false

        // Always mute during active phone or VoIP calls
        if (settings.muteDuringCalls && isInPhoneOrVoipCall()) {
            return false
        }

        if (isManualTest) {
            return true
        }

        // Classroom safeguard: suppress audio in Silent or Vibrate mode unless explicitly opted in
        if (!settings.playInSilentMode && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return false
        }

        // Suppress audio if user is currently watching a video/lecture or listening to external audio
        if (settings.muteDuringMedia && !isOwnAudioPlaying && audioManager.isMusicActive) {
            return false
        }

        return true
    }

    private fun isInPhoneOrVoipCall(): Boolean {
        val mode = audioManager.mode
        if (mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            mode == AudioManager.MODE_CALL_SCREENING
        ) {
            return true
        }
        return false
    }
}
