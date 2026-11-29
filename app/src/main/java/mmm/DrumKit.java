package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.function.Consumer;
import javax.swing.*;

/** A complete kit arranged as cymbals, rack toms, hi-hat, snare, kick and floor tom. */
public final class DrumKit extends PlayableSurface {
  public static final int[] PITCHES={36,38,42,46,48,45,41,49,51};
  public static final String[] NAMES={"킥","스네어","닫힌 하이햇","열린 하이햇","하이 탐","미드 탐","플로어 탐","크래시","라이드"};
  private static final String KEYS="ASDFGHJKL";
  /** Hit area in a compact 820×380 front-view stage; drums are their shell, cymbals a generous band around the plate. */
  private static final double STAGE=820;
  private record Piece(int pitch,String name,String shortcut,double x,double y,double w,double h,boolean cymbal) {
    Shape shape(){return cymbal||pitch==36?new Ellipse2D.Double(x,y,w,h):new RoundRectangle2D.Double(x,y,w,h,18,18);}
  }
  private static final Piece[] PIECES={
      new Piece(49,"크래시","K",44,16,216,62,true),new Piece(51,"라이드","L",496,26,210,62,true),
      new Piece(42,"하이햇","D / F",668,130,142,66,true),
      new Piece(41,"플로어 탐","J",66,186,158,146,false),new Piece(38,"스네어","S",520,206,140,74,false),
      new Piece(48,"하이 탐","G",250,96,126,92,false),new Piece(45,"미드 탐","H",386,96,132,96,false),
      new Piece(36,"킥","A",279,160,208,208,false)};
  public DrumKit(Consumer<int[]> press,Consumer<int[]> release) {
    super(press,release);setLayout(new BorderLayout());setBackground(Theme.PAPER);
    getAccessibleContext().setAccessibleName("드럼 키트 연주");
    JPanel heading=new JPanel(new BorderLayout());heading.setOpaque(false);heading.setBorder(BorderFactory.createEmptyBorder(12,18,8,18));
    JLabel title=Theme.label("DRUMS  ·  스탠다드 키트",16);title.setForeground(Theme.INK);heading.add(title);
    JLabel hint=Theme.muted("A 킥 · S 스네어 · D/F 하이햇 · G/H/J 탐 · K/L 심벌");hint.setForeground(Theme.MUTED);heading.add(hint,BorderLayout.EAST);add(heading,BorderLayout.NORTH);
  }
  public static String noteName(int pitch){for(int i=0;i<PITCHES.length;i++)if(PITCHES[i]==pitch)return NAMES[i];return "타악기 "+pitch;}
  private double scale(){return Math.max(.01,Math.min((getWidth()-24)/STAGE,(getHeight()-54)/380.0));}
  private double left(){return (getWidth()-STAGE*scale())/2;}
  @Override protected int[] notesAt(Point point) {
    double x=(point.x-left())/scale(),y=(point.y-48)/scale();
    for(int i=PIECES.length-1;i>=0;i--)if(PIECES[i].shape().contains(x,y))
      return new int[]{PIECES[i].pitch==42 && y>PIECES[i].y+PIECES[i].h*.60?46:PIECES[i].pitch};
    return new int[0];
  }
  @Override protected int[] notesForKey(int code){int index=KEYS.indexOf(code);return index<0?new int[0]:new int[]{PITCHES[index]};}
  public Point padCenter(int pitch) {
    for(Piece piece:PIECES)if(piece.pitch==pitch || pitch==46 && piece.pitch==42)
      return new Point((int)Math.round(left()+(piece.x+piece.w/2)*scale()),(int)Math.round(48+(piece.y+piece.h*(pitch==46?.80:.40))*scale()));
    throw new IllegalArgumentException("Unknown drum pad");
  }
  // Front view: red-brown lacquer shells, chrome hardware, tan bronze cymbals on tripod stands.
  private static final double FLOOR=372;
  private static final Color LACQUER_LIGHT=new Color(196,92,50), LACQUER=new Color(150,58,28), LACQUER_DARK=new Color(84,30,14),
      CHROME_LIGHT=new Color(246,246,244), CHROME=new Color(186,188,192), CHROME_DARK=new Color(108,110,116),
      HEAD=new Color(236,234,228), HEAD_SHADE=new Color(184,182,176), BRONZE_LIGHT=new Color(232,208,164),
      BRONZE=new Color(205,170,118), BRONZE_DARK=new Color(140,104,62), RUBBER=new Color(34,34,36);

