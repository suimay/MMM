package mmm;

import java.awt.*;
import java.awt.event.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import mmm.Model.*;
import static mmm.GuiFlowTest.*;

/** User navigation and the shared-week mix, exercised through actual Swing controls. */
public final class NavigationWeekGuiTest {
  private static final LocalDate DAY=LocalDate.of(2026,11,18),WEEK=Model.monday(DAY);
  private static MusicService service;
  private static Song song;
  private static int refreshDepth;
  private static Object field(Object object,String name) throws Exception {Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
  private static int depth() throws Exception {return ((Deque<?>)get("navigationHistory")).size();}
  private static Container group(Container root, String name) {
    if (name.equals(root.getName())) return root;
    for (Component c : root.getComponents()) if (c instanceof Container child) {
      Container found = group(child,name); if (found != null) return found;
    }
    return null;
  }
  private static void openShared() {
    JTabbedPane tabs=find(app.getContentPane(),JTabbedPane.class);tabs.setSelectedIndex(1);
    @SuppressWarnings("unchecked") JList<Song> list=find((Container)tabs.getComponentAt(1),JList.class);
    for(int i=0;i<list.getModel().getSize();i++)if(list.getModel().getElementAt(i).id().equals("together"))list.setSelectedIndex(i);
    list.getActionMap().get("open-song").actionPerformed(new java.awt.event.ActionEvent(list,0,"open-song"));
  }
  private static void back() throws Exception {
    AbstractButton back=button(app,"‹ 뒤로가기");
    if(back.isShowing())back.doClick();
    else app.getRootPane().getActionMap().get("navigate-back")
        .actionPerformed(new ActionEvent(app,ActionEvent.ACTION_PERFORMED,"navigate-back"));
  }
  private static JLabel logo() throws Exception {return (JLabel)get("logo");}
  private static void home() throws Exception {
    JLabel logo=logo();
    if(logo.isShowing())logo.dispatchEvent(new MouseEvent(logo,MouseEvent.MOUSE_CLICKED,
        System.currentTimeMillis(),0,logo.getWidth()/2,logo.getHeight()/2,1,false,MouseEvent.BUTTON1));
    else app.getRootPane().getActionMap().get("navigate-home")
        .actionPerformed(new ActionEvent(app,ActionEvent.ACTION_PERFORMED,"navigate-home"));
  }
  private static void confirmSave() {
    dialog("저장하고 이동");javax.swing.Timer confirmation=new javax.swing.Timer(25,null);
    confirmation.addActionListener(event->{for(Window w:Window.getWindows())if(w instanceof JDialog d && d.isVisible() && d.getTitle().startsWith("D03")){AbstractButton ok=button(d,"확인");if(ok!=null){confirmation.stop();ok.doClick();}}});confirmation.start();
  }
  @SuppressWarnings("unchecked") private static List<MidiEngine.Part> playingParts() throws Exception {return (List<MidiEngine.Part>)field(app.midi,"playbackParts");}
  public static void main(String[] args) throws Exception {
    try {
      Thread watchdog=new Thread(()->{try{Thread.sleep(90000);System.err.println("Navigation/week GUI timeout");System.exit(2);}catch(InterruptedException ignored){}});watchdog.setDaemon(true);watchdog.start();
      root=Files.createTempDirectory("mmm-navigation-week-");Clock clock=Clock.fixed(DAY.atTime(12,0).atZone(ZoneId.of("Asia/Seoul")).toInstant(),ZoneId.of("Asia/Seoul"));
      service=new MusicService(new LocalRepository(root),clock,true);service.seed();service.login("demo","demo1234".toCharArray());song=service.access("together");
      edt(()->{Theme.install();app=new MMM(service,root);});idle();
      edt(()->{check(button(app,"홈")==null&&!logo().isShowing()
          &&find(app.getContentPane(),ProloguePanel.class).logo.isShowing(),
          "Entrance shows its interactive logo without a second header logo or Home button");
        check(logo().getFont().equals(Theme.label("mmm",25).getFont())&&logo().getBorder()==null&&!logo().isOpaque(),
          "Other screens retain the original header logo font and label appearance");
        check(!button(app,"‹ 뒤로가기").isEnabled(),"Back starts disabled without a previous page");
        call("library",new Class<?>[]{});});idle();
      edt(()->check(logo().isShowing()&&button(app,"‹ 뒤로가기").isShowing(),
          "The existing header logo and Back control return when leaving the entrance"));
      edt(NavigationWeekGuiTest::openShared);idle();
      edt(()->{
        check(get("screen").equals("S08"),"Shared song opens its week board");SharedWeekPanel board=find(app.getContentPane(),SharedWeekPanel.class);
        app.validate();
        check(button(app,"‹ 보관함")==null&&button(app,"‹ 주간으로")==null&&button(app,"‹ 뒤로")==null,"All screens use the single Back control without competing destination buttons");
        check(button(group(board,"shared-week-navigation"),"이번 주")!=null,"Calendar navigation is grouped above the records");
        check(button(group(board,"shared-record-actions"),"내 오늘 기록")!=null&&button(group(board,"shared-record-actions"),"소리 일기장")!=null,"Writing and diary actions share the record area");
        check(button(group(board,"shared-playback"),"이번 주 전체 듣기")!=null&&button(group(board,"shared-playback"),"정지")!=null&&button(group(board,"shared-playback"),"파트별 음량")!=null,"Weekly playback, transport and part controls share the bottom player");
        check(button(group(board,"shared-playback"),"내 오늘 기록")==null&&button(group(board,"shared-playback"),"소리 일기장")==null,"Record navigation is separated from the player");
        board.selectRecord("star",DAY);home();check(get("screen").equals("S01"),"Clicking the logo goes to the opening home screen");int count=depth();home();check(depth()==count,"Repeated logo clicks do not add duplicate history");back();
      });idle();
      edt(()->{
        check(get("screen").equals("S08")&&((Song)get("current")).id().equals("together"),"Back from Home restores the previous shared song");
        check(get("week").equals(WEEK)&&app.selectedDate(WEEK).equals(DAY)&&app.selectedAuthor().equals("star"),"Back restores week, day and participant");
        SharedWeekPanel board=find(app.getContentPane(),SharedWeekPanel.class);app.showEnsemble(service.phrases(song.id()),DAY.minusDays(1));
        EnsemblePanel mix=find(app.getContentPane(),EnsemblePanel.class);mix.list.setSelectedIndex(1);mix.whole.doClick();call("settings",new Class<?>[]{});back();
      });idle();
      edt(()->{
        EnsemblePanel mix=find(app.getContentPane(),EnsemblePanel.class);check(get("screen").equals("S09")&&mix!=null,"Back from settings returns to the actual previous mixer");
        check(mix.whole.isSelected()&&!mix.dates.isEnabled()&&mix.dates.getSelectedItem().equals(DAY.minusDays(1)),"Mixer week/day mode survives Back");check(mix.list.getSelectedIndex()==1,"Mixer participant survives Back");back();
      });idle();
      edt(()->{check(get("screen").equals("S08")&&app.selectedAuthor().equals("star"),"A second Back returns to the original board without a loop");app.moveWeek(-1);});idle();
      edt(()->{check(get("week").equals(WEEK.minusWeeks(1)),"Week navigation changes the viewed week");back();});idle();
      edt(()->{check(get("week").equals(WEEK)&&app.selectedDate(WEEK).equals(DAY),"Back returns to the exact previous week and selected date");refreshDepth=depth();app.week();});idle();
      edt(()->{
        check(depth()==refreshDepth,"Refreshing the same week does not add duplicate history");
        app.inspectRecord(EnsembleData.find(service.phrases(song.id()),"star",WEEK),WEEK,"star",app::week);
        call("help",new Class<?>[]{});back();
      });idle();
      edt(()->{
        RecordInspector inspector=find(app.getContentPane(),RecordInspector.class);
        check(get("screen").equals("S07")&&inspector.record().date().equals(WEEK)&&inspector.record().author().equals("star"),"Back restores the actual inspected record independently of the board selection");back();
      });idle();
      edt(()->{
        check(get("screen").equals("S08")&&app.selectedDate(WEEK).equals(DAY),"Returning from an older inspected record preserves the board's selected day");
        SharedWeekPanel original=find(app.getContentPane(),SharedWeekPanel.class);List<EnsembleData.Member> members=service.participants(song.id());
        List<Phrase> records=new ArrayList<>(service.phrases(song.id()).stream().filter(p->!p.date().equals(WEEK.plusDays(1))).toList());
        records.add(new Phrase(song.id(),"star",DAY.plusDays(1),0,90,33,"future",List.of(new NoteEvent(0,480,28,90))));
        SharedWeekPanel board=new SharedWeekPanel(app,song,records,members,WEEK);app.show("S08",board);check(button(board,"이번 주 전체 듣기")!=null,"Shared board exposes full-week listening directly");
        button(board,"이번 주 전체 듣기").doClick();List<MidiEngine.Part> parts=playingParts();
        check(app.midi.length()==3*Model.BAR,"Current week plays Monday through today, excluding future silence");
        check(parts.stream().map(p->p.phrase().author()).distinct().count()==3,"All participants are included in weekly playback");
        check(parts.stream().allMatch(p->!p.phrase().date().isBefore(WEEK)&&!p.phrase().date().isAfter(DAY)),"Outside-week and future records are excluded");
        check(parts.stream().noneMatch(p->p.offset()==Model.BAR)&&parts.stream().anyMatch(p->p.offset()==2*Model.BAR),"Empty Tuesday remains a rest and Wednesday keeps its calendar position");
        check(parts.stream().filter(p->p.offset()==0).map(MidiEngine.Part::channel).distinct().count()==3,"Same-day participant parts start together on independent channels");
        app.midi.pauseResume();check(app.midi.paused(),"Existing pause control also pauses weekly listening");app.midi.pauseResume();check(!app.midi.paused(),"Weekly listening resumes with the existing control");
        app.stopSound();board.playDay(DAY);check(app.midi.length()==Model.BAR&&playingParts().stream().allMatch(p->p.offset()==0),"Existing single-day mix remains one bar");
        board.selectRecord("star",DAY);board.playMemberWeek();check(app.midi.length()==7*Model.BAR&&playingParts().stream().allMatch(p->p.phrase().author().equals("star")),"Existing selected participant week remains available");
        capture("navigation-shared-week");app.stopSound();
        SharedWeekPanel empty=new SharedWeekPanel(app,song,List.of(),members,WEEK);empty.playWholeWeek();check(app.midi.length()==0,"Empty week stops cleanly without a stale track");
        SharedWeekPanel future=new SharedWeekPanel(app,song,records,members,WEEK.plusWeeks(1));future.playWholeWeek();check(app.midi.length()==0,"Future week cannot start playback");
        SharedWeekPanel past=new SharedWeekPanel(app,song,records,members,WEEK.minusWeeks(1));past.playWholeWeek();check(app.midi.length()==7*Model.BAR,"A past week preserves the full seven-bar timeline");app.stopSound();
        app.setSize(1000,720);app.validate();
        ExpressionGuiTest.inFrame(button(app,"‹ 뒤로가기"),"Unified Back stays fully visible at minimum size");
        int actionIndex=0;
        for(String label:List.of("이번 주 전체 듣기","내 오늘 기록","소리 일기장","파트별 음량","기록 자세히"))
          ExpressionGuiTest.inFrame(button(board,label),"Grouped action "+(++actionIndex)+" remains fully visible at minimum size");
        check(logo().isShowing(),"Logo remains available as Home at minimum size");
        capture("navigation-minimum");app.setSize(1280,880);app.validate();back();
      });idle();
      edt(()->{check(get("screen").equals("S04"),"Back from the board returns to the song library");check(find(app.getContentPane(),JTabbedPane.class).getSelectedIndex()==1,"Library returns to the shared-song tab");openShared();});idle();
      edt(()->{
        SharedWeekPanel board=find(app.getContentPane(),SharedWeekPanel.class);app.edit(EnsembleData.find(service.phrases(song.id()),"demo",DAY),DAY);
        app.editor.memo.setText("저장 전 초안");int count=depth();dialog("계속 편집");home();
        check(get("screen").equals("S06")&&app.editor.dirty&&app.editor.memo.getText().equals("저장 전 초안")&&depth()==count,"Cancel Home preserves draft and navigation history");
        dialog("계속 편집");back();check(get("screen").equals("S06")&&app.editor.memo.getText().equals("저장 전 초안")&&depth()==count,"Cancel Back preserves draft and history");
        confirmSave();home();
      });idle();
      edt(()->{check(get("screen").equals("S01"),"Save-and-Home waits for persistence and reaches home");back();});idle();
      edt(()->{
        check(get("screen").equals("S06")&&app.editor.memo.getText().equals("저장 전 초안")&&!app.editor.dirty,"Back reopens the saved editor rather than an abandoned draft");
        app.editor.memo.setText("버릴 초안");dialog("버리고 이동");back();
      });idle();
      edt(()->{check(get("screen").equals("S08"),"Discard-and-Back returns to the board");check(service.phrases(song.id()).stream().filter(p->p.author().equals("demo")&&p.date().equals(DAY)).findFirst().orElseThrow().memo().equals("저장 전 초안"),"Discard never changes the saved recording");call("settings",new Class<?>[]{});dialog("OK");click("로그아웃");});idle();
      edt(()->{check(get("screen").equals("S01")&&!button(app,"‹ 뒤로가기").isEnabled(),"Logout clears previous account navigation");app.stopSound();app.midi.close();app.dispose();});
      System.out.println("PASS: "+checks+" home, back, draft protection and shared-week playback checks");System.exit(0);
    }catch(Throwable failure){fail(failure);}
  }
  private static void fail(Throwable failure) throws Exception {failure.printStackTrace();if(app!=null)edt(()->{if(app.editor!=null)app.editor.dispose();app.midi.close();app.dispose();});System.exit(1);}
}
