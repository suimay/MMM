# MMM visual design iterations

## Current direction: flat solid colours — 2026-11-30

The user rejected the gradient version after seeing it in the application. The problem was the
shaded, glossy treatment across the interface, not just the choice of hue. The current version
therefore uses solid note fills, flat controls and bright neutral surfaces.

### What changed and why

| Area | Current treatment | Purpose |
| --- | --- | --- |
| Note shapes | One opaque colour per instrument, thin boundary; no gradients, shadow or specular highlight | Let the contour read clearly without a jelly-like finish |
| Note selection/playback | Flat boundary lines; playing notes use a slightly darker solid fill | Keep state visible while the interior remains flat |
| Cards, buttons, inputs, tabs and piano keys | Solid fill and thin boundary | Remove mixed visual depth across the application |
| Strength knob and slider | Flat disc/track and existing position marks | Preserve interaction without simulated lighting |
| Guitar, bass and drums | Existing instrument silhouettes in solid colours | Keep recognizable instruments with the same flat treatment |
| Selected chord tag | Dark accent text on a pale accent fill | Fix low text contrast in the selected state |

### Note palette

| Instrument | Solid fill |
| --- | --- |
| Piano/default | `#7479D4` |
| Bass | `#8975B5` |
| Guitar | `#DD8D7B` |
| Drums | `#DFC15A` |
| Existing bell family | `#B09AC6` |

These are design choices, not a measured sound spectrum or an emotion classification.
Instrument names remain visible. The shape, start/end time, pitch/velocity mapping, resize
handles, instrument programs, note/rest/expression data, MIDI, file storage and server APIs
are unchanged.

### Actual painter/component previews

These PNGs are rendered by the application's Swing classes with fixed sample data. The editor
image is a review layout of real components, not a screenshot of the complete running app.

![Flat note colours and states](iteration-03-flat.png)

![Flat editor components](editor-flat-components.png)

![Flat instrument components](instruments-flat-components.png)

### Validation

- JDK 21 `sh app/build.sh`: **640 client checks passed**, including instrument hit areas,
  chromatic input, chord strings, MIDI identity, note geometry, selection during playback,
  dynamic instrument colour propagation, persistence and emotion-tag provenance.
- `git diff --check`: passed.
- `rg -n 'GradientPaint' app/src/main/java/mmm`: no matches in production painter source.
- One regression check was added for overlapping same-instrument notes: internal boundaries must remain visible compared with a merged silhouette. Existing 639 checks plus this check total 640.
- These checks do not establish audible playback quality or remote synchronization in the
  presentation environment.
- The packaged flat preview was launched locally, and the actual application window was visually
  inspected: solid piano notes, flat buttons/knob/keys and light surfaces were present. This does
  not establish an audible playback or remote-server rehearsal.

### Detailed change history

| Stage | GitHub commit | Scope |
| --- | --- | --- |
| Replace gradient notes with solid colours | `e66c746` | SoundShape and note preview labels |
| Flatten common controls and lighten surfaces | `c7aedd3` | Theme and VolumeKnob |
| Flatten instrument surfaces | `ab78b6c` | StringInstrument and DrumKit |
| Improve selected chord-tag contrast | `a776102` | EmotionPalette |
| Preserve overlapping chord boundaries | `b9ac3d4` | SoundShape and one visual regression check |
| Record current review and reproducible previews | This documentation commit | Current images and review instructions |

The implementation commits describe the trigger, changed files/behaviour, preserved interactions
and verification. Earlier gradient commits remain in history so that the rejected direction and
its replacement can be traced. They are not the current visual specification.

### Reproduce the current previews

Run from the repository root with JDK 21 available:

```sh
sh app/build.sh
mkdir -p /tmp/mmm-flat-preview
javac --release 21 -encoding UTF-8 -cp app/build/classes -d /tmp/mmm-flat-preview app/tools/preview/MMMSpectralPreview.java app/tools/preview/MMMEditorPreview.java app/tools/preview/MMMInstrumentPreview.java
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-flat-preview mmm.MMMSpectralPreview /tmp/mmm-flat-preview/notes.png
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-flat-preview mmm.MMMEditorPreview /tmp/mmm-flat-preview/editor.png '피아노 · 단색 시각 편집' 0
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-flat-preview mmm.MMMInstrumentPreview /tmp/mmm-flat-preview/instruments.png
```

---

## Archived direction: gradient proposal (rejected)

The following records the earlier proposal and its review, rather than the current appearance.
To reproduce these earlier images, use commit `3c74e988a3920207ad7aaa1ef5051d6fab519f2a`.


## 1. Direction — 2026-11-30

The single muted-teal accent was rejected after its preview: it looked too dull and heavy.
The new direction follows the user's reference qualities: a light paper surface, overlapping
peach/pink/blue/lilac light, softly glowing edges, and distinct material impressions for instruments.
The reference artwork itself is not part of the application or this repository.

### Visual intent

