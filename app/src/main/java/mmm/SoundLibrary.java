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
  private static Soundbank bank;
  private static boolean tried;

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
    return synth.loadAllInstruments(sampled);
  }

  public static String name() {
    Soundbank sampled = bank();
    return sampled == null ? "Java 기본 음원" : sampled.getName();
  }
}
