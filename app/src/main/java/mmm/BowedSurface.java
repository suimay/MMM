package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.function.Consumer;

/**
 * Violin or contrabass seen from the player: scroll and pegs on the left, the ebony fingerboard,
 * the varnished body with f-holes, bridge and tailpiece on the right. Clicking a string at a place
 * on the fingerboard plays that note; the bow sits on the sounding string.
 */
public final class BowedSurface extends MelodicSurface {
  private final boolean contrabass;
  private final int[] open;
  private final String[] names;
  private final InstrumentView words = new InstrumentView();
  static final int PLACES = 8; // open string plus seven semitones

  public static BowedSurface violin(Consumer<int[]> press, Consumer<int[]> release) {
    return new BowedSurface(false, press, release);
  }

  public static BowedSurface contrabass(Consumer<int[]> press, Consumer<int[]> release) {
    return new BowedSurface(true, press, release);
  }

  private BowedSurface(boolean contrabass, Consumer<int[]> press, Consumer<int[]> release) {
    super(contrabass ? "DOUBLE BASS  ·  콘트라베이스" : "VIOLIN  ·  바이올린", contrabass ? 36 : 60,
        contrabass ? 28 : 55, contrabass ? 50 : 83, press, release);
    this.contrabass = contrabass;
    this.open = contrabass ? InstrumentView.BASS_STRINGS : InstrumentView.VIOLIN_STRINGS;
    this.names = contrabass ? new String[] {"E", "A", "D", "G"} : new String[] {"G", "D", "A", "E"};
    getAccessibleContext().setAccessibleName(contrabass ? "콘트라베이스 연주" : "바이올린 연주");
    hintLabel.setText("줄을 클릭 · A–K = 도레미파솔라시도 · W E T Y U = 반음");
  }

  private double top() { return 70; }
  private double bottom() { return getHeight() - 70; }
  private double nut() { return 96; }
  private double boardEnd() { return getWidth() * 0.50; }

  /** Row 0 is the highest string, drawn at the top. */
  private double rowY(int row) { return top() + 14 + row * (bottom() - top() - 28) / 3.0; }
  private int stringForRow(int row) { return 3 - row; }

  /** Real stopping places get closer together going up the string. */
  private double placeX(int semitone) {
    double scale = (boardEnd() - nut()) / (1 - Math.pow(2, -9 / 12.0));
    return nut() + scale * (1 - Math.pow(2, -semitone / 12.0));
  }

  private double cellCenter(int semitone) {
    return semitone == 0 ? nut() - 22 : (placeX(semitone - 1) + placeX(semitone)) / 2;
  }

  @Override protected int pitchAt(Point point) {
    if (point.x < nut() - 40 || point.x > boardEnd() + 10) return -1;
    int row = -1;
    double best = 1e9;
    for (int r = 0; r < 4; r++) {
      double d = Math.abs(point.y - rowY(r));
      if (d < best) { best = d; row = r; }
    }
    if (best > (bottom() - top()) / 7.0) return -1;
    int s = 0;
    for (int k = 1; k < PLACES; k++) if (point.x > placeX(k - 1)) s = k;
    if (point.x < nut()) s = 0;
    return open[stringForRow(row)] + s;
  }

