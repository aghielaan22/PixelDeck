package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.PostmarkStyle
import com.example.data.model.StampPalette
import com.example.data.model.SynthKit
import com.example.data.model.SynthPadConfig
import com.example.data.model.SynthWaveform
import com.example.data.model.VoxelBlueprint
import com.example.data.model.VoxelBox
import com.example.data.model.VoxelLightingMood
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "FirebaseAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

/**
 * Structured AI art direction result for a custom Mosaic Stamps collection.
 */
data class MosaicAiThemeSpec(
    val name: String,
    val seedPrefix: String,
    val paperHex: String,
    val colorsHex: List<String>,
    val organicWeight: Float,
    val postmarkStyle: PostmarkStyle,
    val paperGrain: Float,
    val perforated: Boolean
) {
    fun toPalette(): StampPalette = StampPalette(
        id = "ai_${seedPrefix.lowercase().replace(Regex("[^a-z0-9]"), "")}",
        name = name.take(12),
        paperHex = paperHex,
        colorsHex = colorsHex,
        isCustom = true
    )
}

/**
 * Firebase AI Logic service using general-use Gemini models for structured JSON synthesis.
 */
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

    private val voxelBlueprintSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short diorama title (2-4 words)"),
            "summary" to Schema.string(description = "One-sentence description of the voxel scene"),
            "mood" to Schema.enumeration(
                listOf("STUDIO", "SUNSET", "NEON", "DAYLIGHT"),
                description = "Best lighting rig for this scene"
            ),
            "boxes" to Schema.array(
                description = "40 to 75 colored cuboid voxel blocks centered around x=0, z=0 with base slab around y=0..1 and building up to y=16",
                items = Schema.obj(
                    properties = mapOf(
                        "x" to Schema.integer(description = "Center X coordinate (-10 to 10)"),
                        "y" to Schema.integer(description = "Center Y coordinate (0 to 16)"),
                        "z" to Schema.integer(description = "Center Z coordinate (-10 to 10)"),
                        "w" to Schema.integer(description = "Width X (1 to 16)"),
                        "h" to Schema.integer(description = "Height Y (1 to 12)"),
                        "d" to Schema.integer(description = "Depth Z (1 to 16)"),
                        "c" to Schema.string(description = "Hex color like #E85D3F"),
                        "g" to Schema.boolean(description = "True only for glowing lights, windows, lanterns, or LEDs")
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

    private fun voxelBlueprintConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = voxelBlueprintSchema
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

    private val primaryVoxelModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = voxelBlueprintConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackVoxelModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = voxelBlueprintConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val mosaicThemeSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short poetic collection name, 1-2 words"),
            "seedPrefix" to Schema.string(description = "Uppercase alphanumeric seed prefix, 4-8 chars"),
            "paperHex" to Schema.string(description = "Warm cream or dark archival paper hex color like #F2ECE0"),
            "colorsHex" to Schema.array(
                description = "Exactly 5 harmonious high-contrast ink hex colors like #D94436",
                items = Schema.string()
            ),
            "organicWeight" to Schema.double(description = "0.1 geometric to 0.9 organic botanical"),
            "postmarkStyle" to Schema.enumeration(
                listOf("NONE", "WAVY", "CIRCULAR", "AIRMAIL"),
                description = "Best postage cancellation mark style for the theme"
            ),
            "paperGrain" to Schema.double(description = "0.15 crisp modern to 0.65 vintage textured paper"),
            "perforated" to Schema.boolean(description = "True for scalloped postage stamp edges, false for clean tiles")
        )
    )

    private fun mosaicThemeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mosaicThemeSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryMosaicModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = mosaicThemeConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackMosaicModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = mosaicThemeConfig(ThinkingLevel.MINIMAL)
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

    /**
     * Generates a compact structured JSON 3D voxel blueprint using Gemini models.
     * Faster, smaller, and far more reliable than streaming raw HTML/Three.js code.
     */
    suspend fun generateVoxelBlueprint(
        prompt: String,
        referenceBitmap: Bitmap?,
        onCharCount: (Int) -> Unit
    ): VoxelBlueprint {
        val safeBitmap = referenceBitmap?.let { scaleDownIfNeeded(it, 512) }
        val instruction = """
            You are a master miniature voxel diorama architect.
            Design a striking, recognizable, layered 3D voxel scene matching this concept:
            "$prompt"
            ${if (safeBitmap != null) "Match the silhouette, dominant colors, structure, props, and mood shown in the attached image." else ""}

            Build it using 42 to 68 colored cuboid voxel blocks (x,y,z center coordinates, w,h,d integer sizes, c hex color, g glow boolean):
            - Start with a handsome stepped floating diorama base/ground/water slab centered at x=0, z=0, y=0..1 (e.g. w=14..16, d=14..16).
            - Add crisp layered architecture, roofs, trees, cliffs, bridges, stairs, boats, vehicles, or furniture.
            - Place charming glowing accents (g=true) for windows, lanterns, beacons, neon signs, fire, or LEDs.
            - Keep all coordinates tidy so blocks sit flush/connected rather than floating disconnectedly (except optional tiny clouds or stars).
            - Choose rich, harmonious hex colors.
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = primaryVoxelModel,
            fallback = fallbackVoxelModel
        ) { model ->
            val sb = StringBuilder()
            val stream = if (safeBitmap != null) {
                model.generateContentStream(
                    content {
                        image(safeBitmap)
                        text(instruction)
                    }
                )
            } else {
                model.generateContentStream(instruction)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onCharCount(sb.length)
                }
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            error("Gemini returned an empty voxel blueprint.")
        }

        return parseVoxelBlueprintJson(rawJson, prompt)
    }

    private fun parseVoxelBlueprintJson(rawJson: String, fallbackPrompt: String): VoxelBlueprint {
        val obj = JSONObject(rawJson)
        val title = obj.optString("title", fallbackPrompt.split(" ").take(3).joinToString(" "))
            .ifBlank { "Voxel Diorama" }
        val summary = obj.optString("summary", fallbackPrompt).ifBlank { fallbackPrompt }
        val moodStr = obj.optString("mood", "STUDIO")
        val mood = VoxelLightingMood.entries.firstOrNull {
            it.name.equals(moodStr, ignoreCase = true)
        } ?: VoxelLightingMood.STUDIO

        val boxesArr = obj.getJSONArray("boxes")
        val boxes = mutableListOf<VoxelBox>()
        for (i in 0 until boxesArr.length()) {
            val b = boxesArr.optJSONObject(i) ?: continue
            val hex = b.optString("c", "#5B9DFF")
                .takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: "#5B9DFF"
            boxes.add(
                VoxelBox(
                    x = b.optInt("x", 0).coerceIn(-12, 12),
                    y = b.optInt("y", 0).coerceIn(-2, 18),
                    z = b.optInt("z", 0).coerceIn(-12, 12),
                    w = b.optInt("w", 1).coerceIn(1, 18),
                    h = b.optInt("h", 1).coerceIn(1, 14),
                    d = b.optInt("d", 1).coerceIn(1, 18),
                    colorHex = hex,
                    glow = b.optBoolean("g", false)
                )
            )
        }
        if (boxes.isEmpty()) {
            error("Gemini did not return any voxel blocks. Please try again.")
        }
        return VoxelBlueprint(title = title, summary = summary, mood = mood, boxes = boxes)
    }

    /**
     * Rebuilds the exact current set of voxel blocks into a completely new target sculpture.
     * Maps every returned (id, x, y, z) placement straight back to the original block list so
     * the exact block count, dimensions, and colors are mathematically guaranteed to match.
     */
    suspend fun rebuildVoxelBlueprintWithSameBlocks(
        currentTitle: String,
        currentBoxes: List<VoxelBox>,
        targetPrompt: String,
        onCharCount: (Int) -> Unit
    ): VoxelBlueprint {
        if (currentBoxes.isEmpty()) {
            error("There are no blocks to rebuild yet.")
        }
        val cappedBoxes = currentBoxes.take(96)
        val inventoryLines = cappedBoxes.mapIndexed { idx, b ->
            "id=$idx size=${b.w}x${b.h}x${b.d} color=${b.colorHex}${if (b.glow) " glow" else ""}"
        }.joinToString("\n")

        val morphSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short punchy title for the rebuilt sculpture"),
                "summary" to Schema.string(description = "One-line description of how the blocks were rearranged"),
                "mood" to Schema.enumeration(
                    listOf("STUDIO", "SUNSET", "NEON", "DAYLIGHT"),
                    description = "Best lighting mood for the new shape"
                ),
                "placements" to Schema.array(
                    description = "Exactly one placement for each input block id (0..${cappedBoxes.lastIndex})",
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.integer(description = "Original block id"),
                            "x" to Schema.integer(description = "New integer X coordinate (-10..10)"),
                            "y" to Schema.integer(description = "New integer Y coordinate (0..18)"),
                            "z" to Schema.integer(description = "New integer Z coordinate (-10..10)")
                        ),
                        optionalProperties = emptyList()
                    )
                )
            ),
            optionalProperties = emptyList()
        )

        val morphModel = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 6144
                responseMimeType = "application/json"
                responseSchema = morphSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
        val morphFallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 6144
                responseMimeType = "application/json"
                responseSchema = morphSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )

        val instruction = """
            You are a master LEGO/voxel sculpture architect doing a "same-bricks rebuild" challenge.
            You currently have "$currentTitle" made of EXACTLY ${cappedBoxes.size} blocks listed below.
            Rearrange ALL ${cappedBoxes.size} blocks to form a recognizable, charming 3D sculpture of:
            "$targetPrompt"

            STRICT RULES:
            - Do NOT add, drop, resize, or recolor any block — keep exact id, size, and color.
            - Place bright/glow blocks as lights, windows, eyes, thrusters, or accents.
            - Place dark/large slabs as base, chassis, roof, or structural core.
            - Output one placement entry for every id from 0 to ${cappedBoxes.lastIndex}.
            - Keep blocks tightly assembled and centered around x=0, z=0, resting at y>=0.

            CURRENT BLOCK INVENTORY:
            $inventoryLines
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = morphModel,
            fallback = morphFallback
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(instruction).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onCharCount(sb.length)
                }
            }
            sb.toString()
        }

        val obj = JSONObject(rawJson)
        val title = obj.optString("title", targetPrompt.split(" ").take(3).joinToString(" "))
            .ifBlank { "Rebuilt Sculpture" }
        val summary = obj.optString("summary", "Rebuilt from ${cappedBoxes.size} original blocks").ifBlank { targetPrompt }
        val moodStr = obj.optString("mood", "STUDIO")
        val mood = VoxelLightingMood.entries.firstOrNull {
            it.name.equals(moodStr, ignoreCase = true)
        } ?: VoxelLightingMood.STUDIO

        val placementsArr = obj.optJSONArray("placements") ?: JSONArray()
        val mapped = cappedBoxes.toMutableList()
        for (i in 0 until placementsArr.length()) {
            val p = placementsArr.optJSONObject(i) ?: continue
            val id = p.optInt("id", -1)
            if (id in mapped.indices) {
                val orig = mapped[id]
                mapped[id] = orig.copy(
                    x = p.optInt("x", orig.x).coerceIn(-12, 12),
                    y = p.optInt("y", orig.y).coerceIn(0, 18),
                    z = p.optInt("z", orig.z).coerceIn(-12, 12)
                )
            }
        }
        return VoxelBlueprint(
            title = title,
            summary = summary,
            mood = mood,
            boxes = mapped
        )
    }

    suspend fun generateMosaicCollectionTheme(themePrompt: String): MosaicAiThemeSpec {
        val prompt = """
            You are a mid-century postage stamp art director.
            Design a cohesive, museum-grade generative stamp collection palette and print spec for:
            "$themePrompt"

            Choose 5 rich, distinct, well-contrasted ink hex colors that look stunning together on the chosen paperHex.
            Pick an organicWeight, postmarkStyle, paperGrain, and perforated edge style matching the aesthetic.
        """.trimIndent()

        val rawJson = runWithFallback(
            primary = primaryMosaicModel,
            fallback = fallbackMosaicModel
        ) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            error("Gemini returned an empty mosaic theme.")
        }

        val obj = JSONObject(rawJson)
        val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")
        val name = obj.optString("name", themePrompt.split(" ").take(2).joinToString(" ")).ifBlank { "Custom" }
        val prefix = obj.optString("seedPrefix", "STAMP")
            .uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .take(8)
            .ifBlank { "STAMP" }
        val paperHex = obj.optString("paperHex", "#F3ECE1").takeIf { it.matches(hexRegex) } ?: "#F3ECE1"
        val colorsArr = obj.optJSONArray("colorsHex") ?: JSONArray()
        val parsedColors = (0 until colorsArr.length())
            .mapNotNull { idx -> colorsArr.optString(idx, "").takeIf { it.matches(hexRegex) } }
            .distinct()
            .toMutableList()
        val fallbacks = listOf("#1C2230", "#D94436", "#E7A929", "#28589C", "#548C72")
        var f = 0
        while (parsedColors.size < 5) {
            parsedColors.add(fallbacks[f++ % fallbacks.size])
        }
        val postmarkStr = obj.optString("postmarkStyle", PostmarkStyle.CIRCULAR.name)
        val postmark = PostmarkStyle.entries.firstOrNull {
            it.name.equals(postmarkStr, ignoreCase = true)
        } ?: PostmarkStyle.CIRCULAR

        return MosaicAiThemeSpec(
            name = name,
            seedPrefix = prefix,
            paperHex = paperHex,
            colorsHex = parsedColors.take(5),
            organicWeight = obj.optDouble("organicWeight", 0.5).toFloat().coerceIn(0f, 1f),
            postmarkStyle = postmark,
            paperGrain = obj.optDouble("paperGrain", 0.38).toFloat().coerceIn(0f, 1f),
            perforated = obj.optBoolean("perforated", true)
        )
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        val working = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
        if (largest <= maxDim) return working
        val scale = maxDim.toFloat() / largest.toFloat()
        val w = (working.width * scale).toInt().coerceAtLeast(1)
        val h = (working.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(working, w, h, true)
    }
}
