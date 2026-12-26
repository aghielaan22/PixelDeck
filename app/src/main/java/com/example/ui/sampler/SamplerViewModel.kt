package com.example.ui.sampler

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.audio.RetroSynthEngine
import com.example.data.model.SynthKit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val SAMPLE_RATE = 44100
private const val MAX_RECORD_SECONDS = 6

data class SamplerSlice(
    val index: Int,
    val startFrac: Float,
    val endFrac: Float,
    val pitch: Float = 1.0f,
    val reverse: Boolean = false
)

data class SamplerUiState(
    val sourceLabel: String = "No sample loaded",
    val waveformBars: List<Float> = List(64) { 0f },
    val durationSec: Float = 0f,
    val slices: List<SamplerSlice> = List(8) { i ->
        SamplerSlice(index = i, startFrac = i / 8f, endFrac = (i + 1) / 8f)
    },
    val selectedSliceIndex: Int = 0,
    val activePlayingSlice: Int = -1,
    val sensitivity: Float = 0.5f,
    val isRecording: Boolean = false,
    val isSequencerPlaying: Boolean = false,
    val currentStep: Int = -1,
    val sequence: List<Int> = List(16) { i -> if (i % 4 == 0) 0 else if (i % 4 == 2) 2 else -1 },
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SamplerViewModel(
    private val synthEngine: RetroSynthEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(SamplerUiState())
    val uiState: StateFlow<SamplerUiState> = _uiState.asStateFlow()

    private var pcmBuffer: ShortArray = ShortArray(0)
    private var recordingJob: Job? = null
    private var seqJob: Job? = null

    fun loadFromActiveKit(kit: SynthKit) {
        viewModelScope.launch {
            val rendered = withContext(Dispatchers.Default) {
                synthEngine.renderLoopPcm(kit, 2.2f)
            }
            ingestPcm(rendered, "Kit: ${kit.name}")
        }
    }

    @SuppressLint("MissingPermission")
    fun startMicRecording() {
        if (_uiState.value.isRecording) return
        recordingJob?.cancel()
        recordingJob = viewModelScope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _uiState.update { it.copy(errorMessage = "Microphone unavailable right now. Try chopping the active Beat Kit!") }
                return@launch
            }

            val maxSamples = SAMPLE_RATE * MAX_RECORD_SECONDS
            val captured = ArrayList<Short>(SAMPLE_RATE * 2)
            val chunk = ShortArray(1024)
            _uiState.update { it.copy(isRecording = true, errorMessage = null, statusMessage = "Recording mic… tap Stop when ready") }

            try {
                recorder.startRecording()
                while (isActive && captured.size < maxSamples && _uiState.value.isRecording) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        for (i in 0 until read) {
                            if (captured.size < maxSamples) captured.add(chunk[i])
                        }
                        if (captured.size % 4096 < read) {
                            val bars = buildWaveform(captured.toShortArray(), 64)
                            _uiState.update {
                                it.copy(
                                    waveformBars = bars,
                                    durationSec = captured.size / SAMPLE_RATE.toFloat()
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Mic capture error.") }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                val finalPcm = captured.toShortArray()
                _uiState.update { it.copy(isRecording = false) }
                if (finalPcm.size > 1024) {
                    ingestPcm(finalPcm, "Mic Recording")
                }
            }
        }
    }

    fun stopMicRecording() {
        _uiState.update { it.copy(isRecording = false) }
    }

    private fun ingestPcm(samples: ShortArray, label: String) {
        pcmBuffer = samples
        val bars = buildWaveform(samples, 64)
        val slices = autoSlice(samples, _uiState.value.sensitivity)
        _uiState.update {
            it.copy(
                sourceLabel = label,
                waveformBars = bars,
                durationSec = samples.size / SAMPLE_RATE.toFloat(),
                slices = slices,
                selectedSliceIndex = 0,
                statusMessage = "Chopped \"$label\" into 8 playable slices"
            )
        }
    }

    fun updateSensitivity(value: Float) {
        val sens = value.coerceIn(0f, 1f)
        _uiState.update { it.copy(sensitivity = sens) }
        if (pcmBuffer.isNotEmpty()) {
            _uiState.update { it.copy(slices = autoSlice(pcmBuffer, sens)) }
        }
    }

    fun selectSlice(index: Int) {
        _uiState.update { it.copy(selectedSliceIndex = index.coerceIn(0, 7)) }
    }

    fun updateSelectedSlice(transform: (SamplerSlice) -> SamplerSlice) {
        val idx = _uiState.value.selectedSliceIndex
        _uiState.update { state ->
            state.copy(slices = state.slices.mapIndexed { i, s -> if (i == idx) transform(s) else s })
        }
    }

    fun triggerSlice(index: Int) {
        val safeIdx = index.coerceIn(0, 7)
        val slice = _uiState.value.slices.getOrNull(safeIdx) ?: return
        _uiState.update { it.copy(selectedSliceIndex = safeIdx, activePlayingSlice = safeIdx) }
        if (pcmBuffer.isEmpty()) return
        val extracted = extractSlicePcm(pcmBuffer, slice)
        viewModelScope.launch(Dispatchers.IO) {
            playPcmOneShot(extracted)
            delay(140)
            if (_uiState.value.activePlayingSlice == safeIdx) {
                _uiState.update { it.copy(activePlayingSlice = -1) }
            }
        }
    }

    fun toggleSeqStep(step: Int) {
        val activeSlice = _uiState.value.selectedSliceIndex
        _uiState.update { state ->
            val next = state.sequence.toMutableList()
            next[step] = if (next[step] == activeSlice) -1 else activeSlice
            state.copy(sequence = next)
        }
    }

    fun toggleSequencer(bpm: Int) {
        if (_uiState.value.isSequencerPlaying) {
            seqJob?.cancel()
            _uiState.update { it.copy(isSequencerPlaying = false, currentStep = -1) }
            return
        }
        if (pcmBuffer.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Record a mic clip or pull the Beat Kit first.") }
            return
        }
        _uiState.update { it.copy(isSequencerPlaying = true) }
        seqJob = viewModelScope.launch {
            var step = 0
            val stepMs = ((60_000f / bpm.coerceIn(60, 190)) / 4f).toLong().coerceIn(75L, 260L)
            while (isActive && _uiState.value.isSequencerPlaying) {
                _uiState.update { it.copy(currentStep = step) }
                val sliceIdx = _uiState.value.sequence.getOrNull(step) ?: -1
                if (sliceIdx in 0..7) {
                    val slice = _uiState.value.slices[sliceIdx]
                    val data = extractSlicePcm(pcmBuffer, slice)
                    launch(Dispatchers.IO) { playPcmOneShot(data) }
                }
                step = (step + 1) % 16
                delay(stepMs)
            }
        }
    }

    fun exportSelectedSliceWav(context: Context) {
        if (pcmBuffer.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Load or record a sample first.") }
            return
        }
        val slice = _uiState.value.slices.getOrNull(_uiState.value.selectedSliceIndex) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val slicePcm = extractSlicePcm(pcmBuffer, slice)
                val wavBytes = wrapWav(slicePcm)
                val fileName = "slice_${slice.index + 1}_${System.currentTimeMillis()}.wav"
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/PixelDeck/Samples")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val col = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                val uri = resolver.insert(col, values) ?: error("Could not create sample WAV.")
                resolver.openOutputStream(uri)?.use { it.write(wavBytes) } ?: error("Write failed.")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                fileName
            }.onSuccess { file ->
                _uiState.update { it.copy(statusMessage = "Saved WAV slice to Music/PixelDeck/Samples/$file") }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Slice export failed.") }
            }
        }
    }

    fun sendSelectedSliceToPad(targetPadIndex: Int) {
        val safePad = targetPadIndex.coerceIn(0, 7)
        if (pcmBuffer.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Record a mic clip or chop the Beat Kit first.") }
            return
        }
        val slice = _uiState.value.slices.getOrNull(_uiState.value.selectedSliceIndex) ?: return
        val extracted = extractSlicePcm(pcmBuffer, slice)
        synthEngine.setPadCustomSample(safePad, extracted)
        synthEngine.triggerPad(safePad)
        _uiState.update {
            it.copy(statusMessage = "Loaded Slice S${slice.index + 1} onto Arcade Beats Pad P${safePad + 1}!")
        }
    }

    fun clearBeatPadSample(targetPadIndex: Int) {
        val safePad = targetPadIndex.coerceIn(0, 7)
        synthEngine.clearPadCustomSample(safePad)
        _uiState.update {
            it.copy(statusMessage = "Restored synth voice on Beat Pad P${safePad + 1}")
        }
    }

    private fun autoSlice(samples: ShortArray, sensitivity: Float): List<SamplerSlice> {
        if (samples.size < 8) {
            return List(8) { i -> SamplerSlice(i, i / 8f, (i + 1) / 8f) }
        }
        val window = max(256, samples.size / 64)
        val energies = FloatArray(64) { wIdx ->
            val start = wIdx * window
            val end = min(samples.size, start + window)
            var sum = 0.0
            for (i in start until end) sum += abs(samples[i].toInt())
            (sum / max(1, end - start)).toFloat()
        }
        val peaks = mutableListOf<Int>()
        peaks.add(0)
        val maxE = energies.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val threshold = maxE * (0.65f - sensitivity * 0.45f)
        for (i in 2 until 62) {
            if (energies[i] >= threshold && energies[i] >= energies[i - 1] && energies[i] >= energies[i + 1]) {
                if (peaks.lastOrNull()?.let { i - it >= 4 } != false) peaks.add(i)
            }
            if (peaks.size >= 8) break
        }
        while (peaks.size < 8) {
            peaks.add(((peaks.size * 64) / 8).coerceIn(0, 62))
        }
        val sorted = peaks.distinct().sorted().toMutableList()
        while (sorted.size < 8) {
            sorted.add((sorted.last() + 4).coerceAtMost(63))
        }
        val finalStarts = sorted.take(8)
        return List(8) { idx ->
            val s = finalStarts[idx] / 64f
            val e = if (idx < 7) finalStarts[idx + 1] / 64f else 1f
            SamplerSlice(index = idx, startFrac = s.coerceIn(0f, 0.96f), endFrac = e.coerceIn(s + 0.03f, 1f))
        }
    }

    private fun buildWaveform(samples: ShortArray, bars: Int): List<Float> {
        if (samples.isEmpty()) return List(bars) { 0f }
        val step = max(1, samples.size / bars)
        var peak = 1
        val raw = IntArray(bars) { i ->
            val s = i * step
            val e = min(samples.size, s + step)
            var m = 0
            for (j in s until e) m = max(m, abs(samples[j].toInt()))
            peak = max(peak, m)
            m
        }
        return raw.map { (it.toFloat() / peak.toFloat()).coerceIn(0.04f, 1f) }
    }

    private fun extractSlicePcm(src: ShortArray, slice: SamplerSlice): ShortArray {
        val start = (slice.startFrac * src.size).toInt().coerceIn(0, src.size - 1)
        val end = (slice.endFrac * src.size).toInt().coerceIn(start + 1, src.size)
        val len = end - start
        val speed = slice.pitch.coerceIn(0.5f, 2.0f)
        val outLen = (len / speed).toInt().coerceIn(128, SAMPLE_RATE * 4)
        return ShortArray(outLen) { i ->
            val srcPos = (i * speed).toInt().coerceIn(0, len - 1)
            val idx = if (slice.reverse) end - 1 - srcPos else start + srcPos
            src[idx]
        }
    }

    private fun playPcmOneShot(pcm: ShortArray) {
        if (pcm.isEmpty()) return
        runCatching {
            val minBytes = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val byteSize = max(minBytes, pcm.size * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(((pcm.size.toFloat() / SAMPLE_RATE) * 1000f).toLong().coerceIn(80L, 4000L) + 40L)
            track.stop()
            track.release()
        }
    }

    private fun wrapWav(pcm: ShortArray): ByteArray {
        val dataBytes = pcm.size * 2
        val buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt(36 + dataBytes)
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(SAMPLE_RATE)
        buf.putInt(SAMPLE_RATE * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray())
        buf.putInt(dataBytes)
        pcm.forEach { buf.putShort(it) }
        return buf.array()
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        recordingJob?.cancel()
        seqJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun provideFactory(synthEngine: RetroSynthEngine): ViewModelProvider.Factory = viewModelFactory {
            initializer { SamplerViewModel(synthEngine) }
        }
    }
}
