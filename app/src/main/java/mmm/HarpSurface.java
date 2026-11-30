package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Concert harp: the long bass strings stand next to the column, the sound board rises toward the
 * short treble strings, C strings are red and F strings dark blue. Clicking a string plucks it;
 * sharps come from the keyboard and show their pedal moved down.
 */
public final class HarpSurface extends MelodicSurface {
  private final InstrumentView words = new InstrumentView();
  private final List<Integer> strings = new ArrayList<>();

  public HarpSurface(Consumer<int[]> press, Consumer<int[]> release) {
    super("CONCERT HARP  ·  하프", 60, InstrumentView.HARP_LOW, InstrumentView.HARP_HIGH + 1, press, release);
    for (int p = InstrumentView.HARP_LOW; p <= InstrumentView.HARP_HIGH; p++)
      if (InstrumentView.harpString(p) == p) strings.add(p);
    hintLabel.setText("줄을 클릭 · A–K = 도레미파솔라시도 · W E T Y U = 페달로 반음");
    getAccessibleContext().setAccessibleName("하프 연주");
  }

  private double left() { return 110; }
  private double right() { return getWidth() - 170; }
  private double top() { return 66; }
  private double base() { return getHeight() - 46; }
  private double rise() { return (base() - top()) * 0.5; }

  private double stringX(int i) { return left() + i * (right() - left()) / (strings.size() - 1); }
  private double stringTop(int i) { double t = i / (double) (strings.size() - 1); return top() + 18 + t * t * (base() - rise() - 60 - top()); }
  private double stringBottom(int i) { double t = i / (double) (strings.size() - 1); return base() - t * rise(); }

  @Override protected int pitchAt(Point point) {
    for (int i = 0; i < strings.size(); i++) {
      if (Math.abs(point.x - stringX(i)) <= Math.max(6, (right() - left()) / strings.size() / 2)
          && point.y >= stringTop(i) && point.y <= stringBottom(i)) return strings.get(i);
    }
    return -1;
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    antialias(g);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    double left = left(), right = right(), top = top(), base = base(), rise = rise();
    Color wood = new Color(124, 38, 30), woodLight = new Color(184, 82, 62), gold = new Color(222, 186, 110);
    // sound board along the string feet
    Path2D board = new Path2D.Double();
    board.moveTo(left - 50, base + 18);
    board.lineTo(right + 40, base - rise - 6);
    board.lineTo(right + 40, base - rise + 14);
    board.lineTo(left - 50, base + 34);
    board.closePath();
    g.setPaint(new LinearGradientPaint((float) left, (float) base, (float) right, (float) (base - rise), new float[] {0f, 1f},
        new Color[] {new Color(232, 206, 160), new Color(196, 160, 104)}));
    g.fill(board);
    g.setColor(wood);
    g.setStroke(new BasicStroke(2f));
    g.draw(board);
    // column beside the long bass strings, with a gilded capital and base
    g.setPaint(new LinearGradientPaint(36f, 0f, 76f, 0f, new float[] {0f, 0.4f, 1f}, new Color[] {wood, woodLight, wood}));
    g.fill(new RoundRectangle2D.Double(40, top - 14, 34, base - top + 50, 14, 14));
    g.setColor(gold);
    g.fill(new RoundRectangle2D.Double(34, top - 22, 46, 18, 8, 8));
    g.fill(new RoundRectangle2D.Double(34, base + 26, 46, 14, 8, 8));
    for (double ring : new double[] {top + (base - top) * 0.3, top + (base - top) * 0.62}) {
      g.fill(new Rectangle2D.Double(40, ring, 34, 5));
    }
    // neck curving from the column over the strings to the treble end
    Path2D neck = new Path2D.Double();
    neck.moveTo(60, top - 8);
    neck.curveTo(left + (right - left) * 0.3, top - 30, left + (right - left) * 0.62, top + 40, right + 34, base - rise - 52);
    g.setStroke(new BasicStroke(20, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(wood);
    g.draw(neck);
    g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(woodLight);
    g.draw(AffineTransform.getTranslateInstance(0, -5).createTransformedShape(neck));
    // strings
    int playedString = shown < 0 ? -1 : InstrumentView.harpString(shown);
    for (int i = 0; i < strings.size(); i++) {
      int p = strings.get(i);
      double x = stringX(i), y0 = stringTop(i), y1 = stringBottom(i);
      boolean on = p == playedString && playing();
      g.setColor(gold);
      g.fill(new Ellipse2D.Double(x - 3, y0 - 6, 6, 6)); // tuning pin
      float thick = p < 60 ? 2.6f : p < 72 ? 2.0f : 1.6f;
      Color c = on ? Theme.ACCENT_DEEP : InstrumentView.harpStringColor(p);
      if (on) {
        g.setStroke(new BasicStroke(thick + 0.6f));
        g.setColor(c);
        Path2D wave = new Path2D.Double();
        wave.moveTo(x, y0);
        wave.quadTo(x + 7, (y0 + y1) / 2, x, y1);
        wave.moveTo(x, y0);
        wave.quadTo(x - 7, (y0 + y1) / 2, x, y1);
        g.draw(wave);
      } else {
        g.setStroke(new BasicStroke(thick + 1f));
        g.setColor(new Color(0, 0, 0, 50));
        g.draw(new Line2D.Double(x + 1.5, y0, x + 1.5, y1));
        g.setStroke(new BasicStroke(thick));
        g.setColor(c);
        g.draw(new Line2D.Double(x, y0, x, y1));
      }
      if (p % 12 == 0) {
        g.setFont(Theme.font(10, true));
        g.setColor(Theme.MUTED);
        centered(g, NoteCanvas.noteName(p), (int) x, (int) (y1 + 30));
      }
      String key = shortcut(p);
      if (!key.isEmpty()) {
        g.setFont(Theme.font(10, true));
        g.setColor(Theme.ACCENT_DEEP);
        centered(g, key, (int) x, (int) (y0 - 10));
      }
    }
    // pedals in the base: left foot D C B, right foot E F G A; the moved one is pressed down
    String moved = shown < 0 ? "" : InstrumentView.harpPedal(shown);
    String[] pedals = {"D", "C", "B", "E", "F", "G", "A"};
    double px = w - 150, py = h - 96;
    g.setFont(Theme.font(11, true));
    for (int i = 0; i < pedals.length; i++) {
      double x = px + i * 18 + (i >= 3 ? 10 : 0);
      boolean down = pedals[i].equals(moved);
      g.setPaint(new LinearGradientPaint((float) x, 0f, (float) (x + 12), 0f, new float[] {0f, 0.5f, 1f},
          new Color[] {new Color(150, 120, 60), gold, new Color(150, 120, 60)}));
      g.fill(new RoundRectangle2D.Double(x, py + (down ? 22 : 0), 12, 22, 5, 5));
      g.setColor(down ? Theme.ACCENT_DEEP : Theme.MUTED);
      centered(g, pedals[i], (int) (x + 6), (int) (py - 6));
    }
    g.setFont(Theme.font(10, false));
    g.setColor(Theme.MUTED);
    g.drawString("페달 (내리면 #)", (float) px, (float) (py + 58));
    caption(g, shown < 0 ? "줄을 클릭해 뜯어 보세요 · 빨간 줄 = C, 파란 줄 = F" : words.captionFor(InstrumentView.HARP, shown));
    g.dispose();
  }
}
