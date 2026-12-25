package com.example.ui.voxel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.model.VoxelBox
import com.example.data.model.VoxelEditTool
import com.example.data.model.VoxelLightingMood
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class ProjectedFace(
    val depth: Float,
    val points: List<Offset>,
    val fillColor: Color,
    val edgeColor: Color?,
    val glow: Boolean,
    val boxIndex: Int,
    val nx: Int,
    val ny: Int,
    val nz: Int
)

private fun isPointInQuad(pt: Offset, q: List<Offset>): Boolean {
    if (q.size != 4) return false
    var pos = 0
    var neg = 0
    for (i in 0 until 4) {
        val a = q[i]
        val b = q[(i + 1) % 4]
        val cross = (b.x - a.x) * (pt.y - a.y) - (b.y - a.y) * (pt.x - a.x)
        if (cross > 0f) pos++ else if (cross < 0f) neg++
    }
    return pos == 0 || neg == 0
}

/**
 * 100% native Jetpack Compose 3D voxel engine supporting:
 * - 60fps orbit, pinch-zoom, auto-rotate & studio lighting moods
 * - Smooth flying-block morph transitions on exact-block rebuilds
 * - Real-time Audio Reactor driven by Arcade Beats kick/mid/high telemetry
 * - Front-to-back raycast tap-to-edit face picking (Paint / Add / Erase)
 */
