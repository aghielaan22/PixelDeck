package com.example.ui.voxel

import com.example.data.model.VoxelBox
import com.example.data.model.VoxelLightingMood
import com.example.data.model.VoxelStarterModel

/**
 * Hand-crafted zero-latency built-in 3D voxel starter sculptures.
 * Rendered instantly on launch in NativeVoxelCanvas and ready to morph into new shapes
 * using the exact same set of blocks.
 */
object VoxelBuiltIns {

    val all: List<VoxelStarterModel> by lazy {
        listOf(
            sakuraShrine(),
            coastalLighthouse(),
            arcadeBot(),
            alpineCabin()
        )
    }

    private fun sakuraShrine(): VoxelStarterModel = VoxelStarterModel(
        id = "builtin_sakura",
        title = "Sakura Shrine",
        subtitle = "Torii gate, koi pond & blossom tree",
        mood = VoxelLightingMood.SUNSET,
        accentHex = "#FF8FB1",
        boxes = listOf(
            // Island earth base & lush grass
            VoxelBox(0, 0, 0, 14, 2, 14, "#4E3A2F"),
            VoxelBox(0, 1, 0, 14, 1, 14, "#5A8F52"),
            // Koi pond recessed teal water
            VoxelBox(-3, 2, 3, 5, 1, 5, "#2FA4B8"),
            VoxelBox(-4, 2, 4, 1, 1, 1, "#FF7F50", glow = true),
            VoxelBox(-2, 2, 2, 1, 1, 1, "#FFD166"),
            // Stone stepping path
            VoxelBox(2, 2, 4, 2, 1, 2, "#B8BEC6"),
            VoxelBox(2, 2, 1, 2, 1, 2, "#C6CCD3"),
            VoxelBox(2, 2, -2, 2, 1, 2, "#B8BEC6"),
            // Red Torii gate
            VoxelBox(0, 4, 1, 1, 5, 1, "#D63B3B"),
            VoxelBox(4, 4, 1, 1, 5, 1, "#D63B3B"),
            VoxelBox(2, 6, 1, 7, 1, 1, "#D63B3B"),
            VoxelBox(2, 7, 1, 8, 1, 2, "#B82929"),
            VoxelBox(2, 8, 1, 9, 1, 2, "#242830"),
            VoxelBox(2, 6, 1, 1, 2, 2, "#F5C451"),
            // Stone lantern with glowing amber core
            VoxelBox(-4, 3, -3, 2, 2, 2, "#8D96A0"),
            VoxelBox(-4, 4, -3, 1, 1, 1, "#FFB84D", glow = true),
            VoxelBox(-4, 5, -3, 2, 1, 2, "#6E7680"),
            // Sakura blossom tree trunk + layered pink canopy
            VoxelBox(-2, 3, -4, 2, 4, 2, "#5C3D2E"),
            VoxelBox(-1, 4, -3, 1, 2, 1, "#5C3D2E"),
            VoxelBox(-2, 6, -4, 6, 2, 5, "#F7A1C4"),
            VoxelBox(-1, 7, -3, 5, 2, 4, "#FFC1DA"),
            VoxelBox(-3, 7, -5, 4, 2, 4, "#F284B6"),
            VoxelBox(-2, 8, -4, 3, 1, 3, "#FFD8E8"),
            VoxelBox(1, 5, -3, 2, 1, 2, "#F7A1C4"),
            // Fallen petals
            VoxelBox(-3, 2, -1, 1, 1, 1, "#FFC1DA"),
            VoxelBox(4, 2, 4, 1, 1, 1, "#F7A1C4"),
            VoxelBox(5, 2, -2, 1, 1, 1, "#FFC1DA"),
            // Tiny wooden shrine pavilion
            VoxelBox(4, 3, -4, 4, 2, 3, "#7A4A33"),
            VoxelBox(4, 3, -2, 2, 2, 1, "#FFB84D", glow = true),
            VoxelBox(4, 5, -4, 6, 1, 5, "#2E3440"),
            VoxelBox(4, 6, -4, 4, 1, 3, "#3D4554"),
            // Floating lantern orb
            VoxelBox(5, 8, 3, 1, 1, 1, "#FFE28A", glow = true),
            VoxelBox(-5, 9, 2, 1, 1, 1, "#FFD1DC", glow = true)
        )
    )

