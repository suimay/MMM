package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.function.Consumer;

/** B-flat trumpet in lacquered brass: pressed pistons go down under a fingertip. */
public final class TrumpetSurface extends MelodicSurface {
  private final InstrumentView words = new InstrumentView();

  public TrumpetSurface(Consumer<int[]> press, Consumer<int[]> release) {
    super("B♭ TRUMPET  ·  트럼펫", 60, 52, 82, press, release);
    titleLabel.setText("Bb TRUMPET  ·  트럼펫");
    getAccessibleContext().setAccessibleName("트럼펫 연주");
  }

  private Rectangle rail() { return new Rectangle(24, getHeight() - 112, getWidth() - 48, 58); }

  @Override protected int pitchAt(Point point) { return railPitch(point, rail()); }

  private static final Color BRASS_DARK = new Color(122, 82, 22), BRASS = new Color(214, 166, 72),
      BRASS_LIGHT = new Color(255, 232, 170);

  private Paint brass(double y, double h) {
    return new LinearGradientPaint(0f, (float) y, 0f, (float) (y + h), new float[] {0f, 0.25f, 0.42f, 0.75f, 1f},
        new Color[] {BRASS_DARK, BRASS_LIGHT, BRASS, new Color(170, 120, 40), BRASS_DARK});
  }

