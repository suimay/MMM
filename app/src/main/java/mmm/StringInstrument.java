package mmm;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;

/**
 * Guitar or bass seen from the front: the neck with 12 frets on the left, the body on the right,
 * and a row of chord buttons above. Every sounding note is shown where a finger would press it.
 */
public final class StringInstrument extends PlayableSurface {
  /** Letters play one note each, laid out like the piano: white A–K, black W E T Y U. */
  private static final String WHITE="ASDFGHJK", BLACK="WETYU";
  private static final int[] WHITE_STEPS={0,2,4,5,7,9,11,12}, BLACK_STEPS={1,3,6,8,10};
  /** Number keys 1–0 play the most common chords; '-' minor, '=' seventh, both minor seventh. */
  private static final String[] CHORDS={"C","D","E","F","G","A","B","Bb","F#","C#"};
  private static final int[] BASS_ROOTS={36,38,28,29,31,33,35,34,30,37};
  private static final int FRETS=15;
  // Standard open and barre voicings, low E string first; -1 = string not played.
  private static final int[][] MAJOR={
      {-1,48,52,55,60,64},{-1,-1,50,57,62,66},{40,47,52,56,59,64},{41,48,53,57,60,65},{43,47,50,55,59,67},
      {-1,45,52,57,61,64},{-1,47,54,59,63,66},{-1,46,53,58,62,65},{42,49,54,58,61,66},{-1,49,56,61,65,68}};
  private static final int[][] MINOR={
      {-1,48,55,60,63,67},{-1,-1,50,57,62,65},{40,47,52,55,59,64},{41,48,53,56,60,65},{43,50,55,58,62,67},
      {-1,45,52,57,60,64},{-1,47,54,59,62,66},{-1,46,53,58,61,65},{42,49,54,57,61,66},{-1,49,56,61,64,68}};
  private static final int[][] SEVENTH={
      {-1,48,52,58,60,64},{-1,-1,50,57,60,66},{40,47,50,56,59,64},{41,48,51,57,60,65},{43,47,50,55,59,65},
      {-1,45,52,55,61,64},{-1,47,51,57,59,66},{-1,46,53,56,62,65},{42,49,52,58,61,66},{-1,49,56,59,65,68}};
  private static final int[][] MINOR_SEVENTH={
      {-1,48,55,58,63,67},{-1,-1,50,57,60,65},{40,47,52,55,62,64},{41,48,51,56,60,65},{43,50,53,58,62,67},
      {-1,45,52,55,60,64},{-1,47,54,57,62,66},{-1,46,53,56,61,65},{42,49,52,57,61,66},{-1,49,56,59,64,68}};
  /** 0 major, 1 minor ('-'), 2 seventh ('='), 3 minor seventh ('-' and '='). */
  private static int[][] shapes(int quality){return switch(quality){case 1->MINOR;case 2->SEVENTH;case 3->MINOR_SEVENTH;default->MAJOR;};}
  private static String suffix(int quality){return switch(quality){case 1->"m";case 2->"7";case 3->"m7";default->"";};}
  private static boolean seventhKey(int code){return code==java.awt.event.KeyEvent.VK_EQUALS||code==java.awt.event.KeyEvent.VK_ADD;}
  private final Set<Integer> seventhKeys=new HashSet<>();
  /** Chord quality from the modifier keys currently held. */
  public int quality(){return (minor()?1:0)+(seventhKeys.isEmpty()?0:2);}
  private static int chordIndex(int code) {
    if(code>=java.awt.event.KeyEvent.VK_1&&code<=java.awt.event.KeyEvent.VK_9)return code-java.awt.event.KeyEvent.VK_1;
    if(code==java.awt.event.KeyEvent.VK_0)return 9;
    if(code>=java.awt.event.KeyEvent.VK_NUMPAD1&&code<=java.awt.event.KeyEvent.VK_NUMPAD9)return code-java.awt.event.KeyEvent.VK_NUMPAD1;
    if(code==java.awt.event.KeyEvent.VK_NUMPAD0)return 9;
    return -1;
  }
  private static boolean minorKey(int code){return code==java.awt.event.KeyEvent.VK_MINUS||code==java.awt.event.KeyEvent.VK_SUBTRACT;}
  private final Map<Integer,Integer> heldQuality=new HashMap<>();
  private int minorKeys;
  /** A string position: fret 0–12 on a string row (0 = highest string); row -1 means the chord button row. */
  record Position(int column,int row) {}
  private final boolean bass;
  private boolean electric;
  private JLabel titleLabel,keysLabel;
  private int octave;
  private final JLabel range=Theme.muted("");
  private final JButton lower,higher;

