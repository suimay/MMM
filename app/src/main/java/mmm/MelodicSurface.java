package mmm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import javax.swing.*;

/**
 * A melodic instrument played on its own picture instead of piano keys. The computer keyboard works
 * like the piano (A–K naturals, W E T Y U sharps, ← → octave); the mouse plays the instrument where
 * it makes sense (strings, or the note rail under a wind instrument).
 */
public abstract class MelodicSurface extends PlayableSurface {
  static final String WHITE = "ASDFGHJK", BLACK = "WETYU";
  static final int[] WHITE_STEPS = {0, 2, 4, 5, 7, 9, 11, 12}, BLACK_STEPS = {1, 3, 6, 8, 10};
  static final String[] SOLFEGE = {"도", "도#", "레", "레#", "미", "파", "파#", "솔", "솔#", "라", "라#", "시"};

  protected final int low, high, home;
  protected int base;
  protected int shown = -1;
  private final JLabel range = Theme.muted("");
  private final JButton lower, higher;
  protected final JLabel titleLabel, hintLabel;

  protected MelodicSurface(String title, int home, int low, int high, Consumer<int[]> press, Consumer<int[]> release) {
    super(press, release);
    this.home = home;
    this.base = home;
    this.low = low;
    this.high = high;
    setLayout(new BorderLayout());
    JPanel bar = new JPanel(new BorderLayout());
    bar.setOpaque(false);
    bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 6, 16));
    titleLabel = Theme.label(title, 15);
    bar.add(titleLabel, BorderLayout.WEST);
    lower = Theme.secondary("‹", () -> shift(-1));
    higher = Theme.secondary("›", () -> shift(1));
    lower.setFocusable(false);
    higher.setFocusable(false);
    lower.setToolTipText("한 옥타브 낮게 · ←");
    higher.setToolTipText("한 옥타브 높게 · →");
    hintLabel = Theme.muted("A–K = 도레미파솔라시도 · W E T Y U = 반음");
    JPanel controls = Theme.row(hintLabel, lower, range, higher);
    controls.setOpaque(false);
    bar.add(controls, BorderLayout.EAST);
    add(bar, BorderLayout.NORTH);
    getInputMap().put(KeyStroke.getKeyStroke("LEFT"), "lower");
    getActionMap().put("lower", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { shift(-1); } });
    getInputMap().put(KeyStroke.getKeyStroke("RIGHT"), "higher");
    getActionMap().put("higher", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { shift(1); } });
    updateRange();
  }

  public void shift(int direction) {
    int next = base + 12 * Integer.signum(direction);
    if (next + 12 < low || next > high) return;
    releaseAll();
    base = next;
    updateRange();
    repaint();
  }

  public void resetOctave() { base = home; updateRange(); repaint(); }

  private void updateRange() {
    range.setText(NoteCanvas.noteName(base) + " 부터");
    lower.setEnabled(base - 12 + 12 >= low);
    higher.setEnabled(base + 12 <= high);
  }

  /** Pitch for a computer key, or -1. */
  public int pitchForKey(int code) {
    int i = WHITE.indexOf((char) code);
    if (i >= 0) return base + WHITE_STEPS[i];
    int j = BLACK.indexOf((char) code);
    return j >= 0 ? base + BLACK_STEPS[j] : -1;
  }

  @Override protected int[] notesForKey(int code) {
    if (code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT) return new int[0];
    int p = pitchForKey(code);
    return p < low || p > high ? new int[0] : new int[] {p};
  }

  @Override public boolean keyDown(int code) {
    boolean played = super.keyDown(code);
    if (played) { shown = pitchForKey(code); repaint(); }
    return played;
  }

  /** Mouse: the instrument picture decides which pitch a point plays. */
  protected abstract int pitchAt(Point point);

  @Override protected int[] notesAt(Point point) {
    int p = pitchAt(point);
    if (p < low || p > high) return new int[0];
    shown = p;
    return new int[] {p};
  }

  /** The note currently or last played, shown on the instrument. */
  public int shownPitch() { return shown; }

  protected boolean playing() { return shown >= 0 && sounding(shown); }

  protected String shortcut(int pitch) {
    for (int i = 0; i < WHITE_STEPS.length; i++) if (base + WHITE_STEPS[i] == pitch) return String.valueOf(WHITE.charAt(i));
    for (int i = 0; i < BLACK_STEPS.length; i++) if (base + BLACK_STEPS[i] == pitch) return String.valueOf(BLACK.charAt(i));
    return "";
  }

  /** Note rail for wind instruments: one octave of pads from {@code base} with solfege and key letter. */
  protected Rectangle railPad(int i, Rectangle rail) {
    double w = rail.width / 13.0;
    return new Rectangle((int) (rail.x + i * w) + 2, rail.y, (int) w - 4, rail.height);
  }

  protected int railPitch(Point point, Rectangle rail) {
    if (!rail.contains(point)) return -1;
    for (int i = 0; i < 13; i++) if (railPad(i, rail).contains(point)) return base + i;
    return -1;
  }

  protected void paintRail(Graphics2D g, Rectangle rail) {
    g.setColor(new Color(36, 34, 32));
    g.fillRoundRect(rail.x - 6, rail.y - 6, rail.width + 12, rail.height + 12, 16, 16);
    for (int i = 0; i < 13; i++) {
      int p = base + i;
      Rectangle r = railPad(i, rail);
      boolean sharp = SOLFEGE[Math.floorMod(p, 12)].endsWith("#"), on = sounding(p), out = p < low || p > high;
      g.setPaint(new GradientPaint(0, r.y, on ? Theme.ACCENT_LIGHT : sharp ? new Color(70, 68, 66) : new Color(96, 92, 88),
          0, r.y + r.height, on ? Theme.ACCENT : sharp ? new Color(44, 42, 40) : new Color(62, 58, 54)));
      g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
      g.setColor(out ? new Color(140, 136, 130) : on ? Theme.ACCENT_INK : new Color(238, 232, 222));
      g.setFont(Theme.font(12, true));
      centered(g, SOLFEGE[Math.floorMod(p, 12)], r.x + r.width / 2, r.y + r.height / 2);
      g.setFont(Theme.font(10, false));
      String key = shortcut(p);
      centered(g, key.isEmpty() ? NoteCanvas.noteName(p) : key + " · " + NoteCanvas.noteName(p), r.x + r.width / 2, r.y + r.height - 8);
    }
  }

  protected static void antialias(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
  }

  protected void caption(Graphics2D g, String text) {
    g.setColor(Theme.INK);
    g.setFont(Theme.font(14, true));
    g.drawString(text, 20, getHeight() - 16);
  }
}
