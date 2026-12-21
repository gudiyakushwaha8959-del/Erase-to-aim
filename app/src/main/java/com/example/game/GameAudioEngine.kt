package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class BgmMode {
    NONE,
    LOBBY,
    PLAY,
    WIN;

    companion object {
        fun fromKey(key: String): BgmMode = when (key.trim().lowercase()) {
            "lobby" -> LOBBY
            "play", "gameplay" -> PLAY
            "win", "victory" -> WIN
            else -> NONE
        }
    }
}

/**
 * Mandatory self-contained procedural background music engine.
 * Synthesizes warm, copyright-free lo-fi kalimba/marimba loops (soft sine + triangle
 * blend with short smooth decay and gentle low bass notes) entirely in memory—zero
 * external MP3s, URLs, or licensed assets.
 *
 * Explicit public API:
 * - BGM.init()
 * - BGM.unlock()
 * - BGM.setMode(BgmMode.LOBBY | BgmMode.PLAY | BgmMode.WIN | BgmMode.NONE)
 * - BGM.setMode("lobby" | "play" | "win")
 * - BGM.setMuted(Boolean)
 * - BGM.isMuted(): Boolean
 */
object BGM {
    private const val SAMPLE_RATE = 22050
    private const val CHUNK_SIZE = 2048

    private val lock = Any()
    private var scope: CoroutineScope? = null
    private var synthJob: Job? = null
    private var bgmJob: Job? = null
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var initialized = false

    @Volatile
    private var unlocked = false

    @Volatile
    private var muted = false

    @Volatile
    private var inForeground = true

    @Volatile
    private var mode: BgmMode = BgmMode.NONE

    @Volatile
    private var lobbyLoopPcm: ShortArray? = null

    @Volatile
    private var playLoopPcm: ShortArray? = null

    @Volatile
    private var winLoopPcm: ShortArray? = null

    private fun ensureScope(): CoroutineScope {
        val current = scope
        if (current != null && current.isActive) return current
        val created = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = created
        return created
    }

    /**
     * Initializes the procedural synthesizer and prepares seamless PCM loops for
     * 'lobby', 'play', and 'win' modes off the main thread.
     */
    fun init() {
        synchronized(lock) {
            val activeScope = ensureScope()
            if (initialized && lobbyLoopPcm != null && playLoopPcm != null && winLoopPcm != null) {
                return
            }
            initialized = true
            if (synthJob?.isActive == true) return
            synthJob = activeScope.launch {
                runCatching {
                    if (lobbyLoopPcm == null) lobbyLoopPcm = synthLobbyLoop()
                    if (playLoopPcm == null) playLoopPcm = synthPlayLoop()
                    if (winLoopPcm == null) winLoopPcm = synthWinLoop()
                }
                schedulePlayback()
            }
        }
    }

    /**
     * Unlocks audio playback on the first user pointer/touch/key interaction.
     */
    fun unlock() {
        synchronized(lock) {
            if (!initialized) init()
            if (unlocked) return
            unlocked = true
        }
        schedulePlayback()
    }

    /**
     * Switches the active music loop between LOBBY, PLAY, WIN, or NONE.
     */
    fun setMode(newMode: BgmMode) {
        synchronized(lock) {
            if (!initialized) init()
            if (mode == newMode) return
            mode = newMode
        }
        schedulePlayback()
    }

    /**
     * Convenience string overload accepting "lobby", "play", or "win".
     */
    fun setMode(modeKey: String) {
        setMode(BgmMode.fromKey(modeKey))
    }

    fun getMode(): BgmMode = mode

    /**
     * Mutes or unmutes BGM playback immediately.
     */
    fun setMuted(isMuted: Boolean) {
        synchronized(lock) {
            if (muted == isMuted) return
            muted = isMuted
        }
        schedulePlayback()
    }

    /**
     * Returns true when BGM is muted.
     */
    fun isMuted(): Boolean = muted

    fun isUnlocked(): Boolean = unlocked

    fun isInitialized(): Boolean = initialized

    fun onForegroundChanged(isForeground: Boolean) {
        synchronized(lock) {
            if (inForeground == isForeground) return
            inForeground = isForeground
        }
        schedulePlayback()
    }

