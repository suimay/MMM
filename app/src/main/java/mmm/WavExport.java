package mmm;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Receiver;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Synthesizer;
import javax.sound.midi.Track;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/**
 * Renders a week to a WAV file with Java's built-in synthesizer, so the file sounds like playback
 * in the app. Offline rendering needs a synthesizer method that Java keeps internal; when this JVM
 * may not call it (for example when started from an IDE), a second JVM is started with that one
 * package opened just for the render.
 */
public final class WavExport {
  static final String OPEN = "java.desktop/com.sun.media.sound=ALL-UNNAMED";
  static final float RATE = 44100f;
  static final double TAIL_SECONDS = 2.0;

  private WavExport() {}

  public static void export(Path wav, List<MidiEngine.Part> parts, int length, int bpm) throws Exception {
    Path folder = Files.createTempDirectory("mmm-wav-");
    Path midi = folder.resolve("week.mid");
    Path temp = folder.resolve("week.wav");
    try {
      MidiEngine.export(midi, parts, length, bpm);
      try {
        render(midi, temp);
      } catch (IllegalAccessException | IllegalStateException | SecurityException blocked) {
        renderInChild(midi, temp);
      }
      if (!Files.exists(temp) || Files.size(temp) <= 44) throw new IOException("소리 파일을 만들지 못했어요.");
      Files.move(temp, wav, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    } finally {
      Files.deleteIfExists(temp);
      Files.deleteIfExists(midi);
      Files.deleteIfExists(folder);
    }
  }

  private static void renderInChild(Path midi, Path wav) throws Exception {
    Path bin = Path.of(System.getProperty("java.home"), "bin");
    String java = (Files.exists(bin.resolve("java.exe")) ? bin.resolve("java.exe") : bin.resolve("java")).toString();
    List<String> command = new ArrayList<>(List.of(java, "--add-opens", OPEN, "-Djava.awt.headless=true",
        "-cp", System.getProperty("java.class.path"), WavExport.class.getName(),
        midi.toAbsolutePath().toString(), wav.toAbsolutePath().toString()));
    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
    process.getOutputStream().close();
    byte[] log = process.getInputStream().readAllBytes();
    if (!process.waitFor(120, TimeUnit.SECONDS)) {
      process.destroyForcibly();
      throw new IOException("소리 파일 만들기가 너무 오래 걸려서 멈췄어요.");
    }
    if (process.exitValue() != 0)
      throw new IOException("소리 파일을 만들지 못했어요.\n" + new String(log).strip());
  }

  /** Plays the MIDI file into the synthesizer's audio stream (not the speakers) and saves it as WAV. */
  static void render(Path midi, Path wav) throws Exception {
    Sequence sequence = MidiSystem.getSequence(midi.toFile());
    Synthesizer synth = MidiSystem.getSynthesizer();
    AudioFormat format = new AudioFormat(RATE, 16, 2, true, false);
    AudioInputStream stream;
    try {
      Method open = synth.getClass().getMethod("openStream", AudioFormat.class, java.util.Map.class);
      stream = (AudioInputStream) open.invoke(synth, format, null);
    } catch (IllegalAccessException | java.lang.reflect.InaccessibleObjectException blocked) {
      throw new IllegalAccessException("offline synthesizer is not accessible here");
    } catch (NoSuchMethodException missing) {
      throw new IllegalStateException("this Java has no offline synthesizer");
    } catch (InvocationTargetException failed) {
      throw new IOException("신디사이저를 열 수 없어요.", failed.getCause());
    }
    try {
      SoundLibrary.apply(synth); // same recorded instruments as playback in the app
      Receiver receiver = synth.getReceiver();
      List<MidiEvent> events = new ArrayList<>();
      for (Track track : sequence.getTracks())
        for (int i = 0; i < track.size(); i++) events.add(track.get(i));
      events.sort(java.util.Comparator.comparingLong(MidiEvent::getTick));
      double microsPerTick = 500_000.0 / sequence.getResolution();
      double clock = 0;
      long last = 0;
      for (MidiEvent event : events) {
        clock += (event.getTick() - last) * microsPerTick;
        last = event.getTick();
        MidiMessage message = event.getMessage();
        if (message instanceof MetaMessage meta && meta.getType() == 0x51) {
          byte[] d = meta.getData();
          microsPerTick = (((d[0] & 255) << 16) | ((d[1] & 255) << 8) | (d[2] & 255)) / (double) sequence.getResolution();
        } else if (message instanceof ShortMessage) {
          receiver.send(message, (long) clock);
        }
      }
      double seconds = clock / 1_000_000.0 + TAIL_SECONDS;
      long frames = (long) (seconds * RATE);
      File out = wav.toFile();
      AudioSystem.write(new AudioInputStream(stream, format, frames), AudioFileFormat.Type.WAVE, out);
    } finally {
      stream.close();
      synth.close();
    }
  }

  /** Child-JVM entry point: {@code WavExport in.mid out.wav}. */
  public static void main(String[] args) {
    try {
      render(Path.of(args[0]), Path.of(args[1]));
      System.exit(0);
    } catch (Throwable e) {
      System.err.println(e);
      System.exit(1);
    }
  }
}
