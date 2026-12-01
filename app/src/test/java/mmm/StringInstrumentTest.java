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
  private static final int[] OPEN={64,59,55,50,45,40};
  /** Fretted positions drawn as finger dots, as "fret:row". */
  private static Set<String> marked(StringInstrument surface,boolean bass) {
    BufferedImage image=picture(surface);Set<String> result=new HashSet<>();
    for(int fret=0;fret<=15;fret++)for(int row=0;row<(bass?4:6);row++) {
      Point point=surface.fretCenter(fret,row);
      if(image.getRGB(point.x,point.y)==Theme.ORANGE.getRGB())result.add(fret+":"+row);
    }
    return result;
  }

  private static void run() throws Exception {
    Theme.install();StringInstrument.chordGraceMs=0;List<int[]> pressed=new ArrayList<>(),released=new ArrayList<>();
    StringInstrument guitar=new StringInstrument(false,pressed::add,released::add);
    guitar.setSize(1200,420);guitar.doLayout();
    // 1–0 = C D E F G A B Bb F# C#; '-' minor, '=' seventh, both minor seventh.
    int[] roots={0,2,4,5,7,9,11,10,6,1};
    StringInstrument electric=new StringInstrument(false,p->{},p->{});electric.setElectric(true);
    check(electric.electric(),"Electric guitar look can be switched on");
    for(int column=0;column<10;column++){
      int code=NUMBERS.charAt(column);
      check(Arrays.equals(guitar.notesForKey(code),electric.notesForKey(code)),"Electric guitar uses the same verified chord voicing: "+(char)code);
    }
    for(int column=0;column<10;column++) {
      int code=NUMBERS.charAt(column),r=roots[column];
      int[] major=guitar.notesForKey(code);
      Set<Integer> majorTones=Set.of(r,(r+4)%12,(r+7)%12);
      check(major.length>=4,"Every major chord rings at least four strings: "+(char)code);
      check(Arrays.stream(major).allMatch(p->majorTones.contains(p%12)),"Major voicing uses only chord tones: "+(char)code);
      check(major[0]%12==r,"Lowest string is the root: "+(char)code);
      guitar.keyDown(KeyEvent.VK_MINUS);int[] minor=guitar.notesForKey(code);guitar.keyUp(KeyEvent.VK_MINUS);
      Set<Integer> minorTones=Set.of(r,(r+3)%12,(r+7)%12);
      check(minor.length>=4 && Arrays.stream(minor).allMatch(p->minorTones.contains(p%12)) && minor[0]%12==r,"'-' turns "+(char)code+" into its minor chord");
      guitar.keyDown(KeyEvent.VK_EQUALS);int[] seventh=guitar.notesForKey(code);
      guitar.keyDown(KeyEvent.VK_MINUS);int[] minorSeventh=guitar.notesForKey(code);
      guitar.keyUp(KeyEvent.VK_MINUS);guitar.keyUp(KeyEvent.VK_EQUALS);
      Set<Integer> sevenTones=Set.of(r,(r+4)%12,(r+7)%12,(r+10)%12),minorSevenTones=Set.of(r,(r+3)%12,(r+7)%12,(r+10)%12);
      check(seventh.length>=4 && Arrays.stream(seventh).allMatch(p->sevenTones.contains(p%12)) && Arrays.stream(seventh).anyMatch(p->p%12==(r+10)%12) && seventh[0]%12==r,"'=' gives the dominant 7th: "+(char)code);
      check(minorSeventh.length>=4 && Arrays.stream(minorSeventh).allMatch(p->minorSevenTones.contains(p%12)) && Arrays.stream(minorSeventh).anyMatch(p->p%12==(r+10)%12) && Arrays.stream(minorSeventh).anyMatch(p->p%12==(r+3)%12) && minorSeventh[0]%12==r,"'-' and '=' give the minor 7th: "+(char)code);
      // Holding the number key draws one finger dot per sounding string, at the fret that plays it.
      key(guitar,code,true);Set<String> dots=marked(guitar,false);key(guitar,code,false);
      check(dots.size()==major.length,"One finger dot per sounding string: "+(char)code+" "+dots);
      for(String dot:dots){String[] f=dot.split(":");int pitch=OPEN[Integer.parseInt(f[1])]+Integer.parseInt(f[0]);
        check(Arrays.stream(major).anyMatch(p->p==pitch),"Dot "+dot+" sits on a note of the chord "+(char)code);}
      // Clicking the chord button plays the whole chord.
      pressed.clear();Point chip=guitar.chipCenter(column);
      mouse(guitar,MouseEvent.MOUSE_PRESSED,chip);mouse(guitar,MouseEvent.MOUSE_RELEASED,chip);
      check(pressed.size()==1 && Arrays.equals(pressed.get(0),major),"Chord button "+(char)code+" plays the whole chord");
    }
    check(Arrays.equals(guitar.notesForKey(KeyEvent.VK_NUMPAD6),guitar.notesForKey('6')),"Numpad digits play the same chords");
    guitar.keyDown(KeyEvent.VK_SUBTRACT);check(Arrays.equals(guitar.notesForKey('6'),new int[]{45,52,57,60,64}),"Numpad minus with 6 gives the open Am shape");guitar.keyUp(KeyEvent.VK_SUBTRACT);
    guitar.keyDown(KeyEvent.VK_MINUS);guitar.keyDown(KeyEvent.VK_EQUALS);check(Arrays.equals(guitar.notesForKey('6'),new int[]{45,52,55,60,64}),"- and = with 6 give the open Am7 shape x02010");guitar.keyUp(KeyEvent.VK_EQUALS);guitar.keyUp(KeyEvent.VK_MINUS);
    guitar.keyDown(KeyEvent.VK_ADD);check(Arrays.equals(guitar.notesForKey('5'),new int[]{43,47,50,55,59,65}),"Numpad + with 5 gives G7 320001");guitar.keyUp(KeyEvent.VK_ADD);
    check(Arrays.equals(guitar.notesForKey('A'),new int[]{48}) && Arrays.equals(guitar.notesForKey('K'),new int[]{60}) && Arrays.equals(guitar.notesForKey('W'),new int[]{49}),"Guitar letters play one note each like the piano");
    pressed.clear();key(guitar,'6',true);key(guitar,KeyEvent.VK_MINUS,true);key(guitar,'6',false);key(guitar,KeyEvent.VK_MINUS,false);
    check(pressed.size()==1 && pressed.get(0).length==5 && Arrays.stream(pressed.get(0)).anyMatch(p->p==61),"Pressing '-' after the number keeps the major chord that is already sounding");
    pressed.clear();key(guitar,KeyEvent.VK_MINUS,true);key(guitar,'6',true);
    check(marked(guitar,false).equals(Set.of("0:0","1:1","2:2","2:3","0:4")),"'-' then 6 shows the Am fingering x02210");
    key(guitar,'6',false);key(guitar,KeyEvent.VK_MINUS,false);
    check(pressed.size()==1 && Arrays.stream(pressed.get(0)).anyMatch(p->p==60) && Arrays.stream(pressed.get(0)).noneMatch(p->p==61),"'-' then 6 plays Am (C natural, no C#)");
    // Single positions on the neck.
    Point lowA=guitar.fretCenter(5,5),openA=guitar.fretCenter(0,4);
    pressed.clear();released.clear();mouse(guitar,MouseEvent.MOUSE_PRESSED,lowA);
    check(pressed.size()==1 && pressed.get(0)[0]==45 && marked(guitar,false).equals(Set.of("5:5")),"Clicking low E fret 5 plays A2 and marks only that fret");
    Files.createDirectories(Path.of("build","evidence"));ImageIO.write(picture(guitar),"png",Path.of("build","evidence","guitar-input-isolation.png").toFile());
    mouse(guitar,MouseEvent.MOUSE_DRAGGED,openA);
    check(pressed.size()==2 && released.size()==1 && Arrays.equals(pressed.get(0),pressed.get(1)),"Dragging to the same pitch on another string replucks it");
    check(marked(guitar,false).equals(Set.of("0:4")),"Same-pitch drag moves the dot to the new string only");
    mouse(guitar,MouseEvent.MOUSE_DRAGGED,new Point(openA.x+2,openA.y+1));
    check(pressed.size()==2,"Dragging inside one position does not repeat the note");
    mouse(guitar,MouseEvent.MOUSE_RELEASED,openA);check(marked(guitar,false).isEmpty(),"Mouse release clears feedback");
    Set<String> aShape=Set.of("0:0","2:1","2:2","2:3","0:4"),dShape=Set.of("2:0","3:1","2:2","0:3");
    key(guitar,'6',true);check(marked(guitar,false).equals(aShape),"Keyboard A shows the x02220 fingering");
    key(guitar,'2',true);Set<String> both=new HashSet<>(aShape);both.addAll(dShape);
    check(marked(guitar,false).equals(both),"Two held chords show both fingerings");
    key(guitar,'6',false);check(marked(guitar,false).equals(dShape),"Releasing one chord leaves only the other fingering, even where they share a fret");
    key(guitar,'2',false);key(guitar,'6',true);Point g2=guitar.fretCenter(2,2);mouse(guitar,MouseEvent.MOUSE_PRESSED,g2);
    check(marked(guitar,false).equals(aShape),"Keyboard chord and pointer on a shared fret show one dot");
    released.clear();key(guitar,'6',false);
    check(marked(guitar,false).equals(Set.of("2:2")) && released.stream().flatMapToInt(Arrays::stream).noneMatch(p->p==57),"Shared pitch stays owned by the remaining pointer only");
    mouse(guitar,MouseEvent.MOUSE_RELEASED,g2);
    check(released.stream().flatMapToInt(Arrays::stream).anyMatch(p->p==57),"Last input releases the shared voice");
    mouse(guitar,MouseEvent.MOUSE_PRESSED,lowA);guitar.releaseAll();check(marked(guitar,false).isEmpty(),"Focus and global release clear input feedback");
    key(guitar,'F',true);check(marked(guitar,false).equals(Set.of("3:3")),"Letter F (F3) shows on the D string, third fret");key(guitar,'F',false);
    guitar.shiftOctave(1);pressed.clear();mouse(guitar,MouseEvent.MOUSE_PRESSED,lowA);
    check(pressed.get(0)[0]==45 && marked(guitar,false).equals(Set.of("5:5")),"A place on the neck keeps its real pitch after an octave shift");guitar.releaseAll();
    key(guitar,'6',true);check(marked(guitar,false).equals(Set.of("12:0","14:1","14:2","14:3","12:4")),"An octave-up A chord is shown twelve frets higher, where it really sounds");key(guitar,'6',false);
    guitar.shiftOctave(-1);
    // "6 then -" inside the grace window still makes Am; a quick tap without modifier still sounds.
    StringInstrument.chordGraceMs=180;pressed.clear();
    guitar.keyDown('6');check(pressed.isEmpty(),"A bare number waits briefly for '-' or '='");
    guitar.keyDown(KeyEvent.VK_MINUS);
    check(pressed.size()==1 && Arrays.equals(pressed.get(0),new int[]{45,52,57,60,64}),"6 then '-' plays Am");
    guitar.keyUp('6');guitar.keyUp(KeyEvent.VK_MINUS);pressed.clear();
    guitar.keyDown('5');guitar.keyUp('5');
    check(pressed.size()==1 && Arrays.equals(pressed.get(0),new int[]{43,47,50,55,59,67}),"A quick tap on 5 still plays G");
    guitar.keyDown(KeyEvent.VK_EQUALS);pressed.clear();guitar.keyDown('5');
    check(pressed.size()==1 && Arrays.stream(pressed.get(0)).anyMatch(p->p==65),"With '=' already held the chord starts at once (G7)");
    guitar.releaseAll();StringInstrument.chordGraceMs=0;
    StringInstrument bass=new StringInstrument(true,notes->{},notes->{});bass.setSize(1200,420);bass.doLayout();key(bass,'8',true);
    check(marked(bass,true).equals(Set.of("6:3","8:2","8:1","7:0")),"Bass Bb chord: root E6, fifth A8, octave D8, tenth G7");bass.releaseAll();
    check(Arrays.equals(bass.notesForKey('3'),new int[]{28,35,40,44}) && Arrays.equals(bass.notesForKey('A'),new int[]{36}),"Bass: 3 plays E-B-E-G#, letter A plays C2");
    bass.keyDown(KeyEvent.VK_MINUS);check(Arrays.equals(bass.notesForKey('1'),new int[]{36,43,48,51}),"Bass Cm has its minor tenth (Eb), unlike C");bass.keyUp(KeyEvent.VK_MINUS);
    check(Arrays.equals(bass.notesForKey('1'),new int[]{36,43,48,52}),"Bass C has its major tenth (E)");
    DrumKit drums=new DrumKit(pressed::add,released::add);drums.setSize(1200,420);pressed.clear();Point kick=drums.padCenter(36);
    drums.dispatchEvent(new MouseEvent(drums,MouseEvent.MOUSE_PRESSED,0,0,kick.x,kick.y,1,false,MouseEvent.BUTTON1));
    check(pressed.size()==1 && pressed.get(0)[0]==36,"Shared pointer handling preserves drum input");drums.releaseAll();
  }
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception failure){throw new RuntimeException(failure);}});
    System.out.println("PASS: "+checks+" chord strings, input-local feedback, drag and shared ownership checks");
  }
}
