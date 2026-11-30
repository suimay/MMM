package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.Set;
import java.util.function.Consumer;

/** Concert flute in silver: the keys closed for the note get a fingertip; played from the note rail or keys. */
public final class FluteSurface extends MelodicSurface {
  public FluteSurface(Consumer<int[]> press, Consumer<int[]> release) {
    super("CONCERT FLUTE  ·  플루트", 72, 59, 85, press, release);
    getAccessibleContext().setAccessibleName("플루트 연주");
  }

  private final InstrumentView words = new InstrumentView();

  private Rectangle rail() { return new Rectangle(24, getHeight() - 112, getWidth() - 48, 58); }

  @Override protected int pitchAt(Point point) { return railPitch(point, rail()); }

  private static final Color SILVER_DARK = new Color(96, 100, 108), SILVER = new Color(198, 202, 208),
      SILVER_LIGHT = new Color(250, 251, 252), PAD = new Color(232, 226, 210);

  private Paint metal(double y, double h) {
    return new LinearGradientPaint(0f, (float) y, 0f, (float) (y + h), new float[] {0f, 0.22f, 0.36f, 0.7f, 1f},
        new Color[] {SILVER_DARK, SILVER_LIGHT, SILVER, new Color(150, 154, 162), SILVER_DARK});
  }