    /**
     * Stops active audio stream cleanly when the host ViewModel is cleared.
     * Pre-synthesized buffers remain cached so the engine can resume cleanly.
     */
    fun release() {
        synchronized(lock) {
            stopPlaybackLocked()
            synthJob?.cancel()
            synthJob = null
            scope?.cancel()
            scope = null
        }
    }

    private fun schedulePlayback() {
        synchronized(lock) {
            stopPlaybackLocked()
            if (!unlocked || muted || !inForeground || mode == BgmMode.NONE) {
                return
            }
            val currentMode = mode
            val pcm = when (currentMode) {
                BgmMode.LOBBY -> lobbyLoopPcm
                BgmMode.PLAY -> playLoopPcm
                BgmMode.WIN -> winLoopPcm
                BgmMode.NONE -> null
            } ?: return

            val targetVol = when (currentMode) {
                BgmMode.LOBBY -> 0.56f
                BgmMode.PLAY -> 0.62f
                BgmMode.WIN -> 0.60f
                BgmMode.NONE -> 0f
            }

            val activeScope = ensureScope()
            bgmJob = activeScope.launch {
                runCatching {
                    val track = buildStreamingTrack(pcm.size.coerceAtMost(SAMPLE_RATE))
                    synchronized(lock) {
                        if (!isActive || muted || !unlocked || !inForeground || mode != currentMode) {
                            runCatching { track.release() }
                            return@launch
                        }
                        activeTrack = track
                    }
                    track.setVolume(0f)
                    track.play()

                    var offset = 0
                    var currentVol = 0f
                    while (isActive && !muted && unlocked && inForeground && mode == currentMode) {
                        val remaining = pcm.size - offset
                        val count = remaining.coerceAtMost(CHUNK_SIZE)
                        val written = track.write(pcm, offset, count)
                        if (written < 0) break
                        offset += count
                        if (offset >= pcm.size) offset = 0

                        if (currentVol < targetVol) {
                            currentVol = (currentVol + 0.045f).coerceAtMost(targetVol)
                            track.setVolume(currentVol)
                        }
                    }
                }
            }
        }
    }

    private fun stopPlaybackLocked() {
        bgmJob?.cancel()
        bgmJob = null
        val old = activeTrack
        activeTrack = null
        if (old != null) {
            runCatching {
                old.pause()
                old.flush()
                old.stop()
                old.release()
            }
        }
    }

    private fun buildStreamingTrack(bufferSamples: Int): AudioTrack {
        val minBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        val bufferBytes = maxOf(minBytes, bufferSamples * 2)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()
        return AudioTrack(
            attributes,
            format,
            bufferBytes,
            AudioTrack.MODE_STREAM,
            android.media.AudioManager.AUDIO_SESSION_ID_GENERATE
        )
    }

    /**
     * Soft triangle wave helper for warm hollow kalimba/marimba body without harsh buzz.
     */
    private fun softTriangle(phaseRad: Double): Double = (2.0 / PI) * asin(sin(phaseRad))

