package mmm;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.function.*;
import javax.swing.*;

/** An octave-paged MIDI keyboard; mouse and typing share note ownership. */
public final class Piano extends JPanel implements KeyPlayable {
  private static final int[] SHARPS = {1,3,6,8,10};
  private static final String WHITE_SHORTCUTS = "ASDFGHJK", BLACK_SHORTCUTS = "WETYU";
  private final Map<Integer, Integer> held = new HashMap<>();
  private final IntConsumer press, release;
  private final BooleanSupplier pentatonic;
  private int mouse = -1, hover = -1;
  private int firstPitch=48;
  private int[] whites=whitePitches(firstPitch);
  /** Marimba look: rosewood bars, naturals in front and accidentals behind, on rails over resonators. */
  private boolean marimba;
  public void setMarimba(boolean value){if(marimba!=value){marimba=value;repaint();}}
  public boolean marimba(){return marimba;}
  /** 0 = acoustic piano, 4 = stage/electric piano (silver case), 81 = synth (black case, light bar). */
  private int skin;
  public void setSkin(int program){int next=program==4||program==81?program:0;if(skin!=next){skin=next;repaint();}}
  public int skin(){return skin;}

  public Piano(BooleanSupplier pentatonic, IntConsumer press, IntConsumer release) {
    this.pentatonic = pentatonic;
    this.press = press;
    this.release = release;
    setFocusable(true);
    setOpaque(false);
    setPreferredSize(new Dimension(900, 122));
    setMinimumSize(new Dimension(300, 84));
    setToolTipText("피아노 건반");
    getAccessibleContext().setAccessibleName("피아노 건반 "+rangeLabel());
    getAccessibleContext().setAccessibleDescription("흰 건반 A S D F G H J K, 검은 건반 W E T Y U. 좌우 방향키로 음역 이동, Home으로 기본 음역.");
    addKeyListener(
        new KeyAdapter() {
          public void keyPressed(KeyEvent e) {
            if (e.isControlDown() || e.isMetaDown() || e.isAltDown()) return;
            keyDown(e.getKeyCode());
          }

          public void keyReleased(KeyEvent e) {
            keyUp(e.getKeyCode());
          }
        });
    addMouseListener(
        new MouseAdapter() {
          public void mousePressed(MouseEvent e) {
            if (!SwingUtilities.isLeftMouseButton(e)) return;
            requestFocusInWindow();
            setMouse(playableAt(e.getPoint()));
          }

          public void mouseReleased(MouseEvent e) {
            if (SwingUtilities.isLeftMouseButton(e)) setMouse(-1);
          }

          public void mouseExited(MouseEvent e) {
            hover = -1;
            setMouse(-1);
          }
        });
    addMouseMotionListener(new MouseMotionAdapter() {
      public void mouseMoved(MouseEvent e) {hover=playableAt(e.getPoint());repaint();}
      public void mouseDragged(MouseEvent e) {
        if ((e.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) != 0) setMouse(playableAt(e.getPoint()));
      }
    });
    addFocusListener(
        new FocusAdapter() {
          public void focusLost(FocusEvent e) {
            releaseAll();
          }
        });
    bind("LEFT","lower-octave",()->shiftOctave(-1));
    bind("RIGHT","higher-octave",()->shiftOctave(1));
    bind("HOME","default-range",this::resetRange);
  }

  @Override public boolean playsKey(int code) {
    return code >= 'A' && code <= 'Z' && (WHITE_SHORTCUTS.indexOf(code) >= 0 || BLACK_SHORTCUTS.indexOf(code) >= 0);
  }
  @Override public boolean keyDown(int code) {
    if (!playsKey(code)) return false;
    int i = WHITE_SHORTCUTS.indexOf(code), sharp = BLACK_SHORTCUTS.indexOf(code);
    int p = i >= 0 ? pitch(i) : sharpPitch(sharp);
    if (allowed(p) && !held.containsKey(code)) {
      boolean already = down(p);
      held.put(code, p);
      if (!already) press.accept(p);
      repaint();
    }
    return true;
  }
  @Override public boolean keyUp(int code) {
    Integer p = held.remove(code);
    if (p == null) return false;
    if (!down(p)) release.accept(p);
    repaint();
    return true;
  }

