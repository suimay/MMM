package mmm;

import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** Exercise the entrance's actual mouse/key handlers without MIDI hardware or a repository. */
public final class LogoPlaygroundTest {
  private static int checks;

  private static void check(boolean condition, String description) {
    if (!condition) throw new AssertionError(description);
    checks++;
  }

  private record Tone(int pitch, int ticks) {}

  private static final class Fixture {
    final AtomicLong now = new AtomicLong(1_000_000_000L);
    final List<Tone> tones = new ArrayList<>();
    final int[] routes = new int[3];
    int stops;
    final LogoPlayground view = new LogoPlayground(
        new LogoPlayground.SoundPreview() {
          public void play(int pitch, int ticks) { tones.add(new Tone(pitch, ticks)); }
          public void stop() { stops++; }
        }, () -> routes[0]++, () -> routes[1]++, () -> routes[2]++, now::get);

    Fixture() { view.setSize(1180, 750); }
    int navigations() { return routes[0] + routes[1] + routes[2]; }
    void advance(long millis) { now.addAndGet(millis * 1_000_000L); view.pulse(); }
    Tone latest() { return tones.get(tones.size() - 1); }
  }

  private static Point centre(LogoPlayground view, int index) {
    Rectangle2D bounds = view.letterBounds(index);
    return new Point((int) bounds.getCenterX(), (int) bounds.getCenterY());
  }

  private static void mouse(LogoPlayground view, int id, Point point, int button) {
    int modifiers = id == MouseEvent.MOUSE_DRAGGED ? InputEvent.BUTTON1_DOWN_MASK : 0;
    view.dispatchEvent(new MouseEvent(view, id, System.currentTimeMillis(), modifiers,
        point.x, point.y, 1, false,
        id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : button));
  }

  private static void mouse(LogoPlayground view, int id, Point point) {
    mouse(view, id, point, MouseEvent.BUTTON1);
  }

  private static void click(LogoPlayground view, Point point) {
    mouse(view, MouseEvent.MOUSE_PRESSED, point);
    mouse(view, MouseEvent.MOUSE_RELEASED, point);
  }

  private static void drag(Fixture f, int letter, int dx, int dy) {
    Point start = centre(f.view, letter);
    Point end = new Point(start.x + dx, start.y + dy);
    mouse(f.view, MouseEvent.MOUSE_PRESSED, start);
    f.now.addAndGet(100_000_000L);
    mouse(f.view, MouseEvent.MOUSE_DRAGGED, end);
    mouse(f.view, MouseEvent.MOUSE_RELEASED, end);
  }

  private static void key(LogoPlayground view, String stroke) {
    KeyStroke key = KeyStroke.getKeyStroke(stroke);
    Object name = view.getInputMap(JComponent.WHEN_FOCUSED).get(key);
    Action action = name == null ? null : view.getActionMap().get(name);
    if (action == null) throw new AssertionError("Missing keyboard action: " + stroke);
    action.actionPerformed(new ActionEvent(view, ActionEvent.ACTION_PERFORMED, stroke));
  }

