package mmm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.*;
import java.util.function.Consumer;
import javax.swing.*;

/**
 * Kkwaenggwari, the small brass gong that leads pungmul and samul nori. A player holds it by a red
 * cord, strikes it with a wooden stick and changes the sound by pressing fingers on the back: open
 * strokes ring ("갱"), damped strokes are short ("지", or an accented "깻"). General MIDI has no
 * kkwaenggwari, so the sound uses the closest struck-metal voice (Agogo) at three fixed pitches.
 */
public final class Kkwaenggwari extends PlayableSurface {
  public static final int PROGRAM = 113;
  public static final int OPEN = 84, DAMPED = 82, DAMPED_ACCENT = 83;

  public static String strokeName(int pitch) {
    return switch (pitch) {
      case OPEN -> "갱";
      case DAMPED -> "지";
      case DAMPED_ACCENT -> "깻";
      default -> "쇠";
    };
  }

  public Kkwaenggwari(Consumer<int[]> press, Consumer<int[]> release) {
    super(press, release);
    setLayout(new BorderLayout());
    JPanel bar = new JPanel(new BorderLayout());
    bar.setOpaque(false);
    bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 6, 16));
    JLabel title = Theme.label("KKWAENGGWARI  ·  꽹과리", 15);
    bar.add(title, BorderLayout.WEST);
    bar.add(Theme.muted("A = 갱 (열고 치기) · S = 지 (막고 치기) · D = 깻 (막고 세게)"), BorderLayout.EAST);
    add(bar, BorderLayout.NORTH);
    getAccessibleContext().setAccessibleName("꽹과리 연주");
  }

  @Override protected int[] notesForKey(int code) {
    return switch (code) {
      case KeyEvent.VK_A -> new int[] {OPEN};
      case KeyEvent.VK_S -> new int[] {DAMPED};
      case KeyEvent.VK_D -> new int[] {DAMPED_ACCENT};
      default -> new int[0];
    };
  }

  private Point2D center() { return new Point2D.Double(getWidth() * 0.40, getHeight() * 0.56); }
  private double radius() { return Math.min(getWidth() * 0.22, getHeight() * 0.36); }
  private Rectangle pad(int i) {
    int x = (int) (getWidth() * 0.70), y = (int) (getHeight() * 0.30) + i * 70;
    return new Rectangle(x, y, (int) (getWidth() * 0.24), 56);
  }

  @Override protected int[] notesAt(Point point) {
    Point2D c = center();
    double d = c.distance(point), r = radius();
    if (d <= r * 0.62) return new int[] {OPEN};
    if (d <= r) return new int[] {DAMPED_ACCENT};
    if (pad(0).contains(point)) return new int[] {DAMPED};
    if (pad(1).contains(point)) return new int[] {DAMPED_ACCENT};
    return new int[0];
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    Point2D c = center();
    double r = radius(), cx = c.getX(), cy = c.getY();
    boolean open = sounding(OPEN), damped = sounding(DAMPED) || sounding(DAMPED_ACCENT);
    // red cord hanging from above
    g.setColor(new Color(176, 40, 36));
    g.setStroke(new BasicStroke(4f));
    g.draw(new QuadCurve2D.Double(cx - r * 0.5, cy - r * 0.86, cx, cy - r * 1.5, cx + r * 0.5, cy - r * 0.86));
    // ring of vibration when struck open
    if (open) {
      for (int i = 1; i <= 3; i++) {
        g.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), 120 - i * 30));
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(cx - r - i * 10, cy - r - i * 10, 2 * (r + i * 10), 2 * (r + i * 10)));
      }
    }
    // hammered brass disc with a raised rim
    g.setColor(new Color(0, 0, 0, 60));
    g.fill(new Ellipse2D.Double(cx - r + 4, cy - r + 7, 2 * r, 2 * r));
    g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.3, cy - r * 0.35), (float) (r * 1.3),
        new float[] {0f, 0.55f, 1f}, new Color[] {new Color(244, 206, 146), new Color(198, 136, 70), new Color(122, 74, 34)}));
    g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    g.setColor(new Color(255, 232, 190, 46));
    java.util.Random hammer = new java.util.Random(7);
    for (int i = 0; i < 70; i++) {
      double a = hammer.nextDouble() * Math.PI * 2, d = Math.sqrt(hammer.nextDouble()) * r * 0.9, s = 6 + hammer.nextDouble() * 10;
      g.fill(new Ellipse2D.Double(cx + Math.cos(a) * d - s / 2, cy + Math.sin(a) * d - s / 2, s, s * 0.7));
    }
    g.setColor(new Color(96, 56, 24));
    g.setStroke(new BasicStroke(5f));
    g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    g.setColor(new Color(255, 236, 200, 90));
    g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {6, 6}, 0));
    g.draw(new Ellipse2D.Double(cx - r * 0.62, cy - r * 0.62, r * 1.24, r * 1.24));
    g.setStroke(new BasicStroke(1f));
    g.setFont(Theme.font(15, true));
    g.setColor(new Color(70, 40, 16));
    centered(g, "갱", (int) cx, (int) (cy + 6));
    g.setFont(Theme.font(11, true));
    centered(g, "깻 (가장자리)", (int) cx, (int) (cy + r * 0.84));
    // fingers pressing the back when damped
    if (damped) {
      g.setColor(new Color(236, 200, 170, 230));
      for (int i = 0; i < 3; i++) g.fill(new RoundRectangle2D.Double(cx - r * 1.08, cy - 30 + i * 22, 34, 18, 16, 16));
    }
    // the wooden stick (채)
    double sx = cx + r * (open || damped ? 0.15 : 0.95), sy = cy + r * (open || damped ? 0.1 : 0.55);
    g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(new Color(30, 26, 24));
    g.draw(new Line2D.Double(sx + 40, sy + 60, sx + 120, sy + 150));
    g.setColor(new Color(214, 166, 92));
    g.draw(new Line2D.Double(sx, sy, sx + 40, sy + 60));
    g.setColor(new Color(176, 120, 52));
    g.fill(new Ellipse2D.Double(sx - 12, sy - 9, 24, 18));
    // stroke pads for the damped strokes
    String[][] pads = {{"지", "손가락으로 막고 치기 · S"}, {"깻", "막고 세게 치기 · D"}};
    for (int i = 0; i < 2; i++) {
      Rectangle p = pad(i);
      boolean on = sounding(i == 0 ? DAMPED : DAMPED_ACCENT);
      if (on) Theme.accentSurface(g, p.x, p.y, p.width, p.height, 14, true);
      else Theme.surface(g, p.x, p.y, p.width, p.height, 14, false, false);
      g.setColor(on ? Theme.ACCENT_INK : Theme.INK);
      g.setFont(Theme.font(18, true));
      g.drawString(pads[i][0], p.x + 16, p.y + 34);
      g.setFont(Theme.font(12, false));
      g.drawString(pads[i][1], p.x + 50, p.y + 33);
    }
    g.dispose();
  }
}
