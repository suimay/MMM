package mmm;

import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Actual entrance-component renders with reproducible input and time; no MIDI or repository. */
public final class MMMLogoPreview {
  private static void mouse(LogoPlayground view, int id, int x, int y) {
    view.dispatchEvent(new MouseEvent(view, id, System.currentTimeMillis(),
        id == MouseEvent.MOUSE_RELEASED ? 0 : InputEvent.BUTTON1_DOWN_MASK,
        x, y, 1, false,
        id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1));
  }

  private static void click(LogoPlayground view, int x, int y) {
    mouse(view, MouseEvent.MOUSE_PRESSED, x, y);
    mouse(view, MouseEvent.MOUSE_RELEASED, x, y);
  }

  private static void render(LogoPlayground view, Path file) throws Exception {
    BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics = image.createGraphics();
    view.printAll(graphics);
    graphics.dispose();
    ImageIO.write(image, "png", file.toFile());
  }

  public static void main(String[] args) throws Exception {
    Path output = Path.of(args[0]);
    Files.createDirectories(output);
    SwingUtilities.invokeAndWait(() -> {
      AtomicLong now = new AtomicLong(1_000_000_000L);
      LogoPlayground view = new LogoPlayground(new LogoPlayground.SoundPreview() {
        public void play(int pitch, int ticks) { }
        public void stop() { }
      }, () -> { }, () -> { }, () -> { }, now::get);
      try {
        Theme.install();
        view.setSize(1280, 800);
        render(view, output.resolve("logo-idle.png"));
        click(view, 235, 165);
        now.addAndGet(650_000_000L);
        view.pulse();
        click(view, 1070, 570);
        now.addAndGet(120_000_000L);
        view.pulse();
        render(view, output.resolve("logo-sounds.png"));
        Rectangle2D letter = view.letterBounds(0);
        int x = (int) letter.getCenterX(), y = (int) letter.getCenterY();
        mouse(view, MouseEvent.MOUSE_PRESSED, x, y);
        now.addAndGet(120_000_000L);
        mouse(view, MouseEvent.MOUSE_DRAGGED, x + 70, y - 60);
        render(view, output.resolve("logo-drag.png"));
        mouse(view, MouseEvent.MOUSE_RELEASED, x + 70, y - 60);
      } catch (Exception failure) {
        throw new RuntimeException(failure);
      } finally {
        view.stopPreview();
      }
    });
  }
}
