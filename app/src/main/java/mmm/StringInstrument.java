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
    JLabel title=Theme.label(bass?"FINGER BASS  ·  베이스":"ACOUSTIC  ·  기타",15);title.setForeground(Theme.INK);bar.add(title,BorderLayout.WEST);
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
  private void updateRange(){range.setText((octave==0?"기본 음역":(octave>0?"+":"")+octave/12+" 옥타브"));range.setForeground(Theme.MUTED);lower.setEnabled(octave>(bass?-24:-36));higher.setEnabled(octave<(bass?72:48));}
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
  @Override protected void paintComponent(Graphics raw) {
    super.paintComponent(raw);Graphics2D g=Theme.graphics(raw);
    int w=getWidth(),h=getHeight(),top=boardTop(),bottom=boardBottom();
    Theme.surface(g,3,2,w-8,h-9,22,false,false);
    int count=chords?8:13,left=42,width=Math.max(1,w-66);
    for(int column=0;column<count;column++) {
      int x=left+column*width/count,end=left+(column+1)*width/count,cx=(x+end)/2;
      boolean active=false;for(int row=0;row<strings();row++)active|=activeCell(row,column);
      if(chords)Theme.surface(g,x+3,57,Math.max(1,end-x-7),bottom-54,12,active,false);
      else {
        g.setColor(column==0?Theme.MUTED:Theme.LINE);g.setStroke(new BasicStroke(column==0?3:1));
        g.drawLine(x,top,x,bottom);
        if(Set.of(3,5,7,9,12).contains(column)){g.setColor(Theme.MUTED);g.fillOval(cx-3,(top+bottom)/2-3,6,6);}
      }
      g.setColor(Theme.INK);g.setFont(Theme.font(chords?16:12,chords));
      centered(g,chords?CHORDS[column]:Integer.toString(column),cx,78);
      if(chords){g.setFont(Theme.font(10,false));g.setColor(Theme.MUTED);centered(g,String.valueOf(KEYS.charAt(column)),cx,bottom-4);}
    }
    for(int row=0;row<strings();row++) {
      int y=rowY(row);float thickness=(bass?2f:1f)+row*.20f;
      g.setStroke(new BasicStroke(thickness+1));g.setColor(Theme.HIGHLIGHT);g.drawLine(left,y+1,w-24,y+1);
      g.setStroke(new BasicStroke(thickness));g.setColor(Theme.MUTED);g.drawLine(left,y,w-24,y);
      g.setFont(Theme.font(11,false));g.drawString(Integer.toString(row+1),18,y+4);
      for(int column=0;column<count;column++)if(activeCell(row,column)) {
        int cx=left+(2*column+1)*width/(2*count);
        Theme.surface(g,cx-8,y-8,16,16,16,true,true);
        g.setColor(Theme.ORANGE);g.fillOval(cx-4,y-4,8,8);
      }
    }
    if(hasFocus())Theme.focus(g,w,h,20);g.dispose();
  }
}
