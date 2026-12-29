package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import com.example.data.AudioProjectState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/**
 * Dual-mode audio engine:
 * - Plays imported audio files via MediaPlayer when a user picks an audio track.
 * - Synthesizes a live, warm multi-channel studio loop via AudioTrack PCM so
 *   Beat, Sub Bass, Warm Pad, Air Spark, BPM, Pitch, Mute/Solo, and EQ sliders
 *   have immediate audible feedback on device.
 */
class AudioSynthEngine(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Default)
    private var synthJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var latestState: AudioProjectState = AudioProjectState()

    @Volatile
    private var peakLeft: Float = 0f

    @Volatile
    private var peakRight: Float = 0f

    @Volatile
    private var stepPhase: Float = 0f

    fun updateState(state: AudioProjectState) {
        latestState = state
        mediaPlayer?.let { mp ->
            runCatching {
                val vol = (state.masterGain * 1f).coerceIn(0f, 1f)
                mp.setVolume(vol, vol)
                mp.isLooping = state.loopEnabled
            }
        }
    }

    fun start(state: AudioProjectState) {
        stop()
        latestState = state

        val uriStr = state.importedTrackUri
        if (!uriStr.isNullOrBlank()) {
            val started = startMediaPlayer(Uri.parse(uriStr), state)
            if (started) return
        }
        startSynthLoop()
    }

    private fun startMediaPlayer(uri: Uri, state: AudioProjectState): Boolean = runCatching {
        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            setDataSource(context, uri)
            isLooping = state.loopEnabled
            prepare()
            val v = state.masterGain.coerceIn(0f, 1f)
            setVolume(v, v)
            start()
        }
        mediaPlayer = mp
        synthJob = scope.launch {
            var tick = 0f
            while (isActive && mediaPlayer != null) {
                tick += 0.14f
                val g = latestState.masterGain
                peakLeft = (0.35f + 0.55f * abs(sin(tick * 1.9f))) * g
                peakRight = (0.30f + 0.55f * abs(sin(tick * 2.3f + 0.8f))) * g
                stepPhase = (stepPhase + 0.03f) % 1f
                kotlinx.coroutines.delay(50)
            }
        }
        true
    }.getOrDefault(false)

    private fun startSynthLoop() {
        val sampleRate = 22050
        val bufferSamples = 512
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(bufferSamples * 4)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormatBuilderCompat.build(sampleRate),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        audioTrack = track
        runCatching { track.play() }

        val pcm = ShortArray(bufferSamples * 2)
        val chordRoots = doubleArrayOf(220.0, 174.61, 196.0, 164.81) // Am - F - G - Em

        synthJob = scope.launch {
            var sampleIndex = 0L
            while (isActive) {
                val st = latestState
                val anySolo = st.channels.any { it.solo }
                fun gainFor(idx: Int): Pair<Float, Float> {
                    val ch = st.channels.getOrNull(idx) ?: return 0f to 0f
                    val active = if (anySolo) ch.solo else !ch.muted
                    if (!active) return 0f to 0f
                    val vol = ch.volume.coerceIn(0f, 1f)
                    val pan = ch.pan.coerceIn(-1f, 1f)
                    val left = vol * ((1f - pan).coerceIn(0f, 1.2f))
                    val right = vol * ((1f + pan).coerceIn(0f, 1.2f))
                    return left to right
                }

                val (drumL, drumR) = gainFor(0)
                val (bassL, bassR) = gainFor(1)
                val (padL, padR) = gainFor(2)
                val (airL, airR) = gainFor(3)

                val eqLowBoost = 1f + (st.eqBandsDb.getOrElse(0) { 0f } / 24f)
                val eqMidBoost = 1f + (st.eqBandsDb.getOrElse(2) { 0f } / 24f)
                val eqHighBoost = 1f + (st.eqBandsDb.getOrElse(4) { 0f } / 24f)
                val pitchMul = 2.0.pow(st.pitchSemitones / 12.0)

                val beatsPerSec = st.bpm.coerceIn(60, 180) / 60.0
                var maxL = 0f
                var maxR = 0f

                for (i in 0 until bufferSamples) {
                    val t = sampleIndex.toDouble() / sampleRate.toDouble()
                    val beatPos = t * beatsPerSec
                    val barStep = (beatPos * 2.0) % 8.0
                    val beatFrac = beatPos % 1.0
                    val chordIdx = ((beatPos / 4.0).toInt()) % chordRoots.size
                    val root = chordRoots[chordIdx] * pitchMul

                    // Soft punchy kick on every beat + gentle hat accent
                    val kickEnv = if (beatFrac < 0.25) (1.0 - beatFrac / 0.25).pow(2.5) else 0.0
                    val kickFreq = 52.0 + 75.0 * kickEnv
                    val kick = sin(2.0 * PI * kickFreq * beatFrac / beatsPerSec) * kickEnv * 0.72 * eqLowBoost

                    val isHat = (barStep % 1.0) < 0.08
                    val hatEnv = if (isHat) (1.0 - (barStep % 1.0) / 0.08) else 0.0
                    val hat = (((sampleIndex * 1103515245L + 12345L) and 0x7FFF).toDouble() / 16384.0 - 1.0) * hatEnv * 0.14 * eqHighBoost

                    val drumSample = (kick + hat).toFloat()

                    // Sub Bass following root note
                    val bassEnv = (0.35 + 0.65 * (1.0 - (beatPos % 2.0) / 2.0).coerceAtLeast(0.0))
                    val bassSample = (sin(2.0 * PI * (root * 0.5) * t) * 0.45 * bassEnv * eqLowBoost).toFloat()

                    // Warm Chord Pad (root + minor third + fifth)
                    val p1 = sin(2.0 * PI * root * t)
                    val p2 = sin(2.0 * PI * root * 1.1892 * t)
                    val p3 = sin(2.0 * PI * root * 1.4983 * t)
                    val padSample = (((p1 + p2 + p3) / 3.0) * 0.22 * eqMidBoost).toFloat()

                    // Air shimmer harmonic
                    val shimmerEnv = 0.5 + 0.5 * sin(2.0 * PI * 0.25 * t)
                    val airSample = (sin(2.0 * PI * (root * 2.0) * t) * 0.08 * shimmerEnv * eqHighBoost).toFloat()

                    val outL = ((drumSample * drumL + bassSample * bassL + padSample * padL + airSample * airL) * st.masterGain)
                        .coerceIn(-0.98f, 0.98f)
                    val outR = ((drumSample * drumR + bassSample * bassR + padSample * padR + airSample * airR) * st.masterGain)
                        .coerceIn(-0.98f, 0.98f)

                    if (abs(outL) > maxL) maxL = abs(outL)
                    if (abs(outR) > maxR) maxR = abs(outR)

                    pcm[i * 2] = (outL * Short.MAX_VALUE).toInt().toShort()
                    pcm[i * 2 + 1] = (outR * Short.MAX_VALUE).toInt().toShort()
                    sampleIndex++
                }

                peakLeft = maxL
                peakRight = maxR
                stepPhase = ((sampleIndex.toDouble() / sampleRate.toDouble() * beatsPerSec / 4.0) % 1.0).toFloat()

                val written = runCatching { track.write(pcm, 0, pcm.size) }.getOrDefault(-1)
                if (written < 0) break
            }
        }
    }

    fun readMeter(): Triple<Float, Float, Float> = Triple(peakLeft, peakRight, stepPhase)

    fun stop() {
        synthJob?.cancel()
        synthJob = null
        audioTrack?.let { tr ->
            runCatching {
                tr.pause()
                tr.flush()
                tr.release()
            }
        }
        audioTrack = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
        peakLeft = 0f
        peakRight = 0f
    }
}

private object AudioFormatBuilderCompat {
    fun build(sampleRate: Int): AudioFormat = AudioFormat.Builder()
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(sampleRate)
        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
        .build()
}