  /** One key: a cup with a pad, a rim highlight, an open-hole ring for the main fingers. */
  private void key(Graphics2D g, double cx, double cy, double r, boolean closed, boolean openHole, String finger) {
    g.setColor(new Color(0, 0, 0, 60));
    g.fill(new Ellipse2D.Double(cx - r + 1.5, cy - r + 3, 2 * r, 2 * r));
    g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.35, cy - r * 0.45), (float) (r * 1.4),
        new float[] {0f, 0.5f, 1f}, new Color[] {SILVER_LIGHT, SILVER, SILVER_DARK}));
    g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    g.setColor(new Color(80, 84, 90));
    g.setStroke(new BasicStroke(1.2f));
    g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
    if (openHole) {
      g.setColor(closed ? new Color(120, 90, 70) : new Color(40, 38, 36));
      g.fill(new Ellipse2D.Double(cx - r * 0.38, cy - r * 0.38, r * 0.76, r * 0.76));
    }
    if (closed) {
      // fingertip pressing the key
      g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.2, cy - r * 0.3), (float) (r * 1.3),
          new float[] {0f, 1f}, new Color[] {new Color(248, 214, 190, 235), new Color(206, 150, 120, 235)}));
      g.fill(new Ellipse2D.Double(cx - r * 0.95, cy - r * 1.05, r * 1.9, r * 2.05));
      g.setColor(new Color(170, 110, 86, 200));
      g.draw(new Ellipse2D.Double(cx - r * 0.95, cy - r * 1.05, r * 1.9, r * 2.05));
      g.setColor(new Color(255, 255, 255, 120));
      g.fill(new Ellipse2D.Double(cx - r * 0.35, cy - r * 0.75, r * 0.7, r * 0.35)); // nail shine
    }
    if (finger != null) {
      g.setFont(Theme.font(11, true));
      g.setColor(closed ? Theme.ACCENT_DEEP : Theme.MUTED);
      centered(g, finger, (int) cx, (int) (cy + r + 16));
    }
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    antialias(g);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    Set<InstrumentView.FluteKey> keys = shown < 0 ? Set.of()
        : java.util.Optional.ofNullable(InstrumentView.fluteFingering(shown)).orElse(Set.of());
    double x0 = 40, x1 = w - 40, y = 70 + (h - 230) / 2.0, tube = Math.max(26, Math.min(34, (h - 200) / 5.0));
    double headEnd = x0 + (x1 - x0) * 0.26, footStart = x0 + (x1 - x0) * 0.84;
    // shadow under the instrument
    g.setColor(new Color(0, 0, 0, 30));
    g.fill(new RoundRectangle2D.Double(x0 + 6, y + tube / 2 + 8, x1 - x0 - 12, 10, 10, 10));
    // the tube
    g.setPaint(metal(y - tube / 2, tube));
    g.fill(new RoundRectangle2D.Double(x0, y - tube / 2, x1 - x0, tube, 8, 8));
    // crown at the far left
    g.setPaint(metal(y - tube / 2 - 3, tube + 6));
    g.fill(new RoundRectangle2D.Double(x0 - 14, y - tube / 2 - 3, 18, tube + 6, 6, 6));
    // joints (tenon rings)
    for (double jx : new double[] {headEnd, footStart}) {
      g.setPaint(metal(y - tube / 2 - 2, tube + 4));
      g.fill(new Rectangle2D.Double(jx - 5, y - tube / 2 - 2, 10, tube + 4));
      g.setColor(new Color(110, 114, 122));
      g.draw(new Line2D.Double(jx - 5, y - tube / 2 - 2, jx - 5, y + tube / 2 + 2));
      g.draw(new Line2D.Double(jx + 5, y - tube / 2 - 2, jx + 5, y + tube / 2 + 2));
    }
    // lip plate and embouchure hole on the head joint
    double lx = x0 + (headEnd - x0) * 0.42;
    g.setPaint(metal(y - tube / 2 - 8, tube * 0.7));
    g.fill(new RoundRectangle2D.Double(lx - 24, y - tube / 2 - 8, 48, tube * 0.75, 18, 18));
    g.setColor(new Color(30, 28, 28));
    g.fill(new Ellipse2D.Double(lx - 9, y - tube / 2 - 2, 18, 9));
    // key rod along the top of the body
    double rodY = y - tube / 2 - 3;
    g.setPaint(metal(rodY - 3, 6));
    g.fill(new RoundRectangle2D.Double(headEnd + 30, rodY - 3, footStart - headEnd - 20, 6, 6, 6));
    double left = headEnd + (footStart - headEnd) * 0.12, step = (footStart - headEnd) * 0.085, r = tube * 0.52;
    // left hand: thumb key underneath, then 1 2 3 and the G# lever
    key(g, left - step * 0.7, y + tube * 0.95, r * 0.62, keys.contains(InstrumentView.FluteKey.THUMB), false, "엄지");
    key(g, left, y, r, keys.contains(InstrumentView.FluteKey.L1), true, "1");
    key(g, left + step * 0.7, y - tube * 0.05, r * 0.6, false, false, null); // B-flat/C trill touch (decor)
    key(g, left + step * 1.4, y, r, keys.contains(InstrumentView.FluteKey.L2), true, "2");
    key(g, left + step * 2.4, y, r, keys.contains(InstrumentView.FluteKey.L3), true, "3");
    key(g, left + step * 3.2, y + tube * 0.9, r * 0.55, keys.contains(InstrumentView.FluteKey.G_SHARP), false, "G#");
    // right hand: 1 2 3 and the E-flat key
    double right = left + step * 4.9;
    key(g, right - step * 0.75, y, r * 0.72, false, false, null); // F# key cup (decor)
    key(g, right, y, r, keys.contains(InstrumentView.FluteKey.R1), true, "1");
    key(g, right + step, y, r, keys.contains(InstrumentView.FluteKey.R2), true, "2");
    key(g, right + step * 2, y, r, keys.contains(InstrumentView.FluteKey.R3), true, "3");
    key(g, right + step * 2.9, y + tube * 0.9, r * 0.55, keys.contains(InstrumentView.FluteKey.E_FLAT), false, "Eb");
    // foot joint rollers
    double fx = footStart + (x1 - footStart) * 0.25;
    key(g, fx, y + tube * 0.9, r * 0.5, keys.contains(InstrumentView.FluteKey.FOOT_C_SHARP), false, "C#");
    key(g, fx + 30, y + tube * 0.9, r * 0.5, keys.contains(InstrumentView.FluteKey.FOOT_C), false, "C");
    key(g, fx + 60, y + tube * 0.9, r * 0.5, keys.contains(InstrumentView.FluteKey.FOOT_B), false, "B");
    g.setFont(Theme.font(11, true));
    g.setColor(Theme.MUTED);
    g.drawString("왼손", (float) (left - 10), (float) (y - tube - 14));
    g.drawString("오른손", (float) (right - 14), (float) (y - tube - 14));
    // breath across the embouchure hole while a note sounds
    if (playing()) {
      g.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), 150));
      g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      for (int i = 0; i < 3; i++) g.draw(new QuadCurve2D.Double(lx - 40 + i * 6, y - tube - 26 + i * 6, lx - 18, y - tube - 30 + i * 6, lx, y - tube / 2 - 6));
    }
    paintRail(g, rail());
    caption(g, shown < 0 ? "음을 누르면 막아야 할 키에 손가락이 올라가요" : words.captionFor(InstrumentView.FLUTE, shown));
    g.dispose();
  }
}
