package mmm;

import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.midi.*;
import javax.sound.sampled.*;

public final class MidiOutputTest {
  public static void main(String[] args) throws Exception {
    Class<?> api = Class.forName("com.sun.media.sound.AudioSynthesizer");
    assert api.getModule().isExported("com.sun.media.sound", MidiOutput.class.getModule());
    AtomicInteger ordinaryOpens = new AtomicInteger();
    Synthesizer ordinary = (Synthesizer) Proxy.newProxyInstance(MidiOutputTest.class.getClassLoader(),
        new Class<?>[]{Synthesizer.class}, (proxy, method, values) -> {
          if (method.getName().equals("open")) ordinaryOpens.incrementAndGet();
          return null;
        });
    assert !MidiOutput.open(ordinary) && ordinaryOpens.get() == 1 : "other MIDI providers retain their normal API";

    AtomicInteger attempts = new AtomicInteger(), closes = new AtomicInteger();
    Synthesizer retry = (Synthesizer) Proxy.newProxyInstance(MidiOutputTest.class.getClassLoader(),
        new Class<?>[]{api}, (proxy, method, values) -> {
          if (method.getName().equals("close")) closes.incrementAndGet();
          if (method.getName().equals("open")) {
            Map<?,?> properties = (Map<?,?>) values[1];
            assert Boolean.FALSE.equals(properties.get("jitter correction")) : "retry must not enable the growing queue";
            int attempt = attempts.incrementAndGet();
            assert properties.get("latency").equals(attempt == 1 ? 40_000L : 80_000L);
            if (attempt == 1) throw new MidiUnavailableException("small buffer rejected");
          }
          return null;
        });
    assert MidiOutput.open(retry) && attempts.get() == 2 && closes.get() == 1;

    Synthesizer broken = (Synthesizer) Proxy.newProxyInstance(MidiOutputTest.class.getClassLoader(),
        new Class<?>[]{api}, (proxy, method, values) -> {
          if (method.getName().equals("open")) throw new MidiUnavailableException("no device");
          return null;
        });
    try { MidiOutput.open(broken); throw new AssertionError("unavailable device should be reported"); }
    catch (MidiUnavailableException expected) { assert expected.getCause() instanceof MidiUnavailableException; }

    // Real Gervill rendering without opening a physical device, suitable for Linux and both Mac runners.
    try (Synthesizer synth = MidiSystem.getSynthesizer()) {
      AudioFormat format = new AudioFormat(44100, 16, 2, true, false);
      try (AudioInputStream stream = (AudioInputStream) api.getMethod("openStream", AudioFormat.class, Map.class)
          .invoke(synth, format, MidiOutput.properties(40_000))) {
        assert synth.getLatency() == 40_000;
        Object[] info = (Object[]) api.getMethod("getPropertyInfo", Map.class).invoke(synth, (Object)null);
        boolean disabled = false;
        for (Object property : info) {
          if (property.getClass().getField("name").get(property).equals("jitter correction"))
            disabled = Boolean.FALSE.equals(property.getClass().getField("value").get(property));
        }
        assert disabled : "real engine must retain the disabled queue setting";
        synth.getChannels()[0].noteOn(60, 100);
        byte[] rendered = stream.readNBytes(44100 / 5 * 4);
        boolean sound = false;
        for (byte value : rendered) if (value != 0) { sound = true; break; }
        assert sound : "piano should still render after audio configuration";
      }
    }
    System.out.println("MidiOutputTest: real rendering, disabled jitter queue, small-buffer retry and provider compatibility passed");
  }
}
