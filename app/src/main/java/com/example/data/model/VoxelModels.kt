package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

enum class VoxelRenderMode(val label: String) {
    AI_DIORAMA("AI Sculpture"),
    PHOTO_SCULPT("Photo Sculpt")
}

enum class VoxelPromptMode(val label: String) {
    NEW_SCULPTURE("New Sculpture"),
    REBUILD_SAME_BLOCKS("Rebuild Same Blocks")
}

enum class VoxelEditTool(val label: String) {
    VIEW("Orbit"),
    PAINT("Paint"),
    ADD("Add"),
    ERASE("Erase")
}

val VOXEL_EDITOR_SWATCHES = listOf(
    "#35F2B8", "#5B9DFF", "#FF6B57", "#F5C451",
    "#FF8FB1", "#C87BFF", "#FFFFFF", "#3C4450",
    "#5A8F52", "#D94A38", "#2FA4B8", "#8A5A3C"
)

enum class VoxelLightingMood(
    val label: String,
    val bgHex: String,
    val fogHex: String,
    val keyHex: String,
    val rimHex: String,
    val hemiSkyHex: String,
    val hemiGroundHex: String
) {
    STUDIO("Studio", "#0E1014", "#0E1014", "#FFFFFF", "#5B9DFF", "#A9C8FF", "#1A1E28"),
    SUNSET("Sunset", "#1C1420", "#1C1420", "#FFB36B", "#FF5E7E", "#FF9A76", "#23192D"),
    NEON("Arcade", "#070B12", "#070B12", "#35F2B8", "#FF6B57", "#5B9DFF", "#120A1E"),
    DAYLIGHT("Daylight", "#1B2430", "#1B2430", "#FFF8E7", "#8EC5FF", "#DFF1FF", "#2C3540")
}

enum class VoxelAspectRatio(val label: String, val ratioValue: Float) {
    SQUARE("1:1", 1f),
    STANDARD("4:3", 4f / 3f),
    WIDE("16:9", 16f / 9f)
}

data class VoxelBox(
    val x: Int,
    val y: Int,
    val z: Int,
    val w: Int = 1,
    val h: Int = 1,
    val d: Int = 1,
    val colorHex: String,
    val glow: Boolean = false
)

data class VoxelBlueprint(
    val title: String,
    val summary: String,
    val mood: VoxelLightingMood,
    val boxes: List<VoxelBox>
)

data class VoxelStarterModel(
    val id: String,
    val title: String,
    val subtitle: String,
    val mood: VoxelLightingMood,
    val accentHex: String,
    val boxes: List<VoxelBox>
)

data class VoxelStarterSample(
    val id: String,
    val title: String,
    val prompt: String,
    val aspectRatio: VoxelAspectRatio,
    @DrawableRes val drawableRes: Int
)

val VOXEL_STARTER_SAMPLES = listOf(
    VoxelStarterSample(
        id = "ramen",
        title = "Tokyo Ramen Corner",
        prompt = "Cozy night ramen shop corner diorama with warm amber paper lanterns, tiled roof, vending machine, counter stools, and scooter on a floating city block.",
        aspectRatio = VoxelAspectRatio.SQUARE,
        drawableRes = R.drawable.img_voxel_starter_ramen_1798180035646
    ),
    VoxelStarterSample(
        id = "lighthouse",
        title = "Basalt Lighthouse",
        prompt = "Red and cream coastal lighthouse on stepped dark basalt cliffs with teal voxel ocean waves, tiny wooden dock, sailboat, and glowing golden beacon.",
        aspectRatio = VoxelAspectRatio.STANDARD,
        drawableRes = R.drawable.img_voxel_starter_lighthouse_1798180036288
    ),
    VoxelStarterSample(
        id = "arcade",
        title = "Synth Arcade Plinth",
        prompt = "Retro futuristic arcade cabinet beside a modular analog synth rack on a floating dark obsidian slab with glowing mint cyan and coral amber LEDs.",
        aspectRatio = VoxelAspectRatio.SQUARE,
        drawableRes = R.drawable.img_voxel_starter_arcade_1798180036349
    )
)

val VOXEL_SAMPLE_PROMPTS = listOf(
    "Floating sakura tea house with koi pond and red bridge",
    "Mini cyberpunk rooftop noodle kiosk with glowing lanterns",
    "Tiny desert canyon train station with vintage locomotive",
    "Snowy alpine cabin with glowing fireplace and pine trees",
    "Retro cassette boombox opening into a miniature stage",
    "Cozy wizard observatory tower under floating crystal moons"
)

val VOXEL_REBUILD_PROMPTS = listOf(
    "Futuristic spaceship cruiser",
    "Cute sitting cat figurine",
    "Medieval castle keep with towers",
    "Retro racing sports car",
    "Cozy treehouse lookout",
    "Miniature city skyline"
)
