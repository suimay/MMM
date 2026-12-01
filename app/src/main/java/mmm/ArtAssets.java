package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Original, local instrument illustrations and avatars; no network image dependency. */
public final class ArtAssets {
  private ArtAssets() {}

  private static final Map<String, BufferedImage> cache = new HashMap<>();

  public static String instrumentName(int program) {
    return switch (program) {
      case 0 -> "피아노";
      case 33 -> "베이스";
      case Model.DRUMS -> "드럼";
      case 12 -> "마림바";
      case 24 -> "기타";
      case 27 -> "일렉 기타";
      case 10 -> "오르골";
      case 4 -> "일렉 피아노";
      case 48 -> "스트링";
      case 40 -> "바이올린";
      case 46 -> "하프";
      case 43 -> "콘트라베이스";
      case 107 -> "가야금";
      case 52 -> "보컬 아";
      case 53 -> "보컬 우";
      case 54 -> "보컬 뚜";
      case 55 -> "보컬 두";
      case 73 -> "플루트";
      case 56 -> "트럼펫";
      case 81 -> "신스";
      default -> "MIDI 악기 " + (program + 1);
    };
  }

  public static ImageIcon instrument(int program, int size) {
    return icon("instrument-" + program, size, () -> drawInstrument(program));
  }

  public static ImageIcon avatar(String user, int size) {
    return icon("avatar-" + user, size, () -> drawAvatar(user));
  }

  private interface Picture {
    BufferedImage create();
  }

  private static synchronized ImageIcon icon(String name, int size, Picture fallback) {
    BufferedImage original =
        cache.computeIfAbsent(name, key -> monochrome(fallback.create()));
    return new ImageIcon(original.getScaledInstance(size, size, Image.SCALE_SMOOTH));
  }

  private static BufferedImage monochrome(BufferedImage source) {
    for(int y=0;y<source.getHeight();y++)for(int x=0;x<source.getWidth();x++){
      int pixel=source.getRGB(x,y),alpha=(pixel>>>24)&255;
      int luminance=(int)(.2126*((pixel>>>16)&255)+.7152*((pixel>>>8)&255)+.0722*(pixel&255));
      source.setRGB(x,y,(alpha<<24)|(luminance<<16)|(luminance<<8)|luminance);
    }
    return source;
  }

  private static Graphics2D graphics(BufferedImage image) {
    Graphics2D g = image.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    return g;
  }

  private static BufferedImage drawAvatar(String user) {
    BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = graphics(image);
    Color[] colors = {new Color(235, 215, 192), new Color(213, 224, 217), new Color(220, 215, 233)};
    g.setColor(colors[Math.floorMod(user.hashCode(), colors.length)]);
    g.fillOval(0, 0, 128, 128);
    g.setColor(Theme.INK);
    g.setFont(Theme.font(45, true));
    String text =
        user.equals("demo")
            ? "나"
            : user.equals("star")
                ? "별"
                : user.equals("moon")
                    ? "달"
                    : user.substring(0, Math.min(1, user.length())).toUpperCase(Locale.ROOT);
    FontMetrics metrics = g.getFontMetrics();
    g.drawString(text, (128 - metrics.stringWidth(text)) / 2, 79);
    g.dispose();
    return image;
  }