  /** A tube along a path, drawn as a dark outline, a brass body and a thin highlight. */
  private void tube(Graphics2D g, Shape path, float width) {
    g.setStroke(new BasicStroke(width + 2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(BRASS_DARK);
    g.draw(path);
    g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(BRASS);
    g.draw(path);
    g.setStroke(new BasicStroke(Math.max(1.5f, width * 0.22f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(new Color(255, 240, 196, 200));
    AffineTransform up = AffineTransform.getTranslateInstance(0, -width * 0.22);
    g.draw(up.createTransformedShape(path));
  }

  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    antialias(g);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    String valves = shown < 0 ? "" : java.util.Optional.ofNullable(InstrumentView.trumpetValves(shown)).orElse("");
    double top = 64, bottom = h - 130, mid = (top + bottom) / 2, x0 = 50, x1 = w - 40;
    double vx = x0 + (x1 - x0) * 0.36, gap = 46, tw = 11;
    // main tuning slide (big loop behind the valves) and the lower bow
    Path2D loop = new Path2D.Double();
    loop.moveTo(vx + gap * 2 + 30, mid - 18);
    loop.lineTo(x0 + (x1 - x0) * 0.16, mid - 18);
    loop.curveTo(x0 + (x1 - x0) * 0.06, mid - 18, x0 + (x1 - x0) * 0.06, mid + 46, x0 + (x1 - x0) * 0.16, mid + 46);
    loop.lineTo(vx + gap * 2 + 50, mid + 46);
    loop.curveTo(vx + gap * 2 + 110, mid + 46, vx + gap * 2 + 110, mid + 8, vx + gap * 2 + 60, mid + 8);
    tube(g, loop, (float) tw);
    // valve slides hanging under the pistons
    for (int i = 0; i < 3; i++) {
      double cx = vx + i * gap, depth = i == 1 ? 26 : i == 0 ? 44 : 56;
      Path2D slide = new Path2D.Double();
      slide.moveTo(cx - 8, mid + 30);
      slide.lineTo(cx - 8, mid + 30 + depth);
      slide.curveTo(cx - 8, mid + 44 + depth, cx + 16, mid + 44 + depth, cx + 16, mid + 30 + depth);
      slide.lineTo(cx + 16, mid + 30);
      tube(g, slide, 7f);
    }
    // lead pipe from the mouthpiece to the valves
    tube(g, new Line2D.Double(x0 + 30, mid - 42, vx - 16, mid - 42), (float) tw);
    // mouthpiece in silver
    g.setPaint(new LinearGradientPaint(0f, (float) (mid - 54), 0f, (float) (mid - 30), new float[] {0f, 0.4f, 1f},
        new Color[] {new Color(120, 124, 130), new Color(246, 247, 248), new Color(140, 144, 150)}));
    Path2D mouth = new Path2D.Double();
    mouth.moveTo(x0 - 10, mid - 54);
    mouth.lineTo(x0 + 6, mid - 54);
    mouth.lineTo(x0 + 34, mid - 46);
    mouth.lineTo(x0 + 34, mid - 38);
    mouth.lineTo(x0 + 6, mid - 30);
    mouth.lineTo(x0 - 10, mid - 30);
    mouth.closePath();
    g.fill(mouth);
    // bell pipe and flare
    double bellStart = vx + gap * 2 + 24;
    tube(g, new Line2D.Double(vx + gap * 2 + 16, mid - 42, bellStart + 40, mid - 42), (float) tw);
    Path2D bell = new Path2D.Double();
    bell.moveTo(bellStart + 30, mid - 48);
    bell.curveTo(bellStart + 160, mid - 52, x1 - 70, mid - 70, x1, mid - 112);
    bell.lineTo(x1, mid + 30);
    bell.curveTo(x1 - 70, mid - 12, bellStart + 160, mid - 32, bellStart + 30, mid - 36);
    bell.closePath();
    g.setPaint(new LinearGradientPaint((float) (bellStart + 30), (float) (mid - 100), (float) (bellStart + 40), (float) (mid + 20),
        new float[] {0f, 0.35f, 0.55f, 1f}, new Color[] {BRASS_LIGHT, BRASS, new Color(240, 200, 110), BRASS_DARK}));
    g.fill(bell);
    g.setColor(BRASS_DARK);
    g.setStroke(new BasicStroke(1.6f));
    g.draw(bell);
    // bell rim seen at an angle
    g.setPaint(new LinearGradientPaint((float) x1 - 12, 0f, (float) x1 + 6, 0f, new float[] {0f, 1f}, new Color[] {BRASS_LIGHT, BRASS_DARK}));
    g.fill(new Ellipse2D.Double(x1 - 12, mid - 112, 18, 142));
    g.setColor(new Color(60, 40, 10, 160));
    g.fill(new Ellipse2D.Double(x1 - 8, mid - 100, 10, 118));
    // valve casings, finger buttons and the finger hook
    tube(g, new QuadCurve2D.Double(vx - 40, mid - 56, vx - 52, mid - 74, vx - 30, mid - 76), 4f);
    for (int i = 0; i < 3; i++) {
      double cx = vx + i * gap;
      boolean down = valves.contains(Integer.toString(i + 1));
      g.setPaint(new LinearGradientPaint((float) (cx - 15), 0f, (float) (cx + 15), 0f, new float[] {0f, 0.3f, 0.6f, 1f},
          new Color[] {BRASS_DARK, BRASS_LIGHT, BRASS, BRASS_DARK}));
      g.fill(new RoundRectangle2D.Double(cx - 15, mid - 60, 30, 92, 8, 8));
      g.setColor(BRASS_DARK);
      g.draw(new RoundRectangle2D.Double(cx - 15, mid - 60, 30, 92, 8, 8));
      for (double ring : new double[] {mid - 60, mid + 26}) {
        g.setPaint(brass(ring - 3, 9));
        g.fill(new RoundRectangle2D.Double(cx - 17, ring - 3, 34, 9, 4, 4));
      }
      double stemTop = down ? mid - 74 : mid - 96;
      g.setPaint(new LinearGradientPaint((float) (cx - 3), 0f, (float) (cx + 3), 0f, new float[] {0f, 0.5f, 1f},
          new Color[] {new Color(120, 124, 130), new Color(240, 240, 242), new Color(120, 124, 130)}));
      g.fill(new Rectangle2D.Double(cx - 3, stemTop + 8, 6, mid - 62 - stemTop - 8));
      // mother-of-pearl finger button
      g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - 4, stemTop + 2), 16f, new float[] {0f, 0.6f, 1f},
          new Color[] {new Color(255, 255, 255), new Color(226, 222, 214), new Color(170, 164, 156)}));
      g.fill(new Ellipse2D.Double(cx - 13, stemTop - 4, 26, 14));
      g.setColor(new Color(110, 104, 96));
      g.draw(new Ellipse2D.Double(cx - 13, stemTop - 4, 26, 14));
      if (down) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - 3, stemTop - 12), 18f, new float[] {0f, 1f},
            new Color[] {new Color(248, 214, 190, 240), new Color(204, 148, 118, 240)}));
        g.fill(new Ellipse2D.Double(cx - 12, stemTop - 24, 24, 26));
        g.setColor(new Color(170, 110, 86));
        g.draw(new Ellipse2D.Double(cx - 12, stemTop - 24, 24, 26));
      }
      g.setFont(Theme.font(13, true));
      g.setColor(down ? Theme.ACCENT_DEEP : Theme.MUTED);
      centered(g, Integer.toString(i + 1), (int) cx, (int) (mid + 52));
    }
    if (playing()) {
      g.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), 130));
      g.setStroke(new BasicStroke(2.4f));
      for (int i = 1; i <= 3; i++) g.draw(new Arc2D.Double(x1 - 30 + i * 10, mid - 110 - i * 8, 40 + i * 10, 150 + i * 16, -70, 140, Arc2D.OPEN));
    }
    paintRail(g, rail());
    caption(g, shown < 0 ? "음을 누르면 눌러야 할 밸브가 내려가요 · 악보에는 실제 소리보다 한 음 높게 적어요" : words.captionFor(InstrumentView.TRUMPET, shown));
    g.dispose();
  }
}
