# MMM visual design iterations

## Latest correction: clearer note centres on the pale canvas — 2026-11-30

The user reviewed the actual app and found the pearl notes too faint. This correction keeps
the approved material but deepens its centre, without changing opacity, luminous rims,
geometry, interactions or any service code. The updated packaged review app was opened on
the piano performance screen before committing, as requested. It uses isolated local sample
data; this visual check does not claim a deployed-server rehearsal or an audio-quality test.

| Instrument family | Previous tint | Corrected tint |
| --- | --- | --- |
| Piano / keys | `#C5CDD6` | `#B4C3D3` |
| Bell | `#C6D5D0` | `#B4CBC2` |
| Bass | `#B4B3BE` | `#A7A4B8` |
| Guitar | `#E4C49F` | `#DFBA91` |
| Drums | `#DBB2A9` | `#D6A59B` |

Only the two central face-gradient white mixes change: `0.24 → 0.16` and `0.34 → 0.26`.
Their alpha values, top/bottom mixes and every state-rendering operation remain unchanged.
The preview legend reflects the same palette. An independent diff review confirmed this
scope, `app/build.sh` passed all **640 existing checks**, and `git diff --check` passed.

These are actual Swing component renders in fixed comparison layouts, not complete app
screenshots. Previous images below are preserved to show the design process.

![Corrected instrument colours and state rendering](iteration-06-pearl-contrast.png)

![Corrected editor components](editor-pearl-contrast-components.png)

The separately proposed logo entrance is still a design concept. Its navigation, drag-to-tune
gestures and falling round sound particles are not implemented in this colour correction.

---

## Approved base: pearlescent notes in one hue family per instrument — 2026-11-30

The user approved the image-first pearlescent proposal and explicitly requested implementation,
commits, a merge into `main` and a runnable final build. The approved qualities are a gently
translucent face, continuous same-hue colour changes, a varying luminous rim and a small amount
of coloured light beneath it. A single hue family does not mean a uniform flat fill.

### Implementation

- `SoundShape` renders the existing note contour using a vertical frosted gradient, broad
  upper-left light, clipped inner-rim lighting and a narrow same-hue light spill below the note.
- Piano retains silver-blue, bass smoky grey-lilac, guitar maple/champagne, drums shell coral,
  and existing bell programs pale silver-green. Highlights mix that family with white; there
  is no rainbow, diagonal reflection stripe or independently painted colour cloud.
- Selection and playback brighten the perimeter. A fine inner boundary keeps selection
  identifiable during playback and preserves the separation of overlapping chord tones.
- Light is scaled down for short notes and small views. Miniatures clip their drawing to the
  existing allotted rectangle, so extreme pitches cannot spill light into neighbouring cells.
- Backgrounds, buttons, knob, instrument surfaces and all other production classes remain
  unchanged from the preceding soft-colour candidate. Compared with that candidate, the
  only changed production file is `SoundShape.java`.

The note geometry, time/pitch/velocity mapping, hit testing and handles are unchanged. Rendering
reads existing instrument values without changing them. Server/shared code, model, MIDI,
storage, input handlers and build configuration remain identical to baseline `90d736e`.

### Actual implementation evidence

The images below are rendered by the final Swing code, not generated design concepts. They
use fixed review layouts and must not be presented as screenshots of the complete application.
The packaged macOS review application was also opened and visually inspected: the actual
piano performance screen displayed the new translucent notes over its grid with existing
buttons, knob, keyboard and layout intact. That launch used isolated local sample data.

![Final instrument materials and state rendering](iteration-05-pearl.png)

![Final editor components](editor-pearl-components.png)

### Verification and development record

- Final JDK 21 `sh app/build.sh`: **640 checks passed**. No existing test was weakened.
- The first implementation exposed an unwanted diagonal band on elongated notes; the face
  gradient was changed to a vertical axis before the implementation commit.
- A later lower-rim light refinement caused the existing `PitchRangeTest` to detect drawing
  outside miniature bounds. Clipping the drawing copy to the miniature cell resolved it,
  and the complete suite then passed again.
- Independent review checked rendering-only scope, caller graphics state, inherited alpha
  and clip, empty/minimum shapes and extreme-pitch miniature bounds. Temporary probes were
  kept outside production code.
- GitHub push and PR verification for `8bfea824` both passed. The workflow executes
  `mvn verify`, including the client checks and PostgreSQL API tests.
- `git diff --check` passed. This is not evidence of audible quality or a rehearsal against
  the team's deployed server; those were not claimed or modified.
- `30180f05`: implement the approved material and luminous state contours.
- `8bfea824`: refine same-hue lower-rim light and contain miniature rendering.
- This documentation commit stores the final actual-component evidence and review history.

