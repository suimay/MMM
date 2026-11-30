package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

/**
 * Picture of the instrument above the keys for flute, trumpet, violin, electric piano and synth.
 * It follows the last note played and shows how a player makes that note: the flute keys that
 * are closed, the trumpet valves that are pressed, or the violin string and finger. Fingerings
 * follow standard beginner charts (flute basic chart B3–C#6, B-flat trumpet written F#3–C6,
 * violin first position G3–B5).
 */
public final class InstrumentView extends JComponent {
  public static final int VIOLIN = 40, TRUMPET = 56, FLUTE = 73, HARP = 46, CONTRABASS = 43;

  public static boolean supports(int program) {
    return program == VIOLIN || program == TRUMPET || program == FLUTE || program == HARP || program == CONTRABASS;
  }

  // ---- harp --------------------------------------------------------------------------------
  public static final int HARP_LOW = 48, HARP_HIGH = 84; // drawn strings C3–C6 (a concert harp reaches further)
  private static final int[] NATURAL = {0, 0, 2, 2, 4, 5, 5, 7, 7, 9, 9, 11};
  private static final String[] LETTER = {"C", "C", "D", "D", "E", "F", "F", "G", "G", "A", "A", "B"};

  /** The natural string a pitch is played on; sharps use the string below with its pedal down. */
  public static int harpString(int pitch) { return pitch - Math.floorMod(pitch, 12) + NATURAL[Math.floorMod(pitch, 12)]; }

  /** Pedal for a pitch: "" for natural, otherwise the letter whose pedal goes to sharp. */
  public static String harpPedal(int pitch) {
    int pc = Math.floorMod(pitch, 12);
    return NATURAL[pc] == pc ? "" : LETTER[pc];
  }

  /** C strings are red and F strings dark blue on concert and lever harps; the rest are plain. */
  public static Color harpStringColor(int naturalPitch) {
    int pc = Math.floorMod(naturalPitch, 12);
    return pc == 0 ? new Color(200, 44, 40) : pc == 5 ? new Color(36, 50, 120) : new Color(178, 164, 136);
  }

  // ---- contrabass --------------------------------------------------------------------------
  public static final int[] BASS_STRINGS = {28, 33, 38, 43}; // E1 A1 D2 G2
  private static final String[] BASS_NAMES = {"E", "A", "D", "G"};

  /** {string, semitones above open}: the highest string reaching the note within four semitones (G up to seven). */
  public static int[] contrabassPlace(int pitch) {
    for (int s = BASS_STRINGS.length - 1; s >= 0; s--) {
      int offset = pitch - BASS_STRINGS[s];
      if (offset >= 0 && (offset <= 4 || (s == 3 && offset <= 7))) return new int[] {s, offset};
    }
    return null;
  }

  // ---- flute -------------------------------------------------------------------------------
  public enum FluteKey { THUMB, L1, L2, L3, G_SHARP, R1, R2, R3, E_FLAT, FOOT_C_SHARP, FOOT_C, FOOT_B }

  private static final Map<Integer, EnumSet<FluteKey>> FLUTE_CHART = new HashMap<>();

  private static void flute(int pitch, FluteKey... keys) {
    FLUTE_CHART.put(pitch, keys.length == 0 ? EnumSet.noneOf(FluteKey.class) : EnumSet.copyOf(Arrays.asList(keys)));
  }

  static {
    FluteKey T = FluteKey.THUMB, L1 = FluteKey.L1, L2 = FluteKey.L2, L3 = FluteKey.L3, GS = FluteKey.G_SHARP,
        R1 = FluteKey.R1, R2 = FluteKey.R2, R3 = FluteKey.R3, EB = FluteKey.E_FLAT;
    flute(59, T, L1, L2, L3, R1, R2, R3, FluteKey.FOOT_B);      // B3
    flute(60, T, L1, L2, L3, R1, R2, R3, FluteKey.FOOT_C);      // C4
    flute(61, T, L1, L2, L3, R1, R2, R3, FluteKey.FOOT_C_SHARP); // C#4
    flute(62, T, L1, L2, L3, R1, R2, R3);                        // D4
    flute(63, T, L1, L2, L3, R1, R2, R3, EB);                    // D#4
    flute(64, T, L1, L2, L3, R1, R2, EB);                        // E4
    flute(65, T, L1, L2, L3, R1, EB);                            // F4
    flute(66, T, L1, L2, L3, R3, EB);                            // F#4
    flute(67, T, L1, L2, L3, EB);                                // G4
    flute(68, T, L1, L2, L3, GS, EB);                            // G#4
    flute(69, T, L1, L2, EB);                                    // A4
    flute(70, T, L1, R1, EB);                                    // A#4
    flute(71, T, L1, EB);                                        // B4
    flute(72, L1, EB);                                           // C5
    flute(73, EB);                                               // C#5
    flute(74, T, L2, L3, R1, R2, R3);                            // D5
    flute(75, T, L2, L3, R1, R2, R3, EB);                        // D#5
    // E5–C#6 use the same fingering as the octave below, played with faster air.
    for (int p = 76; p <= 85; p++) FLUTE_CHART.put(p, EnumSet.copyOf(FLUTE_CHART.get(p - 12)));
  }

