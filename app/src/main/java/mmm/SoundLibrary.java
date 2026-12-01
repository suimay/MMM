package mmm;

import java.io.BufferedInputStream;
import java.io.InputStream;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;

/**
 * Sampled instrument sounds. Java's built-in synthesizer only has a small generated sound set;
 * GeneralUser GS (S. Christian Collins, free for software projects, see the licence next to the
 * file) is built from recordings of real instruments and replaces it when available.
 */
public final class SoundLibrary {
  public static final String RESOURCE = "/sound/GeneralUser-GS.sf2";
  /** Sung 아 · 우 · 뚜 · 두 notes (Vocal: Chiaki), loaded over General MIDI programs 52 to 55. */
  public static final String VOICE = "/sound/MMM-Voice.sf2";
  public static final int[] VOICE_PROGRAMS = {52, 53, 54, 55};
  private static Soundbank bank, voice;
  private static boolean tried, triedVoice;

  public static synchronized Soundbank voice() {
    if (!triedVoice) {
      triedVoice = true;
      try (InputStream in = SoundLibrary.class.getResourceAsStream(VOICE)) {
        if (in != null) voice = MidiSystem.getSoundbank(new BufferedInputStream(in, 1 << 16));
      } catch (Exception unreadable) {
        voice = null;
      }
    }
    return voice;
  }

  public static boolean isVoice(int program) { return program >= 52 && program <= 55; }

  private SoundLibrary() {}

  public static synchronized Soundbank bank() {
    if (!tried) {
      tried = true;
      try (InputStream in = SoundLibrary.class.getResourceAsStream(RESOURCE)) {
        if (in != null) bank = MidiSystem.getSoundbank(new BufferedInputStream(in, 1 << 16));
      } catch (Exception unreadable) {
        bank = null;
      }
    }
    return bank;
  }

  /** Loads the sampled instruments into a synthesizer; false keeps the built-in sounds. */
  public static boolean apply(Synthesizer synth) {
    Soundbank sampled = bank();
    if (sampled == null || !synth.isSoundbankSupported(sampled)) return false;
    Soundbank builtIn = synth.getDefaultSoundbank();
    if (builtIn != null) synth.unloadAllInstruments(builtIn);
    boolean ok = synth.loadAllInstruments(sampled);
    Soundbank sung = voice();
    if (ok && sung != null && synth.isSoundbankSupported(sung)) synth.loadAllInstruments(sung);
    return ok;
  }

  public static String name() {
    Soundbank sampled = bank();
    return sampled == null ? "Java 기본 음원" : sampled.getName();
  }
}
