package mmm;

import java.awt.*;
import java.awt.geom.*;
import mmm.Model.*;

/** Tactile note: exact start/end, pitch position and velocity thickness; no measured waveform. */
public final class SoundShape {
  public record LiveNote(double start,double duration,int pitch,int velocity) {}
  public static final Color LIVE = Theme.ACCENT;
  private SoundShape() {}
  public static double thickness(int velocity) { return 8 + velocity * .19; }

  /** A visual timbre family, not an audio spectrum or an emotion label. */
  public enum Timbre { KEYS, BELL, BASS, GUITAR, DRUMS }
  public static Timbre timbre(int program) {
    if (program == Model.DRUMS) return Timbre.DRUMS;
    if (program >= 32 && program <= 39) return Timbre.BASS;
    if (program >= 24 && program <= 31) return Timbre.GUITAR;
    if (program >= 8 && program <= 15) return Timbre.BELL;
    return Timbre.KEYS;
  }

  private record Material(Color paper, Color shade, Color body, Color ribbon, Color light,
                          Color edge, float bodyX, float ribbonX, float lightRadius) {}
  private static Color rgb(int hex) { return new Color(hex); }
  private static final Material OPAL = new Material(rgb(0xF4F8FF), rgb(0xB8BDE9),
      rgb(0x79AFE9), rgb(0xDEA8E1), rgb(0xFFF9DA), rgb(0x667BB5), .20f, .78f, .64f);
  private static final Material GLASS = new Material(rgb(0xF8F2FF), rgb(0xC3B9EE),
      rgb(0xA0CBEF), rgb(0xB49BEF), rgb(0xFFF7EF), rgb(0x8175B5), .33f, .76f, .48f);
  private static final Material VELVET = new Material(rgb(0xBFCFF5), rgb(0x42467F),
      rgb(0x4866C0), rgb(0xBC8AE5), rgb(0xD7F0F0), rgb(0x414C83), .24f, .78f, .32f);
  private static final Material AMBER = new Material(rgb(0xFFE7CE), rgb(0xE48A9B),
      rgb(0xFF955E), rgb(0xCC86D4), rgb(0xFFF4BD), rgb(0xB2687A), .22f, .87f, .62f);
  private static final Material CITRUS = new Material(rgb(0xFFF8D4), rgb(0xEFD78C),
      rgb(0xFFDA60), rgb(0xFFA786), rgb(0xFFFFED), rgb(0x9B884D), .18f, .82f, .24f);
  private static Material material(int program) {
    return switch (timbre(program)) {
      case KEYS -> OPAL; case BELL -> GLASS; case BASS -> VELVET;
      case GUITAR -> AMBER; case DRUMS -> CITRUS;
    };
  }

  private static Color alpha(Color c, int opacity) {
    return new Color(c.getRed(), c.getGreen(), c.getBlue(), opacity);
  }

  /** Elliptical colour fields are clipped inside the unchanged time/pitch contour. */
  private static void light(Graphics2D g, Rectangle2D b, Color colour,
                            float x, float y, float radius, int opacity) {
    AffineTransform space = new AffineTransform(b.getWidth(), 0, 0, b.getHeight(), b.getX(), b.getY());
    Point2D center = new Point2D.Float(x, y);
    g.setPaint(new RadialGradientPaint(center, radius, center, new float[]{0, .42f, 1},
        new Color[]{alpha(colour, opacity), alpha(colour, (int)(opacity * .72)), alpha(colour, 0)},
        MultipleGradientPaint.CycleMethod.NO_CYCLE, MultipleGradientPaint.ColorSpaceType.SRGB, space));
    g.fill(b);
  }