  private static void clickAndDrag() {
    for (int[] size : new int[][] {{1000, 620}, {1180, 750}, {1600, 900}}) {
      Fixture f = new Fixture();
      f.view.setSize(size[0], size[1]);
      for (int i = 0; i < 3; i++) {
        Rectangle2D bounds = f.view.letterBounds(i);
        check(bounds.getMinX() >= 0 && bounds.getMaxX() <= size[0]
                && bounds.getMinY() >= 0 && bounds.getMaxY() <= size[1],
            "Logo letters fit the available entrance at width " + size[0]);
        int before = f.navigations();
        click(f.view, centre(f.view, i));
        check(f.routes[i] == 1 && f.navigations() == before + 1,
            "Each visible letter opens exactly its destination at width " + size[0]);
      }
      f.view.stopPreview();
    }

    Fixture jitter = new Fixture();
    Point start = centre(jitter.view, 1);
    mouse(jitter.view, MouseEvent.MOUSE_PRESSED, start);
    mouse(jitter.view, MouseEvent.MOUSE_DRAGGED, new Point(start.x + 2, start.y + 1));
    mouse(jitter.view, MouseEvent.MOUSE_RELEASED, new Point(start.x + 2, start.y + 1));
    check(jitter.routes[1] == 1, "Small hand movement still acts as a normal navigation click");

    Fixture stretch = new Fixture();
    int initialPitch = stretch.view.pitch(0), initialTicks = stretch.view.durationTicks(0);
    Rectangle2D original = stretch.view.letterBounds(0);
    drag(stretch, 0, 70, -50);
    check(stretch.view.pitch(0) > initialPitch && stretch.view.durationTicks(0) > initialTicks,
        "Dragging up and right raises pitch and lengthens the sound");
    check(stretch.navigations() == 0 && !stretch.tones.isEmpty(),
        "Stretching auditions sound without triggering navigation");
    Rectangle2D changed = stretch.view.letterBounds(0);
    check(changed.getWidth() > original.getWidth() && changed.getHeight() > original.getHeight(),
        "The letter visibly grows in the same dimensions as its sound controls");
    check(stretch.latest().pitch() == stretch.view.pitch(0)
            && stretch.latest().ticks() == stretch.view.durationTicks(0),
        "The audition receives the final displayed pitch and duration");
    stretch.view.stopPreview();

    Fixture returned = new Fixture();
    start = centre(returned.view, 2);
    mouse(returned.view, MouseEvent.MOUSE_PRESSED, start);
    mouse(returned.view, MouseEvent.MOUSE_DRAGGED, new Point(start.x + 50, start.y - 40));
    returned.now.addAndGet(100_000_000L);
    mouse(returned.view, MouseEvent.MOUSE_DRAGGED, start);
    mouse(returned.view, MouseEvent.MOUSE_RELEASED, start);
    check(returned.navigations() == 0, "A drag returning to its origin cannot become a click");
    returned.view.stopPreview();

    Fixture limits = new Fixture();
    drag(limits, 0, 10000, -10000);
    check(limits.view.pitch(0) == 84 && limits.view.durationTicks(0) == 960,
        "Large outward drags stay within the playable pitch and duration ceiling");
    drag(limits, 0, -10000, 10000);
    check(limits.view.pitch(0) == 48 && limits.view.durationTicks(0) == 120,
        "Large inward drags retain a positive duration and safe lower pitch");
    check(limits.navigations() == 0, "Releasing a stretched letter outside the canvas does not navigate");
    limits.view.stopPreview();

    Fixture alternate = new Fixture();
    for (int button : new int[] {MouseEvent.BUTTON2, MouseEvent.BUTTON3}) {
      Point point = centre(alternate.view, 0);
      mouse(alternate.view, MouseEvent.MOUSE_PRESSED, point, button);
      mouse(alternate.view, MouseEvent.MOUSE_RELEASED, point, button);
    }
    check(alternate.navigations() == 0 && alternate.tones.isEmpty(),
        "Secondary and middle clicks do not navigate or audition");
  }

