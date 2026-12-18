package com.yadikhwa.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class TtsFallbackEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false
    @Volatile
    private var isInitializing = false
    @Volatile
    var isSpeaking = false
        private set

    private var pendingText: String? = null
    private var pendingVolume: Float = 0.65f
    private var pendingOnUnavailable: (() -> Unit)? = null
    private var idleShutdownRunnable: Runnable? = null

    fun speakArabic(
        text: String,
        volume: Float,
        onUnavailable: () -> Unit
    ) {
        mainHandler.post {
            scheduleIdleShutdown()
            if (isReady && tts != null) {
                dispatchSpeak(text, volume, onUnavailable)
                return@post
            }

            pendingText = text
            pendingVolume = volume
            pendingOnUnavailable = onUnavailable

            if (!isInitializing) {
                isInitializing = true
                val created = runCatching {
                    TextToSpeech(appContext) { status ->
                        mainHandler.post {
                            isInitializing = false
                            val engine = tts
                            if (status == TextToSpeech.SUCCESS && engine != null) {
                                configureEngine(engine)
                                val langResult = engine.setLanguage(Locale.forLanguageTag("ar"))
                                if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                                    langResult == TextToSpeech.LANG_NOT_SUPPORTED
                                ) {
                                    isReady = false
                                    val fallback = pendingOnUnavailable
                                    clearPending()
                                    shutdownNow()
                                    fallback?.invoke()
                                } else {
                                    isReady = true
                                    val queuedText = pendingText
                                    val queuedVol = pendingVolume
                                    val queuedFallback = pendingOnUnavailable
                                    clearPending()
                                    if (queuedText != null && queuedFallback != null) {
                                        dispatchSpeak(queuedText, queuedVol, queuedFallback)
                                    }
                                }
                            } else {
                                isReady = false
                                val fallback = pendingOnUnavailable
                                clearPending()
                                shutdownNow()
                                fallback?.invoke()
                            }
                        }
                    }
                }.getOrNull()
                if (created == null) {
                    isInitializing = false
                    isReady = false
                    val fallback = pendingOnUnavailable
                    clearPending()
                    fallback?.invoke()
                } else {
                    tts = created
                }
            }
        }
    }

    private fun configureEngine(engine: TextToSpeech) {
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setSpeechRate(0.95f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
            }
            override fun onDone(utteranceId: String?) {
                isSpeaking = false
                mainHandler.post { scheduleIdleShutdown() }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
                mainHandler.post { scheduleIdleShutdown() }
            }
        })
    }

    private fun dispatchSpeak(
        text: String,
        volume: Float,
        onUnavailable: () -> Unit
    ) {
        val engine = tts
        if (engine == null || !isReady) {
            onUnavailable()
            return
        }
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        val res = engine.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            params,
            "zikr_${UUID.randomUUID()}"
        )
        if (res != TextToSpeech.SUCCESS) {
            isSpeaking = false
            onUnavailable()
        } else {
            isSpeaking = true
        }
    }

    private fun scheduleIdleShutdown() {
        idleShutdownRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable { shutdownNow() }
        idleShutdownRunnable = runnable
        // Automatically free TTS memory after 60 seconds of inactivity
        mainHandler.postDelayed(runnable, 60_000L)
    }

    private fun clearPending() {
        pendingText = null
        pendingOnUnavailable = null
    }

    fun shutdownNow() {
        mainHandler.post {
            idleShutdownRunnable?.let { mainHandler.removeCallbacks(it) }
            idleShutdownRunnable = null
            clearPending()
            isReady = false
            isInitializing = false
            isSpeaking = false
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
        }
    }
}
