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

  /** Each instrument keeps one quiet hue family, including its reflected light. */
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
    Color tint=tone(program);
    float[] family=Color.RGBtoHSB(tint.getRed(),tint.getGreen(),tint.getBlue(),null);
    Color lightTint=Color.getHSBColor(family[0],Math.min(.35f,family[1]*1.6f+.06f),.98f);
    float detail=(float)Math.max(.25,Math.min(1,Math.min(b.getWidth()/24,b.getHeight()/20)));
    // A close, quiet shadow grounds the membrane without extending its hit area.
    Graphics2D shadow=(Graphics2D)g.create();
    shadow.translate(0,1.8*detail);
    for(int i=4;i>=1;i--){
      shadow.setStroke(new BasicStroke(i*1.5f*detail,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
      shadow.setColor(alpha(mix(tint,Theme.INK,.25),6));shadow.draw(shape);
    }
    shadow.dispose();
    // Same-hue light gathers just below the rounded rim, like a small caustic.
    Graphics2D spill=(Graphics2D)g.create();spill.translate(0,2.2*detail);
    for(int i=5;i>=1;i--){
      spill.setStroke(new BasicStroke((i*1.7f+1)*detail,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
      spill.setPaint(new GradientPaint((float)b.getCenterX(),(float)b.getCenterY(),alpha(lightTint,0),
          (float)b.getCenterX(),(float)b.getMaxY(),alpha(lightTint,sounding?28:18)));
      spill.draw(shape);
    }
    spill.dispose();
    if(selected||sounding){
      // All glow is confined to a few pixels around the existing contour.
      for(int i=6;i>=1;i--){
        g.setStroke(new BasicStroke((1.5f+i*1.5f)*detail,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(alpha(mix(lightTint,Color.WHITE,.35),sounding?24:18));g.draw(shape);
      }
    }
    // Continuous frosted face: no rainbow, separate colour clouds or reflection stripe.
    g.setPaint(new LinearGradientPaint(
        new Point2D.Double(b.getCenterX(),b.getY()),new Point2D.Double(b.getCenterX(),b.getMaxY()),
        new float[]{0,.42f,.72f,1},
        new Color[]{alpha(mix(tint,Color.WHITE,.68),221),alpha(mix(tint,Color.WHITE,.24),198),
          alpha(mix(tint,Color.WHITE,.34),208),alpha(mix(lightTint,Color.WHITE,.72),235)}));
    g.fill(shape);
    // The light follows the rounded edge; the centre stays broad and calm.
    Graphics2D face=(Graphics2D)g.create();face.clip(shape);
    AffineTransform light=new AffineTransform();light.translate(b.getX(),b.getY());
    light.scale(b.getWidth(),b.getHeight());
    face.setPaint(new RadialGradientPaint(new Point2D.Double(.10,.08),.92f,
        new Point2D.Double(.10,.08),new float[]{0,.46f,1},
        new Color[]{new Color(255,255,255,65),new Color(255,255,255,18),new Color(255,255,255,0)},
        MultipleGradientPaint.CycleMethod.NO_CYCLE,MultipleGradientPaint.ColorSpaceType.SRGB,light));
    face.fill(shape);
    face.setStroke(new BasicStroke(8f*detail));
    face.setPaint(new GradientPaint((float)b.getCenterX(),(float)b.getY(),new Color(255,255,255,60),
        (float)b.getCenterX(),(float)b.getMaxY(),alpha(lightTint,38)));
    face.draw(shape);
    face.setStroke(new BasicStroke(3.2f*detail));
    face.setPaint(new GradientPaint((float)b.getX(),(float)b.getY(),new Color(255,255,255,175),
        (float)b.getMaxX(),(float)b.getMaxY(),alpha(mix(tint,Color.WHITE,.52),35)));
    face.draw(shape);face.dispose();
    // A subdued underlying boundary keeps overlapping chord tones separate.
    g.setStroke(new BasicStroke(.75f));
    g.setPaint(new GradientPaint((float)b.getX(),(float)b.getY(),alpha(mix(tint,Color.WHITE,.9),210),
        (float)b.getMaxX(),(float)b.getMaxY(),alpha(mix(tint,Theme.INK,.26),150)));
    g.draw(shape);
    g.setStroke(new BasicStroke((sounding?1.7f:selected?1.4f:.9f)*detail));
    g.setPaint(new LinearGradientPaint(new Point2D.Double(b.getX(),b.getY()),
        new Point2D.Double(b.getMaxX(),b.getMaxY()),new float[]{0,.32f,.68f,1},
        new Color[]{new Color(255,255,255,250),alpha(mix(tint,Color.WHITE,.74),selected||sounding?245:100),
          alpha(mix(tint,Color.WHITE,.90),selected||sounding?250:170),new Color(255,255,255,245)}));
    g.draw(shape);
    if(selected){
      // A second fine contour remains recognizable even while this note is sounding.
      Graphics2D selection=(Graphics2D)g.create();selection.clip(shape);
      selection.setStroke(new BasicStroke(4.6f*detail));
      selection.setPaint(new GradientPaint((float)b.getCenterX(),(float)b.getY(),
          alpha(mix(tint,Theme.ACCENT_INK,.30),55),(float)b.getCenterX(),(float)b.getMaxY(),
          alpha(mix(tint,Theme.ACCENT_INK,.30),195)));selection.draw(shape);
      selection.setStroke(new BasicStroke(2.8f*detail));
      selection.setColor(new Color(255,255,255,245));selection.draw(shape);selection.dispose();
    }
    g.dispose();
  }
  private static Color mix(Color a,Color b,double amount) {
    return new Color((int)Math.round(a.getRed()+(b.getRed()-a.getRed())*amount),
        (int)Math.round(a.getGreen()+(b.getGreen()-a.getGreen())*amount),
        (int)Math.round(a.getBlue()+(b.getBlue()-a.getBlue())*amount));
  }
  private static Color alpha(Color colour,int opacity) {
    return new Color(colour.getRed(),colour.getGreen(),colour.getBlue(),opacity);
  }
  public static void paintLive(Graphics2D g,Shape shape) { paint(g,shape,false,true,false); }
  public static void paintLive(Graphics2D g,Shape shape,int program) { paint(g,shape,false,true,false,program); }

  public static void miniature(
      Graphics2D g, java.util.List<NoteEvent> notes, double x, double y, double w, double h) {
    miniature(g, notes, x, y, w, h, 0);
  }
  public static void miniature(
      Graphics2D g, java.util.List<NoteEvent> notes, double x, double y, double w, double h, int program) {
    Graphics2D thumbnail=(Graphics2D)g.create();
    // Light may extend beyond a note, but never beyond the allotted thumbnail cell.
    thumbnail.clip(new Rectangle2D.Double(x,y,w,h));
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
      paint(thumbnail, s, false, false, false, program);
    }
    thumbnail.dispose();
  }

  /** Retain the familiar middle register and include any wider saved pitches. */
  public static int[] pitchRange(java.util.List<NoteEvent> notes) {
    int low=48,high=84;
    for(NoteEvent note:notes){low=Math.min(low,note.pitch());high=Math.max(high,note.pitch());}
    return new int[]{low,high};
  }
}