  private static BufferedImage drawInstrument(int program) {
    BufferedImage image = new BufferedImage(192, 192, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = graphics(image);
    g.setColor(Theme.WASH);
    g.fillRoundRect(0, 0, 192, 192, 30, 30);
    g.setStroke(new BasicStroke(3));
    if (program == Model.DRUMS) {
      g.setColor(new Color(49,52,57));g.fillRoundRect(10,14,172,164,22,22);
      for(int[] drum:new int[][]{{42,100,49},{119,100,49},{80,125,60},{68,63,40},{112,63,40}}) {
        g.setColor(new Color(189,193,191));g.fillOval(drum[0]-drum[2]/2,drum[1]-drum[2]/3,drum[2],drum[2]*2/3);
        g.setColor(Theme.INK);g.drawOval(drum[0]-drum[2]/2,drum[1]-drum[2]/3,drum[2],drum[2]*2/3);
      }
      g.setColor(new Color(213,180,87));g.fillOval(17,35,51,27);g.fillOval(126,35,51,27);g.fillOval(17,80,40,22);
    } else if (program == 24 || program == 33 || program == 27) {
      g.rotate(-.55, 96, 96);
      g.setColor(program==33?new Color(151,79,37):program==27?new Color(168,44,38):new Color(191, 130, 81));
      g.fillOval(39, 83, 89, 89);
      g.fillOval(48, 58, 71, 71);
      g.setColor(Theme.INK);
      g.fillRoundRect(75, 19, 18, 94, 5, 5);
      if(program==24)g.fillOval(69, 96, 31, 31);else if(program==27){}else {g.fillRect(67,109,35,6);g.fillRect(67,127,35,6);}
      g.setColor(Theme.SURFACE);
      if (program == 27) { g.setColor(Theme.SURFACE); g.fillRect(67, 112, 35, 6); g.fillRect(67, 130, 35, 6); }
      for (int i = 0; i < (program==33?4:6); i++) g.drawLine(77 + i * 3, 23, 77 + i * 3, 146);
    } else if (program == 12) {
      for (int i = 0; i < 7; i++) {
        g.setColor(i % 2 == 0 ? new Color(156, 102, 63) : new Color(198, 143, 91));
        g.fillRoundRect(29 + i * 20, 40 + i * 4, 16, 110 - i * 7, 5, 5);
      }
      g.setColor(Theme.INK);
      g.drawLine(40, 155, 146, 67);
      g.drawLine(146, 155, 45, 65);
      g.fillOval(136, 57, 19, 19);
      g.fillOval(35, 55, 19, 19);
    } else if (program == 10) {
      g.setColor(new Color(180, 134, 98));
      g.fillRoundRect(31, 70, 130, 87, 10, 10);
      g.setColor(Theme.INK);
      g.fillRoundRect(42, 85, 108, 42, 4, 4);
      g.setColor(Theme.SURFACE);
      for (int i = 0; i < 10; i++) g.fillRect(47 + i * 10, 90, 4, 27 - i % 3 * 6);
      g.setColor(Theme.ORANGE);
      g.drawLine(86, 68, 86, 36);
      g.fillOval(73, 34, 25, 16);
      g.drawLine(161, 118, 175, 118);
      g.drawLine(175, 118, 175, 99);
    } else if (program == 46) {
      // harp: column, neck curve, sound box and coloured strings
      g.setColor(new Color(132, 46, 38));
      g.fillRoundRect(34, 30, 16, 140, 8, 8);
      g.setStroke(new BasicStroke(12, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.drawLine(42, 166, 150, 150);
      g.drawArc(40, 14, 120, 60, 0, 180);
      g.setStroke(new BasicStroke(2));
      for (int i = 0; i < 8; i++) {
        g.setColor(i % 7 == 0 ? new Color(200, 40, 40) : i % 7 == 3 ? new Color(40, 50, 110) : Theme.SURFACE);
        g.drawLine(58 + i * 12, 46 + i * 3, 58 + i * 12, 160 - i * 2);
      }
    } else if (program == 43) {
      // contrabass: tall body with sloping shoulders, f-holes and endpin
      g.setColor(new Color(170, 100, 50));
      g.fillOval(52, 92, 88, 86);
      g.fillOval(60, 46, 72, 70);
      g.setColor(Theme.INK);
      g.fillRoundRect(90, 6, 12, 120, 5, 5);
      g.fillOval(86, 2, 20, 16);
      g.setStroke(new BasicStroke(3));
      g.drawArc(70, 110, 12, 36, 90, 180);
      g.drawArc(110, 110, 12, 36, 270, 180);
      g.drawLine(96, 176, 96, 190);
    } else if (SoundLibrary.isVoice(program)) {
      // voice: a studio microphone with a grille, on a short stand
      g.setColor(new Color(70, 72, 80));
      g.fillRoundRect(80, 120, 32, 40, 10, 10);
      g.fillRect(92, 156, 8, 22);
      g.fillRoundRect(64, 174, 64, 10, 8, 8);
      g.setPaint(new GradientPaint(60, 20, new Color(214, 216, 224), 132, 120, new Color(122, 126, 138)));
      g.fillRoundRect(60, 18, 72, 108, 70, 70);
      g.setColor(new Color(92, 96, 106));
      g.setStroke(new BasicStroke(2));
      for (int y = 34; y < 116; y += 10) g.drawLine(66, y, 126, y);
      for (int x = 72; x < 126; x += 10) g.drawLine(x, 24, x, 120);
      g.setColor(Theme.ACCENT_DEEP);
      g.fillRoundRect(58, 82, 76, 10, 6, 6);
    } else if (program == 107) {
      // gayageum: long body on a slant, strings, a diagonal row of bridges and the cords at the tail
      g.rotate(-.42, 96, 96);
      g.setColor(new Color(196, 142, 86));
      g.fillRoundRect(8, 66, 176, 60, 26, 26);
      g.setColor(new Color(110, 66, 34));
      g.fillRoundRect(8, 66, 12, 60, 8, 8);
      g.setColor(Theme.SURFACE);
      g.setStroke(new BasicStroke(1.6f));
      for (int i = 0; i < 6; i++) g.drawLine(20, 74 + i * 9, 176, 74 + i * 9);
      g.setColor(new Color(244, 230, 200));
      for (int i = 0; i < 6; i++) g.fillPolygon(new int[] {108 - i * 6, 114 - i * 6, 120 - i * 6}, new int[] {78 + i * 9, 70 + i * 9, 78 + i * 9}, 3);
      g.setColor(new Color(120, 66, 34));
      g.setStroke(new BasicStroke(3));
      for (int i = 0; i < 3; i++) g.drawLine(180, 80 + i * 14, 192, 96 + i * 14);
    } else if (program == 48 || program == 40) {
      // violin: body, waist, neck, scroll, f-holes and bow
      g.setColor(new Color(176, 104, 58));
      g.fillOval(56, 92, 80, 74);
      g.fillOval(64, 48, 64, 58);
      g.setColor(Theme.WASH);
      g.fillOval(48, 92, 20, 26);
      g.fillOval(124, 92, 20, 26);
      g.setColor(Theme.INK);
      g.fillRoundRect(89, 14, 14, 92, 5, 5);
      g.fillOval(85, 8, 22, 18);
      g.setStroke(new BasicStroke(4));
      g.drawArc(72, 100, 14, 34, 90, 180);
      g.drawArc(106, 100, 14, 34, 270, 180);
      g.setStroke(new BasicStroke(5));
      g.drawLine(30, 156, 170, 52);
    } else if (program == 73) {
      // flute: long silver tube with keys
      g.rotate(-.5, 96, 96);
      g.setColor(new Color(196, 199, 203));
      g.fillRoundRect(8, 84, 176, 22, 11, 11);
      g.setColor(Theme.INK);
      g.drawRoundRect(8, 84, 176, 22, 11, 11);
      g.fillOval(26, 89, 12, 12);
      for (int i = 0; i < 6; i++) g.fillOval(78 + i * 15, 88, 11, 13);
    } else if (program == 56) {
      // trumpet: bell, tubing and three valves
      g.setColor(new Color(210, 168, 78));
      g.fillPolygon(new int[] {120, 182, 182, 120}, new int[] {84, 52, 140, 108}, 4);
      g.fillRoundRect(22, 84, 104, 22, 10, 10);
      g.setStroke(new BasicStroke(8));
      g.drawRoundRect(40, 106, 84, 34, 18, 18);
      g.setColor(Theme.INK);
      g.setStroke(new BasicStroke(3));
      g.drawPolygon(new int[] {120, 182, 182, 120}, new int[] {84, 52, 140, 108}, 4);
      for (int i = 0; i < 3; i++) g.fillRoundRect(58 + i * 20, 58, 12, 30, 4, 4);
      g.fillRoundRect(10, 88, 16, 14, 4, 4);
    } else if (program == 81) {
      // synth: keyboard with knobs and a screen
      g.setColor(Theme.INK);
      g.fillRoundRect(14, 50, 164, 100, 14, 14);
      g.setColor(Theme.ACCENT);
      g.fillRoundRect(26, 60, 52, 22, 6, 6);
      g.setColor(Theme.SURFACE);
      for (int i = 0; i < 4; i++) g.fillOval(92 + i * 20, 62, 14, 14);
      for (int i = 0; i < 9; i++) g.fillRoundRect(22 + i * 17, 96, 15, 46, 2, 2);
      g.setColor(Theme.INK);
      for (int i : new int[] {0, 1, 3, 4, 5, 7}) g.fillRect(33 + i * 17, 95, 9, 26);
    } else if (program == 4) {
      // electric piano: dark keyboard on a stand
      g.setColor(new Color(150, 64, 52));
      g.fillRoundRect(16, 56, 160, 66, 12, 12);
      g.setColor(Theme.SURFACE);
      for (int i = 0; i < 9; i++) g.fillRoundRect(22 + i * 17, 80, 15, 38, 2, 2);
      g.setColor(Theme.INK);
      for (int i : new int[] {0, 1, 3, 4, 5, 7}) g.fillRect(33 + i * 17, 79, 9, 22);
      g.setStroke(new BasicStroke(6));
      g.drawLine(50, 124, 36, 176);
      g.drawLine(142, 124, 156, 176);
    } else {
      g.setColor(Theme.INK);
      g.fillRoundRect(23, 48, 146, 107, 12, 12);
      g.setColor(Theme.SURFACE);
      for (int i = 0; i < 8; i++) g.fillRoundRect(30 + i * 17, 86, 15, 61, 2, 2);
      g.setColor(Theme.INK);
      for (int i : new int[] {0, 1, 3, 4, 5}) g.fillRect(41 + i * 17, 85, 10, 34);
      g.setColor(Theme.ORANGE);
      g.fillOval(34, 61, 9, 9);
    }
    g.dispose();
    return image;
  }

  public static void main(String[] args) throws Exception {
    Path directory = Path.of(args[0]);
    Files.createDirectories(directory);
    for (int p : new int[] {0, 12, 24, 27, 10, 33, Model.DRUMS, 4, 40, 48, 73, 56, 81, 46, 43, 107, 52, 53, 54, 55})
      ImageIO.write(
          drawInstrument(p), "png", directory.resolve("instrument-" + p + ".png").toFile());
    for (String user : java.util.List.of("demo", "star", "moon"))
      ImageIO.write(drawAvatar(user), "png", directory.resolve("avatar-" + user + ".png").toFile());
    System.out.println("Created 9 original local image assets.");
  }
}
