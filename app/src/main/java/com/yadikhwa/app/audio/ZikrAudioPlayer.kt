package com.yadikhwa.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.yadikhwa.app.R
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.i18n.AppLanguage

class ZikrAudioPlayer(
    context: Context,
    private val safeguardChecker: AudioSafeguardChecker
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ttsEngine = TtsFallbackEngine(appContext)

    @Volatile
    private var isMediaPlayerPlaying: Boolean = false
    private var activePlayer: MediaPlayer? = null
    private var activeFocusRequest: AudioFocusRequest? = null

    val isOwnAudioPlaying: Boolean
        get() = isMediaPlayerPlaying || ttsEngine.isSpeaking

    fun playIfAllowed(
        zikr: ZikrItem,
        settings: UserSettings,
        isManualTest: Boolean
    ) {
        if (!safeguardChecker.canPlayAudio(settings, isManualTest, isOwnAudioPlaying)) {
            return
        }
        val volume = settings.zikrVolume.coerceIn(0f, 1f)
        val rawResId = resolveRawAudioResId(zikr, settings.language)

        if (rawResId != 0) {
            playRawResource(rawResId, volume)
        } else {
            ttsEngine.speakArabic(
                text = zikr.ttsArabic,
                volume = volume,
                onUnavailable = {
                    playRawResource(R.raw.fallback_chime, volume)
                }
            )
        }
    }

    fun stopAndRelease() {
        mainHandler.post {
            releasePlayerAndFocus()
            ttsEngine.shutdownNow()
        }
    }

    private fun resolveRawAudioResId(zikr: ZikrItem, language: AppLanguage): Int {
        val primaryName = when (language) {
            AppLanguage.KURDISH_SORANI -> zikr.audioResCkb
            AppLanguage.ARABIC, AppLanguage.ENGLISH -> zikr.audioResAr
        }
        val secondaryName = when (language) {
            AppLanguage.KURDISH_SORANI -> zikr.audioResAr
            AppLanguage.ARABIC, AppLanguage.ENGLISH -> zikr.audioResCkb
        }

        val primaryId = findRawId(primaryName)
        if (primaryId != 0) return primaryId
        return findRawId(secondaryName)
    }

    private fun findRawId(resName: String): Int {
        if (resName.isBlank()) return 0
        return appContext.resources.getIdentifier(resName, "raw", appContext.packageName)
    }

    private fun playRawResource(rawResId: Int, volume: Float) {
        mainHandler.post {
            releasePlayerAndFocus()

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setAcceptsDelayedFocusGain(false)
                .build()
            activeFocusRequest = focusRequest
            audioManager.requestAudioFocus(focusRequest)

            val player = MediaPlayer()
            try {
                val afd = appContext.resources.openRawResourceFd(rawResId)
                if (afd == null) {
                    runCatching { player.release() }
                    releasePlayerAndFocus()
                    return@post
                }
                player.setAudioAttributes(attributes)
                afd.use { descriptor ->
                    player.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                }
                player.setVolume(volume, volume)
                player.setOnCompletionListener {
                    releasePlayerAndFocus()
                }
                player.setOnErrorListener { _, _, _ ->
                    releasePlayerAndFocus()
                    true
                }
                player.setOnPreparedListener { mp ->
                    try {
                        isMediaPlayerPlaying = true
                        mp.start()
                    } catch (_: Exception) {
                        releasePlayerAndFocus()
                    }
                }
                activePlayer = player
                player.prepareAsync()
            } catch (_: Exception) {
                runCatching { player.release() }
                releasePlayerAndFocus()
            }
        }
    }

    private fun releasePlayerAndFocus() {
        isMediaPlayerPlaying = false
        activePlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        activePlayer = null

        activeFocusRequest?.let { req ->
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        activeFocusRequest = null
    }
}
