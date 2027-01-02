package me.magnum.melonds.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Sonidos propios de la app: click, saludo de inicio y una melodia suave para los menus. */
object ConsoleSounds {

    private const val RATE = 32000

    var soundsEnabled by mutableStateOf(true)
        private set
    var musicEnabled by mutableStateOf(true)
        private set

    private var preferences: SharedPreferences? = null
    private var audioManager: AudioManager? = null
    private var clickTrack: AudioTrack? = null
    private var chimeTrack: AudioTrack? = null
    private var musicTrack: AudioTrack? = null
    private var musicWanted = false
    private var musicLoading = false
    private val handler = Handler(Looper.getMainLooper())

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("mi_app", Context.MODE_PRIVATE)
        preferences = prefs
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        soundsEnabled = prefs.getBoolean("sonidos", true)
        musicEnabled = prefs.getBoolean("musica", true)
    }

    fun toggleSounds() {
        soundsEnabled = !soundsEnabled
        preferences?.edit()?.putBoolean("sonidos", soundsEnabled)?.apply()
        click()
    }

    fun toggleMusic() {
        musicEnabled = !musicEnabled
        preferences?.edit()?.putBoolean("musica", musicEnabled)?.apply()
        if (musicEnabled) startMusic(requested = true) else pauseMusic()
    }

    /** Con el telefono en silencio o vibracion la app no hace ruido. */
    private fun isSilenced() = audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL

    fun click() {
        if (!soundsEnabled || isSilenced()) return
        val track = clickTrack ?: createTrack(clickSamples()).also { clickTrack = it }
        replay(track, 0.5f)
    }

    fun chime() {
        if (!soundsEnabled || isSilenced()) return
        val track = chimeTrack ?: createTrack(chimeSamples()).also { chimeTrack = it }
        replay(track, 0.6f)
    }

    private fun replay(track: AudioTrack?, volume: Float) {
        if (track == null) return
        runCatching {
            track.stop()
            track.reloadStaticData()
            track.setVolume(volume)
            track.play()
        }
    }

    fun startMusic(requested: Boolean = false) {
        musicWanted = true
        if (!musicEnabled || isSilenced()) return
        val ready = musicTrack
        if (ready != null) {
            if (requested || ready.playState == AudioTrack.PLAYSTATE_PLAYING || audioManager?.isMusicActive != true) {
                runCatching { ready.play() }
            }
            return
        }
        // Si ya suena musica de otra app, no se encima
        if (musicLoading || (!requested && audioManager?.isMusicActive == true)) return
        musicLoading = true
        thread {
            val samples = musicSamples()
            handler.post {
                musicLoading = false
                val track = createTrack(samples) ?: return@post
                runCatching {
                    track.setLoopPoints(0, samples.size, -1)
                    track.setVolume(0.22f)
                    musicTrack = track
                    if (musicWanted && musicEnabled) track.play()
                }
            }
        }
    }

    fun pauseMusic() {
        musicWanted = false
        runCatching { musicTrack?.pause() }
    }

    private fun createTrack(samples: ShortArray): AudioTrack? = runCatching {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track
    }.getOrNull()

    /** Suma una nota tipo campana. Lo que sobra al final vuelve al principio, para repetir sin cortes. */
    private fun addNote(target: FloatArray, start: Float, length: Float, midi: Int, volume: Float, attack: Float, decay: Float) {
        val frequency = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val first = (start * RATE).toInt()
        val count = (length * RATE).toInt()
        for (i in 0 until count) {
            val time = i.toFloat() / RATE
            val envelope = min(1f, time / attack) * exp(-time * decay) * min(1f, (length - time) / 0.03f)
            val phase = 2.0 * PI * frequency * time
            val wave = (sin(phase) + 0.25 * sin(2.0 * phase) + 0.08 * sin(3.0 * phase)).toFloat()
            target[(first + i) % target.size] += wave * envelope * volume
        }
    }

    private fun toPcm(source: FloatArray) = ShortArray(source.size) {
        (source[it].coerceIn(-1f, 1f) * 32000f).toInt().toShort()
    }

    private fun clickSamples(): ShortArray {
        val buffer = FloatArray((0.16f * RATE).toInt())
        addNote(buffer, 0f, 0.07f, 88, 0.35f, 0.003f, 45f)
        addNote(buffer, 0.045f, 0.11f, 95, 0.3f, 0.003f, 35f)
        return toPcm(buffer)
    }

    private fun chimeSamples(): ShortArray {
        val buffer = FloatArray((1.6f * RATE).toInt())
        listOf(72, 76, 79, 84).forEachIndexed { index, note ->
            addNote(buffer, index * 0.11f, 1.1f, note, 0.2f, 0.008f, 3.5f)
        }
        return toPcm(buffer)
    }

    private fun musicSamples(): ShortArray {
        val beat = 0.72f
        // Cuatro acordes, cuatro tiempos cada uno
        val chords = listOf(
            listOf(60, 64, 67, 71),
            listOf(57, 60, 64, 67),
            listOf(53, 57, 60, 64),
            listOf(55, 59, 62, 64),
        )
        val melody = listOf(
            listOf(76, 0, 79, 83),
            listOf(81, 0, 76, 0),
            listOf(72, 76, 0, 81),
            listOf(79, 0, 74, 0),
        )
        val buffer = FloatArray((beat * 16 * RATE).toInt())
        chords.forEachIndexed { bar, chord ->
            val start = bar * 4 * beat
            chord.forEach { addNote(buffer, start, beat * 5f, it, 0.07f, 0.6f, 0.45f) }
            addNote(buffer, start, beat * 3f, chord.first() - 12, 0.12f, 0.08f, 1.1f)
            melody[bar].forEachIndexed { step, note ->
                if (note != 0) addNote(buffer, start + step * beat, 1.6f, note, 0.11f, 0.01f, 3f)
            }
        }
        return toPcm(buffer)
    }
}