  public static Set<FluteKey> fluteFingering(int pitch) {
    EnumSet<FluteKey> keys = FLUTE_CHART.get(pitch);
    return keys == null ? null : Collections.unmodifiableSet(keys);
  }

  // ---- trumpet -----------------------------------------------------------------------------
  /** Valves for each written note F#3 (54) to C6 (84); the B-flat trumpet sounds a whole step lower. */
  private static final String[] TRUMPET_VALVES = {
    "123", "13", "23", "12", "1", "2", // F#3 G3 G#3 A3 A#3 B3
    "0", "123", "13", "23", "12", "1", "2", // C4 C#4 D4 D#4 E4 F4 F#4
    "0", "23", "12", "1", "2", // G4 G#4 A4 A#4 B4
    "0", "12", "1", "2", "0", "1", "2", // C5 C#5 D5 D#5 E5 F5 F#5
    "0", "23", "12", "1", "2", "0" // G5 G#5 A5 A#5 B5 C6
  };

  public static int trumpetWritten(int concert) { return concert + 2; }

  /** Valves to press for a concert pitch, e.g. "13"; "0" means open; null when out of range. */
  public static String trumpetValves(int concert) {
    int written = trumpetWritten(concert);
    return written < 54 || written > 84 ? null : TRUMPET_VALVES[written - 54];
  }

  // ---- violin ------------------------------------------------------------------------------
  public static final int[] VIOLIN_STRINGS = {55, 62, 69, 76}; // G3 D4 A4 E5
  private static final String[] VIOLIN_NAMES = {"G", "D", "A", "E"};

  /** {string index, semitones above the open string} in first position, or null when out of range. */
  public static int[] violinPlace(int pitch) {
    for (int s = VIOLIN_STRINGS.length - 1; s >= 0; s--) {
      int offset = pitch - VIOLIN_STRINGS[s];
      if (offset >= 0 && (offset <= 6 || (s == 3 && offset == 7))) return new int[] {s, offset};
    }
    return null;
  }

  /** Finger for a semitone offset in first position: open, low 1, 1, low 2, high 2, 3, high 3, 4. */
  public static String violinFinger(int offset) {
    return new String[] {"개방현", "낮은 1번", "1번", "낮은 2번", "높은 2번", "3번", "높은 3번", "4번"}[offset];
  }

  private static int violinFingerNumber(int offset) {
    return new int[] {0, 1, 1, 2, 2, 3, 3, 4}[offset];
  }

  // ---- state -------------------------------------------------------------------------------
  private int program;
  private int pitch = -1;
  private final Set<Integer> held = new LinkedHashSet<>();

  public InstrumentView() {
    setPreferredSize(new Dimension(800, 150));
    setOpaque(false);
  }

  public void setProgram(int program) {
    this.program = program;
    held.clear();
    pitch = -1;
    setVisible(supports(program));
    repaint();
  }

  public void press(int p) {
    held.add(p);
    pitch = p;
    repaint();
  }

  public void release(int p) {
    held.remove(p);
    repaint();
  }

  public int shownPitch() { return pitch; }

  /** Caption for any supported instrument and note, used by the playing surfaces. */
  public String captionFor(int program, int pitch) {
    this.program = program;
    this.pitch = pitch;
    return caption();
  }