    /**
     * Adds a single soft kalimba/marimba note blending sine + triangle harmonics
     * with a rounded attack and short smooth exponential decay.
     */
    private fun addKalimbaNote(
        buffer: DoubleArray,
        startSample: Int,
        freq: Double,
        durationSec: Double,
        volume: Double
    ) {
        val len = (durationSec * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = (startSample + i) % buffer.size
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-t * 155.0)
            val decay = exp(-t * 7.2)
            val env = attack * decay
            val phase = 2.0 * PI * freq * t
            val sineBody = sin(phase) * 0.68
            val triWarmth = softTriangle(phase) * 0.24 * exp(-t * 10.0)
            val octaveShimmer = sin(phase * 2.0) * 0.08 * exp(-t * 18.0)
            buffer[idx] += (sineBody + triWarmth + octaveShimmer) * env * volume
        }
    }

    /**
     * Gentle warm low bass note (soft sine with subtle triangle undertone).
     */
    private fun addLowBassNote(
        buffer: DoubleArray,
        startSample: Int,
        freq: Double,
        durationSec: Double,
        volume: Double
    ) {
        val len = (durationSec * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = (startSample + i) % buffer.size
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-t * 28.0)
            val decay = exp(-t * 2.2)
            val env = attack * decay
            val phase = 2.0 * PI * freq * t
            val wave = sin(phase) * 0.86 + softTriangle(phase) * 0.14
            buffer[idx] += wave * env * volume
        }
    }

    private fun addSoftShaker(buffer: DoubleArray, startSample: Int, volume: Double) {
        val len = (0.042 * SAMPLE_RATE).toInt()
        var prev = 0.0
        for (i in 0 until len) {
            val idx = (startSample + i) % buffer.size
            val t = i.toDouble() / len
            val env = sin(t * PI)
            val noise = Random.nextDouble(-1.0, 1.0)
            prev = prev * 0.45 + noise * 0.55
            buffer[idx] += (noise - prev * 0.55) * env * volume
        }
    }

    private fun normalizeToPcm(mix: DoubleArray): ShortArray {
        val out = ShortArray(mix.size)
        for (i in mix.indices) {
            val clamped = mix[i].coerceIn(-0.92, 0.92)
            out[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    /**
     * Lobby loop: airy lo-fi kalimba pentatonic melody (~84 BPM) + gentle low bass roots.
     */
    internal fun synthLobbyLoop(): ShortArray {
        val beatSec = 60.0 / 84.0
        val stepSec = beatSec * 0.5
        val melody = doubleArrayOf(
            523.25, 0.0, 659.25, 0.0, 783.99, 659.25, 587.33, 0.0,
            440.00, 0.0, 523.25, 0.0, 659.25, 0.0, 587.33, 0.0,
            523.25, 0.0, 659.25, 783.99, 880.00, 0.0, 783.99, 659.25,
            587.33, 0.0, 523.25, 0.0, 392.00, 0.0, 440.00, 0.0
        )
        val totalSamples = (melody.size * stepSec * SAMPLE_RATE).toInt()
        val mix = DoubleArray(totalSamples)

        melody.forEachIndexed { i, freq ->
            if (freq > 0.0) {
                addKalimbaNote(mix, (i * stepSec * SAMPLE_RATE).toInt(), freq, 0.62, 0.145)
            }
        }
        val bassRoots = listOf(0 to 130.81, 8 to 110.00, 16 to 174.61, 24 to 196.00)
        bassRoots.forEach { (step, freq) ->
            addLowBassNote(mix, (step * stepSec * SAMPLE_RATE).toInt(), freq, stepSec * 7.4, 0.105)
        }
        return normalizeToPcm(mix)
    }

    /**
     * Play loop: warm focused marimba arpeggio (~88 BPM) + soft quarter-beat bass + light brush.
     */
    internal fun synthPlayLoop(): ShortArray {
        val beatSec = 60.0 / 88.0
        val stepSec = beatSec * 0.5
        val pattern = doubleArrayOf(
            392.00, 523.25, 659.25, 523.25, 440.00, 523.25, 587.33, 0.0,
            329.63, 440.00, 523.25, 440.00, 392.00, 0.0, 440.00, 523.25,
            349.23, 440.00, 523.25, 659.25, 587.33, 523.25, 440.00, 0.0,
            392.00, 440.00, 523.25, 587.33, 659.25, 587.33, 523.25, 0.0
        )
        val totalSamples = (pattern.size * stepSec * SAMPLE_RATE).toInt()
        val mix = DoubleArray(totalSamples)

        pattern.forEachIndexed { i, freq ->
            if (freq > 0.0) {
                addKalimbaNote(mix, (i * stepSec * SAMPLE_RATE).toInt(), freq, 0.44, 0.135)
            }
        }
        val bassNotes = listOf(130.81, 130.81, 110.00, 110.00, 174.61, 174.61, 196.00, 146.83)
        bassNotes.forEachIndexed { idx, freq ->
            addLowBassNote(mix, (idx * 4 * stepSec * SAMPLE_RATE).toInt(), freq, stepSec * 3.4, 0.125)
        }
        for (i in pattern.indices step 2) {
            if (i % 4 == 2) {
                addSoftShaker(mix, (i * stepSec * SAMPLE_RATE).toInt(), 0.022)
            }
        }
        return normalizeToPcm(mix)
    }

    /**
     * Win loop: upbeat gentle kalimba celebration motif (~96 BPM) + warm Cmaj7 bass bloom.
     */
    internal fun synthWinLoop(): ShortArray {
        val beatSec = 60.0 / 96.0
        val stepSec = beatSec * 0.5
        val melody = doubleArrayOf(
            523.25, 659.25, 783.99, 1046.50, 0.0, 987.77, 783.99, 0.0,
            659.25, 783.99, 880.00, 1046.50, 0.0, 880.00, 783.99, 0.0,
            523.25, 659.25, 783.99, 987.77, 1046.50, 0.0, 783.99, 0.0,
            659.25, 0.0, 587.33, 0.0, 523.25, 0.0, 0.0, 0.0
        )
        val totalSamples = (melody.size * stepSec * SAMPLE_RATE).toInt()
        val mix = DoubleArray(totalSamples)

        melody.forEachIndexed { i, freq ->
            if (freq > 0.0) {
                addKalimbaNote(mix, (i * stepSec * SAMPLE_RATE).toInt(), freq, 0.58, 0.145)
            }
        }
        val bassRoots = listOf(0 to 130.81, 8 to 174.61, 16 to 196.00, 24 to 130.81)
        bassRoots.forEach { (step, freq) ->
            addLowBassNote(mix, (step * stepSec * SAMPLE_RATE).toInt(), freq, stepSec * 6.8, 0.115)
        }
        return normalizeToPcm(mix)
    }
}

/**
 * Zero-asset procedural SFX engine paired with the global [BGM] music engine.
 */
class GameAudioEngine {
    private val sampleRate = 22050

    var sfxEnabled: Boolean = true
    var musicEnabled: Boolean
        get() = !BGM.isMuted()
        set(value) {
            BGM.setMuted(!value)
        }

    var bgmMode: BgmMode
        get() = BGM.getMode()
        set(value) {
            BGM.setMode(value)
        }

    private var eraseTrack: AudioTrack? = null
    private var bounceMetalTrack: AudioTrack? = null
    private var bounceSlateTrack: AudioTrack? = null
    private var shieldBlockTrack: AudioTrack? = null
    private var armorCrackTrack: AudioTrack? = null
    private var cannonTrack: AudioTrack? = null
    private var guardPoofTrack: AudioTrack? = null
    private var winTrack: AudioTrack? = null
    private var failTrack: AudioTrack? = null

    private var lastEraseTimeMs = 0L

    init {
        BGM.init()
        runCatching {
            eraseTrack = buildStaticTrack(synthEraseTick())
            bounceMetalTrack = buildStaticTrack(synthPing(780.0, 420.0, 0.085, 0.20))
            bounceSlateTrack = buildStaticTrack(synthPing(180.0, 75.0, 0.075, 0.24))
            shieldBlockTrack = buildStaticTrack(synthShieldClang())
            armorCrackTrack = buildStaticTrack(synthArmorCrack())
            cannonTrack = buildStaticTrack(synthCannon())
            guardPoofTrack = buildStaticTrack(synthGuardPoof())
            winTrack = buildStaticTrack(synthWinChord())
            failTrack = buildStaticTrack(synthFail())
        }
    }

    fun unlockBgm() {
        BGM.unlock()
    }

    fun onForegroundChanged(isForeground: Boolean) {
        BGM.onForegroundChanged(isForeground)
    }

    fun playEraseTick() {
        if (!sfxEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastEraseTimeMs < 65L) return
        lastEraseTimeMs = now
        replay(eraseTrack)
    }

    fun playMetalBounce() {
        if (!sfxEnabled) return
        replay(bounceMetalTrack)
    }

    fun playSlateBounce() {
        if (!sfxEnabled) return
        replay(bounceSlateTrack)
    }

    fun playShieldBlock() {
        if (!sfxEnabled) return
        replay(shieldBlockTrack)
    }

    fun playArmorCrack() {
        if (!sfxEnabled) return
        replay(armorCrackTrack)
    }

    fun playCannonFire() {
        if (!sfxEnabled) return
        replay(cannonTrack)
    }

    fun playGuardPoof() {
        if (!sfxEnabled) return
        replay(guardPoofTrack)
    }

    fun playWin() {
        if (!sfxEnabled) return
        replay(winTrack)
    }

    fun playFail() {
        if (!sfxEnabled) return
        replay(failTrack)
    }

    fun release() {
        BGM.release()
        listOf(
            eraseTrack,
            bounceMetalTrack,
            bounceSlateTrack,
            shieldBlockTrack,
            armorCrackTrack,
            cannonTrack,
            guardPoofTrack,
            winTrack,
            failTrack
        ).forEach { track ->
            runCatching {
                track?.stop()
                track?.release()
            }
        }
    }

    private fun replay(track: AudioTrack?) {
        if (track == null) return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        }
    }

    private fun buildStaticTrack(pcm: ShortArray): AudioTrack {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()
        val track = AudioTrack(
            attributes,
            format,
            pcm.size * 2,
            AudioTrack.MODE_STATIC,
            android.media.AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        track.write(pcm, 0, pcm.size)
        return track
    }

    private fun synthEraseTick(): ShortArray {
        val count = (sampleRate * 0.04).toInt()
        val out = ShortArray(count)
        var prev = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = sin(t * PI) * 0.10
            val noise = Random.nextDouble(-1.0, 1.0)
            prev = prev * 0.62 + noise * 0.38
            out[i] = (prev * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthPing(startFreq: Double, endFreq: Double, durationSec: Double, vol: Double): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.5) * vol
            out[i] = (sin(phase) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthShieldClang(): ShortArray {
        val count = (sampleRate * 0.14).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 20.0) * 0.28
            val wave = sin(2.0 * PI * 980.0 * t) * 0.5 + sin(2.0 * PI * 1470.0 * t) * 0.35 + sin(2.0 * PI * 2120.0 * t) * 0.15
            out[i] = (wave * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthArmorCrack(): ShortArray {
        val count = (sampleRate * 0.16).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 14.0) * 0.30
            val wave = sin(2.0 * PI * (420.0 - 180.0 * t * 4.0) * t) * 0.6 +
                Random.nextDouble(-0.5, 0.5) * exp(-t * 28.0) * 0.6
            out[i] = (wave * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthCannon(): ShortArray {
        val count = (sampleRate * 0.14).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = 165.0 - 110.0 * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 7.5) * 0.34
            val punch = sin(phase) * 0.8 + Random.nextDouble(-0.2, 0.2) * exp(-t * 14.0)
            out[i] = (punch * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthGuardPoof(): ShortArray {
        val count = (sampleRate * 0.20).toInt()
        val out = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            p1 += 2.0 * PI * (420.0 + 440.0 * t) / sampleRate
            p2 += 2.0 * PI * (630.0 + 620.0 * t) / sampleRate
            val env = exp(-t * 5.6) * 0.26
            val puff = Random.nextDouble(-0.3, 0.3) * exp(-t * 18.0)
            out[i] = ((sin(p1) * 0.55 + sin(p2) * 0.30 + puff) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthWinChord(): ShortArray {
        val notes = listOf(523.25, 659.25, 783.99, 1046.5)
        val totalSamples = (sampleRate * 0.62).toInt()
        val out = ShortArray(totalSamples)
        notes.forEachIndexed { idx, freq ->
            val start = (idx * sampleRate * 0.08).toInt()
            var phase = 0.0
            for (i in start until totalSamples) {
                val localT = (i - start).toDouble() / (sampleRate * 0.38)
                if (localT > 1.0) break
                phase += 2.0 * PI * freq / sampleRate
                val env = exp(-localT * 4.2) * 0.20
                val mixed = out[i] + (sin(phase) * env * Short.MAX_VALUE).toInt()
                out[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    private fun synthFail(): ShortArray {
        val count = (sampleRate * 0.28).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = if (t < 0.5) 245.0 else 190.0
            phase += 2.0 * PI * freq / sampleRate
            val env = (1.0 - t) * 0.20
            out[i] = (sin(phase) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