  private static void fieldAndLifecycle() {
    Fixture f = new Fixture();
    click(f.view, new Point(40, 50));
    check(f.tones.size() == 1 && f.view.particleCount() == 1 && f.navigations() == 0,
        "A blank-canvas click creates one audible particle without navigation");
    int high = f.latest().pitch();
    click(f.view, new Point(40, 650));
    check(f.tones.size() == 2 && high > f.latest().pitch(),
        "Higher canvas positions produce higher notes");
    int before = f.tones.size();
    mouse(f.view, MouseEvent.MOUSE_PRESSED, new Point(40, 50));
    mouse(f.view, MouseEvent.MOUSE_DRAGGED, new Point(150, 130));
    mouse(f.view, MouseEvent.MOUSE_RELEASED, new Point(150, 130));
    check(f.tones.size() == before, "Dragging empty space cannot accidentally emit a click note");
    for (int i = 0; i < 200; i++) click(f.view, new Point(40 + i % 10, 70));
    check(f.view.particleCount() > 0 && f.view.particleCount() <= 64,
        "Rapid field clicks keep a bounded number of transient particles");
    before = f.tones.size();
    f.advance(10000);
    check(f.view.particleCount() == 0 && f.tones.size() == before,
        "Particles expire without replaying notes or making idle content");

    click(f.view, new Point(40, 50));
    Point start = centre(f.view, 0);
    mouse(f.view, MouseEvent.MOUSE_PRESSED, start);
    int stops = f.stops;
    f.view.stopPreview();
    mouse(f.view, MouseEvent.MOUSE_RELEASED, start);
    check(f.stops > stops && f.view.particleCount() == 0 && f.navigations() == 0,
        "Stopping clears sound and particles and cancels an unfinished navigation press");
    before = f.tones.size();
    f.advance(10000);
    check(f.tones.size() == before, "A later animation pulse cannot restart stopped audio");

    Fixture focus = new Fixture();
    click(focus.view, new Point(40, 50));
    start = centre(focus.view, 0);
    mouse(focus.view, MouseEvent.MOUSE_PRESSED, start);
    stops = focus.stops;
    for (FocusListener listener : focus.view.getFocusListeners())
      listener.focusLost(new FocusEvent(focus.view, FocusEvent.FOCUS_LOST));
    mouse(focus.view, MouseEvent.MOUSE_RELEASED, start);
    check(focus.stops > stops && focus.view.particleCount() == 0 && focus.navigations() == 0,
        "Focus loss cancels the gesture and releases all intro sound");

    Fixture removed = new Fixture();
    click(removed.view, new Point(40, 50));
    start = centre(removed.view, 2);
    mouse(removed.view, MouseEvent.MOUSE_PRESSED, start);
    stops = removed.stops;
    removed.view.removeNotify();
    mouse(removed.view, MouseEvent.MOUSE_RELEASED, start);
    before = removed.tones.size();
    removed.advance(10000);
    check(removed.stops > stops && removed.view.particleCount() == 0
            && removed.navigations() == 0 && removed.tones.size() == before,
        "Removing the entrance clears particles, audio and pending clicks synchronously");
  }

  private static void keyboard() {
    Fixture f = new Fixture();
    key(f.view, "RIGHT");
    check(f.view.selectedIndex() == 1, "Keyboard can choose the middle navigation letter");
    int pitch = f.view.pitch(1), ticks = f.view.durationTicks(1);
    key(f.view, "UP");
    check(f.view.pitch(1) > pitch && f.navigations() == 0, "Up adjusts pitch without navigation");
    key(f.view, "shift RIGHT");
    check(f.view.durationTicks(1) > ticks && f.view.selectedIndex() == 1,
        "Shift Right lengthens the selected sound instead of selecting another letter");
    key(f.view, "DOWN");
    key(f.view, "shift LEFT");
    check(f.view.pitch(1) == pitch && f.view.durationTicks(1) == ticks,
        "Reverse keys restore the previous pitch and duration");
    int before = f.tones.size();
    key(f.view, "SPACE");
    check(f.tones.size() == before + 1 && f.latest().equals(new Tone(pitch, ticks)),
        "Space auditions the selected logo sound");
    key(f.view, "ENTER");
    check(f.routes[1] == 1 && f.navigations() == 1,
        "Enter activates the selected navigation destination once");
    click(f.view, new Point(40, 50));
    int stops = f.stops;
    key(f.view, "ESCAPE");
    check(f.stops > stops && f.view.particleCount() == 0, "Escape clears the entrance preview");
    key(f.view, "LEFT");
    check(f.view.selectedIndex() == 0, "Left returns selection to the first letter");
    f.view.stopPreview();
  }

  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      Theme.install();
      clickAndDrag();
      fieldAndLifecycle();
      keyboard();
    });
    System.out.println("PASS: " + checks + " logo gesture, navigation and transient sound lifecycle checks");
  }
}