  public String caption() {
    if (pitch < 0) return switch (program) {
      case FLUTE -> "음을 누르면 플루트 운지가 보여요";
      case TRUMPET -> "음을 누르면 눌러야 할 밸브가 보여요";
      case VIOLIN -> "음을 누르면 줄과 손가락 위치가 보여요";
      case HARP -> "음을 누르면 뜯는 줄과 페달이 보여요 · 빨간 줄 = C, 파란 줄 = F";
      default -> "음을 누르면 줄과 자리가 보여요 · 악보는 실제 소리보다 한 옥타브 높게 적어요";
    };
    String name = NoteCanvas.noteName(pitch);
    return switch (program) {
      case FLUTE -> {
        Set<FluteKey> keys = fluteFingering(pitch);
        yield keys == null ? name + " · 플루트 기본 운지표(B3–C#6) 밖의 음이에요" : name + " · " + describe(keys)
            + (pitch >= 76 ? " · 아래 옥타브와 같은 운지, 더 빠른 숨" : "");
      }
      case TRUMPET -> {
        String v = trumpetValves(pitch);
        String written = NoteCanvas.noteName(trumpetWritten(pitch));
        yield v == null ? name + " · 트럼펫 음역(실음 E3–Bb5) 밖의 음이에요"
            : "실제 소리 " + name + " · 악보에는 " + written + " · " + (v.equals("0") ? "밸브 안 누름(개방)" : String.join("·", v.split("")) + "번 밸브");
      }
      case VIOLIN -> {
        int[] place = violinPlace(pitch);
        yield place == null ? name + " · 1포지션(G3–B5) 밖의 음이에요"
            : name + " · " + VIOLIN_NAMES[place[0]] + "줄 " + violinFinger(place[1]) + (place[1] == 0 ? "" : " 손가락");
      }
      case HARP -> {
        if (pitch < HARP_LOW || pitch > HARP_HIGH + 1) yield name + " · 그림의 줄(C3–C6) 밖이에요 · 실제 하프는 더 넓어요";
        String pedal = harpPedal(pitch);
        yield name + " · " + NoteCanvas.noteName(harpString(pitch)) + " 줄" + (pedal.isEmpty() ? "" : " · " + pedal + " 페달을 내려 반음 올림(#)");
      }
      default -> {
        int[] place = contrabassPlace(pitch);
        yield place == null ? name + " · 콘트라베이스 낮은 자리(E1–D3) 밖이에요"
            : name + " · " + BASS_NAMES[place[0]] + "줄 " + (place[1] == 0 ? "개방현" : "너트에서 반음 " + place[1] + "칸") + " · 악보에는 한 옥타브 위 " + NoteCanvas.noteName(pitch + 12);
      }
    };
  }

  static String describe(Set<FluteKey> keys) {
    List<String> left = new ArrayList<>(), right = new ArrayList<>();
    if (keys.contains(FluteKey.THUMB)) left.add("엄지");
    if (keys.contains(FluteKey.L1)) left.add("1");
    if (keys.contains(FluteKey.L2)) left.add("2");
    if (keys.contains(FluteKey.L3)) left.add("3");
    if (keys.contains(FluteKey.G_SHARP)) left.add("G#키");
    if (keys.contains(FluteKey.R1)) right.add("1");
    if (keys.contains(FluteKey.R2)) right.add("2");
    if (keys.contains(FluteKey.R3)) right.add("3");
    if (keys.contains(FluteKey.E_FLAT)) right.add("Eb키");
    if (keys.contains(FluteKey.FOOT_C)) right.add("C 발키");
    if (keys.contains(FluteKey.FOOT_C_SHARP)) right.add("C# 발키");
    if (keys.contains(FluteKey.FOOT_B)) right.add("B 발키");
    return "왼손 " + (left.isEmpty() ? "모두 뗌" : String.join(" ", left)) + " / 오른손 " + (right.isEmpty() ? "모두 뗌" : String.join(" ", right));
  }

  // ---- drawing -----------------------------------------------------------------------------
  @Override
  protected void paintComponent(Graphics raw) {
    Graphics2D g = (Graphics2D) raw.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    int w = getWidth(), h = getHeight();
    Theme.surface(g, 0, 0, w - 1, h - 1, 16, false, false);
    int captionY = h - 12;
    Rectangle area = new Rectangle(18, 10, w - 36, h - 38);
    switch (program) {
      case FLUTE -> drawFlute(g, area);
      case TRUMPET -> drawTrumpet(g, area);
      case VIOLIN -> drawViolin(g, area);
      case HARP -> drawHarp(g, area);
      default -> drawContrabass(g, area);
    }
    g.setColor(Theme.INK);
    g.setFont(Theme.font(13, true));
    g.drawString(caption(), 20, captionY);
    g.dispose();
  }

