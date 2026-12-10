package net.hanenashi.onoff

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class TapFeedback(private val context: Context) {
    private val prefs = context.getSharedPreferences("tilezz", Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun buzzBeforeDnd() {
        if (play(Mode.DND)) {
            // Let the haptic finish before DND can suppress touch vibrations.
            SystemClock.sleep(DND_DURATION_MS + 20L)
        }
    }

    fun buzzAfter(result: CycleResult) {
        val mode = when (result.outcome) {
            CycleOutcome.SoundToTilezzDnd,
            CycleOutcome.MissingPolicyAccess,
            CycleOutcome.ExternalDndActive -> return

            CycleOutcome.SoundToVibrate,
            CycleOutcome.TilezzDndToVibrate -> {
                if (result.after.effectiveDnd ||
                    result.after.ringerMode != android.media.AudioManager.RINGER_MODE_VIBRATE
                ) return
                Mode.VIBRATE
            }

            CycleOutcome.VibrateToSound,
            CycleOutcome.TilezzDndToSound,
            CycleOutcome.SoundOnly -> {
                if (result.after.effectiveDnd ||
                    result.after.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL
                ) return
                Mode.SOUND
            }
        }
        play(mode)
    }

    @Suppress("DEPRECATION")
    private fun play(mode: Mode): Boolean {
        if (!isEnabled()) return false

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        } ?: return false
        if (!vibrator.hasVibrator()) return false

        val effect = when (mode) {
            Mode.SOUND -> VibrationEffect.createWaveform(
                longArrayOf(0, 170), intArrayOf(0, 255), -1,
            )
            Mode.VIBRATE -> VibrationEffect.createWaveform(
                longArrayOf(0, 140, 190, 140), intArrayOf(0, 255, 0, 255), -1,
            )
            Mode.DND -> VibrationEffect.createWaveform(
                longArrayOf(0, DND_PULSE_MS, DND_GAP_MS, DND_PULSE_MS, DND_GAP_MS, DND_PULSE_MS),
                intArrayOf(0, 255, 0, 255, 0, 255),
                -1,
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(
                effect,
                VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build(),
            )
        } else {
            vibrator.vibrate(
                effect,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
        }
        return true
    }

    private enum class Mode { SOUND, VIBRATE, DND }

    companion object {
        private const val KEY_ENABLED = "tap_vibration"
        private const val DND_PULSE_MS = 150L
        private const val DND_GAP_MS = 110L
        private const val DND_DURATION_MS = 3 * DND_PULSE_MS + 2 * DND_GAP_MS
    }
}