    private fun coastalLighthouse(): VoxelStarterModel = VoxelStarterModel(
        id = "builtin_lighthouse",
        title = "Coastal Lighthouse",
        subtitle = "Basalt cliffs, waves & beacon",
        mood = VoxelLightingMood.STUDIO,
        accentHex = "#FF6B57",
        boxes = listOf(
            // Deep ocean slab
            VoxelBox(0, 0, 0, 14, 2, 14, "#155E75"),
            VoxelBox(0, 1, 0, 12, 1, 12, "#1D7F96"),
            // White sea foam accents
            VoxelBox(-5, 2, 5, 2, 1, 1, "#DFF6FF"),
            VoxelBox(5, 2, -4, 2, 1, 1, "#DFF6FF"),
            VoxelBox(-3, 2, -5, 1, 1, 2, "#E8FAFF"),
            // Stepped basalt cliff
            VoxelBox(0, 2, -1, 8, 2, 8, "#2D333B"),
            VoxelBox(0, 3, -1, 6, 2, 6, "#3C4450"),
            VoxelBox(1, 4, -2, 5, 1, 5, "#4A6B4F"),
            // Striped red & cream tower
            VoxelBox(1, 5, -2, 4, 2, 4, "#F2ECE1"),
            VoxelBox(1, 7, -2, 4, 2, 4, "#D94A38"),
            VoxelBox(1, 9, -2, 3, 2, 3, "#F2ECE1"),
            VoxelBox(1, 11, -2, 3, 2, 3, "#D94A38"),
            // Balcony & glowing beacon room
            VoxelBox(1, 12, -2, 4, 1, 4, "#242A33"),
            VoxelBox(1, 13, -2, 2, 2, 2, "#FFE066", glow = true),
            VoxelBox(1, 15, -2, 3, 1, 3, "#242A33"),
            VoxelBox(1, 16, -2, 2, 1, 2, "#D94A38"),
            VoxelBox(1, 17, -2, 1, 1, 1, "#FFF2A6", glow = true),
            // Keeper cottage beside tower
            VoxelBox(-2, 5, 0, 3, 2, 3, "#EDE5D8"),
            VoxelBox(-2, 6, 0, 4, 1, 4, "#B84031"),
            VoxelBox(-2, 5, 2, 1, 1, 1, "#FFC857", glow = true),
            // Wooden dock + boat
            VoxelBox(-1, 2, 4, 2, 1, 4, "#8C5D3C"),
            VoxelBox(4, 2, 4, 3, 1, 2, "#6E4427"),
            VoxelBox(4, 3, 4, 1, 2, 1, "#E5E7EB"),
            VoxelBox(5, 4, 4, 1, 1, 1, "#FF6B57"),
            // Puffy voxel clouds
            VoxelBox(-5, 13, -4, 3, 1, 2, "#E5F0FA"),
            VoxelBox(-4, 14, -4, 2, 1, 1, "#FFFFFF"),
            VoxelBox(5, 12, 3, 2, 1, 2, "#E5F0FA")
        )
    )

    private fun arcadeBot(): VoxelStarterModel = VoxelStarterModel(
        id = "builtin_bot",
        title = "Synth Arcade Bot",
        subtitle = "Retro mech with glowing visor",
        mood = VoxelLightingMood.NEON,
        accentHex = "#35F2B8",
        boxes = listOf(
            // Pedestal plinth
            VoxelBox(0, 0, 0, 12, 1, 12, "#131722"),
            VoxelBox(0, 1, 0, 10, 1, 10, "#1D2433"),
            VoxelBox(0, 1, 5, 8, 1, 1, "#35F2B8", glow = true),
            VoxelBox(0, 1, -5, 8, 1, 1, "#5B9DFF", glow = true),
            // Chunky boots & legs
            VoxelBox(-2, 2, 0, 3, 1, 4, "#2A3242"),
            VoxelBox(2, 2, 0, 3, 1, 4, "#2A3242"),
            VoxelBox(-2, 4, 0, 2, 3, 2, "#64748B"),
            VoxelBox(2, 4, 0, 2, 3, 2, "#64748B"),
            // Pelvis & torso
            VoxelBox(0, 6, 0, 6, 1, 4, "#334155"),
            VoxelBox(0, 8, 0, 7, 4, 5, "#475569"),
            // Chest synth buttons / equalizer LEDs
            VoxelBox(0, 8, 3, 5, 2, 1, "#0F172A"),
            VoxelBox(-2, 8, 3, 1, 1, 1, "#35F2B8", glow = true),
            VoxelBox(0, 8, 3, 1, 1, 1, "#F5C451", glow = true),
            VoxelBox(2, 8, 3, 1, 1, 1, "#FF6B57", glow = true),
            // Arms & shoulder pads
            VoxelBox(-5, 9, 0, 2, 2, 3, "#5B9DFF"),
            VoxelBox(5, 9, 0, 2, 2, 3, "#5B9DFF"),
            VoxelBox(-5, 7, 1, 2, 3, 2, "#64748B"),
            VoxelBox(5, 7, 1, 2, 3, 2, "#64748B"),
            VoxelBox(-5, 6, 2, 1, 1, 2, "#35F2B8", glow = true),
            VoxelBox(5, 6, 2, 1, 1, 2, "#FF6B57", glow = true),
            // Neck & boxy CRT head
            VoxelBox(0, 11, 0, 3, 1, 2, "#1E293B"),
            VoxelBox(0, 13, 0, 6, 4, 5, "#CBD5E1"),
            // Glowing visor screen + cute eyes
            VoxelBox(0, 13, 3, 5, 2, 1, "#0B1120"),
            VoxelBox(-1, 13, 3, 1, 1, 1, "#35F2B8", glow = true),
            VoxelBox(1, 13, 3, 1, 1, 1, "#35F2B8", glow = true),
            // Ear dials & antenna
            VoxelBox(-3, 13, 0, 1, 2, 2, "#FF6B57"),
            VoxelBox(3, 13, 0, 1, 2, 2, "#F5C451"),
            VoxelBox(0, 16, 0, 1, 2, 1, "#94A3B8"),
            VoxelBox(0, 17, 0, 1, 1, 1, "#35F2B8", glow = true),
            // Backpack thruster
            VoxelBox(0, 8, -3, 5, 3, 2, "#1E293B"),
            VoxelBox(-1, 6, -3, 1, 2, 1, "#FF6B57", glow = true),
            VoxelBox(1, 6, -3, 1, 2, 1, "#FF6B57", glow = true)
        )
    )

