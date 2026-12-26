<div align="center">

# PixelDeck

**A tactile pocket creative console combining retro synth synthesis, kinetic stamp art, interactive 3D voxel sculpting, and animated AI vector drawing — built natively for Android with Kotlin, Jetpack Compose, and Firebase AI Logic.**

![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024+)-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Material 3](https://img.shields.io/badge/Design-Material%203-0E9F72?style=for-the-badge&logo=materialdesign&logoColor=white)
![Gemini](https://img.shields.io/badge/AI-Firebase%20AI%20Logic-4285F4?style=for-the-badge&logo=googlegemini&logoColor=white)
![Storage](https://img.shields.io/badge/Local%20Vault-Room%20%2B%20DataStore-F5C451?style=for-the-badge)

</div>

---

## What is PixelDeck?

PixelDeck packs four expressive creative studios into one pocket hardware-inspired workspace. Everything saves locally in your **Saved Vault**, works seamlessly across phones and tablets (adaptive bottom navigation bar & navigation rail), includes an interactive **Studio Guide** right beside the Hub settings icon, and supports live appearance customization across dark and light studio themes.

### 1. Arcade Beats — Retro Synth & Sequencer
- **AI Synth Kit Generator:** Describe a genre or mood (e.g., *Chiptune Boss Battle*, *Midnight Synthwave*) and Gemini designs a custom 8-pad kit with waveforms, pitch envelopes, bitcrush settings, BPM, and a starter loop pattern.
- **Native PCM Audio Engine:** Low-latency `AudioTrack` synthesizer with 8-bit & 16-bit modes and live master volume control.
- **Animated 8×20 LED Visualizers:** Every trigger pad pairs tactile press feedback and haptics with a real-time discrete LED meter.
- **16-Step Loop Sequencer:** Toggle steps, randomize grooves with one tap, record live takes, and export WAV files directly to `Music/PixelDeck/`.
- **Pattern Banks (A/B/C/D) & Song Chains:** Store 4 linked 16-step pattern banks per kit, copy banks forward, chain bars in any order (e.g., `A → A → B → C → D`), adjust groove with the **Swing slider**, lock BPM with **Tap Tempo**, and render full multi-bar **Song Chain WAV** tracks offline.

### 2. Mosaic Stamps — Kinetic Poster & Print Studio
- **Deterministic Seed Engine + 13 Vector Motifs:** Powered by a seeded Mulberry32 PRNG across geometric, architectural (*Sundial*, *Archway*, *Typo Mark*), and organic botanical motifs — identical seeds always reproduce the exact artwork.
- **Kinetic Motion Posters (Beat-Synced Live Art):** Toggle **Kinetic** to animate stamps in real time with **Pulse**, **Spin**, **Ripple**, or **Color Shift** synced to live **Arcade Beats** telemetry, complete with an integrated **Mini Beat Bar**.
- **AI Theme & Photo-to-Collection:** Pick a curated collection (*Retro Kyoto*, *Solar Punk*, *Bauhaus Print*, *Cyber Arcade*, *Nordic Press*, *Cobalt Air*), generate custom 5-color palettes and print specs with Gemini from any theme prompt, or extract dominant colors directly from any photo via the Android Photo Picker.
- **Layered Motif Remixing:** Tap any tile to swap its motif across all 13 designs, rotate 90°, shift its colorway, override its postmark mark (*Clean*, *Wavy*, *Postmark*, *Airmail*), tune **Archival Paper Grain**, and auto-lock edits while shuffling the rest.
- **Multi-Format Export & Print Studio:** Export **Poster PNG**, **Phone 9:20 Wallpaper (`1080×2400`)**, **Wide 16:10 (`1920×1200`)**, **Seamless Tile (`1024×1024`)**, individual **720×720 Icon PNGs**, or a **US Letter Printable Stamp Sheet PDF** with dashed scissor cut lines and corner crop marks saved to `Documents/PixelDeck/`.
- **Cross-Studio Bridge:** Send any generated poster straight into **Voxel Studio** to extrude it into an interactive 3D relief sculpture.

### 3. Voxel Studio — 3D Sculpture Playground
- **Native 60fps 3D Viewport:** Custom Jetpack Compose 3D renderer with drag-to-orbit, pinch-to-zoom, studio floor grid, directional/rim lighting moods, wireframe edge toggle, radial explode slider, glow halos, and auto-rotate — zero WebView or CDN failures.
- **Built-in Starter Models:** Instantly explore and spin hand-crafted sculptures (*Sakura Shrine*, *Coastal Lighthouse*, *Synth Arcade Bot*, *Alpine Cabin*) right on launch.
- **Exact-Block AI Morph ("Rebuild Same Blocks"):** Rearrange the exact same set of blocks from your current sculpture into a completely new shape (e.g., morph a shrine into a spaceship or castle) with a smooth 60fps flying-block transition.
- **Interactive Tap-to-Edit 3D Builder:** Switch between **Orbit**, **Paint**, **Add**, and **Erase** directly on the 3D viewport with front-to-back face picking, 12 color swatches, **Glow** toggle, **Mirror X** symmetry, and full **Undo / Redo** history.
- **Voxel Audio Reactor:** Sync live Arcade Beats low/mid/high audio telemetry straight into the 3D canvas to bounce, expand, and pulse glowing blocks — complete with an integrated **Mini Beat Bar** (loop toggle + Kick/Snare/Hat/Synth pads).
- **Prompt & Data Export Modals:** Floating dock with live block counter, a Prompt modal (*New Sculpture* / *Rebuild Same Blocks*), and a 4-tab Data modal for **JSON**, **Import JSON** (with validation), **Three.js HTML**, and **Wavefront `.OBJ` Mesh** export.
- **On-Device Photo Sculpt:** Convert any photo from the Android Photo Picker into a height-extruded 3D voxel relief locally.
- **Nunito Typography:** Clean, rounded studio styling tuned for playful 3D creation.

### 4. Motion Atelier — Smart Art, Vector Layers & Animation
- **6 Expressive Brush Engines:** Draw freehand with **Pen**, **Impasto** (Van Gogh oil ridges), **Spray** (Basquiat mist), **Marker**, **Ribbon**, and **4-Way Symmetry** mandalas on a responsive 1:1 canvas.
- **Illustrator-Inspired Vector Tools:** Toggle **Smart Auto-Shape** snap (lines, circles, rectangles), reveal **Vector Anchor Nodes**, organize art across **3 Layers** (*Backdrop*, *Subject*, *Highlights*) with visibility toggles, and undo/redo up to 40 steps.
- **AI Master Art Recreator:** Paint fresh structured compositions or transform your own sketch in **8 iconic styles** — *Van Gogh*, *Basquiat*, *Monet*, *Kandinsky*, *Haring Pop*, *Ukiyo-e*, *Bauhaus*, and *Neon Synth* — plus 4 built-in masterpieces (*Starry Swirl*, *Neo Crown*, *Musical Orbit*, *Neon Vortex*).
- **After Effects-Inspired Motion Timeline:** Animate strokes with **Trim Paths** draw-on scrubbing, **Breathe**, **Orbit**, and **Beat Pulse** synced to live **Arcade Beats** telemetry via an integrated **Mini Beat Bar**.
- **Vector `.SVG`, MP4, PNG & 3D Bridge:** Save Illustrator-ready `.SVG` files to `Documents/PixelDeck/`, inspect/copy raw SVG markup, export looping `.mp4` motion reels to `Movies/PixelDeck/`, export crisp PNGs, **save layered projects into the Vault**, or send any painting straight into **Voxel Studio** as a 3D relief.

### 5. PixelDeck Post Suite — Grade, Animate & Edit
Launched straight from the **Post Suite** rack beneath the Live Stage banner in the Hub:
- **Color Lab *(Lightroom-inspired)*:** Non-destructive color grading deck with 9 sliders, live **RGB histogram**, draggable **Before/After split bar**, **8 LUT presets** (*Raw*, *Tokyo Neon*, *Warm Film*, *Kyoto Fade*, *Risograph*, *Noir Print*, *CRT Glow*, *Vaporwave*), **AI Mood Grade** prompts powered by Gemini, PNG export to `Pictures/PixelDeck/`, and direct sends to **Motion FX** or **Reel Cut**.
- **Motion FX *(After Effects-inspired)*:** Layered compositor with a real **Keyframe Timeline** (Position, Scale, Rotation, Opacity, Glow with **Linear**, **Smooth**, **Bounce**, and **Elastic** easing), kinetic typography overlays, 4 particle emitters (*Dust*, *Sparks*, *Snow*, *Confetti*), **FX Stack** (*Chromatic RGB Split*, *CRT Scanlines*, *VHS Jitter*, *Halation Glow*, *Vignette*), live **Arcade Beats** sync bar, and looping MP4 export.
- **Reel Cut *(Premiere Pro-inspired)*:** Multi-track pocket editor with a 1:1 program monitor, visual clip timeline + caption track + beat-synced audio waveform track, **Trim**, **Split at playhead**, **Reorder**, **Duplicate**, **Delete**, speed multipliers (`0.5×–2.0×`), 5 transitions (*Cut*, *Crossfade*, *Slide*, *Zoom Punch*, *Glitch Flash*), **Auto-Cut to Beat** synced to your active BPM, and final MP4 reel rendering with **baked AAC Arcade Beats audio** to `Movies/PixelDeck/`.

### 6. Creative Labs, Camera Deck & Liquid Glass
- **Mic Sampler & Chopper *(Koala Sampler-inspired)*:** Record live microphone audio via `AudioRecord` (or pull your active Arcade Beats kit), auto-slice transients into **8 playable chop pads** with **Pitch (`0.5×–2.0×`)**, **Reverse**, **Send Slice → Beat Pad (P1–P8)** right into the main **Arcade Beats** engine/stems/MP4s, WAV slice export to `Music/PixelDeck/Samples/`, and a 16-step slice sequencer.
- **Zine & Album Cover Studio *(InDesign-inspired)*:** Combine renders into *Vinyl 1:1*, *Poster 3:4*, *Spread 16:10*, and *Story 9:16* templates with bleed/crop marks, risograph grain, PNG + printable PDF export, Vault saving, and Reel Cut bridge.
- **Kinetic Type Lab *(Cavalry-inspired)*:** Animated typography playground (*Wave*, *Orbital Ring*, *Stagger Stack*, *Glitch Split*, *Beat Pulse*) exporting transparent PNG stickers and audio-baked MP4 title cards.
- **VJ & Audio Visualizer Lab:** 5 real-time audio- and mic-reactive modes (*Scope*, *Ring*, *Lissajous*, *CRT Grid*, *Beat Tunnel*) with live Mini Beat Bar, dual color swatches, reactivity/speed sliders, Reel Cut frame bridge, and audio-baked MP4 export.
- **Live Camera Deck:** Capture live frames (with runtime camera permission + gallery fallback), preview Color Lab LUTs, extract 5-color palettes straight into **Mosaic Stamps**, and send in 1 tap to Color Lab, Mosaic, Voxel, or Reel Cut.
- **1-Tap Starter Remix Recipes:** Horizontal strip on the Hub **Studios** tab (*Lo-Fi Vinyl Drop*, *Tokyo Neon Teaser*, *Kyoto Print Pack*, *Synth Boss Arena*) that restyles Beats, Mosaic, Voxel, Color Lab, Motion FX, Zine, and VJ Visualizer atomically.
- **Full-Console Animated Liquid Glass & Post Vault:** Toggleable in **Settings** across every screen with a live preview and 6 sliders (*Frost Translucency*, *Specular Sheen*, *Fluid Motion Speed*, *Color Tint Bleed*, *Refraction Glow*, *Rim Border Thickness*). **Color Lab**, **Motion FX**, **Reel Cut**, and **Zine** all bookmark and reload straight from the Vault.
- **Organized 3-Tab Hub & `.pixeldeck` Bundles:** Spacious **Studios · Labs & Post · Vault** switcher with compact hero, side-by-side **Live Stage** + **Camera** buttons, and export/import `.pixeldeck` JSON preset packs.

### Live Stage Mode & On-Device Media Exports
- **Fullscreen Live Stage Performance Deck:** Launch from the Hub banner to jam across **Quad** (4-up split view), **Mosaic**, **Voxel 3D**, and **Atelier** beat-synced visualizers simultaneously.
- **Interactive XY Synth FX Pad:** Sweep live low-pass **Filter Cutoff** (X) and **Arcade Drive** (Y) over your playing kit, with a **Hold FX** lock, 8 illuminated trigger pads, and live take recording.
- **Looping MP4 Video Recorder (Audio-Baked):** Pure on-device `MediaCodec` + `MediaMuxer` dual-track recorder (H.264 + AAC) baking live **Arcade Beats** audio into **Mosaic**, **Voxel**, **Atelier**, **Motion FX**, **Type Lab**, **Reel Cut**, and **VJ Visualizer** MP4s saved to `Movies/PixelDeck/` (24/30 FPS toggle in Settings).
- **Per-Pad WAV Stem Export & Tap Groove:** Quantize live drum taps straight onto Kick with **Tap Groove**, and isolate every active pad (including custom mic slices) into separate mono 16-bit WAV stems in `Music/PixelDeck/Stems/`.

### Hub Vault, Studio Guide & Live Appearance Settings
- **Interactive Studio Guide (book icon beside Settings in Hub):** Filterable quickstart guide explaining every studio, cross-studio pipelines, Live Stage mode, and direct jump buttons.
- **Unified Saved Vault with Visual Thumbnails:** Pull-to-refresh Vault across all 4 studios (*All*, *Beats*, *Mosaic*, *Voxel*, *Atelier*) displaying real PNG artwork thumbnails, live search, and instant optimistic deletion with Undo snackbar.
- **Appearance Studio (gear icon in Hub):** Switch live between **Obsidian**, **Warm Paper** (light daylight mode), **Midnight Neon**, and **Mono Slate**, customize accent colors and corner geometry, adjust master volume, toggle haptics, set default studio modes, and manage vault storage.

---

## Architecture & Tech Stack

| Layer | Technology |
|---|---|
| **UI & Design** | Jetpack Compose, Material 3, Adaptive `BoxWithConstraints` layouts, bundled fonts (`Space Grotesk`, `DM Sans`, `JetBrains Mono`, `Nunito`) |
| **State & Navigation** | MVVM (`ViewModel` + `StateFlow` + `collectAsStateWithLifecycle`), Navigation Compose |
| **AI Synthesis** | Firebase AI Logic (structured JSON schemas via Gemini) + Firebase App Check |
| **Audio & Video** | Native Kotlin PCM synthesis (`RetroSynthEngine` + XY FX filter + WAV stems) & on-device `MediaCodec`/`MediaMuxer` MP4 loop recorder (`Mp4LoopRecorder`) |
| **3D Rendering** | Custom Compose `Canvas` 3D engine (`NativeVoxelCanvas`) + offscreen `VoxelCanvasRenderer` + standalone Three.js HTML & `.OBJ` export |
| **Persistence** | Room SQLite (`StudioDatabase`) + JSON/thumbnail `AtelierVaultStore` + Jetpack DataStore Preferences (`SettingsRepository`) |
| **Media & I/O** | Android Photo Picker (`PickVisualMedia`), `MediaStore` WAV/PNG/PDF/SVG/MP4 export, Coil image loading |

### Project Structure

```text
app/src/main/java/com/example/
├── AppCheckInitializer.kt       # Firebase App Check setup (Debug / reCAPTCHA)
├── MainActivity.kt              # Edge-to-edge system bars & live theme observer
├── media/
│   └── Mp4LoopRecorder.kt       # Native MediaCodec/MediaMuxer looping MP4 recorder
├── data/
│   ├── ai/FirebaseAiService.kt  # Gemini structured JSON for kits, dioramas, themes & art
│   ├── audio/RetroSynthEngine.kt# Native PCM synth, XY FX filter, WAV & stem export
│   ├── local/                   # Room DB, StudioRepository & AtelierVaultStore
│   ├── model/                   # Beats, Mosaic, Voxel & Atelier data models
│   └── prefs/SettingsRepository.kt # DataStore appearance & studio defaults
├── di/AppContainer.kt           # Lightweight manual DI container
└── ui/
    ├── PixelDeckApp.kt          # Adaptive nav shell (Hub · Beats · Mosaic · Voxel · Atelier)
    ├── hub/                     # Hero card, Live Stage banner, thumbnail Vault
    ├── beats/                   # 8-pad console, 8×20 LED viz, 4 banks, stems export
    ├── mosaic/                  # Seeded stamp renderer, kinetic motion, MP4/PDF/PNG export
    ├── voxel/                   # Native 3D canvas, morph modal, turntable MP4 & OBJ/HTML
    ├── atelier/                 # Smart drawing, vector layers, Trim Paths, SVG/MP4 & Vault
    ├── colorlab/                # Color grading deck, RGB histogram, LUTs & AI Mood Grade
    ├── motionfx/                # Keyframe compositor, particles, FX stack & MP4 w/ audio
    ├── reelcut/                 # Multi-track editor, transitions, Auto-Cut & MP4 w/ audio
    ├── sampler/                 # Mic AudioRecord capture, auto-slicer, chop pads & WAV
    ├── zine/                    # Vinyl/poster/spread templates, crop marks & PDF/Vault
    ├── typelab/                 # Kinetic headlines, transparent stickers & title MP4
    ├── visualizer/              # 5-mode audio/mic-reactive VJ Lab & MP4 w/ audio
    ├── camera/                  # Live Camera Deck, instant LUTs & Mosaic palette extractor
    ├── stage/                   # Fullscreen Live Stage Quad deck & XY Synth FX pad
    ├── guide/                   # Interactive filterable Studio Guide & quick-jump cards
    ├── settings/                # Theme studio, Liquid Glass controls, FPS/audio & vault
    └── theme/                   # Multi-theme StudioPalette, LiquidGlass & Typography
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

<div align="center">

Built with Kotlin, Jetpack Compose, and creative curiosity.

</div>