  /** Where a pitch is played: {row, semitone}, preferring the highest string (first position). */
  private int[] place(int pitch) {
    for (int row = 0; row < 4; row++) {
      int s = pitch - open[stringForRow(row)];
      if (s >= 0 && s < PLACES && (s <= (contrabass ? 4 : 6) || row == 0)) return new int[] {row, s};
    }
    return null;
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    antialias(g);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    double top = top(), bottom = bottom(), mid = (top + bottom) / 2, span = bottom - top;
    int[] at = shown < 0 ? null : place(shown);
    // ---- body (upper bout toward the neck, C-bouts, lower bout) ----
    double bx = boardEnd() - 110, bw = w - 30 - bx, bodyTop = top - 22, bodyH = span + 44;
    Area body = new Area(new Ellipse2D.Double(bx, bodyTop + bodyH * 0.07, bw * (contrabass ? 0.44 : 0.46), bodyH * 0.86));
    body.add(new Area(new Ellipse2D.Double(bx + bw * 0.42, bodyTop, bw * 0.58, bodyH)));
    body.add(new Area(new Rectangle2D.Double(bx + bw * 0.2, mid - bodyH * 0.3, bw * 0.5, bodyH * 0.6)));
    body.subtract(new Area(new Ellipse2D.Double(bx + bw * 0.33, bodyTop - bodyH * 0.09, bw * 0.17, bodyH * 0.27)));
    body.subtract(new Area(new Ellipse2D.Double(bx + bw * 0.33, bodyTop + bodyH * 0.82, bw * 0.17, bodyH * 0.27)));
    g.setColor(new Color(0, 0, 0, 40));
    g.fill(AffineTransform.getTranslateInstance(4, 6).createTransformedShape(body));
    Color varnishLight = contrabass ? new Color(206, 140, 70) : new Color(214, 120, 52),
        varnishDark = contrabass ? new Color(116, 62, 24) : new Color(120, 46, 16);
    g.setPaint(new RadialGradientPaint(new Point2D.Double(bx + bw * 0.62, mid - bodyH * 0.18), (float) (bw * 0.7),
        new float[] {0f, 0.55f, 1f}, new Color[] {varnishLight, new Color(170, 88, 34), varnishDark}));
    g.fill(body);
    g.setColor(new Color(60, 26, 8));
    g.setStroke(new BasicStroke(2f));
    g.draw(body);
    g.setColor(new Color(40, 18, 6, 120)); // purfling just inside the edge
    g.setStroke(new BasicStroke(1f));
    g.draw(AffineTransform.getTranslateInstance(0, 0).createTransformedShape(
        new Area(body).createTransformedArea(scaleAbout(0.95, bx + bw / 2, mid))));
    // f-holes
    double fx = bx + bw * 0.60;
    g.setColor(new Color(36, 14, 4));
    g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    for (int side = -1; side <= 1; side += 2) {
      double cy = mid + side * span * 0.34;
      Path2D f = new Path2D.Double();
      f.moveTo(fx - 34, cy - side * 6);
      f.curveTo(fx - 10, cy - side * 22, fx + 10, cy + side * 22, fx + 34, cy + side * 6);
      g.draw(f);
      g.fill(new Ellipse2D.Double(fx - 38, cy - side * 6 - 4, 8, 8));
      g.fill(new Ellipse2D.Double(fx + 30, cy + side * 6 - 4, 8, 8));
    }
    // bridge and tailpiece
    double bridgeX = fx + 4;
    g.setPaint(new LinearGradientPaint((float) bridgeX, 0f, (float) (bridgeX + 10), 0f, new float[] {0f, 1f},
        new Color[] {new Color(240, 222, 186), new Color(196, 170, 120)}));
    g.fill(new RoundRectangle2D.Double(bridgeX, top - 6, 10, span + 12, 4, 4));
    Path2D tail = new Path2D.Double();
    tail.moveTo(bridgeX + 34, mid - span * 0.2);
    tail.lineTo(bx + bw - 34, mid - 5);
    tail.lineTo(bx + bw - 34, mid + 5);
    tail.lineTo(bridgeX + 34, mid + span * 0.2);
    tail.closePath();
    g.setPaint(new LinearGradientPaint(0f, (float) (mid - span * 0.4), 0f, (float) (mid + span * 0.4), new float[] {0f, 0.5f, 1f},
        new Color[] {new Color(30, 28, 26), new Color(70, 66, 62), new Color(20, 18, 16)}));
    g.fill(tail);
    if (!contrabass) {
      g.setColor(new Color(24, 22, 20));
      g.fill(new Ellipse2D.Double(bx + bw * 0.86, mid + span * 0.16, bw * 0.09, span * 0.26)); // chin rest
    }
    // ---- scroll, peg box and pegs on the left ----
    double sx = 30, sy = mid;
    g.setPaint(new RadialGradientPaint(new Point2D.Double(sx - 4, sy - 6), 30f, new float[] {0f, 1f}, new Color[] {varnishLight, varnishDark}));
    g.fill(new Ellipse2D.Double(sx - 22, sy - 22, 44, 44));
    g.setColor(new Color(60, 26, 8));
    g.setStroke(new BasicStroke(2f));
    g.draw(new Arc2D.Double(sx - 14, sy - 14, 28, 28, 0, 300, Arc2D.OPEN));
    g.draw(new Arc2D.Double(sx - 7, sy - 7, 14, 14, 60, 300, Arc2D.OPEN));
    g.setPaint(new LinearGradientPaint(0f, (float) (top - 10), 0f, (float) (bottom + 10), new float[] {0f, 0.5f, 1f},
        new Color[] {varnishDark, varnishLight, varnishDark}));
    g.fill(new RoundRectangle2D.Double(sx + 14, top - 6, nut() - sx - 14, span + 12, 14, 14));
    for (int r = 0; r < 4; r++) {
      double py = rowY(r);
      if (contrabass) {
        g.setColor(new Color(200, 170, 90));
        g.fill(new Ellipse2D.Double(sx + 24 + (r % 2) * 10, py - 6, 12, 12));
      } else {
        g.setColor(new Color(26, 22, 20));
        g.fill(new RoundRectangle2D.Double(sx + 22 + (r % 2) * 10, py - 9, 14, 18, 6, 6));
        g.setColor(new Color(236, 230, 214));
        g.fill(new Ellipse2D.Double(sx + 26 + (r % 2) * 10, py - 2, 5, 5));
      }
    }
    // ---- fingerboard ----
    g.setPaint(new LinearGradientPaint(0f, (float) (top - 8), 0f, (float) (bottom + 8), new float[] {0f, 0.15f, 0.85f, 1f},
        new Color[] {new Color(10, 9, 8), new Color(46, 42, 38), new Color(34, 30, 28), new Color(8, 7, 6)}));
    g.fill(new RoundRectangle2D.Double(nut() - 4, top - 8, boardEnd() - nut() + 60, span + 16, 12, 12));
    g.setColor(new Color(238, 232, 216));
    g.fill(new Rectangle2D.Double(nut() - 6, top - 8, 6, span + 16)); // nut
    if (!contrabass) {
      for (int s : new int[] {2, 4, 5, 7}) { // beginner tapes: 1, high 2, 3, 4
        double x = placeX(s);
        g.setColor(new Color(240, 236, 226, 150));
        g.fill(new Rectangle2D.Double(x - 2, top - 8, 4, span + 16));
      }
    } else {
      for (int s = 1; s < PLACES; s++) {
        g.setColor(new Color(255, 255, 255, 40));
        g.draw(new Line2D.Double(placeX(s), top - 4, placeX(s), bottom + 4));
      }
    }
    // ---- strings ----
    for (int r = 0; r < 4; r++) {
      double y = rowY(r);
      boolean on = at != null && at[0] == r && playing();
      float thick = (contrabass ? 2.6f : 1.3f) + (3 - r) * (contrabass ? 0.0f : 0.0f) + r * (contrabass ? 0.5f : 0.35f);
      g.setStroke(new BasicStroke(thick + 1.2f));
      g.setColor(new Color(0, 0, 0, 120));
      g.draw(new Line2D.Double(nut() - 6, y + 2, bridgeX + 34, y + 2));
      g.setStroke(new BasicStroke(thick));
      g.setColor(on ? Theme.ACCENT_LIGHT : contrabass && r >= 2 ? new Color(196, 176, 140) : new Color(214, 212, 206));
      g.draw(new Line2D.Double(nut() - 6, y, bridgeX + 34, y));
      if (on) { // vibrating blur
        g.setColor(new Color(Theme.ACCENT_LIGHT.getRed(), Theme.ACCENT_LIGHT.getGreen(), Theme.ACCENT_LIGHT.getBlue(), 90));
        g.setStroke(new BasicStroke(thick + 4));
        g.draw(new Line2D.Double(placeX(Math.max(0, at[1])), y, bridgeX, y));
      }
      g.setFont(Theme.font(12, true));
      g.setColor(Theme.MUTED);
      g.drawString(names[stringForRow(r)], (float) (nut() + 8), (float) (y - 7));
    }
    // ---- finger and bow ----
    if (at != null) {
      double y = rowY(at[0]);
      if (at[1] > 0) {
        double x = cellCenter(at[1]);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - 4, y - 6), 22f, new float[] {0f, 1f},
            new Color[] {new Color(248, 214, 190, 240), new Color(200, 140, 110, 240)}));
        g.fill(new Ellipse2D.Double(x - 14, y - 16, 28, 30));
        g.setColor(new Color(160, 100, 76));
        g.draw(new Ellipse2D.Double(x - 14, y - 16, 28, 30));
      } else {
        g.setColor(Theme.ACCENT_DEEP);
        g.setStroke(new BasicStroke(2.4f));
        g.draw(new Ellipse2D.Double(nut() - 34, y - 10, 20, 20));
      }
      // seen from the front the bow crosses the strings almost at right angles, between fingerboard and bridge
      double bowX = boardEnd() + 60 + (bridgeX - boardEnd() - 60) * 0.45;
      double tilt = (at[0] - 1.5) * 8;
      double ax = bowX - tilt - 10, ay = top - 12, ex = bowX + tilt + 10, ey = bottom + 26;
      g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(new Color(100, 46, 20));
      g.draw(new Line2D.Double(ax + 8, ay, ex + 8, ey)); // stick
      g.setStroke(new BasicStroke(4f));
      g.setColor(new Color(246, 242, 228));
      g.draw(new Line2D.Double(ax, ay, ex, ey)); // hair
      g.setColor(new Color(24, 22, 20));
      g.fill(new RoundRectangle2D.Double(ex - 6, ey - 26, 22, 24, 5, 5)); // frog
      double cx = ax + (ex - ax) * ((y - ay) / (ey - ay));
      g.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), 200));
      g.fill(new Ellipse2D.Double(cx - 8, y - 8, 16, 16)); // where the hair meets the string
    }
    caption(g, shown < 0 ? "줄을 클릭하거나 A–K로 연주해 보세요 · 손가락과 활이 보여요"
        : words.captionFor(contrabass ? InstrumentView.CONTRABASS : InstrumentView.VIOLIN, shown));
    g.dispose();
  }

  private static AffineTransform scaleAbout(double s, double cx, double cy) {
    AffineTransform t = AffineTransform.getTranslateInstance(cx, cy);
    t.scale(s, s);
    t.translate(-cx, -cy);
    return t;
  }
}
