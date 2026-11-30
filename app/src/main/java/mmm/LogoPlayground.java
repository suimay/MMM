package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.font.GlyphVector;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.swing.*;

/** The wordmark is both a quiet entrance and a bounded, unsaved sound experiment. */
public final class LogoPlayground extends JPanel {
  public interface SoundPreview {
    void play(int pitch, int durationTicks);
    void stop();
  }

  private static final int[] INITIAL_PITCHES = {60, 64, 67};
  private static final String[] DESTINATIONS = {"연주하기", "곡 보관함", "도움말"};
  private static final long PARTICLE_LIFE = 2_800_000_000L;
  private static final int MAX_PARTICLES = 18;
  private final SoundPreview sound;
  private final Runnable[] destinations;
  private final LongSupplier nanoClock;
  private final int[] pitches = INITIAL_PITCHES.clone();
  private final int[] lengths = {480, 480, 480};
  private final List<Particle> particles = new ArrayList<>();
  private final javax.swing.Timer frames;
  private int selected, hover = -1, pressed = -1, pressedPitch, pressedLength;
  private Point press;
  private boolean dragged, mutePressed, muted, auditioned, keyboardFocus;
  private int lastPreviewPitch = -1, lastPreviewLength = -1;
  private long lastPreviewAt;

  private record Particle(double x, double y, double size, long born) {}
  private record Letter(Shape shape, Rectangle2D bounds, Rectangle2D hit, double labelY) {}

  public LogoPlayground(SoundPreview sound, Runnable begin, Runnable library, Runnable help) {
    this(sound, begin, library, help, System::nanoTime);
  }

