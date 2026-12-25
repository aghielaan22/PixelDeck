package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.SynthKit
import com.example.data.model.SynthPadConfig
import com.example.data.model.SynthWaveform
import com.example.data.model.VoxelAspectRatio
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "FirebaseAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val VOXEL_PRIMARY_TIMEOUT_MS = 45_000L
private const val VOXEL_FALLBACK_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseAiService {

    private val synthKitSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Punchy retro kit title (2-3 words)"),
            "bitMode" to Schema.enumeration(listOf("8-BIT", "16-BIT"), description = "Console bit era"),
            "bpm" to Schema.integer(description = "Tempo between 80 and 175 BPM"),
            "pads" to Schema.array(
                description = "Exactly 8 synth pads ordered 0..7",
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "0 to 7"),
                        "label" to Schema.string(description = "Short uppercase pad name, max 10 chars"),
                        "colorHex" to Schema.string(description = "Vibrant hex color like #35F2B8"),
                        "waveform" to Schema.enumeration(
                            listOf("SQUARE", "PULSE", "TRIANGLE", "SAW", "NOISE", "FM_BLIP"),
                            description = "Oscillator waveform"
                        ),
                        "baseFreqHz" to Schema.double(description = "Start frequency 38..1800 Hz"),
                        "endFreqHz" to Schema.double(description = "End sweep frequency 32..1800 Hz"),
                        "attackMs" to Schema.double(description = "Attack time 1..60 ms"),
                        "decayMs" to Schema.double(description = "Decay time 65..600 ms"),
                        "bitCrush" to Schema.double(description = "0.0 clean to 1.0 crunchy"),
                        "noiseMix" to Schema.double(description = "0.0 pure tone to 1.0 pure noise"),
                        "gain" to Schema.double(description = "0.4 to 0.95"),
                        "steps" to Schema.array(
                            description = "16 booleans for a 1-bar 16th-note loop pattern",
                            items = Schema.boolean()
                        )
                    )
                )
            )
        )
    )

    private fun synthKitConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = synthKitSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryKitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = synthKitConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackKitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = synthKitConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun voxelHtmlConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 16384
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryVoxelModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = voxelHtmlConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackVoxelModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = voxelHtmlConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun imageModelFor(ratio: VoxelAspectRatio): GenerativeModel {
        val sdkRatio = when (ratio) {
            VoxelAspectRatio.SQUARE -> AspectRatio.SQUARE_1x1
            VoxelAspectRatio.STANDARD -> AspectRatio.LANDSCAPE_4x3
            VoxelAspectRatio.WIDE -> AspectRatio.LANDSCAPE_16x9
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(sdkRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    suspend fun generateSynthKit(genrePrompt: String, preferredBitMode: String): SynthKit {
        val prompt = """
            Design a cohesive retro arcade synth kit for a live 8-pad beat maker matching this genre/mood:
            "$genrePrompt"
            Preferred console era: $preferredBitMode.
            Make pad 0 a punchy kick, pad 1 a snappy snare, pad 2 a crisp hi-hat/perc, pad 3 a bass hit,
            pads 4-5 melodic arps/leads, and pads 6-7 arcade FX/power-up accents.
            Ensure the 16-step boolean loop arrays create a genuinely groovy, playable beat together.
            Use vibrant distinct neon/arcade hex colors that look sharp on a dark #0E1014 console.
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = primaryKitModel,
            fallback = fallbackKitModel
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            error("Gemini returned an empty synth kit response.")
        }

        return parseSynthKitJson(rawJson, genrePrompt, preferredBitMode)
    }

    private fun parseSynthKitJson(rawJson: String, genrePrompt: String, fallbackBitMode: String): SynthKit {
        val obj = JSONObject(rawJson)
        val name = obj.optString("name", "Arcade Kit").ifBlank { "Arcade Kit" }
        val bitMode = obj.optString("bitMode", fallbackBitMode).let {
            if (it == "8-BIT" || it == "16-BIT") it else fallbackBitMode
        }
        val bpm = obj.optInt("bpm", 128).coerceIn(80, 175)
        val padsArr = obj.getJSONArray("pads")
        val fallbackKit = SynthKit.defaultArcadeKit()

        val pads = mutableListOf<SynthPadConfig>()
        val pattern = mutableListOf<List<Boolean>>()

        for (i in 0 until 8) {
            val pObj = if (i < padsArr.length()) padsArr.getJSONObject(i) else null
            val fbPad = fallbackKit.pads[i]
            if (pObj != null) {
                val hex = pObj.optString("colorHex", fbPad.colorHex)
                    .takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: fbPad.colorHex
                pads.add(
                    SynthPadConfig(
                        index = i,
                        label = pObj.optString("label", fbPad.label).uppercase().take(10),
                        colorHex = hex,
                        waveform = SynthWaveform.fromString(pObj.optString("waveform", fbPad.waveform.name)),
                        baseFreqHz = pObj.optDouble("baseFreqHz", fbPad.baseFreqHz.toDouble()).toFloat().coerceIn(36f, 1850f),
                        endFreqHz = pObj.optDouble("endFreqHz", fbPad.endFreqHz.toDouble()).toFloat().coerceIn(30f, 1850f),
                        attackMs = pObj.optDouble("attackMs", fbPad.attackMs.toDouble()).toFloat().coerceIn(1f, 80f),
                        decayMs = pObj.optDouble("decayMs", fbPad.decayMs.toDouble()).toFloat().coerceIn(60f, 650f),
                        bitCrush = pObj.optDouble("bitCrush", fbPad.bitCrush.toDouble()).toFloat().coerceIn(0f, 1f),
                        noiseMix = pObj.optDouble("noiseMix", fbPad.noiseMix.toDouble()).toFloat().coerceIn(0f, 1f),
                        gain = pObj.optDouble("gain", fbPad.gain.toDouble()).toFloat().coerceIn(0.35f, 0.95f)
                    )
                )
                val stepsArr = pObj.optJSONArray("steps")
                val row = if (stepsArr != null) {
                    List(16) { s -> stepsArr.optBoolean(s, false) }
                } else {
                    fallbackKit.pattern[i]
                }
                pattern.add(row)
            } else {
                pads.add(fbPad)
                pattern.add(fallbackKit.pattern[i])
            }
        }

        return SynthKit(
            name = name,
            genrePrompt = genrePrompt,
            bitMode = bitMode,
            bpm = bpm,
            pads = pads,
            pattern = pattern
        )
    }

    suspend fun generateVoxelReferenceImage(prompt: String, ratio: VoxelAspectRatio): Bitmap {
        val styledPrompt = """
            Isometric 3D miniature diorama concept art, bold simplified blocky geometry ideal for voxelization,
            crisp studio rim lighting, clean centered collectible floating base against dark #0E1014 background,
            no text or labels: $prompt
        """.trimIndent()

        val model = imageModelFor(ratio)
        val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            model.generateContent(styledPrompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image ?: error(
            "No reference image was returned. Check Firebase Blaze billing or try a different prompt."
        )
    }

    suspend fun generateVoxelSceneHtml(
        referenceBitmap: Bitmap,
        prompt: String,
        aspectRatioLabel: String,
        onCharCount: (Int) -> Unit
    ): String {
        val safeBitmap = scaleDownIfNeeded(referenceBitmap, 768)
        val instruction = """
            You are an expert Three.js voxel artist. Study the attached reference image carefully and recreate it as a rich,
            colorful, interactive 3D VOXEL diorama scene in a SINGLE self-contained HTML document.

            Scene concept: "$prompt" (reference framing: $aspectRatioLabel).

            Strict technical requirements:
            1. Output ONLY raw HTML starting with <!DOCTYPE html> and ending with </html>. No markdown fences or prose.
            2. Load Three.js r128 and OrbitControls from unpkg CDN:
               <script src="https://unpkg.com/three@0.128.0/build/three.min.js"></script>
               <script src="https://unpkg.com/three@0.128.0/examples/js/controls/OrbitControls.js"></script>
            3. Use a dark studio background (#0E1014) with subtle fog, soft hemisphere + directional key light + warm rim light.
            4. Build the diorama out of lots of crisp instanced or grouped BoxGeometry voxels (1x1x1 cubes or stepped helpers)
               capturing the silhouette, colors, architecture, water/roofs, props, glowing windows/lanterns/LEDs, and floating base seen in the image.
               Add gentle ambient animation (e.g., bobbing water/clouds, pulsing emissive lights, or rotating beacon).
            5. Configure OrbitControls with enableDamping = true, enableZoom = true, enableRotate = true, touch-friendly damping,
               and sensible minDistance/maxDistance. Auto-rotate should start ON (autoRotateSpeed = 1.2).
            6. Attach a control bridge on window:
               window.__PIXELDECK__ = {
                 resetCamera: function() { /* restore initial camera position & target */ },
                 setAutoRotate: function(enabled) { controls.autoRotate = !!enabled; }
               };
            7. Resize cleanly on window resize and fill 100vw x 100vh with overflow: hidden and touch-action: none.
            8. Avoid external textures, fonts, or fetch calls; use pure Three.js procedural materials.
        """.trimIndent()

        val rawHtml = runWithFallback(
            primary = primaryVoxelModel,
            fallback = fallbackVoxelModel,
            primaryTimeoutMs = VOXEL_PRIMARY_TIMEOUT_MS,
            fallbackTimeoutMs = VOXEL_FALLBACK_TIMEOUT_MS
        ) { model ->
            val sb = StringBuilder()
            val req = content {
                image(safeBitmap)
                text(instruction)
            }
            model.generateContentStream(req).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onCharCount(sb.length)
                }
            }
            sb.toString()
        }

        val cleaned = extractHtmlDocument(rawHtml)
        if (!cleaned.contains("<html", ignoreCase = true) || !cleaned.contains("THREE", ignoreCase = false)) {
            error("Gemini did not return a valid Three.js voxel HTML scene. Please try again.")
        }
        return cleaned
    }

    private fun extractHtmlDocument(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```html")
            .removePrefix("```HTML")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = trimmed.indexOf("<!DOCTYPE", ignoreCase = true)
            .takeIf { it >= 0 }
            ?: trimmed.indexOf("<html", ignoreCase = true)
        return if (startIdx > 0) trimmed.substring(startIdx) else trimmed
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / largest.toFloat()
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