### Reproduce the final component images

```sh
sh app/build.sh
mkdir -p /tmp/mmm-pearl-preview
javac --release 21 -encoding UTF-8 -cp app/build/classes -d /tmp/mmm-pearl-preview app/tools/preview/MMMSpectralPreview.java app/tools/preview/MMMEditorPreview.java
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-pearl-preview mmm.MMMSpectralPreview /tmp/mmm-pearl-preview/notes.png
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-pearl-preview mmm.MMMEditorPreview /tmp/mmm-pearl-preview/editor.png '최종 진주빛 질감 · 실제 앱 컴포넌트' 0
```

Earlier proposals below remain archived rather than being erased or presented as current.

---

## Archived direction: previous interface + soft solid note colours — 2026-11-30

After comparing the gradient and fully flat versions, the user requested the previous interface
back, with **only the note blobs** changed to gentle single colours inspired by the instruments.
The earlier whole-interface flattening is no longer the current specification.

### Current scope

- Restore `Theme`, `VolumeKnob`, `StringInstrument`, `DrumKit` and `EmotionPalette` exactly to
  the previously reviewed design at GitHub commit `3c74e988` (local mirror `34e1d07`). This
  restores the backgrounds, buttons, tabs, sliders, knob, shared key surfaces and instrument art.
- Keep the existing note contours and fill their interiors with one opaque colour per instrument.
  There is no gradient, shine, texture or shadow inside the notes.
- Keep the same interior colour during playback. Thin outlines distinguish overlapping notes;
  selection and playback have separate visible outlines.
- The only production-source difference from that previous interface is `SoundShape.java`.
  Existing read-only instrument propagation remains in place for performance, editing and
  saved-record miniatures.

### Soft instrument palette

| Instrument | Colour | Visual reference |
| --- | --- | --- |
| Piano / default | `#C5CDD6` | Pearl/silver grey, from the keyboard's neutral keys |
| Bass | `#B4B3BE` | Charcoal body lightened to soft graphite |
| Guitar | `#E4C49F` | Light maple/amber wood |
| Drums | `#DBB2A9` | Muted coral, from the reddish drum shells |
| Existing bell family | `#C6D5D0` | Pale silver-green metal |

These are visual design choices inspired by the instrument artwork. They are not measured
sound spectra, emotion labels or findings from the chord-tag literature. Instrument labels
remain available; colour is not the sole identifier.

### Current actual-component previews

These are rendered by the actual Swing classes in fixed review layouts, not screenshots of
the full running application. Earlier image files below remain archived for comparison.

![Current soft instrument colours and states](iteration-04-soft-notes.png)

![Restored editor controls with soft notes](editor-soft-notes-components.png)

![Restored instrument components](instruments-restored-components.png)

### Validation and commits

- JDK 21 `sh app/build.sh`: **640 checks passed**. No new test was added for this palette edit.
- The five restored UI files match the previous reviewed version byte for byte.
- Server, shared models, workflow/build files, core MIDI, storage and input classes remain
  byte-identical to the published baseline `90d736e` (local mirror `d2fc347`).
- `git diff --check` passed. Visual review confirmed the four soft fills, selection/playback
  outlines and restored button/knob styling. This is not an audible or remote-server rehearsal.
- GitHub `6bbdc148`: restore the previous UI outside the note blobs.
- GitHub `b8184ae8`: change only `SoundShape` to the soft material-inspired palette and keep
  the same fill during playback.
- This documentation commit records the scope, validation and reproducible preview images.

### Reproduce these previews

Run from the repository root with JDK 21 available:

```sh
sh app/build.sh
mkdir -p /tmp/mmm-soft-notes-preview
javac --release 21 -encoding UTF-8 -cp app/build/classes -d /tmp/mmm-soft-notes-preview app/tools/preview/MMMSpectralPreview.java app/tools/preview/MMMEditorPreview.java app/tools/preview/MMMInstrumentPreview.java
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-soft-notes-preview mmm.MMMSpectralPreview /tmp/mmm-soft-notes-preview/notes.png
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-soft-notes-preview mmm.MMMEditorPreview /tmp/mmm-soft-notes-preview/editor.png '이전 화면 + 옅은 단색 덩어리' 0
java -Djava.awt.headless=true -cp app/build/classes:/tmp/mmm-soft-notes-preview mmm.MMMInstrumentPreview /tmp/mmm-soft-notes-preview/instruments.png
```

---

## Archived direction: fully flat interface (reverted) — 2026-11-30

The following describes the previous whole-interface flattening at commit `93b480f8`, not the
current design. Keep these records and images as review history.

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
