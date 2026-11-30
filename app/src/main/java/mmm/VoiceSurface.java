package mmm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The 보컬 instrument: a little singing microphone and a voice ladder beside it. Press a rung (or
 * A–K, W E T Y U) and it sings that pitch with the chosen sound — 아, 우, 뚜 or 두 — picked at the
 * left or with the keys 1 2 3 4.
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
      if (target == 0f && open == 0f) { // settled: stop drawing frames until the next note
        ((javax.swing.Timer) e.getSource()).stop();
        repaint();
        return;
      }
      open += (target - open) * (target > open ? 0.45f : 0.22f);
      if (Math.abs(target - open) < 0.002f) open = target;
      if (playing()) phase = (phase + 0.016f) % 1f;
      repaint();
    });
  }

  private void wake() { if (isDisplayable() && !motion.isRunning()) motion.start(); }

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
    if (played) { attack = System.nanoTime(); wake(); }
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
      wake();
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
   * The singer is a retro ribbon microphone with a calm face on its grille. While it sings its eyes
   * close, its mouth takes the shape of the sound (아 wide, 우 small and round, 뚜 / 두 a quick
   * pop), it rises a little on high notes and sound waves travel toward the ladder.
   */
  private void paintSinger(Graphics2D g) {
    double s = Math.min(1.35, Math.max(0.7, (getHeight() - 110) / 240.0));
    int sound = soundIndex();
    float lift = shown < 0 ? 0 : (float) Math.max(-1, Math.min(1, (shown - 66) / 14.0));
    double cx = faceX(), cy = (getHeight() - 60) / 2.0 + 18 - 8 * s * lift * open;
    double popAge = (System.nanoTime() - attack) / 1e9;
    double pop = sound >= 2 ? Math.max(0.55, 1 - popAge * 2.2) : 1;
    Color ink = new Color(44, 40, 38);
    if (open > 0.02f) {
      g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) (160 * s), new float[] {0f, 1f},
          new Color[] {new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), (int) (52 * open)), new Color(255, 255, 255, 0)}));
      g.fill(new Ellipse2D.Double(cx - 160 * s, cy - 160 * s, 320 * s, 320 * s));
    }
    // stand: yoke, stem and base (the stand stays put while the head rises)
    double standY = (getHeight() - 60) / 2.0 + 18;
    g.setColor(new Color(60, 58, 64));
    g.setStroke(new BasicStroke((float) (8 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.draw(new Line2D.Double(cx, standY + 92 * s, cx, standY + 140 * s));
    g.fill(new RoundRectangle2D.Double(cx - 48 * s, standY + 136 * s, 96 * s, 14 * s, 12 * s, 12 * s));
    g.draw(new Arc2D.Double(cx - 86 * s, standY - 40 * s, 172 * s, 150 * s, 200, 140, Arc2D.OPEN));
    // body with its grille
    RoundRectangle2D body = new RoundRectangle2D.Double(cx - 62 * s, cy - 96 * s, 124 * s, 178 * s, 62 * s, 62 * s);
    g.setPaint(new GradientPaint((float) (cx - 62 * s), 0, new Color(234, 232, 238), (float) (cx + 62 * s), 0, new Color(176, 176, 190)));
    g.fill(body);
    Shape clip = g.getClip();
    g.clip(body);
    g.setColor(new Color(128, 128, 140));
    g.setStroke(new BasicStroke((float) (1.3 * s)));
    for (double y = cy - 96 * s; y < cy + 82 * s; y += 9 * s) g.draw(new Line2D.Double(cx - 62 * s, y, cx + 62 * s, y));
    g.setColor(new Color(255, 255, 255, 70));
    g.fill(new RoundRectangle2D.Double(cx - 50 * s, cy - 88 * s, 18 * s, 150 * s, 18 * s, 18 * s));
    g.setClip(clip);
    g.setColor(new Color(90, 90, 102));
    g.setStroke(new BasicStroke((float) (3 * s)));
    g.draw(body);
    g.setColor(new Color(196, 96, 90));
    g.fill(new RoundRectangle2D.Double(cx - 64 * s, cy + 20 * s, 128 * s, 14 * s, 8 * s, 8 * s));
    // face: eyes, blush and the mouth for the chosen sound
    g.setColor(ink);
    g.setStroke(new BasicStroke((float) (3.2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    double ey = cy - 36 * s;
    if (open > 0.3f) {
      g.draw(new Arc2D.Double(cx - 34 * s, ey, 22 * s, 14 * s, 200, 140, Arc2D.OPEN));
      g.draw(new Arc2D.Double(cx + 12 * s, ey, 22 * s, 14 * s, 200, 140, Arc2D.OPEN));
    } else {
      g.fill(new Ellipse2D.Double(cx - 28 * s, ey, 9 * s, 11 * s));
      g.fill(new Ellipse2D.Double(cx + 19 * s, ey, 9 * s, 11 * s));
    }
    g.setColor(new Color(236, 160, 150, 120));
    g.fill(new Ellipse2D.Double(cx - 50 * s, cy - 16 * s, 20 * s, 11 * s));
    g.fill(new Ellipse2D.Double(cx + 30 * s, cy - 16 * s, 20 * s, 11 * s));
    if (open < 0.05f) {
      g.setColor(ink);
      g.setStroke(new BasicStroke((float) (3.2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(new QuadCurve2D.Double(cx - 12 * s, cy - 8 * s, cx, cy + 2 * s, cx + 12 * s, cy - 8 * s));
    } else {
      double mw = (sound == 0 ? 30 : sound == 1 ? 16 : 24) * open * pop * s, mh = (sound == 0 ? 32 : sound == 1 ? 18 : 24) * open * pop * s;
      mw = Math.max(mw, 6 * s);
      mh = Math.max(mh, 5 * s);
      g.setColor(new Color(110, 50, 56));
      g.fill(new Ellipse2D.Double(cx - mw / 2, cy - 2 * s - mh / 2 + 6 * s, mw, mh));
      if (sound == 0 && open > 0.6f) {
        g.setColor(new Color(214, 110, 116));
        g.fill(new Ellipse2D.Double(cx - mw * 0.3, cy + 4 * s + mh * 0.05, mw * 0.6, mh * 0.35));
      }
    }
    // sound waves toward the ladder
    if (open > 0.05f) {
      double mx = cx + 40 * s, my = cy - 2 * s;
      for (int k = 0; k < 3; k++) {
        float t = (phase + k / 3f) % 1f;
        double r = (70 + 70 * t) * s;
        g.setColor(new Color(Theme.ACCENT.getRed(), Theme.ACCENT.getGreen(), Theme.ACCENT.getBlue(), (int) (180 * (1 - t) * open)));
        g.setStroke(new BasicStroke((float) (3 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(mx - r, my - r, 2 * r, 2 * r, -35, 70, Arc2D.OPEN));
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
