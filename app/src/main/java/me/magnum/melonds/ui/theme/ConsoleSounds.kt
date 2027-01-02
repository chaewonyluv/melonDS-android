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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Sonidos propios de la app: click, saludo de inicio y una melodia suave para los menus. */
object ConsoleSounds {

    private const val RATE = 24000

    var soundsEnabled by mutableStateOf(true)
        private set
    var musicEnabled by mutableStateOf(true)
        private set
    var soundsVolume by mutableFloatStateOf(0.8f)
        private set
    var musicVolume by mutableFloatStateOf(0.6f)
        private set

    private var preferences: SharedPreferences? = null
    private var audioManager: AudioManager? = null
    private var clickTrack: AudioTrack? = null
    private var chimeTrack: AudioTrack? = null
    private var musicTrack: AudioTrack? = null
    private var musicWanted = false
    private var musicLoading = false
    // La melodia espera a que termine la animacion de inicio
    private var musicHeld = true
    private var pendingRequest = false
    private var fadeLevel = 1f
    private val fadeStep = object : Runnable {
        override fun run() {
            fadeLevel = (fadeLevel + 1f / 60f).coerceAtMost(1f)
            runCatching { musicTrack?.setVolume(musicVolume * fadeLevel * fadeLevel) }
            if (fadeLevel < 1f) handler.postDelayed(this, 30)
        }
    }

