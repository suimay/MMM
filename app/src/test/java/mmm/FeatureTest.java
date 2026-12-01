package mmm;

import java.awt.image.BufferedImage;
import java.awt.print.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import javax.sound.midi.*;
import mmm.Model.*;

public final class FeatureTest {
  static int count;

  static void check(boolean ok, String why) {
    if (!ok) throw new AssertionError(why);
    count++;
  }

  interface Task {
    void run() throws Exception;
  }

  static void rejects(Task task, String reason) throws Exception {
    try {
      task.run();
    } catch (Exception e) {
      count++;
      return;
    }
    throw new AssertionError(reason);
  }

  public static void main(String[] args) throws Exception {
    LocalDate day = LocalDate.of(2026, 11, 1);
    Clock clock =
        Clock.fixed(
            day.atTime(12, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant(), ZoneId.of("Asia/Seoul"));
    Path folder = Files.createTempDirectory("mmm-features-");
    LocalRepository repo = new LocalRepository(folder);
    MusicService s = new MusicService(repo, clock, true);
    s.register("demo", "사용자", "demo1234".toCharArray(), "demo1234".toCharArray());
    s.login("demo", "demo1234".toCharArray());
    repo.createSong(new Song("first", "직접 바꾼 이름", "demo", false, 110, 24, Set.of("demo")));
    Phrase custom =
        repo.save(
            new Phrase(
                "first",
                "demo",
                day,
                0,
                110,
                24,
                "내 소중한 기록",
                List.of(new NoteEvent(0, 1920, 76, 80))),
            0);
    s.seed();
    check(repo.phrases("first").contains(custom), "sample migration preserves user's today");
    check(s.access("first").name().equals("직접 바꾼 이름"), "sample migration preserves song settings");
    check(s.songs().size() == 4, "two personal and two shared sample songs");
    check(repo.phrases("first").size() == 14, "14 personal sample days");
    check(repo.phrases("together").size() == 42, "14 days times three ensemble parts");
    List<Phrase> before = repo.phrases("together");
    s.seed();
    check(repo.phrases("together").equals(before), "idempotent samples");
    Song joint = s.access("together");
    Song changed = s.updateSong(joint, "합주 새 이름", 120, 12);
    check(
        changed.bpm() == 120 && s.access("together").name().equals("합주 새 이름"),
        "owner update persists");
    check(repo.phrases("together").equals(before), "metadata update preserves notes");
    rejects(() -> s.updateSong(joint, "오래된 창", 90, 0), "stale metadata update");
    String invite = s.invite("together");
    s.login("star", "demo1234".toCharArray());
    rejects(() -> s.updateSong(changed, "변경 금지", 100, 0), "non-owner change denied");
    rejects(() -> s.invite("together"), "non-owner invite denied");
    s.leave("together");
    rejects(() -> s.access("together"), "leave revokes access");
    check(repo.phrases("together").equals(before), "leave preserves contributions");
    s.join(invite);
    check(s.access("together").members().contains("star"), "valid invite restores membership");
    rejects(() -> s.join(invite), "duplicate membership denied");
    s.login("demo", "demo1234".toCharArray());
    rejects(() -> s.leave("together"), "owner cannot orphan song");
    s.login("star", "demo1234".toCharArray());
    rejects(() -> s.deleteSong("together"), "member cannot delete someone else's song");
    s.login("demo", "demo1234".toCharArray());
    String expired = repo.invite("together", "demo", clock.instant());
    s.login("star", "demo1234".toCharArray());
    s.leave("together");
    rejects(() -> s.join(expired), "exact expiry boundary rejected");
    s.join(invite);
    Song doomed = s.create("지울 곡", true, 90, 0);
    s.invite(doomed.id());
    s.deleteSong(doomed.id());
    check(s.songs().stream().noneMatch(x -> x.id().equals(doomed.id())), "owner deletes a song");
    check(repo.phrases(doomed.id()).isEmpty(), "deleted song leaves no records behind");
    rejects(() -> s.access(doomed.id()), "deleted song can no longer be opened");
    Settings settings = new Settings(65, 24, true, true, 8);
    repo.settings("demo", settings);
    check(
        new LocalRepository(folder).settings("demo").equals(settings),
        "metronome/count-in settings persist");
    check(
        Files.size(folder.resolve("mmm.properties.bak")) > 0, "previous valid file backup exists");
    // The sung voice (보컬 뚜) is part of exported audio too, at the written pitch
    Phrase too = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 120, 54, "", List.of(new NoteEvent(0, 1440, 69, 110)));
    Path sungWav = folder.resolve("voice.wav");
    WavExport.export(sungWav, List.of(new MidiEngine.Part(too, 0, 0, 100)), Model.BAR, 120);
    byte[] sung = javax.sound.sampled.AudioSystem.getAudioInputStream(sungWav.toFile()).readAllBytes();
    double sungEnergy = 0;
    for (int i = 4 * 22050; i < 4 * 30870; i += 4) { double v = (short) ((sung[i] & 255) | (sung[i + 1] << 8)) / 32768.0; sungEnergy += v * v; }
    check(sungEnergy > 1, "보컬 뚜 sounds in the exported WAV (" + Math.round(sungEnergy) + ")");
    Phrase a4 = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 120, 73, "", List.of(new NoteEvent(0, 960, 69, 110)));
    Path wav = folder.resolve("week.wav");
    WavExport.export(wav, List.of(new MidiEngine.Part(a4, 0, 0, 100)), Model.BAR, 120);
    javax.sound.sampled.AudioInputStream sound = javax.sound.sampled.AudioSystem.getAudioInputStream(wav.toFile());
    byte[] pcm = sound.readAllBytes();
    int frames = pcm.length / 4, from = 13230, lag = 0;
    double best = -1;
    for (int l = 40; l < 400; l++) {
      double v = 0;
      for (int i = from; i < from + 8000; i++)
        v += (short) ((pcm[i * 4] & 255) | (pcm[i * 4 + 1] << 8)) * (double) (short) ((pcm[(i + l) * 4] & 255) | (pcm[(i + l) * 4 + 1] << 8));
      if (v > best) { best = v; lag = l; }
    }
    check(Math.abs(frames / 44100.0 - 4.0) < 0.05, "WAV length is the bar plus a 2-second release");
    check(Math.abs(44100.0 / lag - 440) < 8, "WAV sounds the written pitch (A4 = 440 Hz)");
    Path midi = folder.resolve("roundtrip.mid");
    MidiEngine.export(midi, List.of(new MidiEngine.Part(custom, 0, 0, 100)), 1920, 110);
    Sequence sequence = MidiSystem.getSequence(midi.toFile());
    check(sequence.getTickLength() == 1920, "export MIDI exact length");
    boolean tempo = false, signature = false;
    for (Track track : sequence.getTracks())
      for (int i = 0; i < track.size(); i++)
        if (track.get(i).getMessage() instanceof MetaMessage m) {
          if (m.getType() == 0x51) {
            byte[] d = m.getData();
            int value = ((d[0] & 255) << 16) | ((d[1] & 255) << 8) | (d[2] & 255);
            tempo = value == 60000000 / 110;
          }
          if (m.getType() == 0x58) signature = m.getData()[0] == 4;
        }
    check(tempo && signature, "MIDI BPM and time signature roundtrip");
    check(
        ScorePanel.diatonic(60) == 0
            && ScorePanel.diatonic(64) == 2
            && ScorePanel.diatonic(72) == 7,
        "staff pitch mapping");
    Phrase drumBar = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 90, Model.DRUMS, "", List.of(new NoteEvent(0, 480, 36, 90)));
    Phrase bassBar = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 90, 33, "", List.of(new NoteEvent(0, 480, 43, 90)));
    check(ScorePanel.clef(drumBar) == ScorePanel.Clef.PERCUSSION && ScorePanel.position(drumBar, 36) == 3
        && ScorePanel.position(drumBar, 42) > ScorePanel.position(drumBar, 38), "drums use a percussion staff, kick low and hi-hat high");
    // Staff positions: 0 = middle C, 2 = bottom line, 10 = top line (each step is a line or space).
    Phrase pianoBar = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 90, 0, "", List.of(new NoteEvent(0, 480, 64, 90)));
    check(ScorePanel.position(pianoBar, 64) == 2 && ScorePanel.position(pianoBar, 77) == 10 && ScorePanel.position(pianoBar, 60) == 0,
        "treble clef: E4 bottom line, F5 top line, C4 first ledger below");
    Phrase lowMarimba = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 90, 12, "", List.of(new NoteEvent(0, 480, 43, 90), new NoteEvent(480, 480, 48, 90)));
    check(ScorePanel.clef(lowMarimba) == ScorePanel.Clef.BASS && ScorePanel.position(lowMarimba, 43) == 2
        && ScorePanel.position(lowMarimba, 57) == 10 && ScorePanel.position(lowMarimba, 60) == 12,
        "bass clef at pitch: G2 bottom line, A3 top line, middle C first ledger above");
    check(ScorePanel.clef(bassBar) == ScorePanel.Clef.BASS_GUITAR && ScorePanel.position(bassBar, 28) == 0
        && ScorePanel.position(bassBar, 43) == 9, "bass guitar written an octave up: open E (E1) on the first ledger below the bass staff");
    Phrase guitarBar = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 90, 27, "", List.of(new NoteEvent(0, 480, 40, 90)));
    check(ScorePanel.clef(guitarBar) == ScorePanel.Clef.GUITAR && ScorePanel.position(guitarBar, 40) == -5
        && ScorePanel.position(guitarBar, 64) == 9, "guitar written an octave up: low E below three ledger lines, high E on the top space");
    Phrase contrabassBar = new Phrase("s", "u", LocalDate.of(2026, 11, 30), 0, 90, 43, "", List.of(new NoteEvent(0, 480, 28, 90)));
    check(ScorePanel.clef(contrabassBar) == ScorePanel.Clef.BASS_GUITAR && ScorePanel.position(contrabassBar, 28) == 0, "contrabass written an octave up: open E on the first ledger below the bass staff");
    int[][] drumKey = {{36, 3}, {38, 7}, {41, 5}, {45, 8}, {48, 9}, {42, 11}, {51, 10}, {49, 12}};
    boolean drumsStandard = true;
    for (int[] k : drumKey) drumsStandard &= ScorePanel.position(drumBar, k[0]) == k[1];
    check(drumsStandard, "drum key: kick F4, floor tom A4, snare C5, mid tom D5, high tom E5, ride F5, hi-hat G5, crash A5");
    check(ScorePanel.beatX(960) - ScorePanel.beatX(480) == 200, "staff uses same start ticks");
    ScorePanel score = new ScorePanel("검증", List.of(custom));
    score.setSize(score.getPreferredSize());
    BufferedImage image = new BufferedImage(1000, 400, BufferedImage.TYPE_INT_RGB);
    score.paint(image.getGraphics());
    PageFormat format = new PageFormat();
    check(
        score.print(image.getGraphics(), format, 0) == Printable.PAGE_EXISTS,
        "printable first page");
    check(
        score.print(image.getGraphics(), format, 1) == Printable.NO_SUCH_PAGE,
        "print pagination ends");
    check(repo.phrases("first").contains(custom), "render/export do not mutate original");
    System.out.println(
        "PASS: " + count + " sample preservation, management, invitation, export, score checks");
  }
}
