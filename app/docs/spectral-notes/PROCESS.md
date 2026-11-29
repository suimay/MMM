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
