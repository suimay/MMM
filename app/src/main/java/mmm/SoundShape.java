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
    Graphics2D g=Theme.graphics(raw);Rectangle2D b=shape.getBounds2D();
    double h=Math.max(1,b.getHeight());
    for(int i=4;i>=1;i--){
      g.setColor(new Color(32,33,35,6));
      g.fill(AffineTransform.getTranslateInstance(1,i*.65).createTransformedShape(shape));
    }
    // Selected = light beige, sounding = deep brown of the same point colour, idle = matte white.
    Color top=selected?Theme.ACCENT_LIGHT:sounding?new Color(138,104,70):Theme.HIGHLIGHT;
    Color mid=selected?Theme.ACCENT:sounding?new Color(104,74,46):new Color(221,220,217);
    Color bottom=selected?new Color(160,126,88):sounding?new Color(66,46,28):new Color(178,178,176);
    g.setPaint(new LinearGradientPaint((float)b.getX(),(float)b.getY(),(float)b.getX(),(float)(b.getY()+h),
        new float[]{0,.52f,1},new Color[]{top,mid,bottom}));g.fill(shape);
    g.setStroke(new BasicStroke(selected?1.5f: .7f));
    g.setColor(selected?Theme.ACCENT_DEEP:new Color(89,90,91,55));g.draw(shape);
    if(sounding){g.setStroke(new BasicStroke(1.5f));g.setColor(Theme.ACCENT_INK);g.draw(shape);}
    g.dispose();
  }
  public static void paintLive(Graphics2D g,Shape shape) { paint(g,shape,false,true,false); }

  public static void miniature(
      Graphics2D g, java.util.List<NoteEvent> notes, double x, double y, double w, double h) {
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
      paint(g, s, false, false, false);
    }
  }

  /** Retain the familiar middle register and include any wider saved pitches. */
  public static int[] pitchRange(java.util.List<NoteEvent> notes) {
    int low=48,high=84;
    for(NoteEvent note:notes){low=Math.min(low,note.pitch());high=Math.max(high,note.pitch());}
    return new int[]{low,high};
  }
}
