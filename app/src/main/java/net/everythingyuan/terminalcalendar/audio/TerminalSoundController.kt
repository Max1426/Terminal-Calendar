package net.everythingyuan.terminalcalendar.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import android.provider.Settings
import net.everythingyuan.terminalcalendar.R
import net.everythingyuan.terminalcalendar.prefs.AppPrefs

/**
 * Plays synthesized 28ms terminal click sound on explicit user interactions.
 */
class TerminalSoundController {

    private val lock = Any()
    private var soundPool: SoundPool? = null
    private var soundId: Int = 0
    private var loaded: Boolean = false
    private var lastStreamId: Int = 0
    private var lastPlayedMs: Long = 0L
    private var generation: Long = 0L
    private var startedActivityCount: Int = 0

    @Volatile
    var isEnabled: Boolean = true
        private set

    private val inForeground: Boolean
        get() = synchronized(lock) { startedActivityCount > 0 }

    fun init(appContext: Context) {
        val ctx = appContext.applicationContext
        val savedEnabled = AppPrefs.isSoundEnabled(ctx)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val newPool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(attrs)
            .build()

        val expectedGen: Long
        synchronized(lock) {
            releaseLocked()
            generation += 1L
            expectedGen = generation
            startedActivityCount = 0
            isEnabled = savedEnabled
            soundPool = newPool
            loaded = false
            soundId = 0
        }

        newPool.setOnLoadCompleteListener { pool, sampleId, status ->
            synchronized(lock) {
                if (generation == expectedGen && pool === soundPool && sampleId == soundId && status == 0) {
                    loaded = true
                }
            }
        }

        val id = runCatching { newPool.load(ctx, R.raw.yuan_click, 1) }.getOrDefault(0)
        synchronized(lock) {
            if (generation == expectedGen && soundPool === newPool) {
                soundId = id
            }
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        AppPrefs.setSoundEnabled(context, enabled)
        synchronized(lock) {
            isEnabled = enabled
            if (!enabled) {
                stopActiveLocked()
                return
            }
        }
        playOperation(context)
    }

    fun onActivityStarted() {
        synchronized(lock) {
            startedActivityCount += 1
        }
    }

    fun onActivityStopped() {
        synchronized(lock) {
            startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
            if (startedActivityCount == 0) {
                stopActiveLocked()
            }
        }
    }

    fun playOperation(context: Context) {
        if (!isEnabled || !inForeground) return
        if (isReducedMotion(context) || !isRingerNormal(context)) return

        synchronized(lock) {
            val pool = soundPool ?: return
            if (!loaded || soundId == 0 || !isEnabled || startedActivityCount <= 0) return

            val now = SystemClock.elapsedRealtime()
            if (now - lastPlayedMs < DEBOUNCE_MS) return

            stopActiveLocked()
            val stream = runCatching { pool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f) }.getOrDefault(0)
            lastStreamId = stream
            lastPlayedMs = now
        }
    }

    private fun stopActiveLocked() {
        val stream = lastStreamId
        if (stream != 0) {
            runCatching { soundPool?.stop(stream) }
            lastStreamId = 0
        }
    }

    private fun releaseLocked() {
        stopActiveLocked()
        runCatching { soundPool?.release() }
        soundPool = null
        soundId = 0
        loaded = false
    }

    private fun isReducedMotion(context: Context): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        }.getOrDefault(1.0f)
        return scale == 0f
    }

    private fun isRingerNormal(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    companion object {
        private const val DEBOUNCE_MS = 35L
    }
}