  private void key(Graphics2D g, double cx, double cy, double r, boolean closed, String label) {
    Ellipse2D shape = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
    g.setColor(new Color(0, 0, 0, 50));
    g.fill(new Ellipse2D.Double(cx - r + 1, cy - r + 2, 2 * r, 2 * r));
    g.setPaint(new GradientPaint((float) cx, (float) (cy - r), new Color(238, 240, 242), (float) cx, (float) (cy + r), new Color(176, 180, 186)));
    g.fill(shape);
    if (closed) {
      g.setColor(Theme.ACCENT_DEEP);
      g.fill(new Ellipse2D.Double(cx - r + 3, cy - r + 3, 2 * r - 6, 2 * r - 6));
    }
    g.setColor(new Color(110, 114, 120));
    g.setStroke(new BasicStroke(1.4f));
    g.draw(shape);
    if (label != null) {
      g.setFont(Theme.font(10, true));
      g.setColor(Theme.MUTED);
      FontMetrics m = g.getFontMetrics();
      g.drawString(label, (float) (cx - m.stringWidth(label) / 2.0), (float) (cy + r + 13));
    }
  }

  private void drawFlute(Graphics2D g, Rectangle a) {
    Set<FluteKey> keys = pitch < 0 ? Set.of() : Optional.ofNullable(fluteFingering(pitch)).orElse(Set.of());
    int y = a.y + a.height / 2 - 8, tube = 22;
    // tube: head joint with lip plate, body, foot joint
    g.setPaint(new GradientPaint(0, y - tube / 2f, new Color(232, 234, 237), 0, y + tube / 2f, new Color(150, 154, 160)));
    g.fill(new RoundRectangle2D.Double(a.x, y - tube / 2.0, a.width, tube, tube, tube));
    g.setColor(new Color(120, 124, 130));
    g.draw(new RoundRectangle2D.Double(a.x, y - tube / 2.0, a.width, tube, tube, tube));
    g.setColor(new Color(200, 204, 208));
    g.fill(new RoundRectangle2D.Double(a.x + 40, y - 16, 34, 14, 10, 10)); // lip plate
    g.setColor(new Color(60, 60, 64));
    g.fill(new Ellipse2D.Double(a.x + 51, y - 13, 12, 7)); // embouchure hole
    for (double j : new double[] {0.17, 0.80}) {
      int x = (int) (a.x + a.width * j);
      g.setColor(new Color(120, 124, 130));
      g.drawLine(x, y - tube / 2, x, y + tube / 2);
    }
    double left = a.x + a.width * 0.24, step = a.width * 0.065, r = 11;
    g.setFont(Theme.font(11, true));
    g.setColor(Theme.MUTED);
    g.drawString("왼손", (int) left, a.y + 8);
    g.drawString("오른손", (int) (left + step * 4.6), a.y + 8);
    key(g, left - step * 0.9, y + 22, 8, keys.contains(FluteKey.THUMB), "엄지");
    key(g, left, y, r, keys.contains(FluteKey.L1), "1");
    key(g, left + step, y, r, keys.contains(FluteKey.L2), "2");
    key(g, left + step * 2, y, r, keys.contains(FluteKey.L3), "3");
    key(g, left + step * 2.8, y - 18, 7, keys.contains(FluteKey.G_SHARP), "G#");
    key(g, left + step * 4.6, y, r, keys.contains(FluteKey.R1), "1");
    key(g, left + step * 5.6, y, r, keys.contains(FluteKey.R2), "2");
    key(g, left + step * 6.6, y, r, keys.contains(FluteKey.R3), "3");
    key(g, left + step * 7.5, y + 18, 7, keys.contains(FluteKey.E_FLAT), "Eb");
    double foot = a.x + a.width * 0.86;
    key(g, foot, y + 16, 7, keys.contains(FluteKey.FOOT_C_SHARP), "C#");
    key(g, foot + 26, y + 16, 7, keys.contains(FluteKey.FOOT_C), "C");
    key(g, foot + 52, y + 16, 7, keys.contains(FluteKey.FOOT_B), "B");
  }

