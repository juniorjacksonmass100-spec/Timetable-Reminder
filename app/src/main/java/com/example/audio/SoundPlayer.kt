package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
import java.io.File
import java.io.FileOutputStream

data class SoundInfo(
    val key: String,
    val displayName: String,
    val description: String,
    val resId: Int? = null,
    val customFilePath: String? = null
)

object SoundPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var alarmLoopPlayer: MediaPlayer? = null
    private var focusAmbientPlayer: MediaPlayer? = null

    val FOCUS_AMBIENT_KEYS = listOf(
        "sound_soft_piano",
        "sound_calm_melody",
        "sound_morning_chime"
    )

    val BUILT_IN_SOUNDS = listOf(
        SoundInfo("sound_soft_piano", "Soft Piano", "Gentle piano chord with warm resonance", R.raw.sound_soft_piano),
        SoundInfo("sound_gentle_bell", "Gentle Bell", "Clear harmonic bell chime", R.raw.sound_gentle_bell),
        SoundInfo("sound_morning_chime", "Morning Chime", "Bright uplifting morning triad arpeggio", R.raw.sound_morning_chime),
        SoundInfo("sound_cute_notification", "Cute Notification", "Playful two-tone reminder pop", R.raw.sound_cute_notification),
        SoundInfo("sound_digital_reminder", "Digital Reminder", "Crisp modern electronic prompt", R.raw.sound_digital_reminder),
        SoundInfo("sound_calm_melody", "Calm Melody", "Peaceful pentatonic soothing tone", R.raw.sound_calm_melody),
        SoundInfo("sound_classic_alarm", "Classic Alarm", "Rhythmic distinct reminder alert", R.raw.sound_classic_alarm),
        SoundInfo("sound_wake_up_melody", "Wake-Up Melody", "Soothing multi-harmonic wake up arpeggio", R.raw.sound_wake_up_melody)
    )

    fun getAllAvailableSounds(context: Context): List<SoundInfo> {
        val list = BUILT_IN_SOUNDS.toMutableList()
        val customDir = File(context.filesDir, "custom_sounds")
        if (customDir.exists()) {
            customDir.listFiles()?.forEach { file ->
                if (file.isFile && (file.extension.equals("mp3", true) ||
                            file.extension.equals("wav", true) ||
                            file.extension.equals("ogg", true) ||
                            file.extension.equals("m4a", true))
                ) {
                    list.add(
                        SoundInfo(
                            key = "custom_${file.name}",
                            displayName = file.nameWithoutExtension.replace('_', ' ').capitalizeWords(),
                            description = "Custom uploaded sound (${file.extension.uppercase()})",
                            customFilePath = file.absolutePath
                        )
                    )
                }
            }
        }
        return list
    }

    fun playSound(
        context: Context,
        soundKey: String,
        onComplete: (() -> Unit)? = null
    ) {
        stopSound()
        try {
            val mp = createMediaPlayerForKey(
                context = context,
                soundKey = soundKey,
                usage = AudioAttributes.USAGE_NOTIFICATION,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION
            )
            if (mp == null) {
                onComplete?.invoke()
                return
            }
            mp.apply {
                setOnCompletionListener {
                    try {
                        it.release()
                    } catch (_: Exception) {
                    }
                    if (mediaPlayer == it) mediaPlayer = null
                    onComplete?.invoke()
                }
                setOnErrorListener { player, _, _ ->
                    try {
                        player.release()
                    } catch (_: Exception) {
                    }
                    if (mediaPlayer == player) mediaPlayer = null
                    onComplete?.invoke()
                    true
                }
                start()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            e.printStackTrace()
            mediaPlayer = null
            onComplete?.invoke()
        }
    }

    fun stopSound() {
        try {
            mediaPlayer?.let {
                try {
                    if (it.isPlaying) it.stop()
                } catch (_: IllegalStateException) {
                }
                it.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            mediaPlayer = null
        }
    }

    fun startAlarmLoop(context: Context, soundKey: String) {
        stopAlarmLoop(context)
        try {
            val resolvedKey = soundKey.ifBlank { "sound_classic_alarm" }
            val mp = createMediaPlayerForKey(
                context = context,
                soundKey = resolvedKey,
                usage = AudioAttributes.USAGE_ALARM,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION
            )
            mp?.apply {
                isLooping = true
                setVolume(1.0f, 1.0f)
                start()
            }
            alarmLoopPlayer = mp
            startLoopingVibration(context)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopAlarmLoop(context: Context? = null) {
        try {
            alarmLoopPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            alarmLoopPlayer = null
        }
        if (context != null) {
            stopVibration(context)
        }
    }

    fun startFocusAmbientLoop(context: Context, soundKey: String) {
        stopFocusAmbientLoop()
        try {
            val resolvedKey = soundKey.takeIf { it.isNotBlank() } ?: "sound_soft_piano"
            val mp = createMediaPlayerForKey(
                context = context,
                soundKey = resolvedKey,
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_MUSIC
            )
            mp?.apply {
                isLooping = true
                setVolume(0.32f, 0.32f)
                start()
            }
            focusAmbientPlayer = mp
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopFocusAmbientLoop() {
        try {
            focusAmbientPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            focusAmbientPlayer = null
        }
    }

    fun vibrateOnce(context: Context, durationMs: Long = 550L) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun startLoopingVibration(context: Context) {
        try {
            val vibrator = getVibrator(context) ?: return
            val pattern = longArrayOf(0L, 600L, 450L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopVibration(context: Context) {
        try {
            getVibrator(context)?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun createMediaPlayerForKey(
        context: Context,
        soundKey: String,
        usage: Int,
        contentType: Int
    ): MediaPlayer? {
        val sound = getAllAvailableSounds(context).find { it.key == soundKey }
            ?: BUILT_IN_SOUNDS.first()
        val attrs = AudioAttributes.Builder()
            .setContentType(contentType)
            .setUsage(usage)
            .build()

        return if (sound.customFilePath != null) {
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(sound.customFilePath)
                prepare()
            }
        } else if (sound.resId != null) {
            val afd = context.resources.openRawResourceFd(sound.resId) ?: return null
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                prepare()
            }
        } else {
            null
        }
    }

    private const val MAX_CUSTOM_AUDIO_BYTES = 20L * 1024L * 1024L
    private val ALLOWED_AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac")

    fun saveCustomAudio(context: Context, sourceUri: Uri, originalName: String): String? {
        return try {
            val customDir = File(context.filesDir, "custom_sounds").apply { mkdirs() }
            val rawClean = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_')
            val ext = rawClean.substringAfterLast('.', "").lowercase()
                .takeIf { it in ALLOWED_AUDIO_EXTENSIONS } ?: resolveAudioExtension(context, sourceUri)
            val base = rawClean.substringBeforeLast('.', rawClean).ifBlank { "custom_tone" }.take(36)
            val destFile = File(customDir, "${base}_${System.currentTimeMillis() % 100000}.$ext")

            var totalBytes = 0L
            val opened = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_CUSTOM_AUDIO_BYTES) {
                            destFile.delete()
                            return null
                        }
                        output.write(buffer, 0, read)
                    }
                }
                true
            } ?: false

            if (!opened || totalBytes == 0L) {
                destFile.delete()
                return null
            }

            // Validate that Android MediaPlayer can actually open the copied file
            val probe = MediaPlayer()
            val valid = try {
                probe.setDataSource(destFile.absolutePath)
                probe.prepare()
                true
            } catch (_: Exception) {
                false
            } finally {
                try {
                    probe.release()
                } catch (_: Exception) {
                }
            }
            if (!valid) {
                destFile.delete()
                return null
            }
            "custom_${destFile.name}"
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun resolveAudioExtension(context: Context, uri: Uri): String {
        val mime = try {
            context.contentResolver.getType(uri)?.lowercase().orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when {
            "wav" in mime -> "wav"
            "ogg" in mime -> "ogg"
            "mp4" in mime || "m4a" in mime -> "m4a"
            "aac" in mime -> "aac"
            else -> "mp3"
        }
    }

    private fun String.capitalizeWords(): String =
        split(" ").joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
}
