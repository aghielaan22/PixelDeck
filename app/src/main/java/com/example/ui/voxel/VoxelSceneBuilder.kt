package com.example.ui.voxel

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.VoxelBox
import com.example.data.model.VoxelLightingMood
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Local on-device 3D voxel engine:
 * - Converts any Bitmap (photo, starter art, or Mosaic Stamp poster) into a height-extruded 3D voxel sculpture.
 * - Compiles any [VoxelBox] list (either from Photo Sculpt or Gemini's JSON blueprint)
 *   into a self-contained interactive HTML/Three.js scene with live lighting & explode controls.
 */
object VoxelSceneBuilder {

    fun buildPhotoSculptBoxes(
        bitmap: Bitmap,
        gridSize: Int = 18,
        maxReliefHeight: Int = 6
    ): List<VoxelBox> {
        val size = gridSize.coerceIn(10, 26)
        val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
        val half = size / 2
        val boxes = mutableListOf<VoxelBox>()

        // Dark anodized floating plinth base slab
        boxes.add(
            VoxelBox(
                x = 0,
                y = 0,
                z = 0,
                w = size + 2,
                h = 1,
                d = size + 2,
                colorHex = "#1A1F2B",
                glow = false
            )
        )

        for (row in 0 until size) {
            for (col in 0 until size) {
                val px = scaled.getPixel(col, row)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val a = Color.alpha(px)
                if (a < 40) continue

                val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                // Slight radial vignette keeps center subjects elevated cleanly
                val height = max(1, (1f + luminance * (maxReliefHeight - 1)).roundToInt())
                val hex = String.format("#%02X%02X%02X", r, g, b)
                val glow = luminance > 0.86f && (max(r, max(g, b)) - minOf(r, g, b) > 25)

                boxes.add(
                    VoxelBox(
                        x = col - half,
                        y = (height / 2) + 1,
                        z = row - half,
                        w = 1,
                        h = height,
                        d = 1,
                        colorHex = hex,
                        glow = glow
                    )
                )
            }
        }
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return boxes
    }

    fun buildInteractiveThreeJsHtml(
        boxes: List<VoxelBox>,
        mood: VoxelLightingMood,
        title: String
    ): String {
        val jsonArray = JSONArray()
        boxes.forEach { b ->
            jsonArray.put(
                JSONObject().apply {
                    put("x", b.x)
                    put("y", b.y)
                    put("z", b.z)
                    put("w", b.w)
                    put("h", b.h)
                    put("d", b.d)
                    put("c", b.colorHex)
                    put("g", b.glow)
                }
            )
        }
        val escapedTitle = title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val boxesJson = jsonArray.toString()

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<title>$escapedTitle</title>
<style>
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    overflow: hidden; background: ${mood.bgHex}; touch-action: none;
  }
  canvas { display: block; width: 100%; height: 100%; touch-action: none; }
</style>
</head>
<body>
<script src="https://unpkg.com/three@0.128.0/build/three.min.js"></script>
<script src="https://unpkg.com/three@0.128.0/examples/js/controls/OrbitControls.js"></script>
<script>
(function() {
  const DATA = $boxesJson;

  const scene = new THREE.Scene();
  scene.background = new THREE.Color('${mood.bgHex}');
  scene.fog = new THREE.Fog('${mood.fogHex}', 36, 95);

  const camera = new THREE.PerspectiveCamera(42, window.innerWidth / Math.max(1, window.innerHeight), 0.1, 200);
  const renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
  renderer.setSize(window.innerWidth, window.innerHeight);
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = THREE.PCFSoftShadowMap;
  document.body.appendChild(renderer.domElement);

  const controls = new THREE.OrbitControls(camera, renderer.domElement);
  controls.enableDamping = true;
  controls.dampingFactor = 0.08;
  controls.enableZoom = true;
  controls.enableRotate = true;
  controls.enablePan = false;
  controls.autoRotate = true;
  controls.autoRotateSpeed = 1.4;
  controls.minDistance = 8;
  controls.maxDistance = 65;

  const hemi = new THREE.HemisphereLight('${mood.hemiSkyHex}', '${mood.hemiGroundHex}', 0.85);
  scene.add(hemi);

  const keyLight = new THREE.DirectionalLight('${mood.keyHex}', 1.15);
  keyLight.position.set(18, 28, 16);
  keyLight.castShadow = true;
  keyLight.shadow.mapSize.width = 1024;
  keyLight.shadow.mapSize.height = 1024;
  keyLight.shadow.camera.near = 2;
  keyLight.shadow.camera.far = 80;
  const s = 22;
  keyLight.shadow.camera.left = -s;
  keyLight.shadow.camera.right = s;
  keyLight.shadow.camera.top = s;
  keyLight.shadow.camera.bottom = -s;
  scene.add(keyLight);

  const rimLight = new THREE.DirectionalLight('${mood.rimHex}', 0.65);
  rimLight.position.set(-16, 12, -18);
  scene.add(rimLight);

  const diorama = new THREE.Group();
  scene.add(diorama);

  const boxGeo = new THREE.BoxGeometry(1, 1, 1);
  const edgeGeo = new THREE.EdgesGeometry(boxGeo);
  const edgeMat = new THREE.LineBasicMaterial({ color: 0x000000, transparent: true, opacity: 0.14 });

  const entries = [];
  const glowMats = [];
  const bbox = new THREE.Box3();

  DATA.forEach(function(b) {
    const col = new THREE.Color(b.c || '#5B9DFF');
    const mat = new THREE.MeshStandardMaterial({
      color: col,
      roughness: b.g ? 0.25 : 0.72,
      metalness: b.g ? 0.12 : 0.08,
      emissive: b.g ? col : new THREE.Color(0x000000),
      emissiveIntensity: b.g ? 0.95 : 0.0
    });
    if (b.g) glowMats.push(mat);

    const mesh = new THREE.Mesh(boxGeo, mat);
    mesh.scale.set(b.w * 0.96, b.h * 0.96, b.d * 0.96);
    const basePos = new THREE.Vector3(b.x, b.y, b.z);
    mesh.position.copy(basePos);
    mesh.castShadow = !b.g;
    mesh.receiveShadow = true;

    const lines = new THREE.LineSegments(edgeGeo, edgeMat);
    mesh.add(lines);

    diorama.add(mesh);
    entries.push({ mesh: mesh, base: basePos, dir: basePos.clone().normalize() });
    if (entries[entries.length - 1].dir.lengthSq() < 0.001) {
      entries[entries.length - 1].dir.set(0, 1, 0);
    }
    bbox.expandByObject(mesh);
  });

  const center = new THREE.Vector3();
  const size = new THREE.Vector3();
  bbox.getCenter(center);
  bbox.getSize(size);
  diorama.position.set(-center.x, -center.y, -center.z);

  const grid = new THREE.GridHelper(Math.max(size.x, size.z) * 1.9 + 8, 18, 0x364156, 0x1c212d);
  grid.position.y = -(size.y * 0.5) - 1.6;
  scene.add(grid);

  const maxDim = Math.max(size.x, size.y, size.z, 10);
  const initDist = maxDim * 1.65;
  const initCamPos = new THREE.Vector3(initDist * 0.85, initDist * 0.68, initDist * 0.95);
  camera.position.copy(initCamPos);
  controls.target.set(0, 0, 0);
  controls.update();

  let explodeTarget = 0;
  let explodeCurrent = 0;

  window.__PIXELDECK__ = {
    resetCamera: function() {
      camera.position.copy(initCamPos);
      controls.target.set(0, 0, 0);
      controls.update();
    },
    setAutoRotate: function(enabled) {
      controls.autoRotate = !!enabled;
    },
    setExplode: function(amount) {
      explodeTarget = Math.max(0, Math.min(1, Number(amount) || 0));
    },
    setMood: function(bg, fog, key, rim, hSky, hGround) {
      scene.background = new THREE.Color(bg);
      scene.fog = new THREE.Fog(fog, 36, 95);
      keyLight.color.set(key);
      rimLight.color.set(rim);
      hemi.color.set(hSky);
      hemi.groundColor.set(hGround);
    }
  };

  window.addEventListener('resize', function() {
    camera.aspect = window.innerWidth / Math.max(1, window.innerHeight);
    camera.updateProjectionMatrix();
    renderer.setSize(window.innerWidth, window.innerHeight);
  });

  const clock = new THREE.Clock();
  function animate() {
    requestAnimationFrame(animate);
    const t = clock.getElapsedTime();

    explodeCurrent += (explodeTarget - explodeCurrent) * 0.12;
    const spread = explodeCurrent * maxDim * 0.42;
    for (let i = 0; i < entries.length; i++) {
      const e = entries[i];
      e.mesh.position.set(
        e.base.x + e.dir.x * spread,
        e.base.y + e.dir.y * spread + (explodeCurrent * 1.2 * Math.sin(t * 2 + i * 0.3)),
        e.base.z + e.dir.z * spread
      );
    }

    const pulse = 0.8 + 0.35 * Math.sin(t * 2.8);
    for (let j = 0; j < glowMats.length; j++) {
      glowMats[j].emissiveIntensity = pulse;
    }

    diorama.position.y = -center.y + Math.sin(t * 1.4) * 0.28;
    controls.update();
    renderer.render(scene, camera);
  }
  animate();
})();
</script>
</body>
</html>
        """.trimIndent()
    }

    fun parseBoxesFromHtml(html: String): List<VoxelBox> {
        return runCatching {
            val marker = "const DATA = "
            val start = html.indexOf(marker)
            if (start == -1) return emptyList()
            val jsonStart = html.indexOf('[', start)
            if (jsonStart == -1) return emptyList()
            val jsonEnd = html.indexOf("];", jsonStart)
            if (jsonEnd == -1) return emptyList()
            val raw = html.substring(jsonStart, jsonEnd + 1)
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VoxelBox(
                            x = o.optInt("x", 0),
                            y = o.optInt("y", 0),
                            z = o.optInt("z", 0),
                            w = o.optInt("w", 1).coerceAtLeast(1),
                            h = o.optInt("h", 1).coerceAtLeast(1),
                            d = o.optInt("d", 1).coerceAtLeast(1),
                            colorHex = o.optString("c", "#5B9DFF"),
                            glow = o.optBoolean("g", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun exportSculptureJson(
        title: String,
        summary: String?,
        mood: VoxelLightingMood,
        boxes: List<VoxelBox>
    ): String {
        val root = JSONObject().apply {
            put("title", title.ifBlank { "Voxel Sculpture" })
            put("summary", summary.orEmpty())
            put("mood", mood.name)
            put("blockCount", boxes.size)
            val arr = JSONArray()
            boxes.forEach { b ->
                arr.put(
                    JSONObject().apply {
                        put("x", b.x)
                        put("y", b.y)
                        put("z", b.z)
                        put("w", b.w)
                        put("h", b.h)
                        put("d", b.d)
                        put("c", b.colorHex)
                        put("g", b.glow)
                    }
                )
            }
            put("boxes", arr)
        }
        return root.toString(2)
    }

    fun importSculptureJson(rawJson: String): Result<com.example.data.model.VoxelBlueprint> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Paste a voxel JSON payload first." }
        val boxesArr: JSONArray
        val title: String
        val summary: String
        val mood: VoxelLightingMood

        if (trimmed.startsWith("[")) {
            boxesArr = JSONArray(trimmed)
            title = "Imported Sculpture"
            summary = "Loaded from JSON array"
            mood = VoxelLightingMood.STUDIO
        } else {
            val obj = JSONObject(trimmed)
            boxesArr = obj.optJSONArray("boxes")
                ?: throw IllegalArgumentException("JSON must contain a \"boxes\" array.")
            title = obj.optString("title", "Imported Sculpture").ifBlank { "Imported Sculpture" }
            summary = obj.optString("summary", "Imported voxel creation")
            val moodStr = obj.optString("mood", "STUDIO")
            mood = VoxelLightingMood.entries.firstOrNull {
                it.name.equals(moodStr, ignoreCase = true)
            } ?: VoxelLightingMood.STUDIO
        }

        val parsed = mutableListOf<VoxelBox>()
        for (i in 0 until boxesArr.length()) {
            val b = boxesArr.optJSONObject(i) ?: continue
            val rawColor = b.optString("c", b.optString("color", "#5B9DFF"))
            val safeColor = if (rawColor.matches(Regex("^#[0-9A-Fa-f]{6}$"))) rawColor else "#5B9DFF"
            parsed.add(
                VoxelBox(
                    x = b.optInt("x", 0).coerceIn(-20, 20),
                    y = b.optInt("y", 0).coerceIn(-4, 24),
                    z = b.optInt("z", 0).coerceIn(-20, 20),
                    w = b.optInt("w", 1).coerceIn(1, 20),
                    h = b.optInt("h", 1).coerceIn(1, 20),
                    d = b.optInt("d", 1).coerceIn(1, 20),
                    colorHex = safeColor,
                    glow = b.optBoolean("g", b.optBoolean("glow", false))
                )
            )
        }
        require(parsed.isNotEmpty()) { "No valid voxel blocks found in JSON." }
        com.example.data.model.VoxelBlueprint(
            title = title,
            summary = summary,
            mood = mood,
            boxes = parsed
        )
    }

    /**
     * Exports the current voxel sculpture as a standard Wavefront .OBJ 3D mesh
     * compatible with Blender, Unity, Godot, and 3D viewers.
     */
    fun exportSculptureObj(title: String, boxes: List<VoxelBox>): String {
        val sb = StringBuilder()
        sb.appendLine("# PixelDeck Voxel Studio OBJ Export")
        sb.appendLine("# Model: ${title.ifBlank { "Voxel Sculpture" }} (${boxes.size} blocks)")
        sb.appendLine("o ${title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "voxel_sculpture" }}")
        var vOffset = 1
        val faces = arrayOf(
            intArrayOf(0, 1, 2, 3), // back
            intArrayOf(4, 7, 6, 5), // front
            intArrayOf(0, 4, 5, 1), // bottom
            intArrayOf(3, 2, 6, 7), // top
            intArrayOf(0, 3, 7, 4), // left
            intArrayOf(1, 5, 6, 2)  // right
        )
        boxes.forEach { b ->
            val hx = b.w.coerceAtLeast(1) * 0.5f
            val hy = b.h.coerceAtLeast(1) * 0.5f
            val hz = b.d.coerceAtLeast(1) * 0.5f
            val cx = b.x.toFloat()
            val cy = b.y.toFloat()
            val cz = b.z.toFloat()
            val verts = arrayOf(
                Triple(cx - hx, cy - hy, cz - hz),
                Triple(cx + hx, cy - hy, cz - hz),
                Triple(cx + hx, cy + hy, cz - hz),
                Triple(cx - hx, cy + hy, cz - hz),
                Triple(cx - hx, cy - hy, cz + hz),
                Triple(cx + hx, cy - hy, cz + hz),
                Triple(cx + hx, cy + hy, cz + hz),
                Triple(cx - hx, cy + hy, cz + hz)
            )
            verts.forEach { (vx, vy, vz) ->
                sb.appendLine("v $vx $vy $vz")
            }
            faces.forEach { f ->
                sb.appendLine("f ${vOffset + f[0]} ${vOffset + f[1]} ${vOffset + f[2]} ${vOffset + f[3]}")
            }
            vOffset += 8
        }
        return sb.toString()
    }
}