  private void drawTrumpet(Graphics2D g, Rectangle a) {
    String valves = pitch < 0 ? "" : Optional.ofNullable(trumpetValves(pitch)).orElse("");
    int y = a.y + a.height / 2 + 6;
    Color brass = new Color(214, 172, 82), brassDark = new Color(150, 112, 38);
    g.setStroke(new BasicStroke(9, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(brassDark);
    // mouthpiece pipe and the main loop
    g.draw(new Line2D.Double(a.x + 30, y - 10, a.x + a.width * 0.62, y - 10));
    g.draw(new RoundRectangle2D.Double(a.x + a.width * 0.28, y - 10, a.width * 0.40, 42, 40, 40));
    g.setStroke(new BasicStroke(7, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(brass);
    g.draw(new Line2D.Double(a.x + 30, y - 10, a.x + a.width * 0.62, y - 10));
    g.draw(new RoundRectangle2D.Double(a.x + a.width * 0.28, y - 10, a.width * 0.40, 42, 40, 40));
    // mouthpiece
    g.setColor(new Color(200, 202, 206));
    g.fill(new RoundRectangle2D.Double(a.x + 6, y - 17, 30, 14, 8, 8));
    // bell
    double bx = a.x + a.width * 0.62;
    Path2D bell = new Path2D.Double();
    bell.moveTo(bx, y - 14);
    bell.curveTo(bx + 90, y - 16, bx + 150, y - 40, a.x + a.width - 4, y - 52);
    bell.lineTo(a.x + a.width - 4, y + 32);
    bell.curveTo(bx + 150, y + 20, bx + 90, y - 4, bx, y - 6);
    bell.closePath();
    g.setPaint(new GradientPaint((float) bx, 0, brass, (float) (a.x + a.width), 0, new Color(240, 206, 120)));
    g.fill(bell);
    g.setColor(brassDark);
    g.setStroke(new BasicStroke(1.5f));
    g.draw(bell);
    // three piston valves
    double vx = a.x + a.width * 0.36, gap = a.width * 0.075;
    for (int i = 0; i < 3; i++) {
      boolean down = valves.contains(Integer.toString(i + 1));
      double cx = vx + i * gap;
      g.setPaint(new GradientPaint((float) (cx - 13), 0, new Color(230, 196, 110), (float) (cx + 13), 0, brassDark));
      g.fill(new RoundRectangle2D.Double(cx - 13, y - 34, 26, 64, 8, 8));
      double cap = down ? y - 40 : y - 58;
      g.setColor(new Color(170, 172, 176));
      g.fill(new Rectangle2D.Double(cx - 3, cap + 8, 6, y - 34 - cap - 8));
      g.setColor(down ? Theme.ACCENT_DEEP : new Color(236, 232, 224));
      g.fill(new Ellipse2D.Double(cx - 12, cap, 24, 12));
      g.setColor(new Color(90, 80, 60));
      g.draw(new Ellipse2D.Double(cx - 12, cap, 24, 12));
      g.setFont(Theme.font(12, true));
      g.setColor(down ? Theme.ACCENT_INK : Theme.INK);
      g.drawString(Integer.toString(i + 1), (float) (cx - 4), (float) (y + 46));
    }
  }

  private void drawViolin(Graphics2D g, Rectangle a) {
    int[] place = pitch < 0 ? null : violinPlace(pitch);
    double nut = a.x + 30, end = a.x + a.width * 0.62, top = a.y + 14, bottom = a.y + a.height - 10;
    // body with f-holes and bridge
    double bx = end - 10, bw = a.x + a.width - bx - 4;
    double bodyTop = top - 14, bodyH = bottom - top + 28, mid = bodyTop + bodyH / 2;
    Area body = new Area(new Ellipse2D.Double(bx, bodyTop + bodyH * 0.06, bw * 0.46, bodyH * 0.88)); // upper bout
    body.add(new Area(new Ellipse2D.Double(bx + bw * 0.42, bodyTop, bw * 0.58, bodyH)));              // lower bout
    body.add(new Area(new Rectangle2D.Double(bx + bw * 0.2, mid - bodyH * 0.32, bw * 0.5, bodyH * 0.64)));
    body.subtract(new Area(new Ellipse2D.Double(bx + bw * 0.34, bodyTop - bodyH * 0.08, bw * 0.16, bodyH * 0.26))); // C-bouts
    body.subtract(new Area(new Ellipse2D.Double(bx + bw * 0.34, bodyTop + bodyH * 0.82, bw * 0.16, bodyH * 0.26)));
    g.setPaint(new GradientPaint((float) bx, (float) top, new Color(196, 110, 48), (float) (bx + bw), (float) bottom, new Color(120, 54, 22)));
    g.fill(body);
    g.setColor(new Color(80, 34, 12));
    g.setStroke(new BasicStroke(1.5f));
    g.draw(body);
    g.setColor(new Color(60, 26, 10));
    g.setStroke(new BasicStroke(2.5f));
    double fx = bx + bw * 0.55;
    g.draw(new Arc2D.Double(fx - 12, top + 2, 20, (bottom - top) / 2.0, 90, 180, Arc2D.OPEN));
    g.draw(new Arc2D.Double(fx + 30, top + 2, 20, (bottom - top) / 2.0, 270, 180, Arc2D.OPEN));
    g.setColor(new Color(236, 214, 176));
    g.fill(new Rectangle2D.Double(fx + 14, top - 2, 7, bottom - top + 4)); // bridge
    // chin rest and tailpiece (black), scroll and pegs at the far left
    g.setColor(new Color(26, 24, 22));
    double tm = (top + bottom) / 2;
    Path2D tail = new Path2D.Double(); // tailpiece: narrow at the end pin, wide at the bridge side
    tail.moveTo(fx + 34, tm - (bottom - top) * 0.36);
    tail.lineTo(fx + 34 + bw * 0.22, tm - 7);
    tail.lineTo(fx + 34 + bw * 0.22, tm + 7);
    tail.lineTo(fx + 34, tm + (bottom - top) * 0.36);
    tail.closePath();
    g.fill(tail);
    g.fill(new Ellipse2D.Double(bx + bw * 0.86, tm + (bottom - top) * 0.18, bw * 0.12, (bottom - top) * 0.34)); // chin rest
    g.setColor(new Color(150, 70, 30));
    g.fill(new Ellipse2D.Double(a.x + 2, (top + bottom) / 2 - 12, 24, 24));
    g.setColor(new Color(110, 48, 20));
    g.draw(new Arc2D.Double(a.x + 7, (top + bottom) / 2 - 7, 14, 14, 0, 270, Arc2D.OPEN));
    g.setColor(new Color(26, 24, 22));
    for (int i = 0; i < 4; i++) g.fill(new RoundRectangle2D.Double(a.x + 26 + (i % 2) * 2, top - 8 + i * (bottom - top) / 3.0, 8, 14, 4, 4));
    // fingerboard
    g.setColor(new Color(28, 24, 22));
    g.fill(new RoundRectangle2D.Double(nut - 6, top - 6, end - nut + 30, bottom - top + 12, 10, 10));
    g.setColor(new Color(236, 230, 214));
    g.fill(new Rectangle2D.Double(nut - 4, top - 6, 5, bottom - top + 12));
    // finger tapes at 1, high 2, 3, 4 (semitones 2, 4, 5, 7 from the open string)
    double semitone = (end - nut) / 8.5;
    for (int s : new int[] {2, 4, 5, 7}) {
      double x = nut + s * semitone;
      g.setColor(new Color(236, 230, 214, 120));
      g.fill(new Rectangle2D.Double(x - 1, top - 6, 3, bottom - top + 12));
    }
    // strings: E on top, G at the bottom, as a player sees the fingerboard
    for (int s = 0; s < 4; s++) {
      double y = bottom - s * (bottom - top) / 3.0;
      boolean on = place != null && place[0] == s;
      g.setStroke(new BasicStroke(on ? 2.6f : 1.4f + (3 - s) * 0.3f));
      g.setColor(on ? Theme.ACCENT_LIGHT : new Color(210, 206, 196));
      g.draw(new Line2D.Double(nut - 20, y, fx + 40, y));
      g.setFont(Theme.font(11, true));
      g.setColor(Theme.MUTED);
      g.drawString(VIOLIN_NAMES[s], (float) (a.x + 6), (float) (y + 4));
    }
    // bow resting on the played string near the bridge
    if (place != null) {
      double y = bottom - place[0] * (bottom - top) / 3.0;
      g.setStroke(new BasicStroke(3f));
      g.setColor(new Color(110, 72, 40));
      g.draw(new Line2D.Double(fx - 50, y - 38, fx + 10, y + 30));
      g.setColor(new Color(236, 232, 220));
      g.setStroke(new BasicStroke(2f));
      g.draw(new Line2D.Double(fx - 44, y - 40, fx + 16, y + 28));
      if (place[1] > 0) {
        double x = nut + place[1] * semitone;
        g.setColor(Theme.ACCENT_DEEP);
        g.fill(new Ellipse2D.Double(x - 11, y - 11, 22, 22));
        g.setColor(Color.WHITE);
        g.setFont(Theme.font(12, true));
        g.drawString(Integer.toString(violinFingerNumber(place[1])), (float) (x - 4), (float) (y + 5));
      } else {
        g.setColor(Theme.ACCENT_DEEP);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(nut - 22, y - 8, 16, 16));
      }
    }
  }

  private void drawHarp(Graphics2D g, Rectangle a) {
    int strings = 0;
    for (int p = HARP_LOW; p <= HARP_HIGH; p++) if (NATURAL[p % 12] == p % 12) strings++;
    double left = a.x + 60, right = a.x + a.width - 120, step = (right - left) / (strings - 1);
    double top = a.y + 6, base = a.y + a.height - 8;
    Color wood = new Color(132, 46, 38), woodLight = new Color(176, 80, 60);
    double rise = (base - top) * 0.55; // the sound board climbs toward the short treble strings
    // sound board: diagonal from the column foot up toward the neck end
    g.setPaint(new GradientPaint((float) left, (float) base, new Color(222, 196, 150), (float) right, (float) (base - rise), new Color(190, 154, 100)));
    Path2D board = new Path2D.Double();
    board.moveTo(a.x + 30, base + 6);
    board.lineTo(right + 30, base - rise - 6);
    board.lineTo(right + 30, base - rise + 8);
    board.lineTo(a.x + 30, base + 18);
    board.closePath();
    g.fill(board);
    // column beside the long bass strings, neck curving over the string tops
    g.setPaint(new GradientPaint((float) (a.x + 20), 0, woodLight, (float) (a.x + 44), 0, wood));
    g.fill(new RoundRectangle2D.Double(a.x + 22, top - 4, 22, base - top + 22, 10, 10));
    Path2D neck = new Path2D.Double();
    neck.moveTo(a.x + 34, top);
    neck.curveTo(left + (right - left) * 0.35, top - 6, left + (right - left) * 0.65, top + 26, right + 30, base - rise - 40);
    g.setStroke(new BasicStroke(10, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(wood);
    g.draw(neck);
    int index = 0;
    int played = pitch < 0 ? -1 : harpString(pitch);
    for (int p = HARP_LOW; p <= HARP_HIGH; p++) {
      if (NATURAL[p % 12] != p % 12) continue;
      double t = index / (double) (strings - 1);
      double x = left + index * step; // low, long strings next to the column; short treble strings toward the neck end
      double yTop = top + 6 + t * t * ((base - rise - 40) - top) * 0.9, yBottom = base + 4 - t * rise;
      boolean on = p == played && held.contains(pitch);
      g.setStroke(new BasicStroke(on ? 3.2f : 2.2f + (p < 60 ? 0.8f : 0f)));
      g.setColor(on ? Theme.ACCENT_DEEP : harpStringColor(p));
      if (on) {
        Path2D wave = new Path2D.Double();
        wave.moveTo(x, yTop);
        wave.quadTo(x + 6, (yTop + yBottom) / 2, x, yBottom);
        wave.moveTo(x, yTop);
        wave.quadTo(x - 6, (yTop + yBottom) / 2, x, yBottom);
        g.draw(wave);
      } else g.draw(new Line2D.Double(x, yTop, x, yBottom));
      if (p % 12 == 0) {
        g.setFont(Theme.font(9, true));
        g.setColor(Theme.MUTED);
        g.drawString(NoteCanvas.noteName(p), (float) (x - 8), (float) (yBottom + 16));
      }
      index++;
    }
    // pedals: left foot D C B, right foot E F G A; the moved pedal is shown pressed down
    String moved = pitch < 0 ? "" : harpPedal(pitch);
    String[] pedals = {"D", "C", "B", "E", "F", "G", "A"};
    double px = a.x + a.width - 108;
    g.setFont(Theme.font(10, true));
    for (int i = 0; i < pedals.length; i++) {
      double x = px + i * 15 + (i >= 3 ? 6 : 0);
      boolean down = pedals[i].equals(moved);
      g.setColor(down ? Theme.ACCENT_DEEP : new Color(170, 150, 110));
      g.fill(new RoundRectangle2D.Double(x, base - 30 + (down ? 14 : 0), 10, 16, 4, 4));
      g.setColor(Theme.MUTED);
      g.drawString(pedals[i], (float) (x + 1), (float) (base - 36));
    }
  }

  private void drawContrabass(Graphics2D g, Rectangle a) {
    int[] place = pitch < 0 ? null : contrabassPlace(pitch);
    double nut = a.x + 46, end = a.x + a.width * 0.60, top = a.y + 10, bottom = a.y + a.height - 6;
    double bx = end - 16, bw = a.x + a.width - bx - 4, bodyTop = top - 12, bodyH = bottom - top + 24, mid = bodyTop + bodyH / 2;
    Area body = new Area(new Ellipse2D.Double(bx, bodyTop + bodyH * 0.08, bw * 0.48, bodyH * 0.84));
    body.add(new Area(new Ellipse2D.Double(bx + bw * 0.40, bodyTop, bw * 0.60, bodyH)));
    body.add(new Area(new Rectangle2D.Double(bx + bw * 0.2, mid - bodyH * 0.30, bw * 0.5, bodyH * 0.6)));
    body.subtract(new Area(new Ellipse2D.Double(bx + bw * 0.34, bodyTop - bodyH * 0.1, bw * 0.14, bodyH * 0.26)));
    body.subtract(new Area(new Ellipse2D.Double(bx + bw * 0.34, bodyTop + bodyH * 0.84, bw * 0.14, bodyH * 0.26)));
    g.setPaint(new GradientPaint((float) bx, (float) top, new Color(186, 120, 62), (float) (bx + bw), (float) bottom, new Color(110, 58, 26)));
    g.fill(body);
    g.setColor(new Color(70, 34, 12));
    g.setStroke(new BasicStroke(1.5f));
    g.draw(body);
    double fx = bx + bw * 0.56;
    g.setStroke(new BasicStroke(3f));
    g.draw(new Arc2D.Double(fx - 14, top, 22, (bottom - top) * 0.55, 90, 180, Arc2D.OPEN));
    g.draw(new Arc2D.Double(fx + 34, top, 22, (bottom - top) * 0.55, 270, 180, Arc2D.OPEN));
    g.setColor(new Color(230, 206, 160));
    g.fill(new Rectangle2D.Double(fx + 16, top - 2, 8, bottom - top + 4));
    // scroll and tuning machines on the left
    g.setColor(new Color(110, 58, 26));
    g.fill(new Ellipse2D.Double(a.x + 2, mid - 14, 28, 28));
    g.setColor(new Color(200, 170, 90));
    for (int i = 0; i < 4; i++) g.fill(new Ellipse2D.Double(a.x + 30 + (i % 2) * 6, top - 4 + i * (bottom - top) / 3.0, 9, 9));
    g.setColor(new Color(24, 22, 20));
    g.fill(new RoundRectangle2D.Double(nut - 6, top - 6, end - nut + 34, bottom - top + 12, 10, 10));
    g.setColor(new Color(230, 222, 204));
    g.fill(new Rectangle2D.Double(nut - 4, top - 6, 5, bottom - top + 12));
    double semitone = (end - nut) / 8.5;
    for (int s = 0; s < 4; s++) {
      double y = bottom - s * (bottom - top) / 3.0;
      boolean on = place != null && place[0] == s;
      g.setStroke(new BasicStroke(on ? 3.4f : 2.6f - s * 0.3f));
      g.setColor(on ? Theme.ACCENT_LIGHT : new Color(196, 190, 176));
      g.draw(new Line2D.Double(nut - 20, y, fx + 46, y));
      g.setFont(Theme.font(11, true));
      g.setColor(Theme.MUTED);
      g.drawString(BASS_NAMES[s], (float) (nut - 30), (float) (y + 4));
    }
    if (place != null) {
      double y = bottom - place[0] * (bottom - top) / 3.0;
      g.setStroke(new BasicStroke(3.4f));
      g.setColor(new Color(110, 72, 40));
      g.draw(new Line2D.Double(fx - 60, y - 34, fx + 4, y + 30));
      if (place[1] > 0) {
        double x = nut + place[1] * semitone;
        g.setColor(Theme.ACCENT_DEEP);
        g.fill(new Ellipse2D.Double(x - 11, y - 11, 22, 22));
        g.setColor(Color.WHITE);
        g.setFont(Theme.font(12, true));
        g.drawString(Integer.toString(place[1]), (float) (x - 4), (float) (y + 5));
      } else {
        g.setColor(Theme.ACCENT_DEEP);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(nut - 22, y - 8, 16, 16));
      }
    }
  }
}
