package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

enum class VoxelAspectRatio(val label: String, val ratioValue: Float) {
    SQUARE("1:1", 1f),
    STANDARD("4:3", 4f / 3f),
    WIDE("16:9", 16f / 9f)
}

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
    "Isometric floating sakura tea house with koi pond and red bridge",
    "Mini cyberpunk rooftop noodle kiosk glowing in cyan and coral rain",
    "Tiny desert canyon train station with vintage locomotive and cactus",
    "Snowy alpine cabin with glowing fireplace chimney and pine trees",
    "Retro cassette boombox opening into a miniature neon concert stage"
)
