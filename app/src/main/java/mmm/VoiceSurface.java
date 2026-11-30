package mmm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The 보컬 instrument: a singer drawn in a few calm lines and a voice ladder beside her. Press a rung
 * (or A–K, W E T Y U) and she sings that pitch; her mouth takes the shape of the chosen sound —
 * 아 open, 우 rounded, 뚜 and 두 a short pop — her brows lift on high notes and rings of sound leave
 * her lips while the note lasts. The four sounds are chosen under her, or with the keys 1 2 3 4.
 */
public final class VoiceSurface extends MelodicSurface {
  public static final int[] PROGRAMS = {52, 53, 54, 55};
  public static final String[] SOUNDS = {"아", "우", "뚜", "두"};
  private int program = 53;
  private final IntConsumer onSound;
  private float open; // mouth opening 0..1, eased toward the target
  private long attack; // when the current note started, for the pop of 뚜 / 두
  private float phase; // sound rings travel outwards
  private final javax.swing.Timer motion;

  public VoiceSurface(Consumer<int[]> press, Consumer<int[]> release, IntConsumer onSound) {
    super("VOICE  ·  보컬", 60, 48, 84, press, release);
    this.onSound = onSound;
    hintLabel.setText("세로 사다리를 누르거나 A–K · W E T Y U · 소리 바꾸기 1 2 3 4");
    getAccessibleContext().setAccessibleName("보컬 연주");
    addMouseListener(new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) {
        for (int i = 0; i < 4; i++) if (chip(i).contains(e.getPoint())) choose(PROGRAMS[i]);
      }
    });
    motion = new javax.swing.Timer(16, e -> {
      float target = playing() ? 1f : 0f;
      open += (target - open) * (target > open ? 0.45f : 0.22f);
      if (Math.abs(target - open) < 0.002f) open = target;
      if (playing()) phase = (phase + 0.016f) % 1f;
      repaint();
    });
  }

  // The animation runs only while the singer is on screen, so a hidden one never keeps the app alive.
  @Override public void addNotify() { super.addNotify(); motion.start(); }
  @Override public void removeNotify() { motion.stop(); super.removeNotify(); }

  public int program() { return program; }

  /** Shows the chosen sound without telling the editor (used when a record is opened). */
  public void showProgram(int p) {
    for (int q : PROGRAMS) if (q == p) program = p;
    repaint();
  }

  private void choose(int p) {
    if (p == program) return;
    releaseAll();
    program = p;
    onSound.accept(p);
    repaint();
  }

  @Override protected int[] notesForKey(int code) {
    if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_4) return new int[0];
    return super.notesForKey(code);
  }

  @Override public boolean playsKey(int code) {
    return (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_4) || super.playsKey(code);
  }

  @Override public boolean keyDown(int code) {
    if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_4) {
      choose(PROGRAMS[code - KeyEvent.VK_1]);
      return true;
    }
    boolean played = super.keyDown(code);
    if (played) attack = System.nanoTime();
    return played;
  }

  @Override public boolean keyUp(int code) {
    if (code >= KeyEvent.VK_1 && code <= KeyEvent.VK_4) return true;
    return super.keyUp(code);
  }

  // ---- layout -------------------------------------------------------------------------------
  private Rectangle ladder() {
    int h = getHeight() - 110, w = Math.min(190, getWidth() / 5);
    return new Rectangle(getWidth() - w - 40, 56, w, Math.max(130, h));
  }

  private Rectangle rung(int i, Rectangle l) {
    double h = l.height / 13.0;
    return new Rectangle(l.x, (int) (l.y + l.height - (i + 1) * h) + 1, l.width, (int) h - 2);
  }

  /** The four sounds stand in a column at the left, away from the singer. */
  private Rectangle chip(int i) {
    int h = 44, gap = 10, total = 4 * h + 3 * gap, y0 = Math.max(56, (getHeight() - total) / 2 + 10);
    return new Rectangle(28, y0 + i * (h + gap), 92, h);
  }

  private int faceX() { return Math.max(260, (140 + ladder().x) / 2); }

  @Override protected int pitchAt(Point point) {
    Rectangle l = ladder();
    if (!l.contains(point)) return -1;
    for (int i = 0; i < 13; i++) if (rung(i, l).contains(point)) {
      attack = System.nanoTime();
      return base + i;
    }
    return -1;
  }

  // ---- drawing ------------------------------------------------------------------------------
  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    antialias(g);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 2, 2, w - 5, h - 6, 22, false, false);
    paintSinger(g);
    paintLadder(g);
    for (int i = 0; i < 4; i++) paintChip(g, i);
    g.dispose();
  }

  private int soundIndex() {
    for (int i = 0; i < 4; i++) if (PROGRAMS[i] == program) return i;
    return 1;
  }

  /**
   * A singer in profile, drawn as a fine-line illustration facing the voice ladder. The jaw drops for
   * 아, the lips push forward and round for 우, and 뚜 / 두 open briefly; brows lift on high notes.
   */
  private void paintSinger(Graphics2D g) {
    double s = Math.min(1.3, Math.max(0.72, (getHeight() - 110) / 250.0));
    double cx = faceX() - 10 * s, cy = (getHeight() - 60) / 2.0 + 30;
    int sound = soundIndex();
    float lift = shown < 0 ? 0 : (float) Math.max(-1, Math.min(1, (shown - 66) / 14.0));
    double popAge = (System.nanoTime() - attack) / 1e9;
    double pop = sound >= 2 ? Math.max(0.45, 1 - popAge * 2.2) : 1;
    double drop = open * pop * (sound == 0 ? 20 : sound == 1 ? 6 : 11);
    double pout = open * (sound == 1 ? 7 : sound >= 2 ? 3 : 1);
    Color ink = new Color(54, 48, 44), soft = new Color(54, 48, 44, 120), hairInk = new Color(70, 60, 54);
    Stroke main = new BasicStroke((float) (2.6 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    Stroke fine = new BasicStroke((float) (1.5 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    Stroke hairline = new BasicStroke((float) (1.1 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    java.util.function.DoubleUnaryOperator X = v -> cx + v * s, Y = v -> cy + v * s;
    // warm glow while singing
    if (open > 0.02f) {
      g.setPaint(new RadialGradientPaint(new Point2D.Double(X.applyAsDouble(60), Y.applyAsDouble(46)), (float) (170 * s), new float[] {0f, 1f},
          new Color[] {new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), (int) (46 * open)), new Color(255, 255, 255, 0)}));
      g.fill(new Ellipse2D.Double(X.applyAsDouble(-110), Y.applyAsDouble(-124), 340 * s, 340 * s));
    }
    // paper-tone face so the lines read as a finished drawing
    Path2D skin = new Path2D.Double();
    skin.moveTo(X.applyAsDouble(8), Y.applyAsDouble(-96));
    skin.curveTo(X.applyAsDouble(32), Y.applyAsDouble(-92), X.applyAsDouble(46), Y.applyAsDouble(-60), X.applyAsDouble(48), Y.applyAsDouble(-28));
    skin.lineTo(X.applyAsDouble(70), Y.applyAsDouble(24));
    skin.lineTo(X.applyAsDouble(58 + pout), Y.applyAsDouble(46));
    skin.lineTo(X.applyAsDouble(56 + pout * 0.7), Y.applyAsDouble(58 + drop));
    skin.curveTo(X.applyAsDouble(58), Y.applyAsDouble(84 + drop), X.applyAsDouble(46), Y.applyAsDouble(98 + drop), X.applyAsDouble(30), Y.applyAsDouble(98 + drop * 0.8));
    skin.curveTo(X.applyAsDouble(26), Y.applyAsDouble(124), X.applyAsDouble(30), Y.applyAsDouble(140), X.applyAsDouble(50), Y.applyAsDouble(168));
    skin.lineTo(X.applyAsDouble(-96), Y.applyAsDouble(168));
    skin.curveTo(X.applyAsDouble(-50), Y.applyAsDouble(140), X.applyAsDouble(-42), Y.applyAsDouble(110), X.applyAsDouble(-40), Y.applyAsDouble(76));
    skin.lineTo(X.applyAsDouble(-60), Y.applyAsDouble(30));
    skin.curveTo(X.applyAsDouble(-82), Y.applyAsDouble(-40), X.applyAsDouble(-50), Y.applyAsDouble(-100), X.applyAsDouble(8), Y.applyAsDouble(-96));
    skin.closePath();
    g.setColor(new Color(250, 240, 230));
    g.fill(skin);
    // hair: a soft bob drawn with a few flowing strands
    Path2D hair = new Path2D.Double();
    hair.moveTo(X.applyAsDouble(30), Y.applyAsDouble(-70));
    hair.curveTo(X.applyAsDouble(18), Y.applyAsDouble(-112), X.applyAsDouble(-60), Y.applyAsDouble(-118), X.applyAsDouble(-84), Y.applyAsDouble(-60));
    hair.curveTo(X.applyAsDouble(-104), Y.applyAsDouble(-10), X.applyAsDouble(-92), Y.applyAsDouble(50), X.applyAsDouble(-66), Y.applyAsDouble(76));
    hair.curveTo(X.applyAsDouble(-58), Y.applyAsDouble(84), X.applyAsDouble(-44), Y.applyAsDouble(84), X.applyAsDouble(-36), Y.applyAsDouble(74));
    hair.curveTo(X.applyAsDouble(-46), Y.applyAsDouble(40), X.applyAsDouble(-44), Y.applyAsDouble(0), X.applyAsDouble(-22), Y.applyAsDouble(-30));
    hair.curveTo(X.applyAsDouble(-4), Y.applyAsDouble(-54), X.applyAsDouble(18), Y.applyAsDouble(-54), X.applyAsDouble(30), Y.applyAsDouble(-70));
    hair.closePath();
    // a round bun at the back, then the hair, then a light fringe over the forehead
    Ellipse2D bun = new Ellipse2D.Double(X.applyAsDouble(-112), Y.applyAsDouble(-92), 46 * s, 46 * s);
    g.setColor(new Color(84, 70, 62));
    g.fill(bun);
    g.setColor(hairInk);
    g.setStroke(fine);
    g.draw(bun);
    g.setColor(new Color(84, 70, 62));
    g.fill(hair);
    g.setColor(hairInk);
    g.draw(hair);
    Path2D fringe = new Path2D.Double();
    fringe.moveTo(X.applyAsDouble(30), Y.applyAsDouble(-70));
    fringe.curveTo(X.applyAsDouble(44), Y.applyAsDouble(-62), X.applyAsDouble(46), Y.applyAsDouble(-48), X.applyAsDouble(40), Y.applyAsDouble(-40));
    fringe.curveTo(X.applyAsDouble(34), Y.applyAsDouble(-52), X.applyAsDouble(20), Y.applyAsDouble(-58), X.applyAsDouble(8), Y.applyAsDouble(-56));
    fringe.closePath();
    g.setColor(new Color(84, 70, 62));
    g.fill(fringe);
    g.setColor(new Color(150, 132, 120));
    g.setStroke(hairline);
    g.draw(new CubicCurve2D.Double(X.applyAsDouble(-98), Y.applyAsDouble(-80), X.applyAsDouble(-90), Y.applyAsDouble(-86), X.applyAsDouble(-80), Y.applyAsDouble(-80), X.applyAsDouble(-76), Y.applyAsDouble(-70)));
    double[][] strands = {
      {22, -76, -10, -104, -60, -100, -80, -50}, {10, -64, -24, -90, -70, -76, -82, -20},
      {-8, -50, -46, -66, -78, -30, -74, 40}, {-24, -36, -56, -30, -70, 20, -56, 70}};
    g.setColor(new Color(150, 132, 120));
    for (double[] k : strands)
      g.draw(new CubicCurve2D.Double(X.applyAsDouble(k[0]), Y.applyAsDouble(k[1]), X.applyAsDouble(k[2]), Y.applyAsDouble(k[3]),
          X.applyAsDouble(k[4]), Y.applyAsDouble(k[5]), X.applyAsDouble(k[6]), Y.applyAsDouble(k[7])));
    // profile: forehead, brow, nose, lips, chin, jaw
    g.setColor(ink);
    g.setStroke(main);
    Path2D face = new Path2D.Double();
    face.moveTo(X.applyAsDouble(14), Y.applyAsDouble(-86));
    face.curveTo(X.applyAsDouble(34), Y.applyAsDouble(-80), X.applyAsDouble(46), Y.applyAsDouble(-56), X.applyAsDouble(48), Y.applyAsDouble(-28));
    face.quadTo(X.applyAsDouble(50), Y.applyAsDouble(-18), X.applyAsDouble(46), Y.applyAsDouble(-12));
    face.curveTo(X.applyAsDouble(52), Y.applyAsDouble(2), X.applyAsDouble(66), Y.applyAsDouble(14), X.applyAsDouble(71), Y.applyAsDouble(22));
    face.quadTo(X.applyAsDouble(74), Y.applyAsDouble(29), X.applyAsDouble(66), Y.applyAsDouble(30));
    face.quadTo(X.applyAsDouble(60), Y.applyAsDouble(31), X.applyAsDouble(55), Y.applyAsDouble(34));
    face.curveTo(X.applyAsDouble(55 + pout * 0.5), Y.applyAsDouble(38), X.applyAsDouble(60 + pout), Y.applyAsDouble(40), X.applyAsDouble(58 + pout), Y.applyAsDouble(45));
    face.quadTo(X.applyAsDouble(55 + pout), Y.applyAsDouble(48), X.applyAsDouble(52 + pout * 0.6), Y.applyAsDouble(49));
    g.draw(face);
    Path2D lower = new Path2D.Double();
    lower.moveTo(X.applyAsDouble(52 + pout * 0.6), Y.applyAsDouble(51 + drop));
    lower.quadTo(X.applyAsDouble(58 + pout), Y.applyAsDouble(53 + drop), X.applyAsDouble(56 + pout * 0.7), Y.applyAsDouble(59 + drop));
    lower.quadTo(X.applyAsDouble(53), Y.applyAsDouble(63 + drop), X.applyAsDouble(50), Y.applyAsDouble(66 + drop));
    lower.curveTo(X.applyAsDouble(56), Y.applyAsDouble(78 + drop), X.applyAsDouble(56), Y.applyAsDouble(92 + drop), X.applyAsDouble(40), Y.applyAsDouble(97 + drop * 0.9));
    lower.curveTo(X.applyAsDouble(20), Y.applyAsDouble(102 + drop * 0.8), X.applyAsDouble(-6), Y.applyAsDouble(90 + drop * 0.5), X.applyAsDouble(-20), Y.applyAsDouble(52));
    g.draw(lower);
    // open mouth: a dark gap between the lips
    if (drop > 1.2) {
      Path2D gap = new Path2D.Double();
      gap.moveTo(X.applyAsDouble(52 + pout * 0.6), Y.applyAsDouble(49));
      gap.quadTo(X.applyAsDouble(44), Y.applyAsDouble(50 + drop / 2), X.applyAsDouble(52 + pout * 0.6), Y.applyAsDouble(51 + drop));
      gap.quadTo(X.applyAsDouble(57 + pout), Y.applyAsDouble(50 + drop / 2), X.applyAsDouble(52 + pout * 0.6), Y.applyAsDouble(49));
      g.setColor(new Color(110, 54, 58));
      g.fill(gap);
      g.setColor(ink);
      g.setStroke(fine);
      g.draw(gap);
    } else if (open < 0.05f) { // resting: a small smile at the corner
      g.setStroke(fine);
      g.draw(new QuadCurve2D.Double(X.applyAsDouble(46), Y.applyAsDouble(48), X.applyAsDouble(48), Y.applyAsDouble(52), X.applyAsDouble(53), Y.applyAsDouble(50)));
    }
    // neck and shoulder
    g.setColor(ink);
    g.setStroke(main);
    g.draw(new CubicCurve2D.Double(X.applyAsDouble(28), Y.applyAsDouble(100 + drop * 0.6), X.applyAsDouble(26), Y.applyAsDouble(124), X.applyAsDouble(30), Y.applyAsDouble(140),
        X.applyAsDouble(50), Y.applyAsDouble(168)));
    g.draw(new CubicCurve2D.Double(X.applyAsDouble(-40), Y.applyAsDouble(76), X.applyAsDouble(-42), Y.applyAsDouble(110), X.applyAsDouble(-50), Y.applyAsDouble(140),
        X.applyAsDouble(-96), Y.applyAsDouble(168)));
    g.setStroke(hairline);
    g.setColor(soft);
    for (int i = 0; i < 5; i++) // light hatching under the jaw
      g.draw(new Line2D.Double(X.applyAsDouble(-4 + i * 7), Y.applyAsDouble(104 + i * 1.5), X.applyAsDouble(4 + i * 7), Y.applyAsDouble(116 + i * 1.5)));
    // ear
    g.setColor(ink);
    g.setStroke(fine);
    Path2D ear = new Path2D.Double();
    ear.moveTo(X.applyAsDouble(-16), Y.applyAsDouble(-6));
    ear.curveTo(X.applyAsDouble(-34), Y.applyAsDouble(-16), X.applyAsDouble(-40), Y.applyAsDouble(20), X.applyAsDouble(-22), Y.applyAsDouble(34));
    g.draw(ear);
    g.draw(new QuadCurve2D.Double(X.applyAsDouble(-20), Y.applyAsDouble(2), X.applyAsDouble(-30), Y.applyAsDouble(10), X.applyAsDouble(-22), Y.applyAsDouble(22)));
    // brow, eye and lashes
    double by = -30 - 6 * lift * open;
    g.setStroke(new BasicStroke((float) (2.2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.draw(new QuadCurve2D.Double(X.applyAsDouble(18), Y.applyAsDouble(by + 2), X.applyAsDouble(30), Y.applyAsDouble(by - 5), X.applyAsDouble(42), Y.applyAsDouble(by + 1)));
    g.setStroke(fine);
    if (open > 0.3f) { // eyes softly closed while singing
      g.draw(new QuadCurve2D.Double(X.applyAsDouble(22), Y.applyAsDouble(-10), X.applyAsDouble(32), Y.applyAsDouble(-4), X.applyAsDouble(40), Y.applyAsDouble(-10)));
      for (int i = 0; i < 3; i++)
        g.draw(new Line2D.Double(X.applyAsDouble(26 + i * 5), Y.applyAsDouble(-6.5 + (i == 1 ? 0.8 : 0)), X.applyAsDouble(24 + i * 5), Y.applyAsDouble(-1)));
    } else {
      g.draw(new QuadCurve2D.Double(X.applyAsDouble(22), Y.applyAsDouble(-9), X.applyAsDouble(32), Y.applyAsDouble(-16), X.applyAsDouble(40), Y.applyAsDouble(-10)));
      g.draw(new QuadCurve2D.Double(X.applyAsDouble(24), Y.applyAsDouble(-7), X.applyAsDouble(32), Y.applyAsDouble(-3), X.applyAsDouble(39), Y.applyAsDouble(-8)));
      g.fill(new Ellipse2D.Double(X.applyAsDouble(33), Y.applyAsDouble(-12), 5 * s, 6 * s));
      g.draw(new Line2D.Double(X.applyAsDouble(39), Y.applyAsDouble(-11), X.applyAsDouble(43), Y.applyAsDouble(-14)));
    }
    // nostril and a friendly blush
    g.draw(new QuadCurve2D.Double(X.applyAsDouble(58), Y.applyAsDouble(26), X.applyAsDouble(56), Y.applyAsDouble(30), X.applyAsDouble(61), Y.applyAsDouble(30)));
    g.setColor(new Color(232, 150, 140, 70));
    g.fill(new Ellipse2D.Double(X.applyAsDouble(16), Y.applyAsDouble(14), 26 * s, 13 * s));
    // sound waves travel forward toward the ladder
    if (open > 0.05f) {
      double mx = X.applyAsDouble(64 + pout), my = Y.applyAsDouble(50 + drop / 2);
      for (int k = 0; k < 3; k++) {
        float t = (phase + k / 3f) % 1f;
        double r = (16 + 90 * t) * s;
        g.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), (int) (180 * (1 - t) * open)));
        g.setStroke(new BasicStroke((float) (2.2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(mx - r, my - r, 2 * r, 2 * r, -40, 80, Arc2D.OPEN));
      }
    }
    // caption
    g.setColor(Theme.INK);
    g.setFont(Theme.font(14, true));
    String now = shown < 0 ? "사다리를 눌러 불러 보세요" : NoteCanvas.noteName(shown) + " · " + SOLFEGE[Math.floorMod(shown, 12)];
    centered(g, "보컬 " + SOUNDS[sound] + "  ·  " + now, faceX(), 66);
    g.setFont(Theme.font(10, false));
    g.setColor(Theme.MUTED);
    g.drawString("Vocal: Chiaki", 20, getHeight() - 14);
  }

  /** Mouth shapes: 아 tall and open, 우 small and round, 뚜 / 두 a quick pop that settles. */
  static void paintMouth(Graphics2D g, double x, double y, double s, int sound, float open, Color ink) {
    double ow, oh;
    switch (sound) {
      case 0 -> { ow = 30; oh = 34; }
      case 1 -> { ow = 16; oh = 18; }
      default -> { ow = 22; oh = 22; }
    }
    if (open < 0.04f) {
      g.setColor(ink);
      g.setStroke(new BasicStroke((float) (2.2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(new QuadCurve2D.Double(x - 14 * s, y, x, y + 5 * s, x + 14 * s, y));
      return;
    }
    double w = (8 + (ow - 8) * open) * s, h = (4 + (oh - 4) * open) * s;
    Shape mouth = new Ellipse2D.Double(x - w / 2, y - h / 2, w, h);
    g.setColor(new Color(120, 52, 58));
    g.fill(mouth);
    if (sound == 0 && open > 0.5f) { // tongue
      g.setColor(new Color(214, 110, 116));
      g.fill(new Ellipse2D.Double(x - w * 0.3, y + h * 0.05, w * 0.6, h * 0.4));
    }
    g.setColor(new Color(198, 104, 110));
    g.setStroke(new BasicStroke((float) (2.6 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.draw(mouth);
  }

  private void paintLadder(Graphics2D g) {
    Rectangle l = ladder();
    g.setColor(new Color(36, 34, 32));
    g.fillRoundRect(l.x - 8, l.y - 8, l.width + 16, l.height + 16, 18, 18);
    for (int i = 0; i < 13; i++) {
      int p = base + i;
      Rectangle r = rung(i, l);
      boolean sharp = SOLFEGE[Math.floorMod(p, 12)].endsWith("#"), on = sounding(p), out = p < low || p > high;
      int inset = sharp ? r.width / 6 : 0;
      g.setPaint(new GradientPaint(r.x, 0, on ? Theme.ACCENT_LIGHT : sharp ? new Color(70, 68, 66) : new Color(104, 100, 96),
          r.x + r.width, 0, on ? Theme.ACCENT : sharp ? new Color(48, 46, 44) : new Color(72, 68, 64)));
      g.fillRoundRect(r.x + inset, r.y, r.width - inset, r.height, 9, 9);
      g.setColor(out ? new Color(140, 136, 130) : on ? Theme.ACCENT_INK : new Color(238, 232, 222));
      g.setFont(Theme.font(12, true));
      g.drawString(SOLFEGE[Math.floorMod(p, 12)], r.x + inset + 10, r.y + r.height / 2 + 5);
      g.setFont(Theme.font(10, false));
      String key = shortcut(p), label = key.isEmpty() ? NoteCanvas.noteName(p) : key + " · " + NoteCanvas.noteName(p);
      g.drawString(label, r.x + r.width - g.getFontMetrics().stringWidth(label) - 10, r.y + r.height / 2 + 4);
    }
  }

  private void paintChip(Graphics2D g, int i) {
    Rectangle r = chip(i);
    boolean on = PROGRAMS[i] == program;
    g.setColor(on ? Theme.ACCENT_LIGHT : new Color(250, 248, 244));
    g.fillRoundRect(r.x, r.y, r.width, r.height, 18, 18);
    g.setColor(on ? Theme.ACCENT_DEEP : new Color(0, 0, 0, 40));
    g.setStroke(new BasicStroke(on ? 2f : 1f));
    g.drawRoundRect(r.x, r.y, r.width, r.height, 18, 18);
    paintMouth(g, r.x + 22, r.y + r.height / 2.0, 0.6, i, 0.85f, new Color(58, 54, 50));
    g.setColor(on ? Theme.ACCENT_INK : Theme.INK);
    g.setFont(Theme.font(14, true));
    g.drawString(SOUNDS[i], r.x + 44, r.y + r.height / 2 + 6);
    g.setFont(Theme.font(9, false));
    g.setColor(Theme.MUTED);
    g.drawString(String.valueOf(i + 1), r.x + r.width - 11, r.y + 12);
  }
}
