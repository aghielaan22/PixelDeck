<div align="center">

# PixelDeck

**A tactile pocket creative console combining retro synth synthesis, generative stamp art, and interactive 3D voxel sculpting — built natively for Android with Kotlin, Jetpack Compose, and Firebase AI Logic.**

![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024+)-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Material 3](https://img.shields.io/badge/Design-Material%203-0E9F72?style=for-the-badge&logo=materialdesign&logoColor=white)
![Gemini](https://img.shields.io/badge/AI-Firebase%20AI%20Logic-4285F4?style=for-the-badge&logo=googlegemini&logoColor=white)
![Storage](https://img.shields.io/badge/Local%20Vault-Room%20%2B%20DataStore-F5C451?style=for-the-badge)

</div>

---

## What is PixelDeck?

PixelDeck packs three expressive creative studios into one pocket hardware-inspired workspace. Everything saves locally in your **Saved Vault**, works seamlessly across phones and tablets (adaptive bottom navigation bar & navigation rail), and supports live appearance customization across dark and light studio themes.

### 1. Arcade Beats — Retro Synth & Sequencer
- **AI Synth Kit Generator:** Describe a genre or mood (e.g., *Chiptune Boss Battle*, *Midnight Synthwave*) and Gemini designs a custom 8-pad kit with waveforms, pitch envelopes, bitcrush settings, BPM, and a starter loop pattern.
- **Native PCM Audio Engine:** Low-latency `AudioTrack` synthesizer with 8-bit & 16-bit modes and live master volume control.
- **Animated 8×20 LED Visualizers:** Every trigger pad pairs tactile press feedback and haptics with a real-time discrete LED meter.
- **16-Step Loop Sequencer:** Toggle steps, randomize grooves with one tap, record live takes, and export WAV files directly to `Music/PixelDeck/`.

### 2. Mosaic Stamps — Generative Poster Studio
- **Deterministic Seed Engine:** Powered by a seeded Mulberry32 PRNG — identical seeds always reproduce the exact same artwork.
- **Deep Visual Control:** Tune grid rows/columns, switch between 6 curated palettes, blend geometric vs. organic motifs, and toggle scalloped postage-stamp perforations.
- **Lock, Inspect & Copy:** Long-press tiles to lock favorites while shuffling the rest, inspect full swatch breakdowns, copy seed strings, or export PNG posters and individual stamps to `Pictures/PixelDeck/`.
- **Cross-Studio Bridge:** Send any generated poster straight into **Voxel Studio** to extrude it into an interactive 3D relief sculpture.

### 3. Voxel Studio — 3D Sculpture Playground
- **Native 60fps 3D Viewport:** Custom Jetpack Compose 3D renderer with drag-to-orbit, pinch-to-zoom, studio floor grid, directional/rim lighting moods, wireframe edge toggle, radial explode slider, glow halos, and auto-rotate — zero WebView or CDN failures.
- **Built-in Starter Models:** Instantly explore and spin hand-crafted sculptures (*Sakura Shrine*, *Coastal Lighthouse*, *Synth Arcade Bot*, *Alpine Cabin*) right on launch.
- **Exact-Block AI Morph ("Rebuild Same Blocks"):** Rearrange the exact same set of blocks from your current sculpture into a completely new shape (e.g., morph a shrine into a spaceship or castle) with a smooth 60fps flying-block transition.
- **Prompt & JSON Modals:** Floating dock with live block counter, a Prompt modal (*New Sculpture* / *Rebuild Same Blocks*), and a 3-tab Data modal for **Export JSON**, **Import JSON** (with validation), and **Standalone Three.js HTML**.
- **On-Device Photo Sculpt:** Convert any photo from the Android Photo Picker into a height-extruded 3D voxel relief locally.
- **Nunito Typography:** Clean, rounded studio styling tuned for playful 3D creation.

### Hub Vault & Live Appearance Settings
- **Pull-to-Refresh Saved Vault:** Instant optimistic deletion with Undo snackbar, live search, and studio filter chips (*All*, *Beats*, *Mosaic*, *Voxel*).
- **Appearance Studio (accessible via the top Hub gear icon):** Switch live between **Obsidian**, **Warm Paper** (light daylight mode), **Midnight Neon**, and **Mono Slate**, customize accent colors and corner geometry, adjust master volume, toggle haptics, set default studio modes, and manage vault storage.

---

## Architecture & Tech Stack

| Layer | Technology |
|---|---|
| **UI & Design** | Jetpack Compose, Material 3, Adaptive `BoxWithConstraints` layouts, bundled fonts (`Space Grotesk`, `DM Sans`, `JetBrains Mono`, `Nunito`) |
| **State & Navigation** | MVVM (`ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`), Navigation Compose |
| **AI Synthesis** | Firebase AI Logic (structured JSON schemas via Gemini) + Firebase App Check |
| **Audio** | Native Kotlin PCM synthesis via `AudioTrack` (`RetroSynthEngine`) |
| **3D Rendering** | Custom Compose `Canvas` 3D engine (`NativeVoxelCanvas`) with painter's sort, back-face culling, and morph interpolation + standalone Three.js HTML export |
| **Persistence** | Room SQLite (`StudioDatabase`) for Saved Vault + Jetpack DataStore Preferences (`SettingsRepository`) |
| **Media & I/O** | Android Photo Picker (`PickVisualMedia`), `MediaStore` WAV/PNG export, Coil image loading |

### Project Structure

```text
app/src/main/java/com/example/
├── AppCheckInitializer.kt       # Firebase App Check setup (Debug / reCAPTCHA)
├── MainActivity.kt              # Edge-to-edge system bars & live theme observer
├── data/
│   ├── ai/FirebaseAiService.kt  # Gemini structured JSON for kits, dioramas & exact-block morphs
│   ├── audio/RetroSynthEngine.kt# Native PCM synth, sequencer clock & WAV export
│   ├── local/                   # Room entities, DAO, DB & StudioRepository
│   ├── model/                   # Beats, Mosaic & Voxel data models
│   └── prefs/SettingsRepository.kt # DataStore appearance & studio defaults
├── di/AppContainer.kt           # Lightweight manual DI container
└── ui/
    ├── PixelDeckApp.kt          # Adaptive nav shell (Hub · Beats · Mosaic · Voxel) & NavHost
    ├── hub/                     # Hero card, Canvas mini-previews, pull-to-refresh Vault
    ├── beats/                   # 8-pad console, 8×20 LED visualizer, 16-step sequencer
    ├── mosaic/                  # Seeded stamp renderer, lock/detail modal, PNG export
    ├── voxel/                   # Native 3D canvas, built-ins, morph modal & JSON/HTML modal
    ├── settings/                # Live theme studio, acoustics, defaults & vault tools
    └── theme/                   # Multi-theme StudioPalette, Shapes & Typography
```

---

## Getting Started (Local Android Studio)

1. **Clone the repository** and open it in Android Studio (Ladybug / Meerkat or newer).
2. **Add Firebase configuration:**
   - Create or connect a Firebase project with **Firebase AI Logic** enabled.
   - Place your `google-services.json` inside the **`app/`** folder (`app/google-services.json`).
   - Do **not** commit personal API keys or `local.properties` files.
3. **Register your App Check debug token (for debug builds):**
   - Run the app once on your device or emulator and copy the App Check debug token printed in Logcat.
   - Add that UUID under **Firebase Console → App Check → Manage debug tokens**.
4. **Build & Run** on an Android device or emulator (API 24+).

---

## Roadmap Ideas

- **Cross-Studio Music Visualizer ("Voxel Audio Reactor"):** Drive 3D voxel block heights, bounce physics, and neon glow halos live from Arcade Beats' `PadTelemetry`.
- **Interactive Tap-to-Paint / Block Editor:** Tap blocks in 3D space to recolor, delete, or stack new voxels manually, plus Undo/Redo history and mirror symmetry.
- **Scene Share Cards & `.obj` / `.glb` Export:** Export turntable GIF/video clips, printable Mosaic PDF sheets, and standard 3D meshes for Blender or Minecraft-style tools.
- **Live Beat Jam Layers & Song Chains:** Chain multiple 16-step patterns (A/B/C/D) into full chiptune tracks with swing control and live BPM tap tempo.

---

<div align="center">

Built with Kotlin, Jetpack Compose, and creative curiosity.

</div>
