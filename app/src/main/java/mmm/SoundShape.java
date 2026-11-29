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

  /** Soft colours echo instrument materials; each note keeps one unshaded fill. */
  private static Color tone(int program) {
    return switch (timbre(program)) {
      case KEYS -> new Color(0xC5CDD6);   // Pearl/silver grey from the keyboard's neutral keys.
      case BELL -> new Color(0xC6D5D0);   // Pale silver-green for saved bell instruments.
      case BASS -> new Color(0xB4B3BE);   // The charcoal bass body, lifted to a soft graphite.
      case GUITAR -> new Color(0xE4C49F); // Light maple/amber from the wooden guitar body.
      case DRUMS -> new Color(0xDBB2A9);  // Muted coral from the reddish drum shells.
    };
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
    Color fill=tone(program);
    g.setColor(fill);g.fill(shape);
    // Keep individual chord tones readable where two solid fills overlap.
    g.setStroke(new BasicStroke(.85f));g.setColor(fill.darker());g.draw(shape);
    if(sounding){
      g.setStroke(new BasicStroke(1.6f));g.setColor(Theme.ACCENT_INK);g.draw(shape);
    }
    // State outlines are flat; they do not simulate a bevel or a light source.
    if(selected){
      g.setStroke(new BasicStroke(4f));g.setColor(Theme.HIGHLIGHT);g.draw(shape);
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
