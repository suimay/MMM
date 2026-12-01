package mmm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.*;
import java.util.function.Consumer;

/**
 * Sanjo gayageum: twelve silk strings over movable bridges (안족) on a long paulownia body,
 * tuned to the sanjo pentatonic scale G2 C3 D3 G3 A3 C4 D4 E4 G4 A4 C5 D5. Click a string or use
 * the number row 1 2 3 4 5 6 7 8 9 0 - = for strings one to twelve. General MIDI has no gayageum,
 * so it uses the closest plucked zither in the sound set (Koto).
 */
public final class GayageumSurface extends PlayableSurface {
  public static final int PROGRAM = 107;
  public static final int[] TUNING = {43, 48, 50, 55, 57, 60, 62, 64, 67, 69, 72, 74};
  static final String KEYS = "1234567890-=";
  private int shown = -1;

  public GayageumSurface(Consumer<int[]> press, Consumer<int[]> release) {
    super(press, release);
    setLayout(new BorderLayout());
    javax.swing.JPanel bar = new javax.swing.JPanel(new BorderLayout());
    bar.setOpaque(false);
    bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 16, 6, 16));
    bar.add(Theme.label("SANJO GAYAGEUM  ·  가야금", 15), BorderLayout.WEST);
    bar.add(Theme.muted("줄을 클릭 · 숫자 1–0, -, = 가 1–12번 줄 · 산조 조율"), BorderLayout.EAST);
    add(bar, BorderLayout.NORTH);
    getAccessibleContext().setAccessibleName("가야금 연주");
  }

  public static int stringForKey(int code) {
    if (code == KeyEvent.VK_MINUS || code == KeyEvent.VK_SUBTRACT) return 10;
    if (code == KeyEvent.VK_EQUALS || code == KeyEvent.VK_ADD) return 11;
    if (code >= KeyEvent.VK_NUMPAD0 && code <= KeyEvent.VK_NUMPAD9) code = '0' + code - KeyEvent.VK_NUMPAD0;
    int i = KEYS.indexOf((char) code);
    return i >= 0 && i < 10 ? i : -1;
  }

  @Override protected int[] notesForKey(int code) {
    int s = stringForKey(code);
    return s < 0 ? new int[0] : new int[] {TUNING[s]};
  }

  @Override public boolean keyDown(int code) {
    boolean played = super.keyDown(code);
    if (played) { shown = TUNING[stringForKey(code)]; repaint(); }
    return played;
  }

  public int shownPitch() { return shown; }

  // geometry: string 1 (lowest) nearest the player at the bottom, as the instrument lies in front of you
  private double left() { return 70; }
  private double right() { return getWidth() - 60; }
  private double top() { return 78; }
  private double bottom() { return getHeight() - 58; }
  private double stringY(int s) { return bottom() - 10 - s * (bottom() - top() - 20) / 11.0; }
  /** Bridges stand on a diagonal: low strings' bridges further right, high strings' further left. */
  private double bridgeX(int s) { return left() + (right() - left()) * (0.62 - s * 0.028); }

  @Override protected int[] notesAt(Point point) {
    if (point.x < left() || point.x > right()) return new int[0];
    int best = -1;
    double d = 1e9;
    for (int s = 0; s < 12; s++) {
      double dy = Math.abs(point.y - stringY(s));
      if (dy < d) { d = dy; best = s; }
    }
    if (best < 0 || d > (bottom() - top()) / 22.0 + 3) return new int[0];
    shown = TUNING[best];
    return new int[] {TUNING[best]};
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    double left = left(), right = right(), top = top(), bottom = bottom();
    // paulownia body with a soft grain and darker edges
    RoundRectangle2D body = new RoundRectangle2D.Double(left - 40, top - 22, right - left + 70, bottom - top + 44, 40, 40);
    g.setColor(new Color(0, 0, 0, 40));
    g.fill(new RoundRectangle2D.Double(left - 36, top - 16, right - left + 70, bottom - top + 44, 40, 40));
    g.setPaint(new LinearGradientPaint(0f, (float) (top - 22), 0f, (float) (bottom + 22), new float[] {0f, 0.15f, 0.85f, 1f},
        new Color[] {new Color(150, 98, 52), new Color(206, 154, 96), new Color(196, 142, 86), new Color(128, 80, 40)}));
    g.fill(body);
    g.setColor(new Color(120, 74, 36, 60));
    java.util.Random grain = new java.util.Random(12);
    for (int i = 0; i < 26; i++) {
      double y = top - 14 + grain.nextDouble() * (bottom - top + 28);
      Path2D line = new Path2D.Double();
      line.moveTo(left - 30, y);
      line.curveTo(left + (right - left) * 0.3, y + grain.nextGaussian() * 6, left + (right - left) * 0.7, y + grain.nextGaussian() * 6, right + 24, y);
      g.draw(line);
    }
    // head (현침) on the left, tail (봉미) with the brown cords (부들) on the right
    g.setPaint(new LinearGradientPaint((float) (left - 6), 0f, (float) (left + 10), 0f, new float[] {0f, 1f},
        new Color[] {new Color(60, 34, 18), new Color(110, 66, 34)}));
    g.fill(new RoundRectangle2D.Double(left - 8, top - 16, 16, bottom - top + 32, 8, 8));
    double tail = right - 6;
    for (int s = 0; s < 12; s++) {
      double y = stringY(s);
      g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(new Color(120, 66, 34));
      g.draw(new QuadCurve2D.Double(tail, y, tail + 26, y + 6, tail + 30, y + 22 + (s % 3) * 3));
    }
    g.setPaint(new LinearGradientPaint((float) (tail - 8), 0f, (float) (tail + 8), 0f, new float[] {0f, 1f},
        new Color[] {new Color(110, 66, 34), new Color(60, 34, 18)}));
    g.fill(new RoundRectangle2D.Double(tail - 8, top - 10, 14, bottom - top + 20, 6, 6));
    // strings and bridges
    for (int s = 0; s < 12; s++) {
      double y = stringY(s), bx = bridgeX(s);
      boolean on = shown == TUNING[s] && sounding(TUNING[s]);
      float thick = 2.4f - s * 0.1f;
      g.setStroke(new BasicStroke(thick + 1.2f));
      g.setColor(new Color(0, 0, 0, 60));
      g.draw(new Line2D.Double(left, y + 2, tail, y + 2));
      g.setColor(on ? Theme.ACCENT_DEEP : new Color(246, 236, 206));
      if (on) { // the plucked side (right of the bridge) vibrates
        g.setStroke(new BasicStroke(thick + 0.4f));
        g.draw(new Line2D.Double(left, y, bx, y));
        Path2D wave = new Path2D.Double();
        wave.moveTo(bx, y);
        wave.quadTo((bx + tail) / 2, y - 6, tail, y);
        wave.moveTo(bx, y);
        wave.quadTo((bx + tail) / 2, y + 6, tail, y);
        g.draw(wave);
      } else {
        g.setStroke(new BasicStroke(thick));
        g.draw(new Line2D.Double(left, y, tail, y));
      }
      // 안족: an inverted-V bridge
      Path2D bridge = new Path2D.Double();
      bridge.moveTo(bx - 12, y + 9);
      bridge.lineTo(bx, y - 4);
      bridge.lineTo(bx + 12, y + 9);
      bridge.closePath();
      g.setPaint(new LinearGradientPaint((float) (bx - 12), 0f, (float) (bx + 12), 0f, new float[] {0f, 0.5f, 1f},
          new Color[] {new Color(222, 200, 160), new Color(250, 238, 212), new Color(196, 170, 126)}));
      g.fill(bridge);
      g.setColor(new Color(120, 90, 50));
      g.setStroke(new BasicStroke(1f));
      g.draw(bridge);
      // string number, key and pitch on the left
      g.setFont(Theme.font(11, true));
      g.setColor(on ? Theme.ACCENT_DEEP : new Color(70, 44, 22));
      g.drawString("[" + KEYS.charAt(s) + "]", (float) (left + 16), (float) (y - 4));
      g.setFont(Theme.font(10, false));
      g.drawString(NoteCanvas.noteName(TUNING[s]), (float) (left + 42), (float) (y - 4));
    }
    // right-hand plucking finger on the sounding string
    if (shown >= 0 && sounding(shown)) {
      int s = java.util.Arrays.binarySearch(TUNING, shown);
      if (s >= 0) {
        double x = bridgeX(s) + (tail - bridgeX(s)) * 0.55, y = stringY(s);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - 3, y - 6), 20f, new float[] {0f, 1f},
            new Color[] {new Color(248, 214, 190, 235), new Color(200, 140, 110, 235)}));
        g.fill(new Ellipse2D.Double(x - 12, y - 18, 24, 26));
      }
    }
    g.setColor(Theme.INK);
    g.setFont(Theme.font(14, true));
    g.drawString(shown < 0 ? "줄을 뜯어 보세요 · 산조 조율 G C D G A C D E G A C D" :
        NoteCanvas.noteName(shown) + " · " + (java.util.Arrays.binarySearch(TUNING, shown) + 1) + "번 줄 · 오른손으로 뜯기 (음원: Koto)", 20, h - 16);
    g.dispose();
  }
}
