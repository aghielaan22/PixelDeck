package com.example.data.audio

import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.data.model.SynthKit
import com.example.data.model.SynthPadConfig
import com.example.data.model.SynthWaveform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "RetroSynthEngine"
private const val SAMPLE_RATE = 44100
private const val BUFFER_FRAMES = 512
const val VIZ_COLS = 8
const val VIZ_ROWS = 20

data class PadTelemetry(
    val levels: List<Float> = List(8) { 0f },
    /** Flattened 8 pads x 8 columns (0f..1f height bars normalized to 20 pixel rows). */
    val columns: List<FloatArray> = List(8) { FloatArray(VIZ_COLS) },
    val isRecording: Boolean = false,
    val recordedSeconds: Float = 0f,
    val hasRecording: Boolean = false,
    val currentStep: Int = -1,
    val activeBankIndex: Int = 0,
    val chainSlotIndex: Int = -1,
    val isLoopPlaying: Boolean = false
)

private class ActiveVoice(
    val pad: SynthPadConfig,
    val isEightBit: Boolean,
    private val customPcm: ShortArray? = null
) {
    var sampleIndex: Int = 0
    val totalSamples: Int = if (customPcm != null && customPcm.isNotEmpty()) {
        customPcm.size
    } else {
        max(
            (SAMPLE_RATE * ((pad.attackMs + pad.decayMs) / 1000f)).toInt(),
            512
        )
    }
    val attackSamples: Int = max((SAMPLE_RATE * (pad.attackMs / 1000f)).toInt(), 16)
    var phase: Double = 0.0
    var modPhase: Double = 0.0
    var lastCrushedSample: Float = 0f
    var crushCounter: Int = 0
    var peak: Float = 0f
    var finished: Boolean = false

    fun nextSample(): Float {
        if (sampleIndex >= totalSamples) {
            finished = true
            return 0f
        }
        val slice = customPcm
        if (slice != null && slice.isNotEmpty()) {
            val raw = (slice[sampleIndex] / 32767f) * pad.gain.coerceIn(0.2f, 1.15f)
            val tailFade = if (totalSamples - sampleIndex < 120) {
                (totalSamples - sampleIndex) / 120f
            } else 1f
            val s = raw * tailFade
            sampleIndex++
            val absS = kotlin.math.abs(s)
            if (absS > peak) peak = absS
            return s
        }
        val progress = sampleIndex.toFloat() / totalSamples.toFloat()
        val freq = pad.baseFreqHz + (pad.endFreqHz - pad.baseFreqHz) * progress.pow(0.75f)
        val env = if (sampleIndex < attackSamples) {
            sampleIndex.toFloat() / attackSamples.toFloat()
        } else {
            val decayProg = (sampleIndex - attackSamples).toFloat() / max(1, totalSamples - attackSamples)
            (1f - decayProg).pow(if (isEightBit) 1.55f else 1.85f)
        }

        val phaseInc = freq / SAMPLE_RATE.toDouble()
        phase += phaseInc
        if (phase >= 1.0) phase -= 1.0

        val tone = when (pad.waveform) {
            SynthWaveform.SQUARE -> if (phase < 0.5) 1f else -1f
            SynthWaveform.PULSE -> if (phase < 0.25) 1f else -1f
            SynthWaveform.TRIANGLE -> (1f - 4f * kotlin.math.abs((phase - 0.5).toFloat()))
            SynthWaveform.SAW -> (2f * phase.toFloat() - 1f)
            SynthWaveform.NOISE -> (Random.nextFloat() * 2f - 1f)
            SynthWaveform.FM_BLIP -> {
                modPhase += (freq * 2.5) / SAMPLE_RATE.toDouble()
                if (modPhase >= 1.0) modPhase -= 1.0
                val mod = sin(modPhase * 2.0 * PI) * 1.4
                sin((phase * 2.0 * PI) + mod).toFloat()
            }
        }

        val noise = if (pad.noiseMix > 0.01f && pad.waveform != SynthWaveform.NOISE) {
            (Random.nextFloat() * 2f - 1f) * pad.noiseMix
        } else {
            0f
        }

        var sample = (tone * (1f - pad.noiseMix * 0.45f) + noise) * env * pad.gain

        // Apply bitcrush & sample-rate hold for authentic retro arcade grit
        val crushFactor = if (isEightBit) max(pad.bitCrush, 0.35f) else pad.bitCrush * 0.7f
        val holdSteps = (1 + (crushFactor * 10f).toInt())
        if (crushCounter % holdSteps == 0) {
            val levels = if (isEightBit) {
                12f + (1f - crushFactor) * 40f
            } else {
                48f + (1f - crushFactor) * 180f
            }
            lastCrushedSample = floor(sample * levels) / levels
        }
        crushCounter++
        sample = lastCrushedSample

        sampleIndex++
        val absSample = kotlin.math.abs(sample)
        if (absSample > peak) peak = absSample
        return sample
    }
}

class RetroSynthEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val voices = CopyOnWriteArrayList<ActiveVoice>()
    private val padPeaks = FloatArray(8)
    private val vizHistory = Array(8) { FloatArray(VIZ_COLS) }
    private val customPadSamples = arrayOfNulls<ShortArray>(8)
    private val recordLock = Any()
    private var recordingBuffer: ByteArrayOutputStream? = null

    @Volatile
    private var isRunning = true
    @Volatile
    private var isRecordingFlag = false
    @Volatile
    private var recordedSamplesCount: Long = 0L
    @Volatile
    private var lastRecordedPcm: ByteArray? = null

    @Volatile
    private var activeKit: SynthKit = SynthKit.defaultArcadeKit()
    @Volatile
    private var loopPlaying = false
    @Volatile
    private var currentStepIndex = -1
    @Volatile
    private var currentChainSlot = 0
    @Volatile
    private var masterVolume: Float = 0.85f
    @Volatile
    private var fxCutoff: Float = 1f
    @Volatile
    private var fxDrive: Float = 0f
    @Volatile
    private var fxActive: Boolean = false
    private var lpState: Float = 0f

    private val _telemetry = MutableStateFlow(PadTelemetry())
    val telemetry: StateFlow<PadTelemetry> = _telemetry.asStateFlow()

    private var audioTrack: AudioTrack? = null

    init {
        startAudioMixer()
        startTelemetryPump()
        startSequencerClock()
    }

    fun setMasterVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
    }

    fun setXyFx(cutoff: Float, drive: Float, active: Boolean) {
        fxCutoff = cutoff.coerceIn(0.06f, 1f)
        fxDrive = drive.coerceIn(0f, 1f)
        fxActive = active
    }

    fun updateKit(kit: SynthKit) {
        activeKit = kit
    }

    fun setLoopPlaying(playing: Boolean) {
        loopPlaying = playing
        if (playing) {
            currentStepIndex = -1
            currentChainSlot = 0
        } else {
            currentStepIndex = -1
        }
    }

    fun stopAll() {
        loopPlaying = false
        currentStepIndex = -1
        currentChainSlot = 0
        voices.clear()
        if (isRecordingFlag) {
            stopRecording()
        }
        for (i in 0 until 8) {
            padPeaks[i] = 0f
        }
    }

    fun setPadCustomSample(padIndex: Int, pcm: ShortArray?) {
        if (padIndex !in 0..7) return
        customPadSamples[padIndex] = pcm?.takeIf { it.isNotEmpty() }
    }

    fun clearPadCustomSample(padIndex: Int) {
        if (padIndex !in 0..7) return
        customPadSamples[padIndex] = null
    }

    fun hasCustomSample(padIndex: Int): Boolean =
        padIndex in 0..7 && customPadSamples[padIndex] != null

    fun triggerPad(padIndex: Int) {
        val kit = activeKit
        val pad = kit.pads.getOrNull(padIndex) ?: return
        val isEightBit = kit.bitMode.contains("8")
        // Cap simultaneous voices per pad to keep mix crisp
        if (voices.size > 20) {
            voices.removeAt(0)
        }
        val slice = if (padIndex in 0..7) customPadSamples[padIndex] else null
        voices.add(ActiveVoice(pad, isEightBit, slice))
        padPeaks[padIndex] = max(padPeaks[padIndex], 0.96f)
    }

    fun toggleRecording(): Boolean {
        return if (isRecordingFlag) {
            stopRecording()
            false
        } else {
            startRecording()
            true
        }
    }

    private fun startRecording() {
        synchronized(recordLock) {
            recordingBuffer = ByteArrayOutputStream(SAMPLE_RATE * 2 * 10)
            recordedSamplesCount = 0L
            isRecordingFlag = true
        }
    }

    private fun stopRecording() {
        synchronized(recordLock) {
            isRecordingFlag = false
            val bytes = recordingBuffer?.toByteArray()
            if (bytes != null && bytes.isNotEmpty()) {
                lastRecordedPcm = bytes
            }
            recordingBuffer = null
        }
    }

    suspend fun exportWavToMediaStore(context: Context, kitName: String): Result<String> =
        withContext(Dispatchers.IO) {
            val pcmData = synchronized(recordLock) {
                if (isRecordingFlag) {
                    val live = recordingBuffer?.toByteArray()
                    if (live != null && live.isNotEmpty()) live else lastRecordedPcm
                } else {
                    lastRecordedPcm
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Record a take first before exporting WAV audio.")
            )

            runCatching {
                val safeName = kitName.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "pixeldeck_take" }
                val fileName = "${safeName}_${System.currentTimeMillis()}.wav"

                val wavBytes = wrapPcmAsWav(pcmData)
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/PixelDeck")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
                val uri = resolver.insert(collection, values)
                    ?: error("Could not create MediaStore WAV entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(wavBytes)
                } ?: error("Could not open WAV output stream.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                fileName
            }
        }

    /**
     * Renders a looped PCM16 mono buffer of the active kit's groove for exact [durationSec],
     * ready to be AAC-encoded and muxed straight into exported MP4 videos.
     */
    fun renderLoopPcm(kit: SynthKit, durationSec: Float): ShortArray {
        val safeSec = durationSec.coerceIn(0.5f, 30f)
        val totalSamples = (safeSec * SAMPLE_RATE).toInt().coerceAtLeast(1024)
        val chain = if (kit.songChain.isNotEmpty()) kit.songChain else listOf(kit.activeBankIndex)
        val bpm = kit.bpm.coerceIn(70, 190)
        val sixteenthSec = 60.0 / bpm / 4.0
        val swing = kit.swing.coerceIn(0f, 0.42f).toDouble()
        val isEightBit = kit.bitMode.contains("8")

        val triggers = mutableListOf<Pair<Int, SynthPadConfig>>()
        var timeSec = 0.0
        var barCursor = 0
        while (timeSec < safeSec) {
            val bankIdx = chain[barCursor % chain.size]
            val bankPat = kit.bankPattern(bankIdx)
            for (step in 0 until 16) {
                if (timeSec >= safeSec) break
                val samplePos = (timeSec * SAMPLE_RATE).toInt()
                bankPat.forEachIndexed { padIdx, row ->
                    if (row.getOrNull(step) == true) {
                        kit.pads.getOrNull(padIdx)?.let { pad -> triggers.add(samplePos to pad) }
                    }
                }
                val stepDur = if (step % 2 == 0) sixteenthSec * (1.0 + swing) else sixteenthSec * (1.0 - swing)
                timeSec += stepDur
            }
            barCursor++
        }
        triggers.sortBy { it.first }

        val pcmShorts = ShortArray(totalSamples)
        val activeVoices = mutableListOf<ActiveVoice>()
        var trigPtr = 0
        val fadeOutSamples = (SAMPLE_RATE * 0.12f).toInt()
        for (i in 0 until totalSamples) {
            while (trigPtr < triggers.size && triggers[trigPtr].first <= i) {
                if (activeVoices.size > 20) activeVoices.removeAt(0)
                val pad = triggers[trigPtr].second
                val slice = if (pad.index in 0..7) customPadSamples[pad.index] else null
                activeVoices.add(ActiveVoice(pad, isEightBit, slice))
                trigPtr++
            }
            var mix = 0f
            val iter = activeVoices.iterator()
            while (iter.hasNext()) {
                val v = iter.next()
                mix += v.nextSample()
                if (v.finished) iter.remove()
            }
            val env = if (i > totalSamples - fadeOutSamples) {
                ((totalSamples - i).toFloat() / fadeOutSamples.toFloat()).coerceIn(0f, 1f)
            } else 1f
            val clamped = min(1f, max(-1f, mix * 0.6f * masterVolume * env))
            pcmShorts[i] = (clamped * 32767f).toInt().toShort()
        }
        return pcmShorts
    }

    /** Renders the entire chained song (A/B/C/D pattern banks + swing) offline to a WAV file in Music/PixelDeck/. */
    suspend fun exportSongWavToMediaStore(context: Context, kit: SynthKit): Result<String> =
        withContext(Dispatchers.Default) {
            runCatching {
                val chain = if (kit.songChain.isNotEmpty()) kit.songChain else listOf(kit.activeBankIndex)
                val bpm = kit.bpm.coerceIn(70, 190)
                val sixteenthSec = 60.0 / bpm / 4.0
                val swing = kit.swing.coerceIn(0f, 0.42f).toDouble()
                val isEightBit = kit.bitMode.contains("8")

                // Pre-calculate trigger schedule across all bars in the song chain
                var timeSec = 0.0
                val triggers = mutableListOf<Pair<Int, SynthPadConfig>>()
                chain.forEach { bankIdx ->
                    val bankPat = kit.bankPattern(bankIdx)
                    for (step in 0 until 16) {
                        val samplePos = (timeSec * SAMPLE_RATE).toInt()
                        bankPat.forEachIndexed { padIdx, row ->
                            if (row.getOrNull(step) == true) {
                                kit.pads.getOrNull(padIdx)?.let { pad ->
                                    triggers.add(samplePos to pad)
                                }
                            }
                        }
                        val stepDur = if (step % 2 == 0) {
                            sixteenthSec * (1.0 + swing)
                        } else {
                            sixteenthSec * (1.0 - swing)
                        }
                        timeSec += stepDur
                    }
                }
                val tailSamples = (SAMPLE_RATE * 0.65).toInt()
                val totalSamples = (timeSec * SAMPLE_RATE).toInt() + tailSamples
                val pcmShorts = ShortArray(totalSamples)
                val activeVoices = mutableListOf<ActiveVoice>()
                var trigPtr = 0
                triggers.sortBy { it.first }

                for (i in 0 until totalSamples) {
                    while (trigPtr < triggers.size && triggers[trigPtr].first <= i) {
                        if (activeVoices.size > 24) activeVoices.removeAt(0)
                        val pad = triggers[trigPtr].second
                        val slice = if (pad.index in 0..7) customPadSamples[pad.index] else null
                        activeVoices.add(ActiveVoice(pad, isEightBit, slice))
                        trigPtr++
                    }
                    var mix = 0f
                    val iter = activeVoices.iterator()
                    while (iter.hasNext()) {
                        val v = iter.next()
                        mix += v.nextSample()
                        if (v.finished) iter.remove()
                    }
                    val clamped = min(1f, max(-1f, mix * 0.62f * masterVolume))
                    pcmShorts[i] = (clamped * 32767f).toInt().toShort()
                }

                val byteBuf = ByteBuffer.allocate(pcmShorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                pcmShorts.forEach { byteBuf.putShort(it) }
                val wavBytes = wrapPcmAsWav(byteBuf.array())

                withContext(Dispatchers.IO) {
                    val safeName = kit.name.lowercase()
                        .replace(Regex("[^a-z0-9]+"), "_")
                        .trim('_')
                        .ifBlank { "pixeldeck_song" }
                    val fileName = "${safeName}_song_${System.currentTimeMillis()}.wav"
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/PixelDeck")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                    }
                    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else {
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                    }
                    val uri = resolver.insert(collection, values)
                        ?: error("Could not create MediaStore WAV entry.")
                    resolver.openOutputStream(uri)?.use { out -> out.write(wavBytes) }
                        ?: error("Could not open WAV output stream.")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }
                    fileName
                }
            }
        }

    /**
     * Renders every active pad in the kit's song chain (or active bank) into its own
     * isolated mono 16-bit WAV stem file inside Music/PixelDeck/.
     */
    suspend fun exportPadStemsToMediaStore(context: Context, kit: SynthKit): Result<Int> =
        withContext(Dispatchers.Default) {
            runCatching {
                val chain = if (kit.songChain.isNotEmpty()) kit.songChain else listOf(kit.activeBankIndex)
                val bpm = kit.bpm.coerceIn(70, 190)
                val sixteenthSec = 60.0 / bpm / 4.0
                val swing = kit.swing.coerceIn(0f, 0.42f).toDouble()
                val isEightBit = kit.bitMode.contains("8")
                val safeKit = kit.name.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "pixeldeck_kit" }
                val stamp = System.currentTimeMillis()
                var exportedCount = 0

                for (padIdx in 0 until kit.pads.size.coerceAtMost(8)) {
                    val pad = kit.pads[padIdx]
                    var timeSec = 0.0
                    val triggers = mutableListOf<Int>()
                    chain.forEach { bankIdx ->
                        val row = kit.bankPattern(bankIdx).getOrNull(padIdx).orEmpty()
                        for (step in 0 until 16) {
                            if (row.getOrNull(step) == true) {
                                triggers.add((timeSec * SAMPLE_RATE).toInt())
                            }
                            timeSec += if (step % 2 == 0) sixteenthSec * (1.0 + swing) else sixteenthSec * (1.0 - swing)
                        }
                    }
                    if (triggers.isEmpty()) continue

                    val tailSamples = (SAMPLE_RATE * 0.55).toInt()
                    val totalSamples = (timeSec * SAMPLE_RATE).toInt() + tailSamples
                    val pcmShorts = ShortArray(totalSamples)
                    val activeVoices = mutableListOf<ActiveVoice>()
                    var trigPtr = 0

                    for (i in 0 until totalSamples) {
                        while (trigPtr < triggers.size && triggers[trigPtr] <= i) {
                            val slice = if (padIdx in 0..7) customPadSamples[padIdx] else null
                            activeVoices.add(ActiveVoice(pad, isEightBit, slice))
                            trigPtr++
                        }
                        var mix = 0f
                        val iter = activeVoices.iterator()
                        while (iter.hasNext()) {
                            val v = iter.next()
                            mix += v.nextSample()
                            if (v.finished) iter.remove()
                        }
                        val clamped = min(1f, max(-1f, mix * 0.72f * masterVolume))
                        pcmShorts[i] = (clamped * 32767f).toInt().toShort()
                    }

                    val byteBuf = ByteBuffer.allocate(pcmShorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                    pcmShorts.forEach { byteBuf.putShort(it) }
                    val wavBytes = wrapPcmAsWav(byteBuf.array())
                    val safePad = pad.label.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "pad${padIdx + 1}" }
                    val fileName = "${safeKit}_stem_${padIdx + 1}_${safePad}_$stamp.wav"

                    withContext(Dispatchers.IO) {
                        val resolver = context.contentResolver
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                            put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/PixelDeck/Stems")
                                put(MediaStore.MediaColumns.IS_PENDING, 1)
                            }
                        }
                        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        } else {
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                        }
                        val uri = resolver.insert(collection, values) ?: error("Could not create stem WAV entry.")
                        resolver.openOutputStream(uri)?.use { out -> out.write(wavBytes) }
                            ?: error("Could not write stem WAV.")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            values.clear()
                            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                            resolver.update(uri, values, null, null)
                        }
                    }
                    exportedCount++
                }
                if (exportedCount == 0) {
                    error("No active sequencer steps found to export as stems.")
                }
                exportedCount
            }
        }

    private fun wrapPcmAsWav(pcmData: ByteArray): ByteArray {
        val totalDataLen = pcmData.size + 36
        val byteRate = SAMPLE_RATE * 2 // mono 16-bit
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // AudioFormat PCM
            putShort(1.toShort()) // Mono
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(2.toShort()) // Block align
            putShort(16.toShort()) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        return header + pcmData
    }

    private fun startAudioMixer() {
        scope.launch(Dispatchers.IO) {
            try {
                val minBufBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(max(minBufBytes, BUFFER_FRAMES * 4))
                    .build()
                audioTrack = track
                track.play()

                val pcmShorts = ShortArray(BUFFER_FRAMES)
                val byteBuf = ByteBuffer.allocate(BUFFER_FRAMES * 2).order(ByteOrder.LITTLE_ENDIAN)

                while (isRunning) {
                    val active = voices.toList()
                    if (active.isEmpty() && !isRecordingFlag) {
                        pcmShorts.fill(0)
                        track.write(pcmShorts, 0, BUFFER_FRAMES)
                        continue
                    }

                    val framePeaks = FloatArray(8)
                    for (i in 0 until BUFFER_FRAMES) {
                        var mix = 0f
                        for (v in active) {
                            val s = v.nextSample()
                            mix += s
                            val idx = v.pad.index.coerceIn(0, 7)
                            val absS = kotlin.math.abs(s)
                            if (absS > framePeaks[idx]) framePeaks[idx] = absS
                        }
                        // Apply live XY Synth FX pad filter & arcade drive when engaged
                        var processed = mix * 0.65f * masterVolume
                        if (fxActive) {
                            val driveAmt = 1f + fxDrive * 3.8f
                            processed = kotlin.math.tanh((processed * driveAmt).toDouble()).toFloat()
                            val alpha = (fxCutoff * fxCutoff).coerceIn(0.025f, 1f)
                            lpState += alpha * (processed - lpState)
                            processed = lpState
                        } else {
                            lpState = processed
                        }
                        val clamped = min(1f, max(-1f, processed))
                        pcmShorts[i] = (clamped * 32767f).toInt().toShort()
                    }
                    voices.removeAll { it.finished }
                    for (p in 0 until 8) {
                        if (framePeaks[p] > padPeaks[p]) {
                            padPeaks[p] = min(1f, framePeaks[p] * 1.25f)
                        }
                    }

                    track.write(pcmShorts, 0, BUFFER_FRAMES)

                    if (isRecordingFlag) {
                        byteBuf.clear()
                        for (s in pcmShorts) {
                            byteBuf.putShort(s)
                        }
                        synchronized(recordLock) {
                            recordingBuffer?.write(byteBuf.array(), 0, BUFFER_FRAMES * 2)
                            recordedSamplesCount += BUFFER_FRAMES
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "AudioTrack mixer error", e)
            }
        }
    }

    private fun startTelemetryPump() {
        scope.launch {
            while (isRunning) {
                val levels = List(8) { p ->
                    val current = padPeaks[p]
                    padPeaks[p] = (current * 0.78f).let { if (it < 0.015f) 0f else it }
                    val hist = vizHistory[p]
                    // Shift columns slightly and inject fresh harmonic energy at center/right
                    for (c in 0 until VIZ_COLS - 1) {
                        hist[c] = (hist[c] * 0.55f + hist[c + 1] * 0.45f)
                    }
                    val jitter = if (current > 0.04f) (0.72f + Random.nextFloat() * 0.42f) else 0f
                    hist[VIZ_COLS - 1] = min(1f, current * jitter)
                    // Make symmetric-ish lively bars when active
                    val avg = current
                    for (c in 0 until VIZ_COLS) {
                        val centerWeight = 1f - kotlin.math.abs((c - 3.5f) / 4.5f) * 0.35f
                        val wave = if (avg > 0.03f) (0.65f + Random.nextFloat() * 0.5f) * avg * centerWeight else hist[c] * 0.72f
                        hist[c] = min(1f, max(hist[c] * 0.65f, wave)).let { if (it < 0.02f) 0f else it }
                    }
                    current
                }
                val kitSnapshot = activeKit
                val playingBank = if (kitSnapshot.chainModeEnabled && kitSnapshot.songChain.isNotEmpty()) {
                    kitSnapshot.songChain[currentChainSlot.coerceIn(0, kitSnapshot.songChain.lastIndex)]
                } else {
                    kitSnapshot.activeBankIndex
                }
                _telemetry.value = PadTelemetry(
                    levels = levels,
                    columns = vizHistory.map { it.copyOf() },
                    isRecording = isRecordingFlag,
                    recordedSeconds = recordedSamplesCount.toFloat() / SAMPLE_RATE.toFloat(),
                    hasRecording = lastRecordedPcm != null || recordedSamplesCount > 0L,
                    currentStep = currentStepIndex,
                    activeBankIndex = playingBank,
                    chainSlotIndex = if (kitSnapshot.chainModeEnabled && loopPlaying) currentChainSlot else -1,
                    isLoopPlaying = loopPlaying
                )
                delay(42L)
            }
        }
    }

    private fun startSequencerClock() {
        scope.launch {
            while (isRunning) {
                if (!loopPlaying) {
                    delay(40L)
                    continue
                }
                val kit = activeKit
                val nextStep = (currentStepIndex + 1) % 16
                if (nextStep == 0 && currentStepIndex == 15 && kit.chainModeEnabled && kit.songChain.isNotEmpty()) {
                    currentChainSlot = (currentChainSlot + 1) % kit.songChain.size
                }
                currentStepIndex = nextStep

                val playBankIdx = if (kit.chainModeEnabled && kit.songChain.isNotEmpty()) {
                    kit.songChain[currentChainSlot.coerceIn(0, kit.songChain.lastIndex)]
                } else {
                    kit.activeBankIndex
                }
                val activePattern = kit.bankPattern(playBankIdx)

                activePattern.forEachIndexed { padIndex, row ->
                    if (row.getOrNull(nextStep) == true) {
                        triggerPad(padIndex)
                    }
                }
                val baseSixteenthMs = (60_000.0 / kit.bpm.coerceIn(70, 190)) / 4.0
                val swing = kit.swing.coerceIn(0f, 0.42f).toDouble()
                val stepMs = if (nextStep % 2 == 0) {
                    baseSixteenthMs * (1.0 + swing)
                } else {
                    baseSixteenthMs * (1.0 - swing)
                }
                delay(stepMs.toLong().coerceAtLeast(45L))
            }
        }
    }

    fun release() {
        isRunning = false
        loopPlaying = false
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }
}