    /** Otra app esta usando el audio, asi que la melodia esta esperando. */
    var blockedByOtherApp = false
        private set
    private val handler = Handler(Looper.getMainLooper())
    private val retryMusic = Runnable { if (musicWanted) startMusic() }

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("mi_app", Context.MODE_PRIVATE)
        preferences = prefs
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        soundsEnabled = prefs.getBoolean("sonidos", true)
        musicEnabled = prefs.getBoolean("musica", true)
        soundsVolume = prefs.getFloat("volumen_sonidos", 0.8f)
        musicVolume = prefs.getFloat("volumen_musica", 0.6f)
        // La melodia se prepara desde el inicio para que no tarde al sonar
        prepareMusic()
    }

    fun changeSounds(enabled: Boolean) {
        soundsEnabled = enabled
        preferences?.edit()?.putBoolean("sonidos", enabled)?.apply()
        click()
    }

    fun changeMusic(enabled: Boolean) {
        musicEnabled = enabled
        preferences?.edit()?.putBoolean("musica", enabled)?.apply()
        if (enabled) startMusic(requested = true) else pauseMusic()
    }

    fun changeSoundsVolume(volume: Float) {
        soundsVolume = volume
        preferences?.edit()?.putFloat("volumen_sonidos", volume)?.apply()
    }

    fun changeMusicVolume(volume: Float) {
        musicVolume = volume
        handler.removeCallbacks(fadeStep)
        fadeLevel = 1f
        preferences?.edit()?.putFloat("volumen_musica", volume)?.apply()
        runCatching { musicTrack?.setVolume(volume) }
    }

    /** El volumen multimedia del telefono esta en cero. */
    fun isPhoneMuted() = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) == 0

    fun click() {
        if (!soundsEnabled) return
        val track = clickTrack ?: createTrack(clickSamples()).also { clickTrack = it }
        replay(track, soundsVolume)
    }

    fun chime() {
        if (!soundsEnabled) return
        val track = chimeTrack ?: createTrack(chimeSamples()).also { chimeTrack = it }
        replay(track, soundsVolume)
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

    fun releaseMusic() {
        if (!musicHeld) return
        musicHeld = false
        if (musicWanted) startMusic()
    }

    fun startMusic(requested: Boolean = false) {
        musicWanted = true
        handler.removeCallbacks(retryMusic)
        if (!musicEnabled || musicHeld) return
        val track = musicTrack
        if (track == null) {
            pendingRequest = pendingRequest || requested
            prepareMusic()
            return
        }
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) return
        // Si suena otra app no se encima; se vuelve a intentar enseguida
        blockedByOtherApp = !requested && audioManager?.isMusicActive == true
        if (blockedByOtherApp) {
            handler.postDelayed(retryMusic, 200)
            return
        }
        fadeIn(track)
    }

    /** La melodia entra poco a poco, como difuminada. */
    private fun fadeIn(track: AudioTrack) {
        handler.removeCallbacks(fadeStep)
        fadeLevel = 0f
        runCatching {
            track.setVolume(0f)
            track.play()
            handler.post(fadeStep)
        }
    }

    private fun prepareMusic() {
        if (musicTrack != null || musicLoading) return
        musicLoading = true
        thread {
            val samples = musicSamples()
            handler.post {
                musicLoading = false
                val track = createTrack(samples) ?: return@post
                runCatching { track.setLoopPoints(0, samples.size, -1) }
                musicTrack = track
                if (musicWanted) startMusic(pendingRequest)
                pendingRequest = false
            }
        }
    }

    fun pauseMusic() {
        musicWanted = false
        handler.removeCallbacks(retryMusic)
        handler.removeCallbacks(fadeStep)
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

    private fun toPcm(source: FloatArray, level: Float): ShortArray {
        var peak = 0.001f
        source.forEach { if (abs(it) > peak) peak = abs(it) }
        return ShortArray(source.size) { (source[it] / peak * level * 32000f).toInt().toShort() }
    }

    private fun clickSamples(): ShortArray {
        val buffer = FloatArray((0.16f * RATE).toInt())
        addNote(buffer, 0f, 0.07f, 88, 0.35f, 0.003f, 45f)
        addNote(buffer, 0.045f, 0.11f, 95, 0.3f, 0.003f, 35f)
        return toPcm(buffer, 0.7f)
    }

    private fun chimeSamples(): ShortArray {
        val buffer = FloatArray((1.6f * RATE).toInt())
        listOf(72, 76, 79, 84).forEachIndexed { index, note ->
            addNote(buffer, index * 0.11f, 1.1f, note, 0.2f, 0.008f, 3.5f)
        }
        return toPcm(buffer, 0.65f)
    }

    /** Melodia propia y juguetona: silbido, marimba, cuerdas pellizcadas y bajo que camina. */
    private fun musicSamples(): ShortArray {
        val beat = 0.53f
        val eighth = beat / 2f
        val chords = listOf(
            listOf(64, 67, 71),
            listOf(61, 64, 67),
            listOf(60, 65, 69),
            listOf(59, 62, 65),
            listOf(62, 67, 71),
            listOf(61, 64, 67),
            listOf(60, 65, 69),
            listOf(59, 62, 65),
        )
        val bass = listOf(
            listOf(48, 52, 55, 56),
            listOf(57, 55, 52, 49),
            listOf(50, 53, 57, 56),
            listOf(55, 53, 50, 51),
            listOf(52, 55, 59, 56),
            listOf(57, 55, 52, 49),
            listOf(50, 53, 57, 54),
            listOf(55, 50, 47, 49),
        )
        // Cada nota: en que medio tiempo del compas suena y cual es
        val melody = listOf(
            listOf(0 to 76, 1 to 79, 3 to 84, 5 to 81, 6 to 79),
            listOf(1 to 76, 2 to 73, 3 to 76, 5 to 81),
            listOf(0 to 77, 1 to 81, 3 to 86, 5 to 84, 6 to 81),
            listOf(0 to 83, 2 to 79, 3 to 77),
            listOf(0 to 79, 1 to 83, 3 to 88, 5 to 86, 6 to 83),
            listOf(1 to 85, 2 to 81, 4 to 79, 6 to 76),
            listOf(0 to 74, 1 to 77, 2 to 81, 3 to 84, 5 to 83, 6 to 81),
            listOf(0 to 79, 4 to 74, 5 to 76, 6 to 79),
        )
        val buffer = FloatArray((beat * 4 * chords.size * RATE).toInt())
        // Un poco de vaiven en los medios tiempos
        fun at(bar: Int, position: Int) = bar * 4 * beat + position * eighth + if (position % 2 == 1) eighth * 0.25f else 0f

        chords.forEachIndexed { bar, chord ->
            // Cuerdas pellizcadas a contratiempo
            listOf(1, 3, 5, 7).forEach { position ->
                chord.forEach { addNote(buffer, at(bar, position), 0.22f, it, 0.04f, 0.003f, 16f) }
            }
            bass[bar].forEachIndexed { step, note ->
                addNote(buffer, at(bar, step * 2), beat * 0.8f, note, 0.12f, 0.01f, 4.5f)
            }
            melody[bar].forEach { (position, note) ->
                addWhistle(buffer, at(bar, position), eighth * 1.5f, note, 0.07f)
                // Marimba que acompana al silbido
                addNote(buffer, at(bar, position), 0.35f, note - 12, 0.07f, 0.003f, 12f)
            }
            // Golpecito de madera en el segundo y cuarto tiempo
            listOf(2, 6).forEach { addNote(buffer, at(bar, it), 0.05f, 91, 0.045f, 0.001f, 70f) }
            for (position in 0 until 8) {
                addShaker(buffer, at(bar, position), if (position % 2 == 1) 0.02f else 0.009f)
            }
        }
        return toPcm(buffer, 0.8f)
    }

    /** Silbido suave, con un ligero temblor en la voz. */
    private fun addWhistle(target: FloatArray, start: Float, length: Float, midi: Int, volume: Float) {
        val frequency = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val first = (start * RATE).toInt()
        for (i in 0 until (length * RATE).toInt()) {
            val time = i.toFloat() / RATE
            val envelope = min(1f, time / 0.025f) * min(1f, (length - time) / 0.08f)
            val vibrato = 0.35 * sin(2.0 * PI * 5.5 * time)
            val wave = sin(2.0 * PI * frequency * time + vibrato).toFloat()
            target[(first + i) % target.size] += wave * envelope * volume
        }
    }

    private fun addShaker(target: FloatArray, start: Float, volume: Float) {
        val first = (start * RATE).toInt()
        val random = Random(first)
        var previous = 0f
        for (i in 0 until (0.07f * RATE).toInt()) {
            val time = i.toFloat() / RATE
            val noise = random.nextFloat() * 2f - 1f
            val envelope = min(1f, time / 0.01f) * exp(-time * 60f)
            target[(first + i) % target.size] += (noise - previous) * 0.5f * envelope * volume
            previous = noise
        }
    }
}
