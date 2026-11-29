package mmm;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.function.Consumer;
import javax.swing.*;

/** Matte instrument surface; chord and fret geometry is shared with pointer hit testing. */
public final class StringInstrument extends PlayableSurface {
  private static final String KEYS="ASDFGHJK";
  private static final String[] CHORDS={"Em","Am","Dm","G","C","F","Bb","Bdim"};
  private static final int[] ROOTS={28,33,38,31,36,29,34,35};
  private static final int[] SCALE={0,2,3,5,7,8,10,12};
  // Six playable chord tones, including inversions on the lowest string.
  private static final int[][] GUITAR={
      {40,47,52,55,59,64},{40,45,52,57,60,64},{41,45,50,57,62,65},{43,47,50,55,59,67},
      {43,48,52,55,60,64},{41,48,53,57,60,65},{41,46,53,58,62,65},{41,47,53,59,62,65}};
  private record Position(int column,int row) {}
  private final boolean bass;
  private int octave;
  private boolean chords=true;
  private final JLabel range=Theme.muted("");
  private final JButton lower,higher;
  public StringInstrument(boolean bass,Consumer<int[]> press,Consumer<int[]> release) {
    super(press,release);this.bass=bass;setLayout(new BorderLayout());
    getAccessibleContext().setAccessibleName(bass?"베이스 4줄 연주":"기타 6줄 연주");
    JPanel bar=new JPanel(new BorderLayout());bar.setOpaque(false);bar.setBorder(BorderFactory.createEmptyBorder(8,14,6,14));
    JLabel title=Theme.label(bass?"FINGER BASS  ·  베이스":"ACOUSTIC  ·  기타",15);title.setForeground(bass?new Color(238,236,232):Theme.INK);bar.add(title,BorderLayout.WEST);
    JToggleButton chord=new JToggleButton("코드",true),note=new JToggleButton("노트");
    ButtonGroup modes=new ButtonGroup();modes.add(chord);modes.add(note);
    chord.setFocusable(false);note.setFocusable(false);
    chord.addActionListener(e->{releaseAll();chords=true;repaint();requestFocusInWindow();});
    note.addActionListener(e->{releaseAll();chords=false;repaint();requestFocusInWindow();});
    lower=Theme.secondary("‹",()->shiftOctave(-1));higher=Theme.secondary("›",()->shiftOctave(1));
    lower.setFocusable(false);higher.setFocusable(false);lower.setToolTipText("한 옥타브 낮게");higher.setToolTipText("한 옥타브 높게");
    JPanel controls=Theme.row(lower,range,higher,chord,note);controls.setOpaque(false);bar.add(controls,BorderLayout.EAST);add(bar,BorderLayout.NORTH);
    getInputMap().put(KeyStroke.getKeyStroke("LEFT"),"lower");getActionMap().put("lower",new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){shiftOctave(-1);}});
    getInputMap().put(KeyStroke.getKeyStroke("RIGHT"),"higher");getActionMap().put("higher",new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){shiftOctave(1);}});
    updateRange();
  }
  public boolean bass(){return bass;}
  public void shiftOctave(int direction) {
    int next=Math.max(bass?-24:-36,Math.min(bass?72:48,octave+12*Integer.signum(direction)));
    if(next!=octave){releaseAll();octave=next;updateRange();repaint();}requestFocusInWindow();
  }
  private void updateRange(){range.setText((octave==0?"기본 음역":(octave>0?"+":"")+octave/12+" 옥타브"));range.setForeground(bass?new Color(200,200,198):new Color(90,52,20));lower.setEnabled(octave>(bass?-24:-36));higher.setEnabled(octave<(bass?72:48));}
  private int strings(){return bass?4:6;}
  private int boardTop(){return 92;}
  private int boardBottom(){return Math.max(boardTop()+65,getHeight()-18);}
  private int rowY(int row){return boardTop()+24+row*Math.max(1,boardBottom()-boardTop()-48)/Math.max(1,strings()-1);}
  private int[] chord(int index) {
    if(bass)return new int[]{ROOTS[index]+octave};
    return Arrays.stream(GUITAR[index]).filter(p->p>=0).map(p->p+octave).toArray();
  }
  private int stringPitch(int row,int column) {
    if(!chords){int[] open=bass?new int[]{43,38,33,28}:new int[]{64,59,55,50,45,40};return open[row]+column+octave;}
    if(bass){int third=(column==0||column==1||column==2||column==7)?3:4;int[] intervals={12,column==7?6:7,third,0};return ROOTS[column]+intervals[row]+octave;}
    int p=GUITAR[column][5-row];return p<0?-1:p+octave;
  }
  @Override protected int[] notesForKey(int code) {
    int i=KEYS.indexOf(code);if(i<0)return new int[0];
    return chords?chord(i):new int[]{(bass?28:40)+SCALE[i]+octave};
  }
  private Position positionAt(Point point) {
    if(point==null)return null;
    int count=chords?8:13,left=42,width=Math.max(1,getWidth()-66);
    if(point.x<left||point.x>=left+width||point.y<52||point.y>boardBottom())return null;
    int column=Math.min(count-1,(point.x-left)*count/width);
    if(point.y<boardTop())return new Position(column,-1);
    int row=0;for(int i=1;i<strings();i++)if(Math.abs(point.y-rowY(i))<Math.abs(point.y-rowY(row)))row=i;
    return new Position(column,row);
  }
  @Override protected int pointerTarget(Point point) {
    Position position=positionAt(point);return position==null?0:1+position.column+(position.row+1)*13;
  }
  @Override protected int[] notesAt(Point point) {
    Position position=positionAt(point);if(position==null)return new int[0];
    if(position.row<0)return chords?chord(position.column):new int[]{(bass?28:40)+position.column+octave};
    int pitch=stringPitch(position.row,position.column);return pitch<0?new int[0]:new int[]{pitch};
  }
  private boolean activeCell(int row,int column) {
    Position pointer=positionAt(pressedPoint());
    if(pointer!=null && pointer.column==column) {
      if(pointer.row==row)return true;
      if(pointer.row<0 && (chords && !bass || row==strings()-1))return true;
    }
    if(chords)return keyHeld(KEYS.charAt(column)) && (!bass || row==strings()-1);
    for(int i=0;i<SCALE.length;i++)if(column==SCALE[i] && row==strings()-1 && keyHeld(KEYS.charAt(i)))return true;
    return false;
  }
  // Guitar: warm orange spruce top with a round sound hole. Bass: black body, no hole, two pickups.
  private static final Color GUITAR_LIGHT=new Color(234,168,86), GUITAR_DARK=new Color(214,140,58),
      GUITAR_LINE=new Color(120,70,24), HOLE=new Color(38,28,20), BRIDGE=new Color(43,32,24),
      GUITAR_STRING=new Color(250,222,140), BASS_LIGHT=new Color(52,53,57), BASS_DARK=new Color(24,25,27),
      BASS_STRING=new Color(214,214,210), PICKUP=new Color(12,12,13);
  private Color text(){return bass?new Color(238,236,232):Theme.INK;}
  private Color quiet(){return bass?new Color(170,170,168):GUITAR_LINE;}
  private void body(Graphics2D g,int w,int h,int top,int bottom) {
    Shape card=new RoundRectangle2D.Double(3,2,w-8,h-9,22,22);
    for(int i=4;i>=1;i--){g.setColor(new Color(35,36,38,5+(4-i)*2));g.fill(new RoundRectangle2D.Double(3+1-i/2.0,2+i,w-8+i/2.0,h-9,22,22));}
    g.setPaint(new GradientPaint(0,0,bass?BASS_LIGHT:GUITAR_LIGHT,0,h,bass?BASS_DARK:GUITAR_DARK));g.fill(card);
    Shape old=g.getClip();g.clip(card);
    int mid=(top+bottom)/2,span=bottom-top;
    if(!bass) {
      // Faint grain, then the rosette and sound hole sitting under the strings.
      g.setStroke(new BasicStroke(1f));
      for(int y=8;y<h;y+=7){g.setColor(new Color(255,236,200,y%21==1?22:12));g.drawLine(0,y,w,y+3);}
      // Kept between the chord names above and the key letters below so no label is covered.
      int r=Math.max(20,Math.min((int)(span*.40),Math.min(mid-104,bottom-22-mid))),cx=(int)(w*.64);
      g.setColor(new Color(90,52,20,70));g.fill(new Ellipse2D.Double(cx-r-9,mid-r-9,2*r+18,2*r+18));
      g.setColor(GUITAR_LIGHT);g.fill(new Ellipse2D.Double(cx-r-6,mid-r-6,2*r+12,2*r+12));
      g.setColor(HOLE);g.setStroke(new BasicStroke(3f));g.draw(new Ellipse2D.Double(cx-r-5,mid-r-5,2*r+10,2*r+10));
      g.setPaint(new RadialGradientPaint(new Point2D.Double(cx,mid),r,new float[]{0f,1f},new Color[]{new Color(14,10,8),HOLE}));
      g.fill(new Ellipse2D.Double(cx-r,mid-r,2*r,2*r));
    } else {
      // Cream pickguard with two pickups and pole pieces: the bass's answer to a sound hole.
      int gx=(int)(w*.50),gr=w-72,gt=top+4,gb=bottom-18;
      Path2D guard=new Path2D.Double();
      guard.moveTo(gx+30,gt);guard.lineTo(gr-20,gt);guard.quadTo(gr,gt,gr,gt+20);
      guard.lineTo(gr,gb-20);guard.quadTo(gr,gb,gr-20,gb);guard.lineTo(gx+60,gb);
      guard.curveTo(gx+10,gb,gx-10,mid+30,gx+6,mid);guard.curveTo(gx-6,gt+30,gx,gt,gx+30,gt);guard.closePath();
      g.setColor(new Color(0,0,0,110));g.fill(AffineTransform.getTranslateInstance(2,3).createTransformedShape(guard));
      g.setColor(new Color(236,232,224));g.fill(guard);
      g.setColor(new Color(190,186,178));g.setStroke(new BasicStroke(1.5f));g.draw(guard);
      for(double at:new double[]{.62,.78}) {
        int px=(int)(w*at),pw=30,ph=Math.max(24,gb-gt-26);
        g.setColor(new Color(0,0,0,70));g.fillRoundRect(px-pw/2+1,mid-ph/2+2,pw,ph,12,12);
        g.setColor(PICKUP);g.fillRoundRect(px-pw/2,mid-ph/2,pw,ph,12,12);
        for(int row=0;row<strings();row++){int y=rowY(row);g.setColor(new Color(170,170,168));g.fillOval(px-4,y-4,8,8);}
      }
    }
    // Bridge where the strings end.
    int bx=w-58;
    g.setColor(bass?new Color(150,150,148):BRIDGE);
    g.fillRoundRect(bx,top+6,22,Math.max(10,span-12),8,8);
    if(!bass){g.setColor(new Color(245,240,228));g.fillRect(bx+6,top+10,3,Math.max(6,span-20));}
    g.setClip(old);
  }
  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);Graphics2D g=Theme.graphics(raw);
    int w=getWidth(),h=getHeight(),top=boardTop(),bottom=boardBottom();
    body(g,w,h,top,bottom);
    int count=chords?8:13,left=42,width=Math.max(1,w-66);
    for(int column=0;column<count;column++) {
      int x=left+column*width/count,end=left+(column+1)*width/count,cx=(x+end)/2;
      boolean active=false;for(int row=0;row<strings();row++)active|=activeCell(row,column);
      if(chords) {
        Shape strip=new RoundRectangle2D.Double(x+3,57,Math.max(1,end-x-7),bottom-54,12,12);
        g.setColor(active?new Color(Theme.ACCENT_LIGHT.getRed(),Theme.ACCENT_LIGHT.getGreen(),Theme.ACCENT_LIGHT.getBlue(),bass?120:150)
            :new Color(255,255,255,bass?10:26));
        g.fill(strip);
        g.setStroke(new BasicStroke(active?2f:1f));
        g.setColor(active?Theme.ACCENT_LIGHT:new Color(255,255,255,bass?30:60));g.draw(strip);
      } else {
        g.setColor(column==0?(bass?new Color(225,225,222):new Color(250,240,220)):new Color(quiet().getRed(),quiet().getGreen(),quiet().getBlue(),bass?120:150));
        g.setStroke(new BasicStroke(column==0?4:1.5f));
        g.drawLine(x,top,x,bottom);
        if(Set.of(3,5,7,9,12).contains(column)){g.setColor(bass?new Color(230,230,228):new Color(250,240,220));g.fillOval(cx-4,(top+bottom)/2-4,8,8);}
      }
      g.setColor(text());g.setFont(Theme.font(chords?16:12,chords));
      centered(g,chords?CHORDS[column]:Integer.toString(column),cx,78);
      if(chords){g.setFont(Theme.font(10,true));g.setColor(quiet());centered(g,String.valueOf(KEYS.charAt(column)),cx,bottom-4);}
    }
    for(int row=0;row<strings();row++) {
      int y=rowY(row);float thickness=(bass?2.2f:1f)+row*(bass?.45f:.25f);
      g.setStroke(new BasicStroke(thickness+1));g.setColor(new Color(0,0,0,bass?120:70));g.drawLine(left,y+2,w-36,y+2);
      g.setStroke(new BasicStroke(thickness));g.setColor(bass?BASS_STRING:GUITAR_STRING);g.drawLine(left,y,w-36,y);
      g.setColor(bass?new Color(120,120,118):new Color(245,240,228));g.fillOval(w-51,y-3,6,6); // bridge pin
      g.setColor(quiet());g.setFont(Theme.font(11,true));g.drawString(Integer.toString(row+1),18,y+4);
      for(int column=0;column<count;column++)if(activeCell(row,column)) {
        int cx=left+(2*column+1)*width/(2*count);
        g.setColor(Theme.HIGHLIGHT);g.fillOval(cx-10,y-10,20,20);
        Theme.surface(g,cx-8,y-8,16,16,16,true,true);
        g.setColor(Theme.ORANGE);g.fillOval(cx-4,y-4,8,8);
      }
    }
    if(hasFocus())Theme.focus(g,w,h,20);g.dispose();
  }
}
