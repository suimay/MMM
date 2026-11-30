package mmm;

import java.awt.*;
import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import mmm.Model.*;

/** Headless coverage of instrument appearance without pinning individual palette RGB values. */
public final class TimbreRenderingTest {
  private static int checks;
  private static final Shape NOTE = SoundShape.contour(35, 78, 240, 32);

  private static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
    checks++;
  }

  private static BufferedImage draw(int width, int height, Consumer<Graphics2D> painter) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = image.createGraphics();
    try {
      g.setColor(Theme.PAPER);
      g.fillRect(0, 0, width, height);
      painter.accept(g);
    } finally {
      g.dispose();
    }
    return image;
  }

  private static BufferedImage note(int program, boolean selected, boolean sounding) {
    return draw(320, 160, g -> SoundShape.paint(g, NOTE, selected, sounding, false, program));
  }

  private static BufferedImage component(JComponent component) {
    return draw(component.getWidth(), component.getHeight(), component::paint);
  }

  private static boolean same(BufferedImage a, BufferedImage b) {
    return a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight()
        && Arrays.equals(a.getRGB(0, 0, a.getWidth(), a.getHeight(), null, 0, a.getWidth()),
            b.getRGB(0, 0, b.getWidth(), b.getHeight(), null, 0, b.getWidth()));
  }

  private static int differentPixels(BufferedImage a, BufferedImage b, Shape area) {
    int changed = 0;
    for (int y = 0; y < a.getHeight(); y++) {
      for (int x = 0; x < a.getWidth(); x++) {
        if ((area == null || area.contains(x + .5, y + .5)) && a.getRGB(x, y) != b.getRGB(x, y))
          changed++;
      }
    }
    return changed;
  }

  private static double luminance(int pixel) {
    return .2126 * ((pixel >> 16) & 255) + .7152 * ((pixel >> 8) & 255) + .0722 * (pixel & 255);
  }

  private static void profilesAndCompatibility(List<NoteEvent> notes) {
    int[] programs = {0, 33, 24, Model.DRUMS};
    for (int i = 0; i < programs.length; i++) {
      for (int j = i + 1; j < programs.length; j++) {
        check(differentPixels(note(programs[i], false, false), note(programs[j], false, false), NOTE) > 300,
            "instrument profiles differ across the note body: " + programs[i] + "/" + programs[j]);
      }
    }
    check(same(draw(320, 160, g -> SoundShape.paint(g, NOTE, true, true, false)), note(0, true, true)),
        "legacy paint overload retains the piano appearance and state");
    check(same(draw(320, 160, g -> SoundShape.paintLive(g, NOTE)),
        draw(320, 160, g -> SoundShape.paintLive(g, NOTE, 0))),
        "legacy live overload retains the piano appearance");
    check(same(draw(320, 160, g -> SoundShape.miniature(g, notes, 20, 20, 280, 110)),
        draw(320, 160, g -> SoundShape.miniature(g, notes, 20, 20, 280, 110, 0))),
        "legacy miniature overload retains the piano appearance");
    for (int legacy : new int[]{10, 12}) {
      check(differentPixels(note(legacy, false, false), note(0, false, false), NOTE) > 300,
          "saved bell instrument remains supported and visually distinct: " + legacy);
    }
    check(same(note(127, false, false), note(0, false, false)),
        "unclassified valid MIDI instrument has a stable default material");
    check(differentPixels(
        draw(320, 160, g -> SoundShape.miniature(g, notes, 20, 20, 280, 110, 24)),
        draw(320, 160, g -> SoundShape.miniature(g, notes, 20, 20, 280, 110, Model.DRUMS)), null) > 100,
        "stored-record miniatures receive instrument identity, including guitar versus drums");
  }

  private static void selectionDuringPlayback() {
    Shape boundary = new BasicStroke(6f).createStrokedShape(NOTE);
    for (int program : new int[]{0, 33, 24, Model.DRUMS}) {
      BufferedImage playing = note(program, false, true);
      BufferedImage selectedPlaying = note(program, true, true);
      int visibleChanges = 0;
      for (int y = 0; y < playing.getHeight(); y++) {
        for (int x = 0; x < playing.getWidth(); x++) {
          if (boundary.contains(x + .5, y + .5)
              && Math.abs(luminance(playing.getRGB(x, y)) - luminance(selectedPlaying.getRGB(x, y))) > 30)
            visibleChanges++;
        }
      }
      check(visibleChanges > 80, "selection remains visibly distinct during playback: " + program);
    }
  }

  private static void overlappingChordBoundaries() {
    Shape[] chord = {
        SoundShape.contour(35, 58, 240, 32),
        SoundShape.contour(35, 78, 240, 32),
        SoundShape.contour(35, 98, 240, 32)
    };
    Area union = new Area();
    for (Shape shape : chord) union.add(new Area(shape));
    BufferedImage individualNotes = draw(320, 160, g -> {
      for (Shape shape : chord) SoundShape.paint(g, shape, false, false, false, 0);
    });
    BufferedImage mergedSilhouette = draw(320, 160,
        g -> SoundShape.paint(g, union, false, false, false, 0));
    // Ignore the outside edge: only boundaries between overlapping notes count.
    Area interior = new Area(union);
    interior.subtract(new Area(new BasicStroke(6f).createStrokedShape(union)));
    int visibleBoundaryPixels = 0;
    for (int y = 0; y < individualNotes.getHeight(); y++) {
      for (int x = 0; x < individualNotes.getWidth(); x++) {
        if (interior.contains(x + .5, y + .5)
            && Math.abs(luminance(individualNotes.getRGB(x, y))
                - luminance(mergedSilhouette.getRGB(x, y))) > 12)
          visibleBoundaryPixels++;
      }
    }
    check(visibleBoundaryPixels > 80,
        "overlapping idle notes retain visible internal boundaries instead of one merged silhouette");
  }

  private static void dynamicViews(List<NoteEvent> notes) {
    AtomicInteger program = new AtomicInteger(24);
    NoteCanvas canvas = new NoteCanvas(() -> notes, false, null, null);
    canvas.setSize(640, 260);
    check(canvas.programSource.getAsInt() == 0, "standalone canvas defaults to piano");
    canvas.programSource = program::get;
    Rectangle2D bounds = canvas.noteShape(notes.get(0)).getBounds2D();
    Point2D tail = canvas.tailPoint(notes.get(0));
    BufferedImage guitar = component(canvas);
    program.set(Model.DRUMS);
    check(differentPixels(guitar, component(canvas), canvas.noteShape(notes.get(0))) > 100,
        "existing canvas reads its instrument supplier again when repainting");
    check(bounds.equals(canvas.noteShape(notes.get(0)).getBounds2D()) && tail.equals(canvas.tailPoint(notes.get(0))),
        "instrument change preserves note geometry and resize location");

    List<SoundShape.LiveNote> pending = List.of(new SoundShape.LiveNote(480, 600, 64, 90));
    NoteCanvas liveCanvas = new NoteCanvas(List::of, false, null, null);
    liveCanvas.setSize(640, 260);
    liveCanvas.liveSource = () -> pending;
    liveCanvas.programSource = program::get;
    BufferedImage liveDrums = component(liveCanvas);
    program.set(24);
    check(differentPixels(liveDrums, component(liveCanvas), liveCanvas.liveShape(pending.get(0))) > 100,
        "canvas pending notes receive dynamic instrument identity");

    LiveSoundView finishedView = new LiveSoundView(() -> notes, List::of);
    finishedView.setSize(340, 260);
    check(finishedView.programSource.getAsInt() == 0, "standalone live view defaults to piano");
    finishedView.programSource = program::get;
    BufferedImage finishedGuitar = component(finishedView);
    program.set(Model.DRUMS);
    check(differentPixels(finishedGuitar, component(finishedView), null) > 100,
        "performance view forwards instrument identity for finished notes");

    LiveSoundView pendingView = new LiveSoundView(List::of, () -> pending);
    pendingView.setSize(340, 260);
    pendingView.programSource = program::get;
    BufferedImage pendingDrums = component(pendingView);
    program.set(24);
    check(differentPixels(pendingDrums, component(pendingView), null) > 100,
        "performance view forwards instrument identity for held notes");
  }

  public static void main(String[] args) throws Exception {
    checks = 0;
    List<NoteEvent> notes = new ArrayList<>(List.of(
        new NoteEvent(0, 720, 60, 84, Articulation.STACCATO), new NoteEvent(960, 480, 67, 100)));
    List<NoteEvent> original = List.copyOf(notes);
    Phrase phrase = new Phrase("render-only", "tester", LocalDate.of(2026, 11, 1), 3, 90, 24,
        "render check", notes, List.of(new RestEvent(720, 240)),
        List.of(new ExpressionRange(0, 1440, ExpressionKind.CRESCENDO, 40, 110)));
    Phrase before = phrase.versioned(phrase.version());
    SwingUtilities.invokeAndWait(() -> {
      profilesAndCompatibility(notes);
      selectionDuringPlayback();
      overlappingChordBoundaries();
      dynamicViews(notes);
      for (int program : new int[]{0, 10, 12, 24, 33, 127, Model.DRUMS})
        draw(320, 160, g -> SoundShape.miniature(g, phrase.visualNotes(), 20, 20, 280, 110, program));
    });
    check(notes.equals(original) && phrase.equals(before),
        "all render paths preserve notes, rests, expression, memo, instrument and record metadata");
    System.out.println("PASS: " + checks + " instrument material, selection and dynamic rendering checks");
  }
}