@Composable
fun NativeVoxelCanvas(
    boxes: List<VoxelBox>,
    mood: VoxelLightingMood,
    autoRotate: Boolean,
    showWireframe: Boolean,
    explodeAmount: Float,
    resetNonce: Int,
    editTool: VoxelEditTool = VoxelEditTool.VIEW,
    audioLow: Float = 0f,
    audioMid: Float = 0f,
    audioHigh: Float = 0f,
    reactorIntensity: Float = 0f,
    onFaceTapped: ((boxIndex: Int, nx: Int, ny: Int, nz: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var yaw by remember { mutableFloatStateOf(0.68f) }
    var pitch by remember { mutableFloatStateOf(0.46f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var animTime by remember { mutableFloatStateOf(0f) }

    // Smooth morph state when rebuilding with the exact same block count
    var prevBoxes by remember { mutableStateOf(boxes) }
    var morphProgress by remember { mutableFloatStateOf(1f) }

    // Latest drawn faces (painter-sorted back-to-front) for instant tap hit-testing
    val hitFaces = remember { mutableListOf<ProjectedFace>() }

    LaunchedEffect(boxes) {
        if (prevBoxes !== boxes) {
            if (prevBoxes.isNotEmpty() && prevBoxes.size == boxes.size && editTool == VoxelEditTool.VIEW) {
                morphProgress = 0f
                val startNanos = withFrameNanos { it }
                val durationNanos = 900_000_000L
                while (morphProgress < 1f) {
                    val now = withFrameNanos { it }
                    val t = ((now - startNanos).toFloat() / durationNanos.toFloat()).coerceIn(0f, 1f)
                    morphProgress = if (t < 0.5f) {
                        4f * t * t * t
                    } else {
                        1f - ((-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f)) / 2f
                    }
                }
            } else {
                morphProgress = 1f
            }
            prevBoxes = boxes
        }
    }

    LaunchedEffect(resetNonce) {
        if (resetNonce > 0) {
            yaw = 0.68f
            pitch = 0.46f
            zoom = 1f
        }
    }

    LaunchedEffect(autoRotate) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTime += dt
                    if (autoRotate && editTool == VoxelEditTool.VIEW) {
                        yaw += dt * (0.42f + audioMid * reactorIntensity * 0.55f)
                    }
                }
                lastNanos = now
            }
        }
    }

    val normalized = remember(boxes) {
        if (boxes.isEmpty()) {
            null
        } else {
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE
            boxes.forEach { b ->
                val hx = b.w.coerceAtLeast(1) / 2f
                val hy = b.h.coerceAtLeast(1) / 2f
                val hz = b.d.coerceAtLeast(1) / 2f
                minX = min(minX, b.x - hx)
                maxX = max(maxX, b.x + hx)
                minY = min(minY, b.y - hy)
                maxY = max(maxY, b.y + hy)
                minZ = min(minZ, b.z - hz)
                maxZ = max(maxZ, b.z + hz)
            }
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val cz = (minZ + maxZ) / 2f
            val span = max(max(maxX - minX, maxY - minY), maxZ - minZ).coerceAtLeast(6f)
            Triple(Vec3(cx, cy, cz), span, minY - cy)
        }
    }

    val bgColor = remember(mood) { Color(android.graphics.Color.parseColor(mood.bgHex)) }
    val keyColor = remember(mood) { Color(android.graphics.Color.parseColor(mood.keyHex)) }
    val rimColor = remember(mood) { Color(android.graphics.Color.parseColor(mood.rimHex)) }
    val skyColor = remember(mood) { Color(android.graphics.Color.parseColor(mood.hemiSkyHex)) }
    val groundColor = remember(mood) { Color(android.graphics.Color.parseColor(mood.hemiGroundHex)) }

    val parsedColors = remember(boxes) {
        boxes.map { b ->
            runCatching { Color(android.graphics.Color.parseColor(b.colorHex)) }
                .getOrDefault(Color(0xFF5B9DFF))
        }
    }

    val bassPulse = (audioLow * reactorIntensity).coerceIn(0f, 1.2f)
    val midPulse = (audioMid * reactorIntensity).coerceIn(0f, 1.2f)
    val highPulse = (audioHigh * reactorIntensity).coerceIn(0f, 1.2f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        lerp(bgColor, rimColor, (0.16f + bassPulse * 0.24f).coerceIn(0f, 0.55f)),
                        bgColor
                    )
                )
            )
            .pointerInput(editTool, onFaceTapped) {
                if (editTool != VoxelEditTool.VIEW && onFaceTapped != null) {
                    detectTapGestures { tapOffset ->
                        // Hit test front-most face first (reverse painter's order)
                        for (i in hitFaces.lastIndex downTo 0) {
                            val face = hitFaces[i]
                            if (isPointInQuad(tapOffset, face.points)) {
                                onFaceTapped(face.boxIndex, face.nx, face.ny, face.nz)
                                break
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    yaw -= pan.x * 0.0085f
                    pitch = (pitch + pan.y * 0.007f).coerceIn(-0.45f, 1.32f)
                    zoom = (zoom * gestureZoom).coerceIn(0.55f, 2.3f)
                }
            }
    ) {
        val norm = normalized ?: run {
            hitFaces.clear()
            return@Canvas
        }
        val center = norm.first
        val span = norm.second
        val floorY = norm.third - 1.15f

        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        val screenCenter = Offset(size.width / 2f, size.height * 0.52f)
        val reactiveScale = 1f + bassPulse * 0.10f
        val baseScale = (min(size.width, size.height) * 0.58f / span) * zoom * reactiveScale
        val camDist = span * 2.4f
        val bobY = sin(animTime * 1.4f) * (span * 0.015f) + bassPulse * (span * 0.085f)
        val glowPulse = (0.85f + 0.25f * sin(animTime * 3.1f) + highPulse * 0.9f).coerceIn(0.6f, 2.2f)

        fun toCamera(wx: Float, wy: Float, wz: Float): Vec3 {
            val rx = wx * cosY + wz * sinY
            val rz0 = -wx * sinY + wz * cosY
            val ry = wy * cosP - rz0 * sinP
            val rz = wy * sinP + rz0 * cosP
            return Vec3(rx, ry, rz)
        }

        fun project(c: Vec3): Offset {
            val perspective = camDist / (camDist + c.z).coerceAtLeast(camDist * 0.25f)
            return Offset(
                x = screenCenter.x + c.x * baseScale * perspective,
                y = screenCenter.y - c.y * baseScale * perspective
            )
        }

        // Studio floor grid (subtly brightens on bass hits!)
        val gridHalf = (span * 0.72f)
        val gridLines = 6
        val gridColor = lerp(skyColor, keyColor, bassPulse * 0.5f).copy(alpha = (0.14f + bassPulse * 0.22f).coerceIn(0.1f, 0.45f))
        for (i in -gridLines..gridLines) {
            val frac = i.toFloat() / gridLines.toFloat()
            val pos = frac * gridHalf
            drawLine(gridColor, project(toCamera(-gridHalf, floorY, pos)), project(toCamera(gridHalf, floorY, pos)), strokeWidth = if (i == 0) 2.2f else 1f)
            drawLine(gridColor, project(toCamera(pos, floorY, -gridHalf)), project(toCamera(pos, floorY, gridHalf)), strokeWidth = if (i == 0) 2.2f else 1f)
        }

        val keyLen = sqrt(0.55f * 0.55f + 0.78f * 0.78f + 0.42f * 0.42f)
        val keyDir = Vec3(0.55f / keyLen, 0.78f / keyLen, 0.42f / keyLen)
        val rimDir = Vec3(-0.6f, 0.35f, -0.7f)

        val faces = ArrayList<ProjectedFace>(boxes.size * 3)
        val reactiveExplode = (explodeAmount + midPulse * 0.24f).coerceIn(0f, 1.15f)
        val spread = reactiveExplode * span * 0.42f
        val isMorphing = morphProgress < 0.999f && prevBoxes.size == boxes.size
        val morphArc = if (isMorphing) sin(morphProgress * PI.toFloat()) * (span * 0.22f) else 0f

        for (i in boxes.indices) {
            val b = boxes[i]
            val baseColor = parsedColors[i]

            val bx = if (isMorphing) {
                val src = prevBoxes[i]
                src.x + (b.x - src.x) * morphProgress
            } else b.x.toFloat()
            val by = if (isMorphing) {
                val src = prevBoxes[i]
                src.y + (b.y - src.y) * morphProgress + morphArc * (0.5f + 0.5f * sin(i * 0.9f))
            } else b.y.toFloat()
            val bz = if (isMorphing) {
                val src = prevBoxes[i]
                src.z + (b.z - src.z) * morphProgress
            } else b.z.toFloat()

            val relX = bx - center.x
            val relY = by - center.y
            val relZ = bz - center.z
            val dirLen = sqrt(relX * relX + relY * relY + relZ * relZ)
            val dx = if (dirLen > 0.01f) relX / dirLen else 0f
            val dy = if (dirLen > 0.01f) relY / dirLen else 1f
            val dz = if (dirLen > 0.01f) relZ / dirLen else 0f

            val freqBounce = if (reactorIntensity > 0.01f) {
                sin(animTime * 9f + i * 0.7f) * (highPulse * 0.18f) +
                    (if (b.glow) bassPulse * 0.35f else 0f)
            } else 0f

            val ox = relX + dx * spread
            val oy = relY + dy * spread + bobY + freqBounce + (explodeAmount * 0.6f * sin(animTime * 2f + i * 0.4f))
            val oz = relZ + dz * spread

            val scaleBeat = if (b.glow) 1f + highPulse * 0.16f else 1f
            val hx = b.w.coerceAtLeast(1) * 0.485f * scaleBeat
            val hy = b.h.coerceAtLeast(1) * 0.485f * scaleBeat
            val hz = b.d.coerceAtLeast(1) * 0.485f * scaleBeat

            val cornersWorld = arrayOf(
                Vec3(ox - hx, oy - hy, oz - hz),
                Vec3(ox + hx, oy - hy, oz - hz),
                Vec3(ox + hx, oy + hy, oz - hz),
                Vec3(ox - hx, oy + hy, oz - hz),
                Vec3(ox - hx, oy - hy, oz + hz),
                Vec3(ox + hx, oy - hy, oz + hz),
                Vec3(ox + hx, oy + hy, oz + hz),
                Vec3(ox - hx, oy + hy, oz + hz)
            )
            val cornersCam = Array(8) { idx -> toCamera(cornersWorld[idx].x, cornersWorld[idx].y, cornersWorld[idx].z) }
            val corners2D = Array(8) { idx -> project(cornersCam[idx]) }

            val cubeFaces = arrayOf(
                Triple(intArrayOf(3, 2, 6, 7), Vec3(0f, 1f, 0f), Triple(0, 1, 0)),
                Triple(intArrayOf(0, 4, 5, 1), Vec3(0f, -1f, 0f), Triple(0, -1, 0)),
                Triple(intArrayOf(4, 7, 6, 5), Vec3(0f, 0f, 1f), Triple(0, 0, 1)),
                Triple(intArrayOf(1, 2, 3, 0), Vec3(0f, 0f, -1f), Triple(0, 0, -1)),
                Triple(intArrayOf(5, 6, 2, 1), Vec3(1f, 0f, 0f), Triple(1, 0, 0)),
                Triple(intArrayOf(0, 3, 7, 4), Vec3(-1f, 0f, 0f), Triple(-1, 0, 0))
            )

            for ((idxs, normal, intNormal) in cubeFaces) {
                val camN = toCamera(normal.x, normal.y, normal.z)
                if (camN.z >= 0.05f) continue

                val avgDepth = (
                    cornersCam[idxs[0]].z +
                        cornersCam[idxs[1]].z +
                        cornersCam[idxs[2]].z +
                        cornersCam[idxs[3]].z
                    ) / 4f

                val shadeColor = if (b.glow) {
                    lerp(baseColor, Color.White, (0.22f * glowPulse).coerceIn(0f, 0.72f))
                } else {
                    val keyDot = (normal.x * keyDir.x + normal.y * keyDir.y + normal.z * keyDir.z).coerceAtLeast(0f)
                    val rimDot = (normal.x * rimDir.x + normal.y * rimDir.y + normal.z * rimDir.z).coerceAtLeast(0f)
                    val hemi = (normal.y * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val lit = lerp(groundColor, skyColor, hemi)
                    val bassLift = bassPulse * 0.14f
                    baseColor.copy(
                        red = ((baseColor.red * (0.42f + 0.52f * keyDot + 0.14f * lit.red + bassLift)) + keyColor.red * keyDot * 0.12f + rimColor.red * rimDot * (0.14f + midPulse * 0.2f)).coerceIn(0f, 1f),
                        green = ((baseColor.green * (0.42f + 0.52f * keyDot + 0.14f * lit.green + bassLift)) + keyColor.green * keyDot * 0.12f + rimColor.green * rimDot * (0.14f + midPulse * 0.2f)).coerceIn(0f, 1f),
                        blue = ((baseColor.blue * (0.42f + 0.52f * keyDot + 0.14f * lit.blue + bassLift)) + keyColor.blue * keyDot * 0.12f + rimColor.blue * rimDot * (0.14f + midPulse * 0.2f)).coerceIn(0f, 1f),
                        alpha = 1f
                    )
                }

                val edgeCol = if (showWireframe || editTool != VoxelEditTool.VIEW) {
                    when {
                        editTool != VoxelEditTool.VIEW -> Color.White.copy(alpha = 0.34f)
                        b.glow -> Color.White.copy(alpha = 0.32f)
                        else -> Color.Black.copy(alpha = 0.22f)
                    }
                } else null

                faces.add(
                    ProjectedFace(
                        depth = avgDepth,
                        points = listOf(corners2D[idxs[0]], corners2D[idxs[1]], corners2D[idxs[2]], corners2D[idxs[3]]),
                        fillColor = shadeColor,
                        edgeColor = edgeCol,
                        glow = b.glow,
                        boxIndex = i,
                        nx = intNormal.first,
                        ny = intNormal.second,
                        nz = intNormal.third
                    )
                )
            }
        }

        faces.sortByDescending { it.depth }
        hitFaces.clear()
        hitFaces.addAll(faces)

        val path = Path()
        val stroke = Stroke(width = if (editTool != VoxelEditTool.VIEW) 1.4f else 1.1f)
        for (face in faces) {
            path.reset()
            path.moveTo(face.points[0].x, face.points[0].y)
            path.lineTo(face.points[1].x, face.points[1].y)
            path.lineTo(face.points[2].x, face.points[2].y)
            path.lineTo(face.points[3].x, face.points[3].y)
            path.close()

            if (face.glow) {
                drawPath(path, face.fillColor.copy(alpha = (0.24f * glowPulse).coerceIn(0f, 0.65f)), style = Stroke(width = 4f + highPulse * 6f))
            }
            drawPath(path, face.fillColor)
            if (face.edgeColor != null) {
                drawPath(path, face.edgeColor, style = stroke)
            }
        }
    }
}
