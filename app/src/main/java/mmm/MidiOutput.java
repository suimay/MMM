package mmm;

import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import javax.sound.midi.*;
import javax.sound.sampled.SourceDataLine;

/** Per-instance Gervill configuration; never changes the user's shared Java Sound preferences. */
final class MidiOutput {
  private MidiOutput() {}
  static Map<String, Object> properties(long latencyMicros) {
    // Gervill's adaptive jitter queue can accumulate almost six seconds of rendered audio
    // while a Windows output is idle/stalled. Interactive input must not use that queue.
    return Map.of("latency", latencyMicros, "jitter correction", false);
  }

  static boolean open(Synthesizer synth) throws MidiUnavailableException {
    Class<?> api;
    try { api = Class.forName("com.sun.media.sound.AudioSynthesizer"); }
    catch (ClassNotFoundException unsupported) { synth.open(); return false; }
    if (!api.isInstance(synth) || !api.getModule().isExported("com.sun.media.sound", MidiOutput.class.getModule())) {
      synth.open();
      return false;
    }
    Exception failure = null;
    // Some devices reject a small buffer. Keep the jitter queue disabled on the retry too.
    for (long latency : new long[]{40_000, 80_000}) {
      try {
        api.getMethod("open", SourceDataLine.class, Map.class).invoke(synth, null, properties(latency));
        return true;
      } catch (ReflectiveOperationException error) {
        failure = error instanceof InvocationTargetException invoked && invoked.getCause() instanceof Exception cause
            ? cause : error;
        synth.close();
      }
    }
    MidiUnavailableException unavailable = new MidiUnavailableException("소리 출력 장치를 열 수 없습니다.");
    unavailable.initCause(failure);
    throw unavailable;
  }
}
