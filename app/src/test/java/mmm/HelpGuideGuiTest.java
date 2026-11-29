package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import mmm.Model.*;
import static mmm.GuiFlowTest.*;

/** Exercises the guide's actual controls, isolated practice data, navigation and compact layout. */
public final class HelpGuideGuiTest {
  private static HelpPanel guide;
  private static Component named(Container root, String name) {
    for (Component c : root.getComponents()) {
      if (name.equals(c.getName())) return c;
      if (c instanceof Container child) { Component found = named(child, name); if (found != null) return found; }
    }
    return null;
  }
  private static void topic(int index) { ((AbstractButton)named(guide, "help-topic-" + index)).doClick(); }
  private static void visible(Component c, String message) { ExpressionGuiTest.inFrame(c, message); }
  private static JComponent picture(Container root, String type) {
    if (root.getClass().getSimpleName().equals(type)) return (JComponent)root;
    for (Component c : root.getComponents()) if (c instanceof Container child) {
      JComponent found = picture(child,type); if (found != null) return found;
    }
    return null;
  }
  private static BufferedImage frame() {
    BufferedImage image = new BufferedImage(app.getWidth(),app.getHeight(),BufferedImage.TYPE_INT_RGB);
    Graphics2D g = image.createGraphics(); app.paint(g); g.dispose(); return image;
  }
  /** Swing repaints from the nearest opaque ancestor, clipped to the requested dirty region. */
  private static void repaintPicture(JComponent target, BufferedImage image) {
    JComponent ancestor = target;
    while (!ancestor.isOpaque() && ancestor.getParent() instanceof JComponent parent) ancestor = parent;
    Rectangle dirty = SwingUtilities.convertRectangle(target,target.getVisibleRect(),app);
    Point origin = SwingUtilities.convertPoint(ancestor,0,0,app);
    Graphics2D g = image.createGraphics();
    g.clip(dirty);
    g.translate(origin.x,origin.y); ancestor.paint(g); g.dispose();
  }
  private static void samePicture(JComponent target, BufferedImage actual, String message) {
    BufferedImage expected = frame(); Rectangle p = SwingUtilities.convertRectangle(target,target.getVisibleRect(),app);
    boolean same = true;
    for (int y=Math.max(0,p.y);y<Math.min(expected.getHeight(),p.y+p.height) && same;y++)
      for (int x=Math.max(0,p.x);x<Math.min(expected.getWidth(),p.x+p.width);x++)
        if(actual.getRGB(x,y)!=expected.getRGB(x,y)){same=false;break;}
    check(same,message);
  }
  private static void clearsPicture(String type, String message) {
    JComponent target = picture(guide,type); BufferedImage dirty = frame();
    Rectangle p = SwingUtilities.convertRectangle(target,target.getVisibleRect(),app);
    Graphics2D g=dirty.createGraphics();g.setColor(Color.MAGENTA);
    g.fill(p);g.dispose();
    repaintPicture(target,dirty); samePicture(target,dirty,message);
  }
  private static Map<String,List<Phrase>> recordings(MusicService service) throws Exception {
    Map<String,List<Phrase>> all = new LinkedHashMap<>();
    for (Song song : service.songs()) all.put(song.id(), List.copyOf(service.phrases(song.id())));
    return all;
  }
  public static void main(String[] args) throws Exception {
    Thread watchdog = new Thread(() -> { try { Thread.sleep(90000); System.err.println("Help guide timeout"); System.exit(2); } catch (InterruptedException ignored) {} });
    watchdog.setDaemon(true); watchdog.start();
    try {
      root = Files.createTempDirectory("mmm-help-guide-");
      LocalDate day = LocalDate.of(2026,11,18);
      Clock clock = Clock.fixed(day.atTime(12,0).atZone(ZoneId.of("Asia/Seoul")).toInstant(), ZoneId.of("Asia/Seoul"));
      MusicService service = new MusicService(new LocalRepository(root), clock, true);
      service.seed(); service.login("demo", "demo1234".toCharArray());
      Map<String,List<Phrase>> before = recordings(service);
      edt(() -> { Theme.install(); app = new MMM(service, root); }); idle();
      edt(() -> {
        call("help", new Class<?>[]{}); guide = find(app.getContentPane(), HelpPanel.class); app.validate();
        check(get("screen").equals("S13") && guide.selectedTopic() == 0, "Help opens as the in-app visual guide");
        visible(named(guide,"help-topic-5"), "All six guide topics fit the app navigation");
        capture("help-01-start");
        clearsPicture("Overview","Overview clears stale pixels during an incremental repaint");
        button(guide,"악기 눌러보기").doClick(); app.validate();
        check(guide.selectedTopic() == 1 && guide.piano.isShowing(), "Overview action opens the real practice keyboard");
        key(guide.piano, KeyEvent.VK_A, 'a', true); key(guide.piano, KeyEvent.VK_A, 'a', false);
        check(app.editor == null, "Practice keyboard never opens or edits a song draft");
        button(guide,"베이스").doClick(); check(guide.bass.isShowing(), "Bass choice displays its four-string surface");
        button(guide,"기타").doClick(); check(guide.guitar.isShowing(), "Guitar choice displays its six-string surface");
        button(guide,"드럼").doClick(); check(guide.drums.isShowing(), "Drum choice displays the real kit");
        capture("help-02-instruments");
        topic(2); app.validate();
        guide.duration.setValue(4); guide.pitch.setValue(72); guide.velocity.setValue(110);
        check(guide.practice.get(0).duration() == 480 && guide.practice.get(0).pitch() == 72 && guide.practice.get(0).velocity() == 110, "Length, pitch and strength update the practice note together");
        Point point = new Point((int)guide.canvas.noteCenter(guide.practice.get(0)).getX()+10, (int)guide.canvas.noteCenter(guide.practice.get(0)).getY());
        ExpressionGuiTest.mouse(guide.canvas, MouseEvent.MOUSE_PRESSED, point.x, point.y);
        ExpressionGuiTest.mouse(guide.canvas, MouseEvent.MOUSE_DRAGGED, point.x+48, point.y+18);
        ExpressionGuiTest.mouse(guide.canvas, MouseEvent.MOUSE_RELEASED, point.x+48, point.y+18);
        check(guide.practice.get(0).start() > 0 && guide.practice.get(0).pitch() < 72, "Dragging the real sound shape changes start and pitch");
        button(guide,"처음 모양으로").doClick();
        check(guide.practice.get(0).equals(new NoteEvent(0,960,60,80)), "Reset restores only the local practice note");
        button(guide,"바꾼 소리 듣기").doClick();
        check(app.midi.length() == Model.BAR && app.midi.playing(), "The shape example uses actual MIDI playback");
        capture("help-03-edit"); topic(3); app.validate();
        check(!app.midi.playing() && app.midi.length() == 0, "Switching lessons stops the previous example");
        clearsPicture("WeekPicture","Week picture clears stale pixels during an incremental repaint");
        capture("help-04-save"); topic(4); app.validate();
        clearsPicture("EnsemblePicture","Ensemble drawing clears stale text and controls during an incremental repaint");
        check(guide.ensembleParts(false).size() == 3 && guide.ensembleParts(true).size() == 9, "Ensemble example contains three attributed parts per day");
        check(guide.ensembleParts(true).stream().map(MidiEngine.Part::offset).distinct().count() == 3, "Weekly example preserves three separate calendar positions");
        button(guide,"같은 날 함께 듣기").doClick(); check(app.midi.length() == Model.BAR, "Daily example plays the three participants in one bar");
        button(guide,"세 날 이어 듣기").doClick(); check(app.midi.length() == 3*Model.BAR, "Whole example joins three daily ensembles");
        BufferedImage playing = frame();
        app.midi.stop();
        JComponent drawing = picture(guide,"EnsemblePicture");
        repaintPicture(drawing,playing);
        samePicture(drawing,playing,"Stopping playback removes the old playhead and active-day outline");
        capture("help-05-together"); topic(5); app.validate();
        AbstractButton answer = button(guide,"소리가 나지 않아요  +");
        answer.doClick(); app.validate(); check(answer.getText().endsWith("−"), "FAQ expands its answer in place");
        capture("help-06-questions");
        answer.doClick(); check(answer.getText().endsWith("+"), "FAQ can collapse again");
        JTabbedPane info = find(guide,JTabbedPane.class); info.setSelectedIndex(1);
        check(find(guide,JTree.class) != null, "Course component reference remains available under additional information");
        app.setSize(1000,720); app.validate();
        for (int i=0;i<6;i++) {
          topic(i); app.validate();
          visible(named(guide,"help-topic-"+i), "Topic " + i + " remains accessible at minimum size");
          if(i==0) check(named(guide,"help-overview").getHeight() >= 170, "Narrow guide retains its visual overview instead of collapsing it");
          if(i==1) {
            button(guide,"피아노").doClick(); app.validate();
            guide.piano.scrollRectToVisible(new Rectangle(guide.piano.getSize())); app.validate();
            visible(guide.piano,"Practice piano can be brought fully into view at minimum size");
          }
          if(i==2) check(guide.canvas.getHeight() >= 220, "Narrow guide preserves the sound editing area and scrolls the remaining content");
          if(i==4) {
            JViewport viewport=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,picture(guide,"EnsemblePicture"));
            viewport.setViewPosition(new Point(0,110));app.validate();
            clearsPicture("EnsemblePicture","Scrolled ensemble diagram repaints cleanly at minimum size");
            viewport.setViewPosition(new Point(0,0));
          }
          capture("help-minimum-"+i);
        }
        check(recordings(service).equals(before), "Every guide action leaves saved songs and recordings unchanged");
        topic(2); button(guide,"바꾼 소리 듣기").doClick();
        button(guide,"곡 보관함 열기").doClick();
      }); idle();
      edt(() -> {
        check(get("screen").equals("S04") && !app.midi.playing(), "Library action leaves the guide and stops all practice audio");
        click("‹ 뒤로가기");
      }); idle();
      edt(() -> {
        check(get("screen").equals("S13") && find(app.getContentPane(),HelpPanel.class) != null, "Global Back can return to the guide");
        app.midi.close(); app.dispose();
      });
      System.out.println("PASS: " + checks + " visual guide, real practice, data isolation and layout checks"); System.exit(0);
    } catch (Throwable error) {
      error.printStackTrace(); if(app != null) edt(() -> { capture("help-failure"); app.midi.close(); app.dispose(); }); System.exit(1);
    }
  }
}