  LogoPlayground(SoundPreview sound, Runnable begin, Runnable library, Runnable help,
                 LongSupplier nanoClock) {
    this.sound = Objects.requireNonNull(sound);
    this.destinations = new Runnable[] {Objects.requireNonNull(begin),
        Objects.requireNonNull(library), Objects.requireNonNull(help)};
    this.nanoClock = Objects.requireNonNull(nanoClock);
    setOpaque(true);
    setBackground(Theme.PAPER);
    setPreferredSize(new Dimension(1180, 760));
    setMinimumSize(new Dimension(480, 360));
    setFocusable(true);
    setFocusTraversalKeysEnabled(true);
    getAccessibleContext().setAccessibleName("mmm · 연주하기, 곡 보관함, 도움말");
    describeSelection();
    frames = new javax.swing.Timer(25, e -> pulse());
    frames.setCoalesce(true);

    addMouseListener(new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        requestFocusInWindow();
        keyboardFocus = false;
        press = e.getPoint();
        dragged = false;
        pressed = letterAt(press);
        mutePressed = muteBounds().contains(press);
        if (pressed >= 0) {
          selected = pressed;
          pressedPitch = pitches[pressed];
          pressedLength = lengths[pressed];
          lastPreviewPitch = lastPreviewLength = -1;
          describeSelection();
        }
        repaint();
      }

      @Override public void mouseReleased(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e) || press == null) return;
        int target = pressed;
        boolean wasDrag = dragged || press.distance(e.getPoint()) > 6;
        boolean wasMute = mutePressed;
        press = null;
        pressed = -1;
        dragged = false;
        mutePressed = false;
        if (wasDrag) {
          if (target >= 0) audition(pitches[target], lengths[target]);
        } else if (wasMute && muteBounds().contains(e.getPoint())) {
          muted = !muted;
          if (muted) stopAudio();
          describeSelection();
        } else if (target >= 0 && letterAt(e.getPoint()) == target) {
          navigate(target);
          return;
        } else if (target < 0 && !wasMute && letterAt(e.getPoint()) < 0) {
          int pitch = clamp(48 + (int) Math.round(36 *
              (1 - e.getY() / (double) Math.max(1, getHeight()))), 48, 84);
          audition(pitch, lengths[selected]);
          spawn(e.getX(), e.getY(), lengths[selected]);
        }
        updateCursor(e.getPoint());
        repaint();
      }

      @Override public void mouseExited(MouseEvent e) {
        hover = -1;
        if (press == null) setCursor(Cursor.getDefaultCursor());
        repaint();
      }
    });
    addMouseMotionListener(new MouseMotionAdapter() {
      @Override public void mouseMoved(MouseEvent e) {
        hover = letterAt(e.getPoint());
        updateCursor(e.getPoint());
        repaint();
      }

      @Override public void mouseDragged(MouseEvent e) {
        if (press == null) return;
        if (press.distance(e.getPoint()) > 6) dragged = true;
        if (!dragged || pressed < 0) return;
        int dx = e.getX() - press.x, dy = e.getY() - press.y;
        pitches[pressed] = clamp(pressedPitch - (int) Math.round(dy / 7.0), 48, 84);
        lengths[pressed] = clamp(pressedLength + (int) Math.round(dx / 24.0) * 120, 120, 960);
        selected = pressed;
        describeSelection();
        long now = nanoClock.getAsLong();
        if ((lastPreviewPitch != pitches[pressed] || lastPreviewLength != lengths[pressed])
            && (lastPreviewPitch < 0 || now - lastPreviewAt >= 90_000_000L)) {
          audition(pitches[pressed], lengths[pressed]);
          lastPreviewPitch = pitches[pressed];
          lastPreviewLength = lengths[pressed];
          lastPreviewAt = now;
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        repaint();
      }
    });
    addFocusListener(new FocusAdapter() {
      @Override public void focusGained(FocusEvent e) {
        keyboardFocus = true;
        repaint();
      }
      @Override public void focusLost(FocusEvent e) { stopPreview(); }
    });
    bind("LEFT", "select-left", () -> select(selected - 1));
    bind("RIGHT", "select-right", () -> select(selected + 1));
    bind("UP", "pitch-up", () -> tune(1, 0));
    bind("DOWN", "pitch-down", () -> tune(-1, 0));
    bind("shift LEFT", "duration-shorter", () -> tune(0, -120));
    bind("shift RIGHT", "duration-longer", () -> tune(0, 120));
    bind("SPACE", "audition", () -> {
      keyboardFocus = true;
      audition(pitches[selected], lengths[selected]);
      Rectangle2D b = letterBounds(selected);
      spawn(b.getCenterX(), b.getY() - 48, lengths[selected]);
    });
    bind("ENTER", "navigate", () -> navigate(selected));
    bind("ESCAPE", "stop", this::stopPreview);
    bind("M", "mute", () -> {
      muted = !muted;
      if (muted) stopAudio();
      describeSelection();
      repaint();
    });
  }

  private void bind(String stroke, String name, Runnable action) {
    getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(stroke), name);
    getActionMap().put(name, new AbstractAction() {
      @Override public void actionPerformed(ActionEvent e) { action.run(); }
    });
  }

  private void select(int index) {
    selected = Math.floorMod(index, 3);
    keyboardFocus = true;
    describeSelection();
    repaint();
  }

  private void tune(int pitchDelta, int lengthDelta) {
    keyboardFocus = true;
    pitches[selected] = clamp(pitches[selected] + pitchDelta, 48, 84);
    lengths[selected] = clamp(lengths[selected] + lengthDelta, 120, 960);
    audition(pitches[selected], lengths[selected]);
    describeSelection();
    repaint();
  }

  private void describeSelection() {
    getAccessibleContext().setAccessibleDescription(DESTINATIONS[selected] + " 선택. "
        + "좌우 방향키로 탐색, Enter로 이동, 위아래로 음높이, Shift와 좌우로 길이, "
        + "Space로 듣기, M으로 음소거, Escape로 멈춤. "
        + NoteCanvas.noteName(pitches[selected]) + ", " + lengths[selected] / 480.0 + "박. "
        + (muted ? "소리 꺼짐" : "소리 켜짐"));
  }

  private void navigate(int index) {
    stopPreview();
    destinations[index].run();
  }

  private void audition(int pitch, int durationTicks) {
    if (muted) return;
    auditioned = true;
    sound.play(pitch, durationTicks);
  }

  private void stopAudio() {
    if (auditioned) sound.stop();
    auditioned = false;
  }

  /** Cancels a gesture too: a later mouse release cannot accidentally navigate. */
  public void stopPreview() {
    press = null;
    pressed = -1;
    dragged = mutePressed = false;
    hover = -1;
    particles.clear();
    frames.stop();
    stopAudio();
    setCursor(Cursor.getDefaultCursor());
    repaint();
  }

  @Override public void removeNotify() {
    stopPreview();
    super.removeNotify();
  }

  private void spawn(double x, double y, int durationTicks) {
    pruneParticles();
    if (particles.size() == MAX_PARTICLES) particles.remove(0);
    particles.add(new Particle(x, y, 49 + durationTicks / 960.0 * 23, nanoClock.getAsLong()));
    if (isShowing()) frames.start();
    repaint();
  }

  private void pruneParticles() {
    long now = nanoClock.getAsLong();
    particles.removeIf(p -> now - p.born >= PARTICLE_LIFE);
    if (particles.isEmpty()) frames.stop();
  }

  void pulse() {
    pruneParticles();
    repaint();
  }

  public int pitch(int index) { return pitches[index]; }
  public int durationTicks(int index) { return lengths[index]; }
  public int selectedIndex() { return selected; }
  public int particleCount() { pruneParticles(); return particles.size(); }
  public Rectangle2D letterBounds(int index) { return letters()[index].bounds; }

  private int letterAt(Point p) {
    Letter[] letters = letters();
    for (int i = 0; i < letters.length; i++) if (letters[i].hit.contains(p)) return i;
    return -1;
  }

  private void updateCursor(Point p) {
    setCursor(Cursor.getPredefinedCursor(letterAt(p) >= 0 || muteBounds().contains(p)
        ? Cursor.HAND_CURSOR : Cursor.CROSSHAIR_CURSOR));
  }

  private Rectangle2D muteBounds() {
    return new Rectangle2D.Double(Math.max(0, getWidth() - 125), Math.max(0, getHeight() - 48), 105, 32);
  }

  private Letter[] letters() {
    double fontSize = Math.min(232, Math.max(72, getWidth() * .195));
    Font font = Theme.font((int) fontSize, true);
    GlyphVector glyph = font.createGlyphVector(getFontMetrics(font).getFontRenderContext(), "m");
    Shape original = glyph.getGlyphOutline(0);
    Rectangle2D source = original.getBounds2D();
    double naturalWidth = source.getWidth(), naturalHeight = source.getHeight();
    double gap = fontSize * .075, total = gap * 2;
    double[] widths = new double[3], heights = new double[3];
    for (int i = 0; i < 3; i++) {
      widths[i] = naturalWidth * (.78 + lengths[i] / 480.0 * .22);
      heights[i] = naturalHeight * (1 + (pitches[i] - INITIAL_PITCHES[i]) * .012);
      total += widths[i];
    }
    double x = (getWidth() - total) / 2;
    double baseline = getHeight() * .48 + naturalHeight * .43;
    double labelY = baseline + Math.max(25, fontSize * .15);
    Letter[] out = new Letter[3];
    for (int i = 0; i < 3; i++) {
      AffineTransform transform = new AffineTransform();
      transform.translate(x, baseline - heights[i]);
      transform.scale(widths[i] / naturalWidth, heights[i] / naturalHeight);
      transform.translate(-source.getX(), -source.getY());
      Shape shape = transform.createTransformedShape(original);
      Rectangle2D b = shape.getBounds2D();
      Rectangle2D hit = new Rectangle2D.Double(x - gap * .35, b.getY() - 8,
          widths[i] + gap * .7, labelY - b.getY() + 17);
      out[i] = new Letter(shape, b, hit, labelY);
      x += widths[i] + gap;
    }
    return out;
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = Theme.graphics(raw);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    long now = nanoClock.getAsLong();
    for (Particle particle : particles) drawParticle(g, particle, now);
    Letter[] letters = letters();
    for (int i = 0; i < letters.length; i++) {
      Letter letter = letters[i];
      boolean focused = keyboardFocus && hasFocus() && selected == i;
      g.setColor(i == pressed && dragged ? Theme.ACCENT_INK : Theme.INK);
      g.fill(letter.shape);
      g.setFont(Theme.font(14, false));
      g.setColor(hover == i || focused ? Theme.INK : Theme.MUTED);
      centered(g, DESTINATIONS[i], letter.bounds.getCenterX(), letter.labelY);
      if (focused || hover == i || pressed == i) {
        g.setColor(Theme.ACCENT_DEEP);
        g.fill(new RoundRectangle2D.Double(letter.bounds.getCenterX() - 11,
            letter.labelY + 11, 22, 2, 2, 2));
      }
    }
    if (hover >= 0 || keyboardFocus && hasFocus() || dragged) {
      int index = pressed >= 0 ? pressed : hover >= 0 ? hover : selected;
      g.setFont(Theme.font(11, false));
      g.setColor(Theme.MUTED);
      String hint = dragged ? NoteCanvas.noteName(pitches[index]) + "  ·  "
          + lengths[index] / 480.0 + "박" : "클릭하여 이동  ·  위아래로 높낮이, 좌우로 길이";
      centered(g, hint, getWidth() / 2.0, letters[0].labelY + 48);
    }
    g.setFont(Theme.font(13, false));
    g.setColor(Theme.MUTED);
    centered(g, "빈 곳을 누르면 소리가 피어나요", getWidth() / 2.0, getHeight() - 74);
    g.setFont(Theme.font(11, false));
    Rectangle2D mute = muteBounds();
    centered(g, muted ? "소리 꺼짐" : "소리 켜짐", mute.getCenterX(), mute.getCenterY() + 4);
    g.dispose();
  }

  private void drawParticle(Graphics2D raw, Particle p, long now) {
    double t = Math.max(0, (now - p.born) / (double) PARTICLE_LIFE);
    if (t >= 1) return;
    double appear = Math.min(1, .35 + t / .055);
    float alpha = (float) (appear * Math.pow(1 - t, .82));
    double size = p.size * (.90 + .10 * Math.min(1, t / .06));
    double x = p.x - size / 2, y = p.y - size / 2 + 102 * t * t;
    // A softly irregular closed oval, never a note tail or a travelling streak.
    Path2D shape = new Path2D.Double();
    shape.moveTo(x + size * .49, y);
    shape.curveTo(x + size * .78, y - size * .01, x + size, y + size * .20, x + size, y + size * .49);
    shape.curveTo(x + size * 1.01, y + size * .79, x + size * .76, y + size, x + size * .48, y + size);
    shape.curveTo(x + size * .20, y + size, x - size * .01, y + size * .76, x, y + size * .48);
    shape.curveTo(x, y + size * .20, x + size * .20, y, x + size * .49, y);
    shape.closePath();
    Graphics2D g = (Graphics2D) raw.create();
    g.setComposite(AlphaComposite.SrcOver.derive(alpha));
    // The entrance auditions piano, so its particles retain the piano's silver-blue family.
    SoundShape.paint(g, shape, false, false, false, 0);
    g.dispose();
  }

  private static void centered(Graphics2D g, String text, double x, double baseline) {
    g.drawString(text, (float) (x - g.getFontMetrics().stringWidth(text) / 2.0), (float) baseline);
  }

  private static int clamp(int value, int low, int high) {
    return Math.max(low, Math.min(high, value));
  }
}