  /** Rounded asymmetric mass with a broad editable end, including very short notes. */
  public static Shape contour(double x,double y,double width,double halfHeight) {
    double w=Math.max(2,width), h=Math.max(1,halfHeight);
    Path2D p=new Path2D.Double();
    p.moveTo(x,y);
    p.curveTo(x,y-h*.72,x+w*.12,y-h,x+w*.28,y-h);
    p.curveTo(x+w*.52,y-h,x+w*.62,y-h*.62,x+w*.86,y-h*.62);
    p.curveTo(x+w*.96,y-h*.62,x+w,y-h*.34,x+w,y);
    p.curveTo(x+w,y+h*.36,x+w*.96,y+h*.62,x+w*.86,y+h*.62);
    p.curveTo(x+w*.59,y+h*.62,x+w*.47,y+h,x+w*.25,y+h);
    p.curveTo(x+w*.10,y+h,x,y+h*.68,x,y);
    p.closePath();return p;
  }
  public static void paint(Graphics2D raw,Shape shape,boolean selected,boolean sounding,boolean readonly) {
    paint(raw, shape, selected, sounding, readonly, 0);
  }
  public static void paint(Graphics2D raw, Shape shape, boolean selected, boolean sounding,
                           boolean readonly, int program) {
    Graphics2D g=Theme.graphics(raw);Rectangle2D b=shape.getBounds2D();
    if (b.isEmpty()) { g.dispose(); return; }
    Material m=material(program);
    // A small contact shadow, not a heavy bevel or a blurred editable boundary.
    g.setColor(new Color(41,40,61,10));
    g.fill(AffineTransform.getTranslateInstance(0,1.5).createTransformedShape(shape));
    Shape clip=g.getClip();g.clip(shape);
    g.setPaint(new GradientPaint((float)b.getMinX(),(float)b.getMinY(),m.paper(),
        (float)b.getMaxX(),(float)b.getMaxY(),m.shade()));g.fill(b);
    boolean percussion=timbre(program)==Timbre.DRUMS;
    light(g,b,m.body(),m.bodyX(),.70f,percussion?.62f:.86f,215);
    light(g,b,m.ribbon(),m.ribbonX(),.38f,percussion?.42f:.69f,percussion?150:195);
    light(g,b,m.light(),.29f,.10f,m.lightRadius(),sounding?255:225);
    if(percussion) light(g,b,m.light(),.24f,.30f,.15f,sounding?255:230);
    else light(g,b,Color.WHITE,.73f,.02f,.48f,sounding?205:110);
    g.setClip(clip);
    g.setStroke(new BasicStroke(.8f));g.setColor(alpha(m.edge(),125));g.draw(shape);
    if(sounding){
      g.setStroke(new BasicStroke(3.5f));g.setColor(new Color(255,255,255,180));g.draw(shape);
      g.setStroke(new BasicStroke(1.4f));g.setColor(m.edge());g.draw(shape);
    }
    // A double outline remains readable on both pale keys and dark bass, even during playback.
    if(selected){
      g.setStroke(new BasicStroke(4f));g.setColor(new Color(255,255,255,240));g.draw(shape);
      g.setStroke(new BasicStroke(1.7f));g.setColor(Theme.INK);g.draw(shape);
    }
    g.dispose();
  }
  public static void paintLive(Graphics2D g,Shape shape) { paint(g,shape,false,true,false); }
  public static void paintLive(Graphics2D g,Shape shape,int program) { paint(g,shape,false,true,false,program); }

  public static void miniature(
      Graphics2D g, java.util.List<NoteEvent> notes, double x, double y, double w, double h) {
    miniature(g, notes, x, y, w, h, 0);
  }
  public static void miniature(
      Graphics2D g, java.util.List<NoteEvent> notes, double x, double y, double w, double h, int program) {
    int[] range=pitchRange(notes);
    for (NoteEvent n : notes) {
      double cx = x + n.start() * w / Model.BAR,
          cy = y+h*.15+(range[1]-n.pitch())*h*.70/(range[1]-range[0]);
      Shape s =
          contour(
              cx,
              cy,
              n.duration() * w / Model.BAR,
              Math.min(h * .15, thickness(n.velocity()) * .32));
      paint(g, s, false, false, false, program);
    }
  }

  /** Retain the familiar middle register and include any wider saved pitches. */
  public static int[] pitchRange(java.util.List<NoteEvent> notes) {
    int low=48,high=84;
    for(NoteEvent note:notes){low=Math.min(low,note.pitch());high=Math.max(high,note.pitch());}
    return new int[]{low,high};
  }
}
