package com.example.ui.voxel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
    val glow: Boolean
)

/**
 * 100% native Jetpack Compose 3D voxel renderer.
 * Zero WebView / zero CDN / zero black-screen WebGL issues — works offline at 60fps on every device.
 * Supports smooth touch-drag orbit, pinch-to-zoom, live lighting moods, wireframe edges, glow halos,
 * floating animation, auto-rotate, and radial layer explode.
 */
@Composable
fun NativeVoxelCanvas(
    boxes: List<VoxelBox>,
    mood: VoxelLightingMood,
    autoRotate: Boolean,
    showWireframe: Boolean,
    explodeAmount: Float,
    resetNonce: Int,
    modifier: Modifier = Modifier
) {
    var yaw by remember { mutableFloatStateOf(0.68f) }
    var pitch by remember { mutableFloatStateOf(0.46f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var animTime by remember { mutableFloatStateOf(0f) }

    var prevBoxes by remember { mutableStateOf(boxes) }
    var morphProgress by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(boxes) {
        if (prevBoxes !== boxes) {
            if (prevBoxes.isNotEmpty() && prevBoxes.size == boxes.size) {
                morphProgress = 0f
                val startNanos = androidx.compose.runtime.withFrameNanos { it }
                val durationNanos = 950_000_000L
                while (morphProgress < 1f) {
                    val now = androidx.compose.runtime.withFrameNanos { it }
                    val t = ((now - startNanos).toFloat() / durationNanos.toFloat()).coerceIn(0f, 1f)
                    // Smooth cubic ease-in-out
                    morphProgress = if (t < 0.5f) 4f * t * t * t else 1f - ((-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f)) / 2f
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
                    if (autoRotate) {
                        yaw += dt * 0.42f
                    }
                }
                lastNanos = now
            }
        }
    }

    val renderBoxes = boxes

    // Pre-compute normalized bounds so every AI diorama & photo sculpt frames centered and large
    val normalized = remember(renderBoxes) {
        if (renderBoxes.isEmpty()) {
            null
        } else {
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE
            renderBoxes.forEach { b ->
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

    val parsedColors = remember(renderBoxes) {
        renderBoxes.map { b ->
            runCatching { Color(android.graphics.Color.parseColor(b.colorHex)) }
                .getOrDefault(Color(0xFF5B9DFF))
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        lerp(bgColor, rimColor, 0.16f),
                        bgColor
                    )
                )
            )
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    yaw -= pan.x * 0.0085f
                    pitch = (pitch + pan.y * 0.007f).coerceIn(-0.45f, 1.32f)
                    zoom = (zoom * gestureZoom).coerceIn(0.55f, 2.3f)
                }
            }
    ) {
        val norm = normalized ?: return@Canvas
        val center = norm.first
        val span = norm.second
        val floorY = norm.third - 1.15f

        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        val screenCenter = Offset(size.width / 2f, size.height * 0.52f)
        val baseScale = (min(size.width, size.height) * 0.58f / span) * zoom
        val camDist = span * 2.4f
        val bobY = sin(animTime * 1.4f) * (span * 0.015f)
        val glowPulse = 0.85f + 0.25f * sin(animTime * 3.1f)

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

        // Draw subtle studio floor grid beneath diorama
        val gridHalf = (span * 0.72f)
        val gridLines = 6
        val gridColor = skyColor.copy(alpha = 0.14f)
        for (i in -gridLines..gridLines) {
            val frac = i.toFloat() / gridLines.toFloat()
            val pos = frac * gridHalf
            val a1 = project(toCamera(-gridHalf, floorY, pos))
            val b1 = project(toCamera(gridHalf, floorY, pos))
            drawLine(gridColor, a1, b1, strokeWidth = if (i == 0) 2f else 1f)

            val a2 = project(toCamera(pos, floorY, -gridHalf))
            val b2 = project(toCamera(pos, floorY, gridHalf))
            drawLine(gridColor, a2, b2, strokeWidth = if (i == 0) 2f else 1f)
        }

        // Light vectors in world space (normalized)
        val keyLen = sqrt(0.55f * 0.55f + 0.78f * 0.78f + 0.42f * 0.42f)
        val keyDir = Vec3(0.55f / keyLen, 0.78f / keyLen, 0.42f / keyLen)
        val rimDir = Vec3(-0.6f, 0.35f, -0.7f)

        val faces = ArrayList<ProjectedFace>(boxes.size * 3)
        val spread = explodeAmount * span * 0.42f

        val isMorphing = morphProgress < 0.999f && prevBoxes.size == boxes.size
        val morphArc = if (isMorphing) sin(morphProgress * PI.toFloat()) * (span * 0.22f) else 0f

        for (i in boxes.indices) {
            val b = boxes[i]
            val baseColor = parsedColors[i]

            val bx = if (isMorphing) {
                val src = prevBoxes[i]
                src.x + (b.x - src.x) * morphProgress
            } else {
                b.x.toFloat()
            }
            val by = if (isMorphing) {
                val src = prevBoxes[i]
                src.y + (b.y - src.y) * morphProgress + morphArc * (0.5f + 0.5f * sin(i * 0.9f))
            } else {
                b.y.toFloat()
            }
            val bz = if (isMorphing) {
                val src = prevBoxes[i]
                src.z + (b.z - src.z) * morphProgress
            } else {
                b.z.toFloat()
            }

            val relX = bx - center.x
            val relY = by - center.y
            val relZ = bz - center.z
            val dirLen = sqrt(relX * relX + relY * relY + relZ * relZ)
            val dx = if (dirLen > 0.01f) relX / dirLen else 0f
            val dy = if (dirLen > 0.01f) relY / dirLen else 1f
            val dz = if (dirLen > 0.01f) relZ / dirLen else 0f

            val ox = relX + dx * spread
            val oy = relY + dy * spread + bobY + (explodeAmount * 0.6f * sin(animTime * 2f + i * 0.4f))
            val oz = relZ + dz * spread

            val hx = (b.w.coerceAtLeast(1) * 0.485f)
            val hy = (b.h.coerceAtLeast(1) * 0.485f)
            val hz = (b.d.coerceAtLeast(1) * 0.485f)

            val cornersWorld = arrayOf(
                Vec3(ox - hx, oy - hy, oz - hz), // 0: ---
                Vec3(ox + hx, oy - hy, oz - hz), // 1: +--
                Vec3(ox + hx, oy + hy, oz - hz), // 2: ++-
                Vec3(ox - hx, oy + hy, oz - hz), // 3: -+-
                Vec3(ox - hx, oy - hy, oz + hz), // 4: --+
                Vec3(ox + hx, oy - hy, oz + hz), // 5: +-+
                Vec3(ox + hx, oy + hy, oz + hz), // 6: +++
                Vec3(ox - hx, oy + hy, oz + hz)  // 7: -++
            )
            val cornersCam = Array(8) { idx ->
                val p = cornersWorld[idx]
                toCamera(p.x, p.y, p.z)
            }
            val corners2D = Array(8) { idx -> project(cornersCam[idx]) }

            // 6 faces: indices, outward world normal
            val cubeFaces = arrayOf(
                intArrayOf(3, 2, 6, 7) to Vec3(0f, 1f, 0f),   // top
                intArrayOf(0, 4, 5, 1) to Vec3(0f, -1f, 0f),  // bottom
                intArrayOf(4, 7, 6, 5) to Vec3(0f, 0f, 1f),   // front
                intArrayOf(1, 2, 3, 0) to Vec3(0f, 0f, -1f),  // back
                intArrayOf(5, 6, 2, 1) to Vec3(1f, 0f, 0f),   // right
                intArrayOf(0, 3, 7, 4) to Vec3(-1f, 0f, 0f)   // left
            )

            for ((idxs, normal) in cubeFaces) {
                val p0 = corners2D[idxs[0]]
                val p1 = corners2D[idxs[1]]
                val p2 = corners2D[idxs[2]]
                val p3 = corners2D[idxs[3]]

                // Compute camera-space normal Z to cull hidden back faces cleanly
                val camN = toCamera(normal.x, normal.y, normal.z)
                if (camN.z >= 0.05f) continue

                val avgDepth = (
                    cornersCam[idxs[0]].z +
                        cornersCam[idxs[1]].z +
                        cornersCam[idxs[2]].z +
                        cornersCam[idxs[3]].z
                    ) / 4f

                val shadeColor = if (b.glow) {
                    val boosted = lerp(baseColor, Color.White, 0.25f * glowPulse)
                    boosted
                } else {
                    val keyDot = (normal.x * keyDir.x + normal.y * keyDir.y + normal.z * keyDir.z).coerceAtLeast(0f)
                    val rimDot = (normal.x * rimDir.x + normal.y * rimDir.y + normal.z * rimDir.z).coerceAtLeast(0f)
                    val hemi = (normal.y * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val lit = lerp(groundColor, skyColor, hemi)
                    val shaded = baseColor.copy(
                        red = ((baseColor.red * (0.42f + 0.52f * keyDot + 0.14f * lit.red)) + keyColor.red * keyDot * 0.12f + rimColor.red * rimDot * 0.14f).coerceIn(0f, 1f),
                        green = ((baseColor.green * (0.42f + 0.52f * keyDot + 0.14f * lit.green)) + keyColor.green * keyDot * 0.12f + rimColor.green * rimDot * 0.14f).coerceIn(0f, 1f),
                        blue = ((baseColor.blue * (0.42f + 0.52f * keyDot + 0.14f * lit.blue)) + keyColor.blue * keyDot * 0.12f + rimColor.blue * rimDot * 0.14f).coerceIn(0f, 1f),
                        alpha = 1f
                    )
                    shaded
                }

                val edgeCol = if (showWireframe) {
                    if (b.glow) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.22f)
                } else {
                    null
                }

                faces.add(
                    ProjectedFace(
                        depth = avgDepth,
                        points = listOf(p0, p1, p2, p3),
                        fillColor = shadeColor,
                        edgeColor = edgeCol,
                        glow = b.glow
                    )
                )
            }
        }

        // Painter's algorithm: farthest depth first
        faces.sortByDescending { it.depth }

        val path = Path()
        val stroke = Stroke(width = 1.1f)
        for (face in faces) {
            path.reset()
            path.moveTo(face.points[0].x, face.points[0].y)
            path.lineTo(face.points[1].x, face.points[1].y)
            path.lineTo(face.points[2].x, face.points[2].y)
            path.lineTo(face.points[3].x, face.points[3].y)
            path.close()

            if (face.glow) {
                drawPath(path, face.fillColor.copy(alpha = 0.22f * glowPulse), style = Stroke(width = 5f))
            }
            drawPath(path, face.fillColor)
            if (face.edgeColor != null) {
                drawPath(path, face.edgeColor, style = stroke)
            }
        }
    }
}