  private static void tube(Graphics2D g,double x1,double y1,double x2,double y2,float width) {
    g.setStroke(new BasicStroke(width+1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(CHROME_DARK);g.draw(new Line2D.Double(x1,y1,x2,y2));
    g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(CHROME);g.draw(new Line2D.Double(x1,y1,x2,y2));
    g.setStroke(new BasicStroke(Math.max(1f,width*.35f),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(CHROME_LIGHT);
    double dx=x2-x1,dy=y2-y1,len=Math.max(1,Math.hypot(dx,dy)),ox=-dy/len*width*.2,oy=dx/len*width*.2;
    g.draw(new Line2D.Double(x1+ox,y1+oy,x2+ox,y2+oy));
  }
  private static void foot(Graphics2D g,double x,double y){g.setColor(RUBBER);g.fill(new RoundRectangle2D.Double(x-7,y-6,14,9,5,5));}
  /** Upright tube ending in three splayed legs with rubber feet. */
  private static void tripod(Graphics2D g,double x,double top,double spread) {
    double joint=FLOOR-58;
    tube(g,x,top,x,joint,5f);
    g.setColor(CHROME_DARK);g.fill(new RoundRectangle2D.Double(x-6,joint-4,12,12,4,4));
    tube(g,x,joint+4,x-spread,FLOOR,3.4f);tube(g,x,joint+4,x+spread,FLOOR,3.4f);tube(g,x,joint+4,x+spread*.18,FLOOR-6,3.4f);
    tube(g,x-spread*.45,FLOOR-24,x+spread*.45,FLOOR-24,1.8f);
    foot(g,x-spread,FLOOR);foot(g,x+spread,FLOOR);foot(g,x+spread*.18,FLOOR-6);
  }
  private void cymbal(Graphics2D g,double cx,double cy,double w,double h,boolean active,double tilt) {
    AffineTransform old=g.getTransform();g.rotate(tilt,cx,cy);
    Ellipse2D under=new Ellipse2D.Double(cx-w/2,cy-h/2+3,w,h);
    g.setColor(BRONZE_DARK);g.fill(under);
    Ellipse2D plate=new Ellipse2D.Double(cx-w/2,cy-h/2,w,h);
    g.setPaint(new RadialGradientPaint(new Point2D.Double(cx-w*.12,cy-h*.2),(float)(w*.58),new float[]{0f,.6f,1f},
        new Color[]{active?Theme.ACCENT_LIGHT:BRONZE_LIGHT,active?Theme.ACCENT:BRONZE,active?Theme.ACCENT_DEEP:BRONZE_DARK}));
    g.fill(plate);
    g.setStroke(new BasicStroke(.8f));
    for(int i=1;i<7;i++){double k=1-i*.12;g.setColor(new Color(110,76,40,i%2==0?46:24));g.draw(new Ellipse2D.Double(cx-w*k/2,cy-h*k/2,w*k,h*k));}
    g.setColor(new Color(255,246,226,120));g.setStroke(new BasicStroke(3f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    g.draw(new Arc2D.Double(cx-w*.42,cy-h*.38,w*.84,h*.76,110,60,Arc2D.OPEN));
    Ellipse2D bell=new Ellipse2D.Double(cx-w*.10,cy-h*.42,w*.20,h*.62);
    g.setPaint(new GradientPaint((float)cx,(float)(cy-h*.4),BRONZE_LIGHT,(float)cx,(float)(cy+h*.2),BRONZE));g.fill(bell);
    g.setColor(RUBBER);g.fill(new RoundRectangle2D.Double(cx-5,cy-h*.48-7,10,9,3,3)); // wing nut and felt
    g.setColor(active?Theme.ACCENT_INK:new Color(120,88,50));g.setStroke(new BasicStroke(active?3f:1.1f));g.draw(plate);
    g.setTransform(old);
  }
  /** A cylinder seen slightly from above: top head, lacquered shell, chrome hoops and tension lugs. */
  private void shell(Graphics2D g,double x,double y,double w,double h,boolean active,boolean chromeShell) {
    double ellipse=Math.max(14,w*.22),top=y+ellipse/2,bottom=y+h-ellipse/2;
    Rectangle2D body=new Rectangle2D.Double(x,top,w,bottom-top);
    Color dark=chromeShell?CHROME_DARK:LACQUER_DARK,mid=chromeShell?CHROME:LACQUER,light=chromeShell?CHROME_LIGHT:LACQUER_LIGHT;
    g.setPaint(new LinearGradientPaint((float)x,0f,(float)(x+w),0f,new float[]{0f,.28f,.55f,1f},new Color[]{dark,light,mid,dark}));
    g.fill(body);g.fill(new Ellipse2D.Double(x,bottom-ellipse/2,w,ellipse));
    // bottom hoop (front half) and lugs
    g.setColor(CHROME);g.setStroke(new BasicStroke(3f));g.draw(new Arc2D.Double(x,bottom-ellipse/2,w,ellipse,180,180,Arc2D.OPEN));
    int lugs=w>150?5:4;
    for(int i=0;i<lugs;i++){double lx=x+w*(i+.5)/lugs,ly=top+(bottom-top)*.30,lh=(bottom-top)*.40;
      g.setPaint(new GradientPaint((float)lx-3,0f,CHROME_LIGHT,(float)lx+3,0f,CHROME_DARK));g.fill(new RoundRectangle2D.Double(lx-3.5,ly,7,lh,5,5));}
    if(!chromeShell){g.setColor(new Color(236,226,200));g.fill(new Ellipse2D.Double(x+w/2-9,top+(bottom-top)*.55,18,9));}
    // top head and hoop
    Ellipse2D head=new Ellipse2D.Double(x+2,y+1,w-4,ellipse-2);
    g.setPaint(new GradientPaint((float)x,(float)y,active?Theme.ACCENT_LIGHT:HEAD,(float)(x+w),(float)(y+ellipse),active?Theme.ACCENT:HEAD_SHADE));g.fill(head);
    g.setColor(CHROME_LIGHT);g.setStroke(new BasicStroke(3.4f));g.draw(new Ellipse2D.Double(x,y,w,ellipse));
    g.setColor(CHROME_DARK);g.setStroke(new BasicStroke(1f));g.draw(new Ellipse2D.Double(x,y+1.5,w,ellipse));
    if(active){g.setColor(new Color(Theme.ACCENT.getRed(),Theme.ACCENT.getGreen(),Theme.ACCENT.getBlue(),70));g.fill(body);
      g.setColor(Theme.ACCENT_INK);g.setStroke(new BasicStroke(3f));g.draw(new Ellipse2D.Double(x,y,w,ellipse));}
  }
  private void kick(Graphics2D g,Piece p,boolean active) {
    double cx=p.x+p.w/2,cy=p.y+p.h/2,r=p.w/2;
    // spurs
    tube(g,p.x+18,cy+r*.35,p.x-26,FLOOR,3.4f);tube(g,p.x+p.w-18,cy+r*.35,p.x+p.w+26,FLOOR,3.4f);
    foot(g,p.x-26,FLOOR);foot(g,p.x+p.w+26,FLOOR);
    g.setPaint(new RadialGradientPaint(new Point2D.Double(cx-r*.3,cy-r*.3),(float)r,new float[]{0f,1f},new Color[]{LACQUER_LIGHT,LACQUER_DARK}));
    g.fill(new Ellipse2D.Double(cx-r,cy-r,2*r,2*r));
    double hoop=r*.90;
    g.setColor(CHROME);g.setStroke(new BasicStroke(4f));g.draw(new Ellipse2D.Double(cx-hoop,cy-hoop,2*hoop,2*hoop));
    double head=r*.84;
    g.setPaint(new RadialGradientPaint(new Point2D.Double(cx-head*.25,cy-head*.3),(float)(head*1.2),new float[]{0f,1f},
        new Color[]{active?Theme.ACCENT_LIGHT:new Color(214,212,208),active?Theme.ACCENT:new Color(150,148,144)}));
    g.fill(new Ellipse2D.Double(cx-head,cy-head,2*head,2*head));
    for(int i=0;i<12;i++){double a=2*Math.PI*i/12,lx=cx+Math.cos(a)*r*.95,ly=cy+Math.sin(a)*r*.95;
      AffineTransform old=g.getTransform();g.rotate(a,lx,ly);
      g.setPaint(new GradientPaint((float)lx,(float)ly-4,CHROME_LIGHT,(float)lx,(float)ly+4,CHROME_DARK));g.fill(new RoundRectangle2D.Double(lx-7,ly-4,14,8,4,4));
      g.setTransform(old);}
    g.setColor(active?Theme.ACCENT_INK:LACQUER_DARK);g.setStroke(new BasicStroke(active?4f:1.5f));g.draw(new Ellipse2D.Double(cx-r,cy-r,2*r,2*r));
  }
  private void label(Graphics2D g,Piece p,double cx,double cy,double scale) {
    Font name=Theme.font((int)Math.max(16,12/scale),true),key=Theme.font((int)Math.max(13,10/scale),true);
    g.setFont(name);int nw=g.getFontMetrics().stringWidth(p.name);g.setFont(key);int kw=g.getFontMetrics().stringWidth(p.shortcut);
    double w=Math.max(nw,kw)+22,h=46/Math.max(.7,scale);
    g.setColor(new Color(252,250,246,215));g.fill(new RoundRectangle2D.Double(cx-w/2,cy-h/2,w,h,16,16));
    g.setColor(Theme.INK);g.setFont(name);centered(g,p.name,(int)cx,(int)(cy-2));
    g.setColor(Theme.ACCENT_DEEP);g.setFont(key);centered(g,p.shortcut,(int)(cx),(int)(cy+h/2-6));
  }
  private boolean active(Piece p){return sounding(p.pitch)||(p.pitch==42&&sounding(46));}
  /** Soft accent glow behind a struck piece; the instrument's material colours stay unchanged. */
  private static void glow(Graphics2D g,double cx,double cy,double w,double h) {
    g.setPaint(new RadialGradientPaint(new Point2D.Double(cx,cy),(float)(Math.max(w,h)*.62),new float[]{0f,.6f,1f},
        new Color[]{new Color(Theme.ACCENT.getRed(),Theme.ACCENT.getGreen(),Theme.ACCENT.getBlue(),150),
          new Color(Theme.ACCENT.getRed(),Theme.ACCENT.getGreen(),Theme.ACCENT.getBlue(),70),
          new Color(Theme.ACCENT.getRed(),Theme.ACCENT.getGreen(),Theme.ACCENT.getBlue(),0)}));
    g.fill(new Ellipse2D.Double(cx-w*.62,cy-h*.62-(h<w*.3?w*.12:0),w*1.24,h*1.24+(h<w*.3?w*.24:0)));
  }
  private Piece piece(int pitch){for(Piece p:PIECES)if(p.pitch==pitch)return p;throw new IllegalArgumentException();}
  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);Graphics2D g=Theme.graphics(raw);
    Theme.surface(g,3,2,getWidth()-8,getHeight()-9,22,false,false);
    double scale=scale();g.translate(left(),48);g.scale(scale,scale);
    g.setPaint(new RadialGradientPaint(new Point2D.Double(STAGE/2,FLOOR),(float)(STAGE*.55),new float[]{0f,1f},new Color[]{new Color(0,0,0,46),new Color(0,0,0,0)}));
    g.fill(new Ellipse2D.Double(-20,FLOOR-30,STAGE+40,60));
    Piece crash=piece(49),ride=piece(51),hat=piece(42),floor=piece(41),snare=piece(38),high=piece(48),mid=piece(45),kick=piece(36);
    // Stands behind everything.
    tripod(g,crash.x+crash.w*.5,crash.y+crash.h*.5,58);
    tripod(g,ride.x+ride.w*.5,ride.y+ride.h*.5,44);
    double hx=hat.x+hat.w/2;tripod(g,hx,hat.y+20,46);
    g.setColor(RUBBER);g.fill(new RoundRectangle2D.Double(hx-16,FLOOR-30,32,30,8,8)); // hi-hat pedal
    tube(g,snare.x+snare.w/2,snare.y+snare.h-6,snare.x+snare.w/2,FLOOR-58,4f);tripod(g,snare.x+snare.w/2,FLOOR-60,40);
    // Floor tom legs.
    for(double fx:new double[]{floor.x+10,floor.x+floor.w-10})tube(g,fx,floor.y+floor.h*.45,fx+(fx<floor.x+floor.w/2?-14:14),FLOOR,3.6f);
    for(double fx:new double[]{floor.x-4,floor.x+floor.w+4})foot(g,fx+(fx<floor.x+floor.w/2?-10:10),FLOOR);
    // Tom holder rising from the bass drum.
    double holder=kick.x+kick.w/2;
    tube(g,holder,kick.y+18,holder,high.y+high.h*.55,6f);
    tube(g,holder,high.y+high.h*.62,high.x+high.w*.72,high.y+high.h*.70,4f);
    tube(g,holder,mid.y+mid.h*.62,mid.x+mid.w*.28,mid.y+mid.h*.70,4f);
    for(Piece p:PIECES)if(active(p))glow(g,p.x+p.w/2,p.y+p.h/2,p.w,p.h);
    // Shells and cymbals, back to front.
    shell(g,high.x,high.y,high.w,high.h,active(high),false);
    shell(g,mid.x,mid.y,mid.w,mid.h,active(mid),false);
    shell(g,floor.x,floor.y,floor.w,floor.h,active(floor),false);
    shell(g,snare.x,snare.y,snare.w,snare.h,active(snare),true);
    kick(g,kick,active(kick));
    g.setColor(RUBBER);g.fill(new RoundRectangle2D.Double(kick.x+kick.w/2-18,FLOOR-14,36,16,6,6)); // kick pedal
    cymbal(g,crash.x+crash.w/2,crash.y+crash.h/2,crash.w*.96,crash.h*.62,active(crash),-.08);
    cymbal(g,ride.x+ride.w/2,ride.y+ride.h/2,ride.w*.96,ride.h*.62,active(ride),.07);
    cymbal(g,hx,hat.y+hat.h*.42,hat.w*.92,hat.h*.40,active(hat),0); // bottom hat
    cymbal(g,hx,hat.y+hat.h*.30,hat.w*.92,hat.h*.40,active(hat),0); // top hat
    // Labels sit on each piece.
    label(g,crash,crash.x+crash.w/2,crash.y+crash.h+18,scale);
    label(g,ride,ride.x+ride.w/2,ride.y+ride.h+18,scale);
    label(g,hat,hx,hat.y+hat.h+18,scale);
    label(g,high,high.x+high.w/2,high.y+high.h*.62,scale);
    label(g,mid,mid.x+mid.w/2,mid.y+mid.h*.62,scale);
    label(g,floor,floor.x+floor.w/2,floor.y+floor.h*.58,scale);
    label(g,snare,snare.x+snare.w/2,snare.y+snare.h*.62,scale);
    label(g,kick,kick.x+kick.w/2,kick.y+kick.h*.56,scale);
    g.dispose();
  }
}