- Piano/keys: opal, pearl light, blue/lilac refraction.
- Bass: a denser ink-blue/violet centre with a cool light rim.
- Guitar: warm apricot/coral light with a pink spectral ribbon.
- Drums: compact citrus/coral flashes with a more concentrated highlight.
- Controls: restrained periwinkle accents on the existing neutral surface; avoid recolouring all chrome.

These colours are a team design choice for identifying instrument timbre, not measured sound
spectra, audio waveforms, emotion classifications, or a finding from the chord-tag literature.

### Invariants

The existing note contour, start/end, length, pitch and velocity mapping remain unchanged.
Hit testing, editable handles, note data, MIDI, repositories, server APIs and playback timing
remain unchanged. Instrument identity comes from the existing Phrase/Editor instrument value.
Selection and playback must remain visible without relying on colour alone.
Short notes and miniature week/journal views must still be legible.

### Work log

1. Record the rejected direction and the new constraints before changing the renderer.
2. Implement deterministic vector gradients and inspect actual Swing painter previews.
3. Propagate existing instrument values through editor, performance and saved-record views.
4. Run existing regression checks plus focused rendering/instrument propagation checks;
   record results and review limitations. Commit meaningful stages separately.

This branch is a design candidate. A component render is not evidence of a full desktop,
audio-output or remote-server rehearsal.

## 2. Implementation and visual review

`SoundShape` fills the existing note contour with clipped vector colour fields. There are no
new image assets, timers, changes to sound synthesis, or changes to saved song data.
The two PNGs below are documentation generated from the actual Java painter.

| Existing instrument | Material | Design reason |
| --- | --- | --- |
| Piano / default MIDI family | Pearl, blue, lilac | A light, translucent starting point |
| Bass (programs 32–39) | Ink blue and violet | More visual depth than the keys |
| Guitar (programs 24–31) | Apricot, coral, pink | A warm colour ribbon |
| Drums (program 128) | Lemon, peach, concentrated ivory light | Clear separation from the guitar |
| Existing bell instruments (programs 8–15, including 10/12) | Pale violet and icy blue | Keep saved instruments recognizable |

Instrument colour is read from the existing phrase/editor program in the live view, edit canvas,
record inspector, day cards, song list, journal, shared week and ensemble. The existing instrument
names remain available; colour does not replace the labels. Selection has a dark/white double
outline, while playback uses a lit edge. Resize handles and exact note bounds are unchanged.

### Review iteration 1

The first actual render made guitar and drums look too similar. The light fields were also broad.
The image is preserved so that the revision is reviewable:

![First renderer iteration](iteration-01.png)

### Review iteration 2

Drums now use a lemon base and a smaller concentrated light; the bass highlight is narrower.
Piano and guitar retain their blue/lilac and apricot/pink combinations. Controls use periwinkle.

![Refined materials and states](iteration-02.png)

The following is a **component review layout**, not a screenshot of the running application.
It uses the real `NoteCanvas`, button, knob and slider components with fixed sample notes.

![Actual Swing component rendering](editor-components.png)

## 3. Validation — 2026-11-30

- Java 21 `sh app/build.sh`: **639 checks passed** (614 existing + 25 new material checks).
- The new checks cover four distinct profiles, legacy overloads/programs, miniature rendering,
  selection during playback, dynamic instrument suppliers, pending/finished live notes,
  unchanged geometry/resize points and unchanged model data.
- `git diff --check`: passed.
- The component previews were inspected for note ends, pitch position, length handles and states.
- Full desktop launch, audible playback and remote synchronization were **not exercised in this
  headless validation**. These checks do not establish presentation-environment readiness.

### Reproduce the previews

Run from the repository root using JDK 21:

```sh
sh app/build.sh
mkdir -p /tmp/mmm-spectral-preview
javac --release 21 -encoding UTF-8 -cp app/build/classes -d /tmp/mmm-spectral-preview app/tools/preview/MMMSpectralPreview.java app/tools/preview/MMMEditorPreview.java
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-spectral-preview mmm.MMMSpectralPreview /tmp/mmm-spectral-preview/materials.png
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-spectral-preview mmm.MMMEditorPreview /tmp/mmm-spectral-preview/editor.png '피아노 · 오팔빛 시각 편집' 0
```

The final argument of `MMMEditorPreview` is the instrument program; use 24, 33 or 128 to inspect
guitar, bass or drums. These generators live under the explicitly tracked `app/tools/preview/`
subdirectory; other local JDK/tool downloads remain ignored.

## 4. Published implementation stages

| Stage | GitHub commit |
| --- | --- |
| Design direction and invariants | `d5b6502` |
| Spectral painter, controls and first preview | `07918fd` |
| Instrument propagation across application views | `5701581` |
| Citrus/bass refinement and component preview | `a61e76a` |
| Regression checks and this review record | The commit adding this section |

Branch: `design/spectral-instrument-notes`, based on published main `90d736e`.
The reference artwork informed the direction; no claim of a measured timbre-to-colour mapping
or a completed user study is made.