  private void bind(String key,String name,Runnable action) {
    getInputMap().put(KeyStroke.getKeyStroke(key),name);
    getActionMap().put(name,new AbstractAction(){public void actionPerformed(ActionEvent event){action.run();}});
  }
  private static int[] whitePitches(int first) {
    return java.util.stream.IntStream.rangeClosed(first,Math.min(Model.MAX_PITCH,first+36))
        .filter(p->switch(p%12){case 0,2,4,5,7,9,11 -> true;default -> false;}).toArray();
  }
  public int firstPitch(){return firstPitch;}
  public int lastPitch(){return Math.min(Model.MAX_PITCH,firstPitch+36);}
  public String rangeLabel(){return NoteCanvas.noteName(firstPitch())+"–"+NoteCanvas.noteName(lastPitch());}
  public boolean canShift(int direction){return direction<0?firstPitch>0:direction>0 && firstPitch<96;}
  public void shiftOctave(int direction){setFirstPitch(Math.max(0,Math.min(96,firstPitch+Integer.signum(direction)*12)));}
  public void resetRange(){setFirstPitch(48);}
  /** Starts the visible keys at a C suited to the instrument (e.g. C1 for contrabass). */
  public void startAt(int pitch){setFirstPitch(Math.max(0,Math.min(96,pitch)));}
  private void setFirstPitch(int value) {
    if(value==firstPitch)return;
    releaseAll();hover=-1;int previous=firstPitch;firstPitch=value;whites=whitePitches(value);
    getAccessibleContext().setAccessibleName("피아노 건반 "+rangeLabel());
    firePropertyChange("pitchRange",previous,value);repaint();
  }
  private int sharpPitch(int i){return firstPitch+12+SHARPS[i];}

  @Override public Dimension getPreferredSize() {
    Dimension size=super.getPreferredSize();
    Window window=SwingUtilities.getWindowAncestor(this);
    if(window!=null && window.getHeight()>0 && window.getHeight()<780)
      return new Dimension(size.width,Math.min(size.height,marimba?120:84));
    return size;
  }

  private boolean down(int p) {return mouse == p || held.containsValue(p);}
  private boolean allowed(int p) {
    return !pentatonic.getAsBoolean() || switch(Math.floorMod(p,12)){case 0,2,4,7,9 -> true;default -> false;};
  }
  private void setMouse(int next) {
    if(next==mouse)return;
    int previous=mouse;mouse=-1;
    if(previous>=0 && !down(previous))release.accept(previous);
    if(next>=0) {
      boolean already=down(next);mouse=next;
      if(!already)press.accept(next);
    }
    repaint();
  }

  /** Shared geometry keeps visible keys and mouse hit testing aligned at any size. */
  private Rectangle whiteBounds(int i) {
    int width=Math.max(0,getWidth()-2), x=1+i*width/whites.length, end=1+(i+1)*width/whites.length;
    if(marimba) {
      // Front row: bars hang from the middle rail and get shorter toward the high end.
      int top=frontTop(),room=Math.max(8,getHeight()-top-3);
      int length=(int)Math.round(room*(1-.30*i/Math.max(1,whites.length-1)));
      return new Rectangle(x+2,top,Math.max(0,end-x-4),Math.max(6,length));
    }
    return new Rectangle(x,1,Math.max(0,end-x),Math.max(0,getHeight()-2));
  }
  private int frontTop(){return (int)Math.round(getHeight()*.40);}
  private Rectangle blackBounds(int i) {
    if(marimba) {
      int width=Math.max(0,getWidth()-2), slot=width/Math.max(1,whites.length);
      int center=1+(i+1)*width/whites.length, w=Math.max(4,slot-4);
      int room=frontTop()-6, length=(int)Math.round(room*(1-.30*i/Math.max(1,whites.length-1)));
      return new Rectangle(center-w/2,frontTop()-4-length,w,Math.max(6,length));
    }
    Rectangle white=whiteBounds(i);
    int width=Math.max(1,(int)Math.round(white.width*.60));
    return new Rectangle(white.x+white.width-width/2,1,width,Math.max(0,(int)Math.round((getHeight()-2)*.62)));
  }
  private boolean sharpAfter(int i) {
    return i<whites.length-1 && switch(whites[i]%12){case 0,2,5,7,9 -> true;default -> false;};
  }
  private int physicalAt(Point point) {
    for(int i=0;i<whites.length;i++)if(sharpAfter(i) && blackBounds(i).contains(point))return whites[i]+1;
    for(int i=0;i<whites.length;i++)if(whiteBounds(i).contains(point))return whites[i];
    return -1;
  }
  private int playableAt(Point point) {int p=physicalAt(point);return p>=0 && allowed(p)?p:-1;}

