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
  private record Piece(int pitch,String name,String shortcut,double x,double y,double w,double h,boolean cymbal) {
    Ellipse2D shape(){return new Ellipse2D.Double(x,y,w,h);}
  }
  private static final Piece[] PIECES={
      new Piece(49,"크래시","K",5,5,220,95,true),new Piece(51,"라이드","L",770,5,220,95,true),
      new Piece(42,"하이햇","D / F",20,140,190,90,true),
      new Piece(48,"하이 탐","G",275,40,170,125,false),new Piece(45,"미드 탐","H",490,40,180,125,false),
      new Piece(38,"스네어","S",200,205,210,125,false),new Piece(41,"플로어 탐","J",700,195,230,140,false),
      new Piece(36,"킥","A",420,175,230,160,false)};
  public DrumKit(Consumer<int[]> press,Consumer<int[]> release) {
    super(press,release);setLayout(new BorderLayout());setBackground(Theme.PAPER);
    getAccessibleContext().setAccessibleName("드럼 키트 연주");
    JPanel heading=new JPanel(new BorderLayout());heading.setOpaque(false);heading.setBorder(BorderFactory.createEmptyBorder(12,18,8,18));
    JLabel title=Theme.label("DRUMS  ·  스탠다드 키트",16);title.setForeground(Theme.INK);heading.add(title);
    JLabel hint=Theme.muted("A 킥 · S 스네어 · D/F 하이햇 · G/H/J 탐 · K/L 심벌");hint.setForeground(Theme.MUTED);heading.add(hint,BorderLayout.EAST);add(heading,BorderLayout.NORTH);
  }
  public static String noteName(int pitch){for(int i=0;i<PITCHES.length;i++)if(PITCHES[i]==pitch)return NAMES[i];return "타악기 "+pitch;}
  private double scale(){return Math.max(.01,Math.min((getWidth()-24)/1000.0,(getHeight()-54)/380.0));}
  private double left(){return (getWidth()-1000*scale())/2;}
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
  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);Graphics2D g=Theme.graphics(raw);
    Theme.surface(g,3,2,getWidth()-8,getHeight()-9,22,false,false);
    double scale=scale();g.translate(left(),48);g.scale(scale,scale);
    for(Piece p:PIECES) {
      double cx=p.x+p.w/2,cy=p.y+p.h/2;boolean active=sounding(p.pitch)||(p.pitch==42&&sounding(46));
      g.setColor(new Color(40,41,43,18));g.fill(new Ellipse2D.Double(p.x+2,p.y+6,p.w,p.h));
      g.setPaint(new GradientPaint((float)p.x,(float)p.y,active?Theme.WASH:Theme.HIGHLIGHT,
          (float)p.x,(float)(p.y+p.h),active?new Color(164,165,166):new Color(211,211,209)));
      g.fill(p.shape());g.setColor(active?Theme.INK:Theme.LINE);g.setStroke(new BasicStroke(active?3:1));g.draw(p.shape());
      if(p.cymbal){g.setColor(Theme.LINE);g.setStroke(new BasicStroke(1));g.draw(new Ellipse2D.Double(p.x+12,p.y+6,p.w-24,p.h-12));}
      g.setColor(Theme.INK);g.setFont(Theme.font((int)Math.max(18,12/scale),true));
      centered(g,p.name,(int)cx,(int)(cy+p.h*.06));
      g.setColor(Theme.MUTED);g.setFont(Theme.font((int)Math.max(15,10/scale),false));
      centered(g,p.shortcut,(int)cx,(int)(cy+p.h*.06+24/Math.max(.65,scale)));
    }
    g.dispose();
  }
}