    private fun alpineCabin(): VoxelStarterModel = VoxelStarterModel(
        id = "builtin_cabin",
        title = "Alpine Cabin",
        subtitle = "Snowy pines, chimney & hearth",
        mood = VoxelLightingMood.DAYLIGHT,
        accentHex = "#F5C451",
        boxes = listOf(
            // Rocky mountain base + snow blanket
            VoxelBox(0, 0, 0, 14, 2, 14, "#4B5563"),
            VoxelBox(0, 1, 0, 14, 1, 14, "#E6EEF5"),
            // Frozen pond patch
            VoxelBox(-4, 2, 4, 4, 1, 3, "#7DD3FC"),
            // Log cabin walls
            VoxelBox(1, 3, -1, 6, 3, 5, "#8A5A3C"),
            VoxelBox(1, 2, -1, 6, 1, 5, "#5C3A24"),
            // Glowing cabin windows & cozy door
            VoxelBox(0, 3, 2, 1, 1, 1, "#FFB703", glow = true),
            VoxelBox(2, 3, 2, 1, 2, 1, "#4A2E1B"),
            VoxelBox(4, 3, -1, 1, 1, 1, "#FFB703", glow = true),
            VoxelBox(1, 4, -3, 2, 1, 1, "#FFD166", glow = true),
            // Pitched snowy A-frame roof
            VoxelBox(1, 5, -1, 8, 1, 7, "#3B2820"),
            VoxelBox(1, 6, -1, 6, 1, 6, "#F8FAFC"),
            VoxelBox(1, 7, -1, 4, 1, 5, "#E2E8F0"),
            VoxelBox(1, 8, -1, 2, 1, 5, "#FFFFFF"),
            // Stone chimney & smoke puffs
            VoxelBox(3, 7, -3, 2, 4, 2, "#6B7280"),
            VoxelBox(3, 10, -3, 1, 1, 1, "#CBD5E1"),
            VoxelBox(4, 11, -3, 1, 1, 1, "#E2E8F0"),
            VoxelBox(4, 12, -2, 2, 1, 1, "#F1F5F9"),
            // Pine trees (two sizes)
            VoxelBox(-4, 3, -3, 1, 2, 1, "#5C3A24"),
            VoxelBox(-4, 4, -3, 4, 2, 4, "#1F5E4B"),
            VoxelBox(-4, 6, -3, 3, 2, 3, "#2A7A62"),
            VoxelBox(-4, 8, -3, 2, 1, 2, "#F1F5F9"),
            VoxelBox(5, 3, 4, 1, 2, 1, "#5C3A24"),
            VoxelBox(5, 4, 4, 3, 2, 3, "#1F5E4B"),
            VoxelBox(5, 6, 4, 2, 2, 2, "#2A7A62"),
            VoxelBox(5, 7, 4, 1, 1, 1, "#FFFFFF"),
            // Outdoor campfire
            VoxelBox(0, 2, 4, 2, 1, 2, "#4B5563"),
            VoxelBox(0, 3, 4, 1, 1, 1, "#FF6B35", glow = true),
            VoxelBox(0, 4, 4, 1, 1, 1, "#FFD166", glow = true),
            // Mini snowman
            VoxelBox(-2, 3, 2, 1, 1, 1, "#FFFFFF"),
            VoxelBox(-2, 4, 2, 1, 1, 1, "#F1F5F9")
        )
    )
}