  @Override public String getToolTipText(MouseEvent event) {
    int p=physicalAt(event.getPoint());
    if(p<0)return null;
    return solfege(p)+" · "+NoteCanvas.noteName(p)+(allowed(p)?"":" · 5음계 모드에서는 쉬는 건반");
  }

  public int pitch(int i) {
    return firstPitch+12
        + (pentatonic.getAsBoolean()
                ? new int[] {0, 2, 4, 7, 9, 12, 14, 16}
                : new int[] {0, 2, 4, 5, 7, 9, 11, 12})
            [i];
  }

  public void releaseAll() {
    Set<Integer> pitches=new HashSet<>(held.values());
    if(mouse>=0)pitches.add(mouse);
    held.clear();
    mouse = -1;
    for(int p:pitches)release.accept(p);
    repaint();
  }

  @Override
  protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);
    Graphics2D g = (Graphics2D) raw.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    if(marimba){paintMarimba(g);g.dispose();return;}
    if(skin!=0) {
      // the case around the keys: brushed silver for the stage piano, black with a light bar for the synth
      g.setPaint(skin==4?new GradientPaint(0,0,new Color(214,216,220),0,getHeight(),new Color(150,154,160))
          :new GradientPaint(0,0,new Color(52,54,60),0,getHeight(),new Color(18,19,22)));
      g.fillRoundRect(0,0,getWidth(),getHeight(),12,12);
      if(skin==81){g.setColor(Theme.ACCENT);g.fillRoundRect(6,2,getWidth()-12,3,3,3);}
    }
    for(int i=0;i<whites.length;i++) {
      int p=whites[i];Rectangle key=whiteBounds(i);
      if(down(p))Theme.accentSurface(g,key.x+1,key.y+1,Math.max(1,key.width-3),Math.max(1,key.height-5),7,true);
      else Theme.surface(g,key.x+1,key.y+1,Math.max(1,key.width-3),Math.max(1,key.height-5),7,false,false);
      if(skin==4&&!down(p)){g.setColor(new Color(255,250,236,70));g.fillRoundRect(key.x+1,key.y+1,key.width-3,key.height-5,7,7);}
      if(skin==81&&!down(p)){g.setColor(new Color(200,214,255,40));g.fillRoundRect(key.x+1,key.y+1,key.width-3,key.height-5,7,7);}
      if(!allowed(p)){g.setColor(new Color(130,130,130,45));g.fillRoundRect(key.x+1,key.y+1,key.width-3,key.height-5,7,7);}
      if(hover==p && allowed(p)){g.setColor(Theme.MUTED);g.drawRoundRect(key.x+1,key.y+1,key.width-3,key.height-5,7,7);}
      String shortcut=shortcut(p);
      g.setColor(allowed(p)?Theme.INK:Theme.MUTED);
      centered(g,solfege(p),key,getHeight()-26,Theme.font(12,!shortcut.isEmpty()));
      if(!shortcut.isEmpty())centered(g,shortcut,key,getHeight()-10,Theme.font(10,true));
      else if(p%12==0)centered(g,NoteCanvas.noteName(p),key,getHeight()-10,Theme.font(10,false));
    }
    for(int i=0;i<whites.length;i++)if(sharpAfter(i)) {
      int p=whites[i]+1;Rectangle key=blackBounds(i);
      Theme.surface(g,key.x,key.y,Math.max(1,key.width-1),Math.max(1,key.height-3),5,down(p),true);
      if(!allowed(p)){g.setColor(new Color(220,220,218,100));g.fillRoundRect(key.x,key.y,key.width-1,key.height-3,5,5);}
      if(hover==p && allowed(p)){g.setColor(Theme.MUTED);g.drawRoundRect(key.x,key.y,key.width-1,key.height-3,5,5);}
      if(down(p)){g.setColor(Theme.ACCENT);g.fillRoundRect(key.x+3,key.y+key.height-9,Math.max(2,key.width-6),3,3,3);}
      String shortcut=shortcut(p);
      if(!shortcut.isEmpty()) {
        g.setColor(down(p)?Color.WHITE:new Color(225,222,215));
        centered(g,shortcut,key,key.y+key.height-10,Theme.font(10,false));
      }
    }
    if(skin!=0) {
      // key slip across the top: brushed silver on the stage piano, black with a light bar on the synth
      int slip=Math.max(8,getHeight()/9);
      g.setPaint(skin==4?new GradientPaint(0,0,new Color(226,228,232),0,slip,new Color(160,164,170))
          :new GradientPaint(0,0,new Color(46,48,54),0,slip,new Color(14,15,18)));
      g.fillRect(0,0,getWidth(),slip);
      if(skin==81){g.setColor(Theme.ACCENT);g.fillRect(8,slip-3,getWidth()-16,2);}
      else{g.setColor(new Color(110,114,120));g.drawLine(0,slip-1,getWidth(),slip-1);}
      g.setColor(skin==4?new Color(60,62,66):new Color(200,204,214));
      g.setFont(Theme.font(9,true));
      g.drawString(skin==4?"STAGE PIANO":"SYNTH",10,slip-2);
    }
    if (hasFocus()) {
      g.setColor(Theme.ORANGE);
      g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
    }
    g.dispose();
  }

  private static final Color ROSE_LIGHT=new Color(176,92,58), ROSE_DARK=new Color(118,52,30),
      RAIL=new Color(58,44,36), MALLET=new Color(214,52,46), TUBE=new Color(44,40,38);

  private void paintMarimba(Graphics2D g) {
    int w=getWidth(),h=getHeight();
    // frame and resonator tubes seen between the bars
    g.setPaint(new GradientPaint(0,0,new Color(70,58,50),0,h,new Color(28,24,22)));g.fillRoundRect(0,0,w,h,10,10);
    for(int i=0;i<whites.length;i++){Rectangle k=whiteBounds(i);g.setColor(TUBE);g.fillRect(k.x+k.width/2-3,k.y,6,h-k.y);}
    // rails with pins: one under the back row, one under the front row
    for(int y:new int[]{frontTop()-3,frontTop()+Math.max(10,(h-frontTop())/2)}){g.setColor(RAIL);g.fillRect(0,y-2,w,5);}
    for(int i=0;i<whites.length;i++)bar(g,whiteBounds(i),whites[i],true);
    for(int i=0;i<whites.length;i++)if(sharpAfter(i))bar(g,blackBounds(i),whites[i]+1,false);
    // two mallets: bars left of the middle belong to the left hand, the rest to the right hand
    // one struck bar goes to the hand on its side; two or more are split, lowest to the left hand
    java.util.List<Rectangle> struck=new java.util.ArrayList<>();
    for(int i=0;i<whites.length;i++)
      for(int p:sharpAfter(i)?new int[]{whites[i],whites[i]+1}:new int[]{whites[i]})
        if(down(p))struck.add(p==whites[i]?whiteBounds(i):blackBounds(i));
    struck.sort(java.util.Comparator.comparingInt(r->r.x));
    Rectangle left=null,right=null;
    if(struck.size()==1){if(struck.get(0).getCenterX()<w/2.0)left=struck.get(0);else right=struck.get(0);}
    else if(struck.size()>1){left=struck.get(0);right=struck.get(struck.size()-1);}
    mallet(g,left,w*0.30,true);
    mallet(g,right,w*0.70,false);
    g.setColor(new Color(255,240,226,90));g.setStroke(new BasicStroke(1f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,1f,new float[]{4,4},0));
    g.drawLine(w/2,2,w/2,h-2);g.setStroke(new BasicStroke(1f));
    if (hasFocus()) {g.setColor(Theme.ORANGE);g.drawRect(0,0,w-1,h-1);}
  }

  /** A yarn mallet: striking the given bar, or resting above the middle of its half. */
  private void mallet(Graphics2D g,Rectangle bar,double restX,boolean leftHand){
    int h=getHeight();
    double hx=bar==null?restX:bar.getCenterX(),hy=bar==null?frontTop()-14:bar.getCenterY();
    double sx=hx+(leftHand?-70:70),sy=h+30; // the stick runs toward the player
    if(bar==null){g.setColor(new Color(0,0,0,70));g.fillOval((int)hx-8,(int)hy+10,16,6);}
    g.setStroke(new BasicStroke(4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    g.setColor(new Color(150,110,60));g.drawLine((int)hx,(int)hy,(int)sx+1,(int)sy+1);
    g.setColor(new Color(226,200,150));g.setStroke(new BasicStroke(2.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.drawLine((int)hx,(int)hy,(int)sx,(int)sy);
    g.setStroke(new BasicStroke(1f));
    g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(hx-3,hy-4),11f,new float[]{0f,1f},new Color[]{new Color(240,96,86),MALLET.darker()}));
    g.fillOval((int)hx-9,(int)hy-9,18,18);
    g.setColor(new Color(255,255,255,110));g.fillOval((int)hx-5,(int)hy-6,6,5);
    if(bar==null){g.setFont(Theme.font(10,true));g.setColor(new Color(255,236,220));centered(g,leftHand?"왼손":"오른손",new Rectangle((int)hx-30,(int)hy-30,60,10),(int)hy-14,Theme.font(10,true));}
  }

  private void bar(Graphics2D g,Rectangle k,int p,boolean front) {
    boolean on=down(p);
    g.setColor(new Color(0,0,0,90));g.fillRoundRect(k.x+2,k.y+3,k.width,k.height,6,6);
    g.setPaint(new GradientPaint(k.x,k.y,on?ROSE_LIGHT.brighter():ROSE_LIGHT,k.x,k.y+k.height,on?ROSE_LIGHT:ROSE_DARK));
    g.fillRoundRect(k.x,k.y,k.width,k.height,6,6);
    g.setColor(new Color(255,220,190,28));
    for(int x=k.x+3;x<k.x+k.width-2;x+=4)g.drawLine(x,k.y+3,x+1,k.y+k.height-3);
    if(!allowed(p)){g.setColor(new Color(20,20,20,110));g.fillRoundRect(k.x,k.y,k.width,k.height,6,6);}
    if(on){g.setColor(Theme.ACCENT_LIGHT);g.setStroke(new BasicStroke(2f));g.drawRoundRect(k.x,k.y,k.width-1,k.height-1,6,6);g.setStroke(new BasicStroke(1f));}
    else if(hover==p && allowed(p)){g.setColor(new Color(255,240,225,120));g.drawRoundRect(k.x,k.y,k.width-1,k.height-1,6,6);}
    // pin where the cord holds the bar
    g.setColor(new Color(200,196,188));g.fillOval(k.x+k.width/2-2,front?k.y+3:k.y+k.height-7,4,4);
    String shortcut=shortcut(p);
    g.setColor(new Color(255,240,226));
    if(front) {
      centered(g,solfege(p),k,k.y+Math.min(k.height-14,30),Theme.font(11,!shortcut.isEmpty()));
      if(!shortcut.isEmpty())centered(g,shortcut,k,k.y+Math.min(k.height-3,45),Theme.font(10,true));
    } else if(!shortcut.isEmpty())centered(g,shortcut,k,k.y+k.height-10,Theme.font(10,true));
  }

  private String shortcut(int p) {
    for(int i=0;i<WHITE_SHORTCUTS.length();i++)if(pitch(i)==p)return Character.toString(WHITE_SHORTCUTS.charAt(i));
    if(!pentatonic.getAsBoolean())for(int i=0;i<SHARPS.length;i++)if(sharpPitch(i)==p)return Character.toString(BLACK_SHORTCUTS.charAt(i));
    return "";
  }
  private static void centered(Graphics2D g,String text,Rectangle key,int baseline,Font font) {
    g.setFont(font);g.drawString(text,key.x+(key.width-g.getFontMetrics().stringWidth(text))/2,baseline);
  }

  public static String solfege(int pitch) {
    return new String[] {"도", "도♯", "레", "레♯", "미", "파", "파♯", "솔", "솔♯", "라", "라♯", "시"}
        [Math.floorMod(pitch, 12)];
  }
}
