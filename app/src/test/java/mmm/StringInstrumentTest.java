package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Regression checks for silent chord strings and pitch-based visual aliasing. */
public final class StringInstrumentTest {
  private static final String NUMBERS="1234567890";
  private static int checks;
  private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
  private static Point cell(int column,int row,boolean chords,boolean bass) {
    int count=chords?10:13,strings=bass?4:6;
    return new Point(42+(2*column+1)*(1200-66)/(2*count),116+row*(420-18-92-48)/(strings-1));
  }
  private static void mouse(StringInstrument surface,int type,Point point) {
    surface.dispatchEvent(new MouseEvent(surface,type,System.currentTimeMillis(),
        type==MouseEvent.MOUSE_DRAGGED?InputEvent.BUTTON1_DOWN_MASK:0,
        point.x,point.y,1,false,type==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1));
  }
  private static void key(StringInstrument surface,int code,boolean down) {
    KeyEvent event=new KeyEvent(surface,down?KeyEvent.KEY_PRESSED:KeyEvent.KEY_RELEASED,System.currentTimeMillis(),0,code,(char)code);
    for(KeyListener listener:surface.getKeyListeners())if(down)listener.keyPressed(event);else listener.keyReleased(event);
  }
  private static BufferedImage picture(StringInstrument surface) {
    layout(surface);
    BufferedImage image=new BufferedImage(1200,420,BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics=image.createGraphics();surface.paint(graphics);graphics.dispose();return image;
  }
  private static void layout(Container container){container.doLayout();for(Component child:container.getComponents())if(child instanceof Container nested)layout(nested);}
  private static Set<String> marked(StringInstrument surface,boolean chords,boolean bass) {
    BufferedImage image=picture(surface);Set<String> result=new HashSet<>();
    for(int column=0;column<(chords?10:13);column++)for(int row=0;row<(bass?4:6);row++) {
      Point point=cell(column,row,chords,bass);
      if(image.getRGB(point.x,point.y)==Theme.ORANGE.getRGB())result.add(column+":"+row);
    }
    return result;
  }
  /** Marked cells for a held chord column: every string the voicing actually plays. */
  private static Set<String> chordMarkers(StringInstrument guitar,int... columns) {
    Set<String> result=new HashSet<>();
    for(int column:columns){int[] voicing=voicing(guitar,column);for(int row=0;row<6;row++)if(voicing[5-row]>=0)result.add(column+":"+row);}
    return result;
  }
  /** Per-string pitches (low E first, -1 muted) read back through the mouse, so the test does not copy the table. */
  private static int[] voicing(StringInstrument guitar,int column) {
    int[] result=new int[6];List<int[]> pressed=new ArrayList<>();
    StringInstrument probe=new StringInstrument(false,pressed::add,n->{});probe.setSize(1200,420);probe.doLayout();
    for(int row=0;row<6;row++){pressed.clear();Point p=cell(column,row,true,false);mouse(probe,MouseEvent.MOUSE_PRESSED,p);mouse(probe,MouseEvent.MOUSE_RELEASED,p);
      result[5-row]=pressed.isEmpty()?-1:pressed.get(0)[0];}
    return result;
  }
  private static JToggleButton mode(StringInstrument surface,String name) {
    return findMode(surface,name);
  }
  private static JToggleButton findMode(Container container,String name) {
    for(Component component:container.getComponents()) {
      if(component instanceof JToggleButton button && name.equals(button.getText()))return button;
      if(component instanceof Container child){JToggleButton found=findMode(child,name);if(found!=null)return found;}
    }
    return null;
  }
  private static void run() throws Exception {
    Theme.install();List<int[]> pressed=new ArrayList<>(),released=new ArrayList<>();
    StringInstrument guitar=new StringInstrument(false,pressed::add,released::add);
    guitar.setSize(1200,420);guitar.doLayout();
    // 1–0 = C D E F G A B Bb F# C#; '-' held = minor on the same root.
    int[] roots={0,2,4,5,7,9,11,10,6,1};
    for(int column=0;column<10;column++) {
      int code=NUMBERS.charAt(column);
      int[] major=guitar.notesForKey(code);
      Set<Integer> majorTones=Set.of(roots[column],(roots[column]+4)%12,(roots[column]+7)%12);
      check(major.length>=4,"Every major chord rings at least four strings: "+(char)code);
      check(Arrays.stream(major).allMatch(p->majorTones.contains(p%12)),"Major voicing uses only chord tones: "+(char)code);
      check(major[0]%12==roots[column],"Lowest string is the root: "+(char)code);
      guitar.keyDown(KeyEvent.VK_MINUS);int[] minor=guitar.notesForKey(code);guitar.keyUp(KeyEvent.VK_MINUS);
      Set<Integer> minorTones=Set.of(roots[column],(roots[column]+3)%12,(roots[column]+7)%12);
      check(minor.length>=4 && Arrays.stream(minor).allMatch(p->minorTones.contains(p%12)) && minor[0]%12==roots[column],"'-' turns "+(char)code+" into its minor chord");
      int r=roots[column];
      guitar.keyDown(KeyEvent.VK_EQUALS);int[] seventh=guitar.notesForKey(code);
      guitar.keyDown(KeyEvent.VK_MINUS);int[] minorSeventh=guitar.notesForKey(code);
      guitar.keyUp(KeyEvent.VK_MINUS);guitar.keyUp(KeyEvent.VK_EQUALS);
      Set<Integer> sevenTones=Set.of(r,(r+4)%12,(r+7)%12,(r+10)%12),minorSevenTones=Set.of(r,(r+3)%12,(r+7)%12,(r+10)%12);
      check(seventh.length>=4 && Arrays.stream(seventh).allMatch(p->sevenTones.contains(p%12)) && Arrays.stream(seventh).anyMatch(p->p%12==(r+10)%12) && seventh[0]%12==r,"'=' gives the dominant 7th: "+(char)code);
      check(minorSeventh.length>=4 && Arrays.stream(minorSeventh).allMatch(p->minorSevenTones.contains(p%12)) && Arrays.stream(minorSeventh).anyMatch(p->p%12==(r+10)%12) && Arrays.stream(minorSeventh).anyMatch(p->p%12==(r+3)%12) && minorSeventh[0]%12==r,"'-' and '=' give the minor 7th: "+(char)code);
      int[] perString=voicing(guitar,column);
      check(Arrays.equals(Arrays.stream(perString).filter(p->p>=0).toArray(),major),"Each string cell plays its voicing note, muted strings stay silent: "+(char)code);
    }
    check(Arrays.equals(guitar.notesForKey(KeyEvent.VK_NUMPAD6),guitar.notesForKey('6')),"Numpad digits play the same chords");
    guitar.keyDown(KeyEvent.VK_SUBTRACT);check(Arrays.equals(guitar.notesForKey('6'),new int[]{45,52,57,60,64}),"Numpad minus with 6 gives the open Am shape");guitar.keyUp(KeyEvent.VK_SUBTRACT);
    guitar.keyDown(KeyEvent.VK_MINUS);guitar.keyDown(KeyEvent.VK_EQUALS);check(Arrays.equals(guitar.notesForKey('6'),new int[]{45,52,55,60,64}),"- and = with 6 give the open Am7 shape x02010");guitar.keyUp(KeyEvent.VK_EQUALS);guitar.keyUp(KeyEvent.VK_MINUS);
    guitar.keyDown(KeyEvent.VK_ADD);check(Arrays.equals(guitar.notesForKey('5'),new int[]{43,47,50,55,59,65}),"Numpad + with 5 gives G7 320001");guitar.keyUp(KeyEvent.VK_ADD);
    check(Arrays.equals(guitar.notesForKey('A'),new int[]{48}) && Arrays.equals(guitar.notesForKey('K'),new int[]{60}) && Arrays.equals(guitar.notesForKey('W'),new int[]{49}),"Guitar letters play one note each like the piano");
    pressed.clear();key(guitar,'6',true);key(guitar,KeyEvent.VK_MINUS,true);key(guitar,'6',false);key(guitar,KeyEvent.VK_MINUS,false);
    check(pressed.size()==1 && pressed.get(0).length==5 && Arrays.stream(pressed.get(0)).anyMatch(p->p==61),"Pressing '-' after the number keeps the major chord that is already sounding");
    pressed.clear();key(guitar,KeyEvent.VK_MINUS,true);key(guitar,'6',true);key(guitar,'6',false);key(guitar,KeyEvent.VK_MINUS,false);
    check(pressed.size()==1 && Arrays.stream(pressed.get(0)).anyMatch(p->p==60) && Arrays.stream(pressed.get(0)).noneMatch(p->p==61),"'-' then 6 plays Am (C natural, no C#)");
    Point am=cell(5,2,true,false),dm=cell(1,2,true,false);
    pressed.clear();released.clear();mouse(guitar,MouseEvent.MOUSE_PRESSED,am);
    check(marked(guitar,true,false).equals(Set.of("5:2")),"Clicking A on the G string marks only that string and strip, not D");
    Files.createDirectories(Path.of("build","evidence"));ImageIO.write(picture(guitar),"png",Path.of("build","evidence","guitar-input-isolation.png").toFile());
    mouse(guitar,MouseEvent.MOUSE_DRAGGED,dm);
    check(pressed.size()==2 && released.size()==1 && Arrays.equals(pressed.get(0),pressed.get(1)),"Dragging to a different strip replucks the same pitch");
    check(marked(guitar,true,false).equals(Set.of("1:2")),"Same-pitch drag moves the marker to the new cell only");
    mouse(guitar,MouseEvent.MOUSE_DRAGGED,new Point(dm.x+2,dm.y+1));
    check(pressed.size()==2,"Dragging inside one cell does not repeat the note");
    mouse(guitar,MouseEvent.MOUSE_RELEASED,dm);check(marked(guitar,true,false).isEmpty(),"Mouse release clears feedback");
    key(guitar,'6',true);check(marked(guitar,true,false).equals(chordMarkers(guitar,5)),"Keyboard A highlights only the strings its shape plays");
    key(guitar,'2',true);check(marked(guitar,true,false).equals(chordMarkers(guitar,5,1)),"Simultaneously held chords show only the two pressed strips");
    key(guitar,'6',false);check(marked(guitar,true,false).equals(chordMarkers(guitar,1)),"Releasing one chord clears its feedback despite shared pitches");
    key(guitar,'2',false);key(guitar,'6',true);mouse(guitar,MouseEvent.MOUSE_PRESSED,dm);
    Set<String> mixed=chordMarkers(guitar,5);mixed.add("1:2");
    check(marked(guitar,true,false).equals(mixed),"Keyboard and pointer retain their own feedback");
    released.clear();key(guitar,'6',false);
    check(marked(guitar,true,false).equals(Set.of("1:2")) && released.stream().flatMapToInt(Arrays::stream).noneMatch(p->p==57),"Shared pitch stays owned by the remaining pointer only");
    mouse(guitar,MouseEvent.MOUSE_RELEASED,dm);
    check(released.stream().flatMapToInt(Arrays::stream).anyMatch(p->p==57),"Last input releases the shared voice");
    mouse(guitar,MouseEvent.MOUSE_PRESSED,am);guitar.releaseAll();check(marked(guitar,true,false).isEmpty(),"Focus and global release clear input feedback");
    mode(guitar,"노트").doClick();Point fret=cell(5,5,false,false);mouse(guitar,MouseEvent.MOUSE_PRESSED,fret);
    check(marked(guitar,false,false).equals(Set.of("5:5")),"Note mode marks the played fret, not equal pitches on other strings");
    mouse(guitar,MouseEvent.MOUSE_RELEASED,fret);key(guitar,'F',true);
    check(marked(guitar,false,false).equals(Set.of("3:3")),"Letter F (F3) shows on the D string, third fret");
    key(guitar,'F',false);mode(guitar,"코드").doClick();guitar.shiftOctave(1);
    mouse(guitar,MouseEvent.MOUSE_PRESSED,am);check(marked(guitar,true,false).equals(Set.of("5:2")),"Octave changes retain input-local feedback");guitar.releaseAll();
    StringInstrument bass=new StringInstrument(true,notes->{},notes->{});bass.setSize(1200,420);bass.doLayout();key(bass,'8',true);
    check(marked(bass,true,true).equals(Set.of("7:3")),"Bass root feedback does not light matching pitches in other chords");bass.releaseAll();
    check(Arrays.equals(bass.notesForKey('3'),new int[]{28}) && Arrays.equals(bass.notesForKey('A'),new int[]{36}),"Bass: 3 plays low E root, letter A plays C2");
    DrumKit drums=new DrumKit(pressed::add,released::add);drums.setSize(1200,420);pressed.clear();Point kick=drums.padCenter(36);
    drums.dispatchEvent(new MouseEvent(drums,MouseEvent.MOUSE_PRESSED,0,0,kick.x,kick.y,1,false,MouseEvent.BUTTON1));
    check(pressed.size()==1 && pressed.get(0)[0]==36,"Shared pointer handling preserves drum input");drums.releaseAll();
  }
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception failure){throw new RuntimeException(failure);}});
    System.out.println("PASS: "+checks+" chord strings, input-local feedback, drag and shared ownership checks");
  }
}