  public StringInstrument(boolean bass,Consumer<int[]> press,Consumer<int[]> release) {
    super(press,release);this.bass=bass;setLayout(new BorderLayout());
    getAccessibleContext().setAccessibleName(bass?"베이스 4줄 연주":"기타 6줄 연주");
    JPanel bar=new JPanel(new BorderLayout());bar.setOpaque(false);bar.setBorder(BorderFactory.createEmptyBorder(8,14,6,14));
    JLabel title=Theme.label(bass?"FINGER BASS  ·  베이스":"ACOUSTIC  ·  기타",15);titleLabel=title;title.setForeground(text());bar.add(title,BorderLayout.WEST);
    lower=Theme.secondary("‹",()->shiftOctave(-1));higher=Theme.secondary("›",()->shiftOctave(1));
    lower.setFocusable(false);higher.setFocusable(false);lower.setToolTipText("한 옥타브 낮게");higher.setToolTipText("한 옥타브 높게");
    JLabel keys=Theme.muted("글자 = 한 음 · 1–0 = 코드 · 숫자 + - 마이너 · 숫자 + = 7th · 둘 다 m7");keys.setForeground(quiet());keysLabel=keys;
    range.setForeground(quiet());
    JPanel controls=Theme.row(keys,lower,range,higher);controls.setOpaque(false);bar.add(controls,BorderLayout.EAST);add(bar,BorderLayout.NORTH);
    getInputMap().put(KeyStroke.getKeyStroke("LEFT"),"lower");getActionMap().put("lower",new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){shiftOctave(-1);}});
    getInputMap().put(KeyStroke.getKeyStroke("RIGHT"),"higher");getActionMap().put("higher",new AbstractAction(){public void actionPerformed(java.awt.event.ActionEvent e){shiftOctave(1);}});
    updateRange();
  }
  public boolean bass(){return bass;}
  /** Electric guitar: same strings, tuning and chord shapes, drawn as a red solid body with pickups. */
  public void setElectric(boolean value){
    if(bass||electric==value)return;
    electric=value;
    titleLabel.setText(value?"ELECTRIC  ·  일렉 기타":"ACOUSTIC  ·  기타");
    titleLabel.setForeground(text());
    keysLabel.setForeground(quiet());range.setForeground(quiet());
    repaint();
  }
  public boolean electric(){return electric;}
  public void shiftOctave(int direction) {
    int next=Math.max(bass?-24:-36,Math.min(bass?72:48,octave+12*Integer.signum(direction)));
    if(next!=octave){releaseAll();octave=next;updateRange();repaint();}requestFocusInWindow();
  }
  private void updateRange(){range.setText((octave==0?"기본 음역":(octave>0?"+":"")+octave/12+" 옥타브"));lower.setEnabled(octave>(bass?-24:-36));higher.setEnabled(octave<(bass?72:48));}
  private int strings(){return bass?4:6;}

  // ---- chord, note and key logic -------------------------------------------------------------
  private static final int[] OPEN_GUITAR={64,59,55,50,45,40}, OPEN_BASS={43,38,33,28};
  private int[] open(){return bass?OPEN_BASS:OPEN_GUITAR;}
  public boolean minor(){return minorKeys>0;}
  private int[] chord(int index){return chord(index,quality());}
  private int[] chord(int index,int quality) {
    if(bass)return Arrays.stream(bassShape(index,quality)).filter(p->p>=0).map(p->p+octave).toArray();
    return Arrays.stream(shapes(quality)[index]).filter(p->p>=0).map(p->p+octave).toArray();
  }
  /**
   * The way bassists play a chord, low string first (E A D G): root on the E string, the fifth two frets
   * up on A, the octave (or flat seventh) on D and the tenth (major or minor third) on G.
   * Every root sits on the E string (frets 0–10), so major and minor always sound different.
   */
  private static int[] bassShape(int index,int quality) {
    int root=BASS_ROOTS[index];if(root<28)root+=12;while(root>38)root-=12;
    boolean minor=quality==1||quality==3,seventh=quality>=2;
    return new int[]{root,root+7,root+(seventh?10:12),root+(minor?15:16)};
  }
  private int[] lowFirst(int index,int quality){return bass?bassShape(index,quality):shapes(quality)[index];}
  /** Where a chord is fretted for the pitches it actually sounds (octave shift included). */
  private List<Position> chordPositions(int index,int quality) {
    List<Position> result=new ArrayList<>();int[] shape=lowFirst(index,quality),open=open();int n=strings();
    for(int row=0;row<n;row++){int p=shape[n-1-row];if(p<0)continue;int fret=p+octave-open[row];
      if(fret>=0&&fret<=FRETS)result.add(new Position(fret,row));}
    return result;
  }
  private boolean muted(int index,int quality,int row){return lowFirst(index,quality)[strings()-1-row]<0;}
  /** Single note for a letter key, or -1. */
  private int letterPitch(int code) {
    if(code<'A'||code>'Z')return -1;
    int white=WHITE.indexOf(code),black=BLACK.indexOf(code);
    if(white<0&&black<0)return -1;
    return (bass?36:48)+(white>=0?WHITE_STEPS[white]:BLACK_STEPS[black])+octave;
  }
  /** Lowest fret that plays a pitch, preferring the thicker string on ties. */
  private Position fretFor(int pitch) {
    int best=-1,fret=99;
    for(int row=0;row<strings();row++){int f=pitch-open()[row];if(f>=0&&f<=FRETS&&f<=fret){fret=f;best=row;}}
    return best<0?null:new Position(fret,best);
  }
  @Override protected int[] notesForKey(int code) {
    int letter=letterPitch(code);if(letter>=0)return new int[]{letter};
    int index=chordIndex(code);return index<0?new int[0]:chord(index);
  }
  @Override public boolean playsKey(int code){return minorKey(code)||seventhKey(code)||super.playsKey(code);}
  /**
   * A number pressed without '-' or '=' waits this long so "6 then -" still makes Am.
   * With a modifier already held the chord starts at once. Tests set 0 for immediate chords.
   */
  public static int chordGraceMs=180;
  private final Map<Integer,javax.swing.Timer> pending=new HashMap<>();
  private void startChord(int code) {
    javax.swing.Timer timer=pending.remove(code);if(timer!=null)timer.stop();
    if(keyHeld(code))return;
    heldQuality.put(code,quality());super.keyDown(code);repaint();
  }
  private void flushPending(){for(Integer code:new ArrayList<>(pending.keySet()))startChord(code);}
  @Override public boolean keyDown(int code) {
    if(minorKey(code)){if(!heldQuality.containsKey(code)){heldQuality.put(code,1);minorKeys++;}flushPending();repaint();return true;}
    if(seventhKey(code)){seventhKeys.add(code);flushPending();repaint();return true;}
    int index=chordIndex(code);
    if(index>=0) {
      if(keyHeld(code)||pending.containsKey(code))return true;
      if(quality()!=0||chordGraceMs<=0){startChord(code);return true;}
      javax.swing.Timer timer=new javax.swing.Timer(chordGraceMs,e->startChord(code));timer.setRepeats(false);
      pending.put(code,timer);timer.start();return true;
    }
    return super.keyDown(code);
  }
  @Override public boolean keyUp(int code) {
    if(minorKey(code)){if(heldQuality.remove(code)!=null){minorKeys=Math.max(0,minorKeys-1);repaint();}return true;}
    if(seventhKey(code)){if(seventhKeys.remove(code))repaint();return true;}
    if(pending.containsKey(code))startChord(code); // a quick tap still sounds
    heldQuality.remove(code);return super.keyUp(code);
  }
  @Override public void releaseAll(){for(javax.swing.Timer t:pending.values())t.stop();pending.clear();heldQuality.clear();minorKeys=0;seventhKeys.clear();super.releaseAll();}

  // ---- geometry shared by drawing and hit testing ---------------------------------------------
  private static final int LEFT=42, CHIP_TOP=50, CHIP_HEIGHT=40;
  private int chipRight(){return getWidth()-24;}
  private int boardTop(){return CHIP_TOP+CHIP_HEIGHT+18;}
  private int boardBottom(){return Math.max(boardTop()+70,getHeight()-30);}
  private int nutX(){return LEFT+30;}
  private int neckEnd(){return Math.max(nutX()+200,(int)(getWidth()*.78));}
  /** Fret wire x for frets 1–12; spacing shrinks toward the body like a real neck. */
  private double fretX(int fret) {
    if(fret<=0)return nutX();
    double ratio=(1-Math.pow(2,-fret/12.0))/(1-Math.pow(2,-FRETS/12.0));
    return nutX()+(neckEnd()-nutX())*ratio;
  }
  private int rowY(int row){return boardTop()+14+row*Math.max(1,boardBottom()-boardTop()-28)/Math.max(1,strings()-1);}
  private Rectangle chip(int column) {
    int width=chipRight()-LEFT,x=LEFT+column*width/CHORDS.length,end=LEFT+(column+1)*width/CHORDS.length;
    return new Rectangle(x+3,CHIP_TOP,Math.max(1,end-x-6),CHIP_HEIGHT);
  }
  /** Centre of a chord button. */
  public Point chipCenter(int column){Rectangle r=chip(column);return new Point((int)r.getCenterX(),(int)r.getCenterY());}
  /** Where a finger goes for a fret on a string row; fret 0 sits just left of the nut. */
  public Point fretCenter(int fret,int row) {
    double x=fret==0?(LEFT+nutX())/2.0:(fretX(fret-1)+fretX(fret))/2+ (fret==1?2:0);
    return new Point((int)Math.round(x),rowY(row));
  }
  private Position positionAt(Point point) {
    if(point==null)return null;
    if(point.y>=CHIP_TOP&&point.y<CHIP_TOP+CHIP_HEIGHT) {
      for(int column=0;column<CHORDS.length;column++)if(chip(column).contains(point))return new Position(column,-1);
      return null;
    }
    if(point.x<LEFT-14||point.x>neckEnd()||point.y<boardTop()||point.y>boardBottom())return null;
    int fret=0;if(point.x>=nutX())for(int f=1;f<=FRETS;f++)if(point.x<fretX(f)){fret=f;break;}
    if(point.x>=fretX(FRETS))fret=FRETS;
    int row=0;for(int i=1;i<strings();i++)if(Math.abs(point.y-rowY(i))<Math.abs(point.y-rowY(row)))row=i;
    return new Position(fret,row);
  }
  @Override protected int pointerTarget(Point point) {
    Position position=positionAt(point);return position==null?0:1+position.column+(position.row+1)*(FRETS+1);
  }
  @Override protected int[] notesAt(Point point) {
    Position position=positionAt(point);if(position==null)return new int[0];
    if(position.row<0)return chord(position.column);
    return new int[]{open()[position.row]+position.column}; // a place on the neck always sounds its real pitch
  }

  // ---- what is currently fretted --------------------------------------------------------------
  private int heldChord(int column) {
    for(int code=KeyEvent.VK_0;code<=KeyEvent.VK_9;code++)if(chordIndex(code)==column&&keyHeld(code))return code;
    for(int code=KeyEvent.VK_NUMPAD0;code<=KeyEvent.VK_NUMPAD9;code++)if(chordIndex(code)==column&&keyHeld(code))return code;
    return -1;
  }
  private boolean chipActive(int column) {
    Position pointer=positionAt(pressedPoint());
    return heldChord(column)>=0||pointer!=null&&pointer.row<0&&pointer.column==column;
  }
  /** Every fretted position of held chords, held letters and the pointer. */
  private Set<Position> fretted() {
    Set<Position> result=new HashSet<>();
    Position pointer=positionAt(pressedPoint());
    if(pointer!=null){if(pointer.row<0)result.addAll(chordPositions(pointer.column,quality()));else result.add(pointer);}
    for(int column=0;column<CHORDS.length;column++){int code=heldChord(column);
      if(code>=0)result.addAll(chordPositions(column,heldQuality.getOrDefault(code,0)));}
    for(int code:new int[]{'A','S','D','F','G','H','J','K','W','E','T','Y','U'})
      if(keyHeld(code)){Position at=fretFor(letterPitch(code));if(at!=null)result.add(at);}
    return result;
  }
  /** Rows not played by a held guitar chord, to mark with ×. */
  private Set<Integer> mutedRows() {
    Set<Integer> rows=new HashSet<>();
    Position pointer=positionAt(pressedPoint());
    for(int column=0;column<CHORDS.length;column++){
      int code=heldChord(column);boolean byPointer=pointer!=null&&pointer.row<0&&pointer.column==column;
      if(code<0&&!byPointer)continue;int quality=code>=0?heldQuality.getOrDefault(code,0):quality();
      for(int row=0;row<strings();row++)if(muted(column,quality,row))rows.add(row);
    }
    return rows;
  }

  // ---- drawing --------------------------------------------------------------------------------
  private static final Color ELECTRIC_LIGHT=new Color(196,56,46), ELECTRIC_DARK=new Color(122,26,24);
  private static final Color GUITAR_LIGHT=new Color(234,168,86), GUITAR_DARK=new Color(214,140,58),
      GUITAR_LINE=new Color(110,62,20), HOLE=new Color(38,28,20), BRIDGE=new Color(43,32,24),
      ROSEWOOD=new Color(58,36,24), ROSEWOOD_DARK=new Color(36,22,14), FRET=new Color(214,210,200),
      NUT=new Color(240,234,218), GUITAR_STRING=new Color(250,222,140), BASS_LIGHT=new Color(52,53,57),
      BASS_DARK=new Color(24,25,27), BASS_STRING=new Color(214,214,210), PICKUP=new Color(12,12,13),
      DOT=new Color(244,206,96);
  private Color text(){return bass||electric?new Color(238,236,232):Theme.INK;}
  private Color quiet(){return bass?new Color(190,190,188):electric?new Color(250,226,220):GUITAR_LINE;}

  private void body(Graphics2D g,int w,int h,int top,int bottom) {
    Shape card=new RoundRectangle2D.Double(3,2,w-8,h-9,22,22);
    for(int i=4;i>=1;i--){g.setColor(new Color(35,36,38,5+(4-i)*2));g.fill(new RoundRectangle2D.Double(3+1-i/2.0,2+i,w-8+i/2.0,h-9,22,22));}
    g.setPaint(new GradientPaint(0,0,bass?BASS_LIGHT:electric?ELECTRIC_LIGHT:GUITAR_LIGHT,0,h,bass?BASS_DARK:electric?ELECTRIC_DARK:GUITAR_DARK));g.fill(card);
    Shape old=g.getClip();g.clip(card);
    int mid=(top+bottom)/2,span=bottom-top,neck=neckEnd(),bodyMid=(neck+w-58)/2;
    if(!bass && !electric) {
      g.setStroke(new BasicStroke(1f));
      for(int y=8;y<h;y+=7){g.setColor(new Color(255,236,200,y%21==1?22:12));g.drawLine(0,y,w,y+3);}
      int r=Math.max(18,Math.min(span/2-6,(w-58-neck)/2-10));
      g.setColor(new Color(90,52,20,70));g.fill(new Ellipse2D.Double(bodyMid-r-9,mid-r-9,2*r+18,2*r+18));
      g.setColor(GUITAR_LIGHT);g.fill(new Ellipse2D.Double(bodyMid-r-6,mid-r-6,2*r+12,2*r+12));
      g.setColor(HOLE);g.setStroke(new BasicStroke(3f));g.draw(new Ellipse2D.Double(bodyMid-r-5,mid-r-5,2*r+10,2*r+10));
      g.setPaint(new RadialGradientPaint(new Point2D.Double(bodyMid,mid),r,new float[]{0f,1f},new Color[]{new Color(14,10,8),HOLE}));
      g.fill(new Ellipse2D.Double(bodyMid-r,mid-r,2*r,2*r));
    } else {
      for(double at:electric?new double[]{.28,.5,.72}:new double[]{.38,.68}) {
        int px=(int)(neck+(w-58-neck)*at),pw=26,ph=span+6;
        g.setColor(new Color(0,0,0,90));g.fillRoundRect(px-pw/2+2,mid-ph/2+3,pw,ph,12,12);
        g.setColor(PICKUP);g.fillRoundRect(px-pw/2,mid-ph/2,pw,ph,12,12);
        g.setColor(new Color(80,80,82));g.drawRoundRect(px-pw/2,mid-ph/2,pw,ph,12,12);
        for(int row=0;row<strings();row++){int y=rowY(row);g.setColor(new Color(170,170,168));g.fillOval(px-4,y-4,8,8);}
      }
    }
    int bx=w-58;
    g.setColor(bass?new Color(150,150,148):BRIDGE);g.fillRoundRect(bx,top-4,22,span+8,8,8);
    if(!bass){g.setColor(new Color(245,240,228));g.fillRect(bx+6,top,3,span);}
    // The neck: rosewood fretboard, nut, frets and inlays.
    RoundRectangle2D board=new RoundRectangle2D.Double(LEFT-16,top-8,neck-LEFT+16,span+16,10,10);
    g.setColor(new Color(0,0,0,70));g.fill(new RoundRectangle2D.Double(LEFT-14,top-4,neck-LEFT+16,span+16,10,10));
    g.setPaint(new GradientPaint(0,top,ROSEWOOD,0,bottom,ROSEWOOD_DARK));g.fill(board);
    g.setColor(new Color(255,255,255,8));for(int y=top-6;y<bottom+8;y+=3)g.drawLine(LEFT-14,y,neck,y+1);
    g.setColor(NUT);g.fillRect(nutX()-5,top-8,6,span+16);
    for(int fret=1;fret<=FRETS;fret++){int x=(int)Math.round(fretX(fret));
      g.setColor(new Color(0,0,0,90));g.fillRect(x+1,top-8,2,span+16);g.setColor(FRET);g.fillRect(x-1,top-8,2,span+16);}
    g.setColor(new Color(236,230,214));
    for(int fret:new int[]{3,5,7,9,15}){double cx=(fretX(fret-1)+fretX(fret))/2;g.fill(new Ellipse2D.Double(cx-5,mid-5,10,10));}
    double twelve=(fretX(11)+fretX(12))/2;
    g.fill(new Ellipse2D.Double(twelve-5,(top+mid)/2-5,10,10));g.fill(new Ellipse2D.Double(twelve-5,(mid+bottom)/2-5,10,10));
    g.setClip(old);
  }
  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);Graphics2D g=Theme.graphics(raw);
    int w=getWidth(),h=getHeight(),top=boardTop(),bottom=boardBottom();
    body(g,w,h,top,bottom);
    // Chord buttons.
    int quality=quality();
    for(int column=0;column<CHORDS.length;column++) {
      Rectangle r=chip(column);boolean active=chipActive(column);
      RoundRectangle2D shape=new RoundRectangle2D.Double(r.x,r.y,r.width,r.height,14,14);
      g.setColor(active?Theme.ACCENT_LIGHT:bass?new Color(255,255,255,18):new Color(255,250,240,90));g.fill(shape);
      g.setStroke(new BasicStroke(active?2f:1f));g.setColor(active?Theme.ACCENT_INK:bass?new Color(255,255,255,50):new Color(120,70,24,70));g.draw(shape);
      g.setColor(active?Theme.ACCENT_INK:text());g.setFont(Theme.font(15,true));
      centered(g,CHORDS[column]+suffix(quality),r.x+r.width/2,r.y+19);
      g.setFont(Theme.font(10,true));g.setColor(active?Theme.ACCENT_INK:quiet());
      centered(g,Integer.toString((column+1)%10),r.x+r.width/2,r.y+r.height-6);
    }
    Set<Position> fretted=fretted();Set<Integer> muted=mutedRows();
    Set<Integer> sounding=new HashSet<>();for(Position p:fretted)sounding.add(p.row);
    for(int row=0;row<strings();row++) {
      int y=rowY(row);float thickness=(bass?2.2f:1f)+row*(bass?.45f:.25f);
      if(sounding.contains(row)){
        final int r0=row;int from=fretted.stream().filter(p->p.row==r0).mapToInt(p->fretCenter(p.column,r0).x).min().orElse(nutX());
        g.setStroke(new BasicStroke(thickness+6,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(DOT.getRed(),DOT.getGreen(),DOT.getBlue(),110));g.drawLine(from,y,w-36,y);
      }
      g.setStroke(new BasicStroke(thickness+1));g.setColor(new Color(0,0,0,bass?120:80));g.drawLine(LEFT-14,y+2,w-36,y+2);
      g.setStroke(new BasicStroke(thickness));g.setColor(sounding.contains(row)?DOT:bass?BASS_STRING:GUITAR_STRING);g.drawLine(LEFT-14,y,w-36,y);
      g.setColor(bass?new Color(120,120,118):new Color(245,240,228));g.fillOval(w-51,y-3,6,6);
      g.setColor(quiet());g.setFont(Theme.font(11,true));
      g.drawString(bass?new String[]{"G","D","A","E"}[row]:new String[]{"E","B","G","D","A","E"}[row],18,y+4);
      if(muted.contains(row)){g.setColor(new Color(240,236,226));g.setStroke(new BasicStroke(2f));int mx=(LEFT+nutX())/2;
        g.drawLine(mx-5,y-5,mx+5,y+5);g.drawLine(mx-5,y+5,mx+5,y-5);}
    }
    // Finger dots where each note is fretted.
    for(Position p:fretted){Point c=fretCenter(p.column,p.row);
      g.setColor(new Color(0,0,0,90));g.fillOval(c.x-10,c.y-8,20,20);
      g.setColor(DOT);g.fillOval(c.x-10,c.y-10,20,20);
      g.setColor(Theme.ACCENT_INK);g.setStroke(new BasicStroke(1.4f));g.drawOval(c.x-10,c.y-10,20,20);
      g.setColor(Theme.ORANGE);g.fillOval(c.x-4,c.y-4,8,8);}
    // Fret numbers under the neck.
    g.setFont(Theme.font(10,true));g.setColor(quiet());
    for(int fret:new int[]{1,3,5,7,9,12,15})centered(g,Integer.toString(fret),(int)((fretX(fret-1)+fretX(fret))/2),bottom+20);
    if(hasFocus())Theme.focus(g,w,h,20);g.dispose();
  }
}
