package com.example.data.model

import com.example.data.local.SynthKitEntity
import org.json.JSONArray
import org.json.JSONObject

enum class SynthWaveform {
    SQUARE,
    PULSE,
    TRIANGLE,
    SAW,
    NOISE,
    FM_BLIP;

    companion object {
        fun fromString(raw: String): SynthWaveform =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: SQUARE
    }
}

data class SynthPadConfig(
    val index: Int,
    val label: String,
    val colorHex: String,
    val waveform: SynthWaveform,
    val baseFreqHz: Float,
    val endFreqHz: Float,
    val attackMs: Float,
    val decayMs: Float,
    val bitCrush: Float,
    val noiseMix: Float,
    val gain: Float = 0.8f
)

data class SynthKit(
    val id: Long = 0,
    val name: String,
    val genrePrompt: String,
    val bitMode: String,
    val bpm: Int,
    val pads: List<SynthPadConfig>,
    val pattern: List<List<Boolean>>, // Active bank's 8 pads x 16 steps
    val banks: List<List<List<Boolean>>> = defaultBanksFrom(pattern), // 4 banks: A, B, C, D
    val activeBankIndex: Int = 0,
    val songChain: List<Int> = listOf(0, 0, 1, 2),
    val chainModeEnabled: Boolean = false,
    val swing: Float = 0f // 0f straight .. 0.42f heavy groove
) {
    fun bankPattern(index: Int): List<List<Boolean>> {
        val safeIdx = index.coerceIn(0, banks.lastIndex.coerceAtLeast(0))
        return banks.getOrNull(safeIdx) ?: pattern
    }

    fun withActiveBank(index: Int): SynthKit {
        val safe = index.coerceIn(0, 3)
        val normalizedBanks = ensureFourBanks(banks, pattern)
        return copy(
            banks = normalizedBanks,
            activeBankIndex = safe,
            pattern = normalizedBanks[safe]
        )
    }

    fun withUpdatedActivePattern(newPattern: List<List<Boolean>>): SynthKit {
        val safe = activeBankIndex.coerceIn(0, 3)
        val updatedBanks = ensureFourBanks(banks, pattern).toMutableList()
        updatedBanks[safe] = newPattern
        return copy(pattern = newPattern, banks = updatedBanks)
    }

    fun toEntity(): SynthKitEntity {
        val padsArray = JSONArray()
        pads.forEach { p ->
            padsArray.put(
                JSONObject().apply {
                    put("index", p.index)
                    put("label", p.label)
                    put("colorHex", p.colorHex)
                    put("waveform", p.waveform.name)
                    put("baseFreqHz", p.baseFreqHz.toDouble())
                    put("endFreqHz", p.endFreqHz.toDouble())
                    put("attackMs", p.attackMs.toDouble())
                    put("decayMs", p.decayMs.toDouble())
                    put("bitCrush", p.bitCrush.toDouble())
                    put("noiseMix", p.noiseMix.toDouble())
                    put("gain", p.gain.toDouble())
                }
            )
        }
        val normalizedBanks = ensureFourBanks(banks, pattern)
        val banksArray = JSONArray()
        normalizedBanks.forEach { bank ->
            val bankArr = JSONArray()
            bank.forEach { row ->
                val rowArr = JSONArray()
                row.forEach { active -> rowArr.put(active) }
                bankArr.put(rowArr)
            }
            banksArray.put(bankArr)
        }
        val chainArr = JSONArray()
        songChain.forEach { chainArr.put(it.coerceIn(0, 3)) }

        // Backward-compatible envelope inside patternJson (no Room migration needed)
        val patternEnvelope = JSONObject().apply {
            put("v", 2)
            put("activeBank", activeBankIndex.coerceIn(0, 3))
            put("swing", swing.coerceIn(0f, 0.42f).toDouble())
            put("chainMode", chainModeEnabled)
            put("chain", chainArr)
            put("banks", banksArray)
        }
        return SynthKitEntity(
            id = 0,
            name = name,
            genrePrompt = genrePrompt,
            bitMode = bitMode,
            bpm = bpm.coerceIn(70, 190),
            padsJson = padsArray.toString(),
            patternJson = patternEnvelope.toString()
        )
    }

    companion object {
        val BANK_LABELS = listOf("A", "B", "C", "D")

        private fun parseGrid(patArr: JSONArray): List<List<Boolean>> {
            val out = mutableListOf<List<Boolean>>()
            for (r in 0 until patArr.length()) {
                val rowArr = patArr.optJSONArray(r) ?: JSONArray()
                out.add(List(16) { c -> rowArr.optBoolean(c, false) })
            }
            return (0 until 8).map { i -> out.getOrNull(i) ?: List(16) { false } }
        }

        fun ensureFourBanks(
            banks: List<List<List<Boolean>>>,
            fallback: List<List<Boolean>>
        ): List<List<List<Boolean>>> {
            if (banks.size >= 4) return banks.take(4)
            val generated = defaultBanksFrom(fallback)
            return (0 until 4).map { idx -> banks.getOrNull(idx) ?: generated[idx] }
        }

        fun defaultBanksFrom(basePattern: List<List<Boolean>>): List<List<List<Boolean>>> {
            val bankA = (0 until 8).map { i -> basePattern.getOrNull(i) ?: List(16) { false } }
            // Bank B: subtle percussion push + fill at end
            val bankB = bankA.mapIndexed { pad, row ->
                row.mapIndexed { step, on ->
                    when {
                        pad == 1 && (step == 14 || step == 15) -> true
                        pad == 2 && step % 2 == 0 -> true
                        else -> on
                    }
                }
            }
            // Bank C: half-time breakdown (lighter kick/hat, open space for synths)
            val bankC = bankA.mapIndexed { pad, row ->
                row.mapIndexed { step, on ->
                    when {
                        pad == 0 -> step == 0 || step == 8 || step == 14
                        pad == 1 -> step == 8
                        pad == 2 -> step % 4 == 2
                        pad >= 4 -> on || step == 0 || step == 12
                        else -> on
                    }
                }
            }
            // Bank D: overdrive finale (energetic snare/hat build)
            val bankD = bankA.mapIndexed { pad, row ->
                row.mapIndexed { step, on ->
                    when {
                        pad == 0 -> step % 4 == 0 || step == 14
                        pad == 1 -> step == 4 || step == 12 || step == 13 || step == 15
                        pad == 2 -> true
                        pad == 5 -> step == 6 || step == 14
                        pad == 6 -> step == 10
                        else -> on
                    }
                }
            }
            return listOf(bankA, bankB, bankC, bankD)
        }

        fun fromEntity(entity: SynthKitEntity): SynthKit {
            val pads = mutableListOf<SynthPadConfig>()
            val padsArr = JSONArray(entity.padsJson)
            for (i in 0 until padsArr.length()) {
                val obj = padsArr.getJSONObject(i)
                pads.add(
                    SynthPadConfig(
                        index = obj.optInt("index", i),
                        label = obj.optString("label", "PAD ${i + 1}"),
                        colorHex = obj.optString("colorHex", DEFAULT_PAD_COLORS[i % DEFAULT_PAD_COLORS.size]),
                        waveform = SynthWaveform.fromString(obj.optString("waveform", "SQUARE")),
                        baseFreqHz = obj.optDouble("baseFreqHz", 220.0).toFloat().coerceIn(32f, 2400f),
                        endFreqHz = obj.optDouble("endFreqHz", 110.0).toFloat().coerceIn(28f, 2400f),
                        attackMs = obj.optDouble("attackMs", 4.0).toFloat().coerceIn(1f, 120f),
                        decayMs = obj.optDouble("decayMs", 180.0).toFloat().coerceIn(40f, 900f),
                        bitCrush = obj.optDouble("bitCrush", 0.35).toFloat().coerceIn(0f, 1f),
                        noiseMix = obj.optDouble("noiseMix", 0.1).toFloat().coerceIn(0f, 1f),
                        gain = obj.optDouble("gain", 0.8).toFloat().coerceIn(0.2f, 1f)
                    )
                )
            }
            val normalizedPads = (0 until 8).map { i ->
                pads.getOrNull(i) ?: defaultArcadeKit().pads[i]
            }

            val trimmed = entity.patternJson.trim()
            if (trimmed.startsWith("{")) {
                val env = JSONObject(trimmed)
                val banksArr = env.optJSONArray("banks") ?: JSONArray()
                val parsedBanks = mutableListOf<List<List<Boolean>>>()
                for (b in 0 until banksArr.length()) {
                    parsedBanks.add(parseGrid(banksArr.optJSONArray(b) ?: JSONArray()))
                }
                val fallback = parsedBanks.firstOrNull() ?: List(8) { List(16) { false } }
                val fourBanks = ensureFourBanks(parsedBanks, fallback)
                val activeIdx = env.optInt("activeBank", 0).coerceIn(0, 3)
                val swingVal = env.optDouble("swing", 0.0).toFloat().coerceIn(0f, 0.42f)
                val chainMode = env.optBoolean("chainMode", false)
                val chainArr = env.optJSONArray("chain")
                val chainList = if (chainArr != null && chainArr.length() > 0) {
                    (0 until chainArr.length()).map { chainArr.optInt(it, 0).coerceIn(0, 3) }
                } else {
                    listOf(0, 0, 1, 2)
                }
                return SynthKit(
                    id = entity.id,
                    name = entity.name,
                    genrePrompt = entity.genrePrompt,
                    bitMode = entity.bitMode,
                    bpm = entity.bpm.coerceIn(70, 190),
                    pads = normalizedPads,
                    pattern = fourBanks[activeIdx],
                    banks = fourBanks,
                    activeBankIndex = activeIdx,
                    songChain = chainList,
                    chainModeEnabled = chainMode,
                    swing = swingVal
                )
            }

            // Legacy v1 single-pattern JSON array support
            val legacyPattern = parseGrid(JSONArray(trimmed))
            val banks = defaultBanksFrom(legacyPattern)
            return SynthKit(
                id = entity.id,
                name = entity.name,
                genrePrompt = entity.genrePrompt,
                bitMode = entity.bitMode,
                bpm = entity.bpm.coerceIn(70, 190),
                pads = normalizedPads,
                pattern = legacyPattern,
                banks = banks
            )
        }

        val DEFAULT_PAD_COLORS = listOf(
            "#35F2B8", "#FF6B57", "#F5C451", "#5B9DFF",
            "#C87BFF", "#FF8F47", "#38E2F2", "#7CFF6B"
        )

        val QUICK_MOOD_PROMPTS = listOf(
            "Chiptune Boss Battle",
            "Neon Synthwave Drive",
            "Cozy 16-Bit RPG Town",
            "Cyber Funk Arcade",
            "Dungeon Crawl 8-Bit"
        )

        fun defaultArcadeKit(): SynthKit {
            val basePattern = listOf(
                listOf(true, false, false, false, true, false, false, false, true, false, false, false, true, false, true, false),
                listOf(false, false, false, false, true, false, false, false, false, false, false, false, true, false, false, false),
                listOf(true, false, true, false, true, false, true, true, true, false, true, false, true, false, true, true),
                listOf(true, false, false, true, false, false, true, false, true, false, false, false, false, true, false, false),
                listOf(false, false, true, false, false, false, false, true, false, false, true, false, false, false, false, false),
                listOf(false, false, false, false, false, false, false, false, false, false, false, false, false, false, true, false),
                listOf(false, false, false, false, false, false, true, false, false, false, false, false, false, false, false, false),
                listOf(true, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false)
            )
            return SynthKit(
                name = "Starport Overdrive",
                genrePrompt = "Chiptune Boss Battle",
                bitMode = "8-BIT",
                bpm = 132,
                pads = listOf(
                    SynthPadConfig(0, "KICK 8", "#35F2B8", SynthWaveform.TRIANGLE, 155f, 38f, 2f, 185f, 0.25f, 0.08f, 0.95f),
                    SynthPadConfig(1, "CRUSH SNR", "#FF6B57", SynthWaveform.NOISE, 260f, 140f, 1f, 155f, 0.55f, 0.85f, 0.82f),
                    SynthPadConfig(2, "HI-HAT", "#F5C451", SynthWaveform.NOISE, 1400f, 900f, 1f, 75f, 0.6f, 0.95f, 0.52f),
                    SynthPadConfig(3, "SUB BASS", "#5B9DFF", SynthWaveform.PULSE, 110f, 98f, 4f, 280f, 0.35f, 0.0f, 0.8f),
                    SynthPadConfig(4, "ARP LEAD", "#C87BFF", SynthWaveform.SQUARE, 523f, 659f, 5f, 240f, 0.4f, 0.0f, 0.62f),
                    SynthPadConfig(5, "LASER ZAP", "#FF8F47", SynthWaveform.SAW, 980f, 140f, 2f, 210f, 0.45f, 0.05f, 0.65f),
                    SynthPadConfig(6, "COIN PING", "#38E2F2", SynthWaveform.FM_BLIP, 988f, 1319f, 2f, 190f, 0.2f, 0.0f, 0.6f),
                    SynthPadConfig(7, "POWER HIT", "#7CFF6B", SynthWaveform.SQUARE, 262f, 392f, 6f, 340f, 0.35f, 0.12f, 0.68f)
                ),
                pattern = basePattern,
                banks = defaultBanksFrom(basePattern),
                activeBankIndex = 0,
                songChain = listOf(0, 0, 1, 2, 3),
                chainModeEnabled = false,
                swing = 0.08f
            )
        }
    }
}
