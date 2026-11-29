# Instrument-specific spectral sound shapes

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
