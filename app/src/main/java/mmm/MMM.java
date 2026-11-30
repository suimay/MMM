package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.print.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.List;
import java.util.function.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import mmm.Model.*;

public final class MMM extends JFrame {
  // Grouped by family: keys, guitars and basses, strings, winds, drums, Korean, voice.
  public static final String[] INSTRUMENT_NAMES = {"피아노", "일렉 피아노", "신스", "마림바", "기타", "일렉 기타", "베이스", "바이올린", "콘트라베이스", "하프", "플루트", "트럼펫", "드럼", "가야금", "보컬"};
  public static final int[] PROGRAMS = {0, 4, 81, 12, 24, 27, 33, 40, 43, 46, 73, 56, Model.DRUMS, GayageumSurface.PROGRAM, 53};

  /** Acoustic (24) and electric (27) guitar share the fretboard surface and chord keys. */
  public static boolean guitarProgram(int program) { return program == 24 || program == 27; }

  public static int instrumentProgram(JComboBox<?> combo) {return instrumentProgram(combo,combo.getSelectedIndex());}
  /** 보컬 is one entry; which sound it sings (아 우 뚜 두 = programs 52-55) rides on the combo. */
  public static int instrumentProgram(JComboBox<?> combo,int index) {
    if(index>=0 && index<PROGRAMS.length && SoundLibrary.isVoice(PROGRAMS[index])){Object v=combo.getClientProperty("voice");return v instanceof Integer p?p:PROGRAMS[index];}
    return index>=0 && index<PROGRAMS.length?PROGRAMS[index]:(Integer)combo.getClientProperty("legacy-instrument");
  }
  public static void selectInstrument(JComboBox<String> combo,int program) {
    if(SoundLibrary.isVoice(program)){combo.putClientProperty("voice",program);program=53;}
    for(int i=0;i<PROGRAMS.length;i++)if(PROGRAMS[i]==program){combo.setSelectedIndex(i);return;}
    combo.putClientProperty("legacy-instrument",program);
    if(combo.getItemCount()>PROGRAMS.length)combo.removeItemAt(PROGRAMS.length);
    combo.addItem("기존 · "+ArtAssets.instrumentName(program));combo.setSelectedIndex(PROGRAMS.length);
  }

  public static int instrumentIndex(int p) {
    if (SoundLibrary.isVoice(p)) p = 53;
    for (int i = 0; i < PROGRAMS.length; i++) if (PROGRAMS[i] == p) return i;
    return 0;
  }

  // My instrument per 함께 곡, kept on this computer next to the other app data.
  private final java.util.Properties myInstruments = new java.util.Properties();
  private boolean myInstrumentsLoaded;

  private java.nio.file.Path myInstrumentFile() { return dataPath.resolve("song-instruments.properties"); }

  /** The instrument this user plays in the song: their own choice, else the song's default. */
  public int myInstrument(Song song) {
    if (!myInstrumentsLoaded) {
      myInstrumentsLoaded = true;
      try (java.io.InputStream in = java.nio.file.Files.newInputStream(myInstrumentFile())) {
        myInstruments.load(in);
      } catch (java.io.IOException ignored) {
        // nothing saved yet
      }
    }
    String saved = myInstruments.getProperty(service.user() + "|" + song.id());
    if (saved != null) {
      try {
        return Integer.parseInt(saved);
      } catch (NumberFormatException ignored) {
        // fall back to the song's instrument
      }
    }
    return song.instrument();
  }

  public void setMyInstrument(Song song, int program) {
    myInstrument(song);
    myInstruments.setProperty(service.user() + "|" + song.id(), Integer.toString(program));
    try (java.io.OutputStream out = java.nio.file.Files.newOutputStream(myInstrumentFile())) {
      myInstruments.store(out, "내 악기 · 함께 곡별");
    } catch (java.io.IOException ignored) {
      // the choice still applies until the app closes
    }
  }

  public final MusicService service;
  public final MidiEngine midi = new MidiEngine();
  public Settings settings = new Settings(80, 0, true);
  public EditorPanel editor;
  private final JPanel cards = new JPanel(new CardLayout());
  private final JLabel banner = new JLabel();
  private Song current;
  private LocalDate week;
  private LocalDate selectedDay;
  private String selectedAuthor;
  private String screen = "S01";
  private boolean busy;
  private JPanel glass;
  private final Path dataPath;
  private javax.swing.Timer viewerTimer;
  private final JLabel breadcrumb = Theme.muted("하루 한 마디");
  private final JLabel logo = Theme.label("mmm", 25);
  private final JPanel nav = new JPanel(new BorderLayout());
  private final JButton previous = Theme.button("‹ 뒤로가기", this::goBack);
  private record ViewedRecord(LocalDate day, String author) {}
  private record Location(
      String screen, String song, LocalDate week, LocalDate day, String author,
      boolean whole, ViewedRecord record) {}
  private final Deque<Location> navigationHistory = new ArrayDeque<>();
  private Location visibleLocation, pendingBack;
  private String navigationUser;
  private int libraryTab;
  private List<EnsembleData.Member> currentMembers = List.of();
  private Runnable detailBack;
  private Location detailOrigin;
  private final Map<String, List<Phrase>> libraryRecords = new HashMap<>();

  public MMM(MusicService service, Path dataPath) {
    super("MMM · 음음음 2.6.0");
    this.service = service;
    this.dataPath = dataPath;
    this.week = Model.monday(service.today());
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    setMinimumSize(new Dimension(1000, 720));
    setSize(1280, 880);
    setLocationRelativeTo(null);
    JPanel shell = new JPanel(new BorderLayout());
    nav.setBorder(
        new CompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.LINE), new EmptyBorder(8, 20, 8, 20)));
    JPanel identity =
        Theme.row(
            logo,
            new JSeparator(SwingConstants.VERTICAL),
            previous, breadcrumb);
    previous.setName("app-back");
    logo.setToolTipText("홈 · 시작 화면으로 이동 · Alt+Home");
    logo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    logo.setFocusable(true);
    logo.getAccessibleContext().setAccessibleName("mmm · 홈으로 이동");
    logo.addMouseListener(new MouseAdapter() {
      public void mouseClicked(MouseEvent e) {
        if (SwingUtilities.isLeftMouseButton(e)) goHome();
      }
      // Hover tint in the point colour shows the logo is clickable.
      public void mouseEntered(MouseEvent e) { logo.setForeground(Theme.ACCENT_DEEP); }
      public void mouseExited(MouseEvent e) { logo.setForeground(Theme.INK); }
    });
    logo.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "navigate-home");
    logo.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("SPACE"), "navigate-home");
    logo.getActionMap().put("navigate-home", new AbstractAction() {
      public void actionPerformed(ActionEvent e) { goHome(); }
    });
    previous.setToolTipText("이전에 보던 화면으로 돌아가기 · Alt+←");
    previous.setEnabled(false);
    getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, InputEvent.ALT_DOWN_MASK), "navigate-back");
    getRootPane().getActionMap().put("navigate-back", new AbstractAction() {
      public void actionPerformed(ActionEvent e) { goBack(); }
    });
    getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_HOME, InputEvent.ALT_DOWN_MASK), "navigate-home");
    getRootPane().getActionMap().put("navigate-home", new AbstractAction() {
      public void actionPerformed(ActionEvent e) { goHome(); }
    });
    nav.add(identity);
    JButton more = Theme.button("메뉴 ···", () -> {});
    more.addActionListener(
        e -> {
          JPopupMenu menu = new JPopupMenu();
          popup(menu, "시작", () -> guard(this::start));
          popup(menu, "곡 보관함", () -> guard(this::library));
          popup(menu, "설정·계정", () -> guard(this::settings));
          popup(menu, "도움말", () -> guard(this::help));
          menu.addSeparator();
          popup(menu, "모든 소리 정지 · Esc", this::stopSound);
          menu.show(more, 0, more.getHeight());
        });
    nav.add(more, BorderLayout.EAST);
    shell.add(nav, BorderLayout.NORTH);
    shell.add(cards);
    banner.setFont(Theme.font(11, false));
    banner.setBorder(new EmptyBorder(7, 24, 7, 24));
    banner.setForeground(Theme.MUTED);
    banner.setVisible(false);
    shell.add(banner, BorderLayout.SOUTH);
    Theme.prepare(shell);
    shell.setOpaque(true);
    setContentPane(shell);
    glass = new JPanel(new GridBagLayout());
    glass.setOpaque(false);
    JLabel working = Theme.label("처리 중 · 잠시만 기다려 주세요", 19);
    working.setOpaque(true);
    working.setBackground(Theme.PAPER);
    working.setBorder(new EmptyBorder(20, 30, 20, 30));
    GridBagConstraints waiting = new GridBagConstraints();
    waiting.gridx = 0;
    waiting.gridy = 0;
    glass.add(working, waiting);
    JProgressBar progress = new JProgressBar();
    progress.setIndeterminate(true);
    progress.setPreferredSize(new Dimension(280, 8));
    waiting.gridy = 1;
    glass.add(progress, waiting);
    glass.addMouseListener(new MouseAdapter() {});
    glass.addKeyListener(new KeyAdapter() {});
    glass.setFocusable(true);
    setGlassPane(glass);
    addWindowListener(
        new WindowAdapter() {
          public void windowClosing(WindowEvent e) {
            if (!busy)
              guard(
                  () -> {
                    if (viewerTimer != null) viewerTimer.stop();
                    if (editor != null) editor.dispose();
                    stopSound();
                    midi.close();
                    dispose();
                  });
          }
        });
    addWindowFocusListener(
        new WindowAdapter() {
          public void windowLostFocus(WindowEvent e) {
            stopSound();
          }
        });
    installMenus();
    start();
    setVisible(true);
    work(
        () -> {
          service.seed();
          midi.open();
          return null;
        },
        v -> updateBanner());
  }

  private void popup(JPopupMenu menu, String text, Runnable action) {
    JMenuItem item = new JMenuItem(text);
    item.addActionListener(e -> action.run());
    menu.add(item);
  }

  boolean working(){return busy;}

  void enableDevelopmentPreview(Path stateFile,Runnable restart) {
    setTitle(getTitle()+" · 개발 미리보기");setMinimumSize(new Dimension(1000,780));
    JPanel shell=(JPanel)getContentPane();
    Component nav=((BorderLayout)shell.getLayout()).getLayoutComponent(BorderLayout.NORTH);
    JPanel top=new JPanel(new BorderLayout()),tools=new JPanel(new BorderLayout(12,0));
    tools.setBorder(new EmptyBorder(4,24,4,20));tools.setBackground(Theme.WASH);
    JLabel label=Theme.muted("개발 미리보기 · 샘플 계정 · 코드를 수정한 뒤 F5로 반영");
    tools.add(label);
    Runnable refresh=()->{
      if(busy)return;
      stopSound();
      guard(()->{
      try {
        Properties state=new Properties();state.setProperty("screen",screen);
        if(current!=null)state.setProperty("song",current.id());
        state.setProperty("week",week.toString());
        if(selectedDay!=null)state.setProperty("date",selectedDay.toString());
        if(selectedAuthor!=null)state.setProperty("author",selectedAuthor);
        state.setProperty("width",Integer.toString(getWidth()));state.setProperty("height",Integer.toString(getHeight()));
        try(var writer=Files.newBufferedWriter(stateFile)){state.store(writer,"MMM development preview view");}
        closeWindow();restart.run();
      }catch(Exception failure){error(failure);}
      });
    };
    JButton reload=Theme.secondary("변경 반영 · F5",refresh);tools.add(reload,BorderLayout.EAST);
    shell.remove(nav);top.add(nav,BorderLayout.NORTH);top.add(tools,BorderLayout.SOUTH);shell.add(top,BorderLayout.NORTH);
    getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F5"),"development-reload");
    getRootPane().getActionMap().put("development-reload",new AbstractAction(){public void actionPerformed(ActionEvent event){refresh.run();}});
    shell.revalidate();
  }

  private record PreviewData(Song song,List<Phrase> records,List<EnsembleData.Member> members,Settings settings) {}
  void restoreDevelopmentPreview(Properties view) {
    try {
      int width=Math.min(1800,Math.max(1000,Integer.parseInt(view.getProperty("width","1180"))));
      int height=Math.min(1000,Math.max(780,Integer.parseInt(view.getProperty("height","850"))));
      setSize(width,height);
      week=LocalDate.parse(view.getProperty("week",Model.monday(service.today()).toString()));
      selectedDay=LocalDate.parse(view.getProperty("date",service.today().toString()));
      selectedAuthor=view.getProperty("author",service.user());
    }catch(IllegalArgumentException ignored){week=Model.monday(service.today());selectedDay=service.today();}
    work(()->{
      List<Song> songs=service.songs();
      Song song=songs.stream().filter(s->s.id().equals(view.getProperty("song","first"))).findFirst().orElse(songs.get(0));
      return new PreviewData(song,service.phrases(song.id()),service.participants(song.id()),service.repository.settings(service.user()));
    },data->{
      current=data.song();currentMembers=data.members();settings=data.settings();midi.volume(settings.volume());
      switch(view.getProperty("screen","S06")) {
        case "S01" -> start();
        case "S04" -> library();
        case "S06" -> edit(find(data.records(),service.user(),service.today()),service.today());
        case "S07" -> inspectRecord(find(data.records(),selectedAuthor,selectedDay),selectedDay,selectedAuthor,this::week);
        case "S09" -> showEnsemble(data.records(),selectedDay);
        case "S10" -> showManagement();
        case "S11" -> showScore();
        case "S12" -> settings();
        case "S13" -> help();
        case "S14" -> showJournal(data.records());
        default -> week();
      }
    });
  }

  private void closeWindow() {
    if(viewerTimer!=null)viewerTimer.stop();
    if(editor!=null)editor.dispose();
    stopSound();midi.close();dispose();
  }

  private void installMenus() {
    JMenuBar bar = new JMenuBar();
    JMenu file = new JMenu("파일"),
        edit = new JMenu("편집"),
        playback = new JMenu("재생"),
        help = new JMenu("도움말");
    int cmd = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
    menu(file, "곡 보관함", KeyStroke.getKeyStroke(KeyEvent.VK_O, cmd), () -> guard(this::library));
    menu(
        file,
        "새 곡",
        KeyStroke.getKeyStroke(KeyEvent.VK_N, cmd),
        () ->
            guard(
                () -> {
                  if (service.user() == null) login(service.demo ? "demo" : "");
                  else createDialog();
                }));
    menu(
        file,
        "저장",
        KeyStroke.getKeyStroke(KeyEvent.VK_S, cmd),
        () -> {
          if (editor != null) saveEditor(this::week);
        });
    menu(file, "설정", KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, cmd), () -> guard(this::settings));
    menu(
        edit,
        "실행 취소",
        KeyStroke.getKeyStroke(KeyEvent.VK_Z, cmd),
        () -> {
          if (editor != null) editor.undo();
        });
    menu(
        edit,
        "다시 실행",
        KeyStroke.getKeyStroke(KeyEvent.VK_Z, cmd | InputEvent.SHIFT_DOWN_MASK),
        () -> {
          if (editor != null) editor.redo();
        });
    menu(playback, "모든 소리 정지", KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), this::stopSound);
    menu(help, "사용 방법", KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), () -> guard(this::help));
    bar.add(file);
    bar.add(edit);
    bar.add(playback);
    bar.add(help);
    setJMenuBar(bar);
  }

  private void menu(JMenu parent, String title, KeyStroke key, Runnable action) {
    JMenuItem item = new JMenuItem(title);
    item.setAccelerator(key);
    item.addActionListener(
        e -> {
          if (!busy) action.run();
        });
    parent.add(item);
  }

  @FunctionalInterface
  interface Job<T> {
    T run() throws Exception;
  }

  <T> void work(Job<T> task, Consumer<T> success) {
    work(task,success,this::error);
  }

  <T> void work(Job<T> task, Consumer<T> success, Consumer<Throwable> failure) {
    if (busy) return;
    busy = true;
    glass.setVisible(true);
    glass.requestFocusInWindow();
    new SwingWorker<T, Void>() {
      protected T doInBackground() throws Exception {
        return task.run();
      }

      protected void done() {
        busy = false;
        glass.setVisible(false);
        try {
          success.accept(get());
        } catch (Exception e) {
          Throwable cause = e.getCause() != null ? e.getCause() : e;
          pendingBack = null;
          failure.accept(cause);
        }
        updateBanner();
      }
    }.execute();
  }

  private void updateBanner() {
    // The date/storage footer is hidden; only a sound-device failure is worth interrupting for.
    boolean silent = midi.status().startsWith("MIDI 장치를 열 수 없음");
    banner.setText(silent ? "소리 장치를 열 수 없어요 · 화면 편집과 저장은 그대로 할 수 있어요" : "");
    banner.setVisible(silent);
  }

  public void error(Throwable e) {
    if (e instanceof RemoteRepository.RemoteException remote && remote.status==401 && !remote.code.equals("INVALID_CREDENTIALS")) {
      reauthenticate();
      return;
    }
    if (editor!=null && e instanceof RemoteRepository.RemoteException remote && remote.code.equals("VERSION_CONFLICT")) {
      Object[] choices={"최신 저장본 보기","초안 유지"};
      int choice=JOptionPane.showOptionDialog(this,e.getMessage(),"저장본 충돌",JOptionPane.DEFAULT_OPTION,JOptionPane.WARNING_MESSAGE,null,choices,choices[1]);
      if(choice==0) {
        Phrase draft=editor.snapshot();
        work(()->service.phrases(draft.songId()),records->{
          Phrase latest=records.stream().filter(p->p.author().equals(draft.author())&&p.date().equals(draft.date())).findFirst().orElse(null);
          RecordInspector inspector=new RecordInspector(this);
          inspector.setRecord(latest,draft.date(),new EnsembleData.Member(draft.author(),draft.author(),false),draft.bpm(),draft.instrument());
          JScrollPane scroll=new JScrollPane(inspector);scroll.setPreferredSize(new Dimension(800,520));
          JOptionPane.showMessageDialog(this,scroll,"최신 저장본 · 초안은 편집기에 유지됩니다",JOptionPane.PLAIN_MESSAGE);
          stopSound();
        });
      }
      return;
    }
    JOptionPane.showMessageDialog(
        this,
        e.getMessage() + (editor==null ? "" : "\n편집 초안과 기존 저장본은 유지됩니다. 원인을 확인하고 같은 작업을 다시 시도하세요."),
        "작업을 완료하지 못했어요",
        JOptionPane.ERROR_MESSAGE);
  }

  private void reauthenticate() {
    String author=editor==null?service.user():editor.snapshot().author();
    JTextField id=new JTextField(author==null?"":author,20);
    id.setEditable(editor==null);
    JPasswordField password=new JPasswordField(20);
    JPanel fields=new JPanel(new GridLayout(0,1,5,8));
    fields.add(new JLabel("세션이 만료되었습니다. 같은 계정으로 다시 로그인하세요."));
    fields.add(id);fields.add(password);
    if(JOptionPane.showConfirmDialog(this,fields,"다시 로그인",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
    char[] pass=password.getPassword();password.setText("");
    work(()->{try{service.reauthenticate(id.getText().strip(),pass);return null;}finally{Arrays.fill(pass,'\0');}},
        ignored->{
          if(editor==null)library();
          else JOptionPane.showMessageDialog(this,"로그인했습니다. 초안을 확인하고 저장을 다시 시도하세요.","로그인 완료",JOptionPane.INFORMATION_MESSAGE);
        },
        failure->JOptionPane.showMessageDialog(this,"로그인하지 못했습니다. 입력과 연결을 확인하세요. 초안은 유지됩니다.","다시 로그인 실패",JOptionPane.ERROR_MESSAGE));
  }

  void show(String id, JPanel panel) {
    rememberPage(id, panel);
    getRootPane().setDefaultButton(null);
    stopSound();
    if (viewerTimer != null) {
      viewerTimer.stop();
      viewerTimer = null;
    }
    if (editor != null) {
      editor.dispose();
      editor = null;
    }
    Theme.prepare(panel);
    screen = id;
    nav.setVisible(!id.equals("S01"));
    breadcrumb.setText(
        switch (id) {
          case "S04" -> "곡 보관함";
          case "S05", "S08" -> current == null ? "한 주의 기록" : current.name();
          case "S06" -> "오늘의 한 마디";
          case "S07" -> "기록 감상";
          case "S09" -> "파트별 음량";
          case "S10" -> "곡 관리";
          case "S11" -> "악보·출력";
          case "S12" -> "설정·계정";
          case "S13" -> "도움말";
          case "S14" -> "소리 일기장";
          default -> "하루 한 마디";
        });
    cards.removeAll();
    cards.add(panel, id);
    ((CardLayout) cards.getLayout()).show(cards, id);
    cards.revalidate();
    cards.repaint();
    updateBanner();
  }

  public void goHome() {
    if (busy) return;
    stopSound();
    guard(this::start);
  }

  public void goBack() {
    if (busy || navigationHistory.isEmpty()) return;
    stopSound();
    guard(() -> {
      pendingBack = navigationHistory.peekLast();
      if (screen.equals("S07") && detailOrigin != null && detailOrigin.equals(pendingBack)) {
        Runnable restore = detailBack;
        detailOrigin = null;
        restore.run();
      } else restoreLocation(pendingBack);
    });
  }

  private Location location(String id, JPanel panel) {
    boolean music = Set.of("S05", "S06", "S07", "S08", "S09", "S10", "S11", "S14").contains(id);
    return new Location(
        id, music && current != null ? current.id() : null, music ? week : null,
        music ? selectedDay : null, music ? selectedAuthor : null,
        panel instanceof EnsemblePanel mix && mix.whole.isSelected(),
        panel.getClientProperty("mmm.viewedRecord") instanceof ViewedRecord record ? record : null);
  }

  private void rememberPage(String id, JPanel panel) {
    if (!Objects.equals(navigationUser, service.user())) {
      navigationHistory.clear();
      visibleLocation = null;
      pendingBack = null;
      detailOrigin = null;
      detailBack = null;
      libraryTab = 0;
      navigationUser = service.user();
    }
    Location next = location(id, panel);
    if (pendingBack != null) {
      if (pendingBack.equals(navigationHistory.peekLast())) navigationHistory.removeLast();
      pendingBack = null;
    } else if (visibleLocation != null && !visibleLocation.equals(next)) {
      navigationHistory.addLast(visibleLocation);
      if (navigationHistory.size() > 50) navigationHistory.removeFirst();
    }
    visibleLocation = next;
    previous.setEnabled(!navigationHistory.isEmpty());
  }

  private void restoreLocation(Location target) {
    switch (target.screen()) {
      case "S01" -> start();
      case "S02" -> login("");
      case "S03" -> signup();
      case "S04" -> library();
      case "S12" -> settings();
      case "S13" -> help();
      default -> {
        if (target.song() == null) { library(); return; }
        work(
            () -> new PreviewData(service.access(target.song()), service.phrases(target.song()),
                service.participants(target.song()), settings),
            data -> {
              current = data.song();
              currentMembers = data.members();
              week = target.week();
              selectedDay = target.day();
              selectedAuthor = target.author();
              switch (target.screen()) {
                case "S06" -> edit(find(data.records(), service.user(), service.today()), service.today());
                case "S07" -> {
                  ViewedRecord record = target.record();
                  inspectRecord(find(data.records(), record.author(), record.day()),
                      record.day(), record.author(), this::goBack);
                }
                case "S09" -> {
                  EnsemblePanel mix = new EnsemblePanel(this, current, data.records(), currentMembers, week, selectedDay);
                  mix.whole.setSelected(target.whole());
                  mix.dates.setEnabled(!target.whole());
                  for (int i = 0; i < mix.list.getModel().getSize(); i++)
                    if (mix.list.getModel().getElementAt(i).id().equals(target.author())) mix.list.setSelectedIndex(i);
                  show("S09", mix);
                }
                case "S10" -> showManagement();
                case "S11" -> showScore();
                case "S14" -> showJournal(data.records());
                default -> show(current.shared() ? "S08" : "S05", current.shared()
                    ? new SharedWeekPanel(this, current, data.records(), currentMembers, week)
                    : new PersonalWeekPanel(this, current, data.records(), week));
              }
            }, failure -> { pendingBack = null; error(failure); });
      }
    }
  }

  public void stopSound() {
    if (editor != null) editor.stop();
    midi.stop();
  }

  public void guard(Runnable action) {
    if (busy) return;
    if (editor != null && editor.dirty) {
      stopSound();
      Object[] choices = {"저장하고 이동", "버리고 이동", "계속 편집"};
      int choice =
          JOptionPane.showOptionDialog(
              this,
              "아직 저장하지 않은 오늘의 소리가 있어요.",
              "미저장 변경 처리",
              JOptionPane.DEFAULT_OPTION,
              JOptionPane.QUESTION_MESSAGE,
              null,
              choices,
              choices[2]);
      if (choice == 0) saveEditor(action);
      else if (choice == 1) {
        editor.dirty = false;
        action.run();
      }
    } else action.run();
  }

  private void start() {
    ProloguePanel next =
        new ProloguePanel(
            this,
            () -> guard(() -> {
              if (service.user() == null) login(service.demo ? "demo" : "");
              else createDialog();
            }),
            () -> guard(this::library),
            this::help);
    show("S01", next);
  }

  private void login(String id) {
    JPanel p = Theme.page("S02", "다시 만나 반가워요.", service.remote() ? "서버 계정 · " + service.storageDescription() : "이 기기에만 저장되는 로컬 데모 인증입니다. 실제 서비스 비밀번호를 사용하지 마세요.");
    JTextField user = new JTextField(id, 24);
    JPasswordField password = new JPasswordField(24);
    JLabel message =
        new JLabel(service.demo ? "시연 계정  demo / demo1234" : service.remote() ? "처음이라면 이 서버에 회원가입하세요." : "처음이라면 회원가입 · 샘플 시연은 demo.cmd 실행");
    JPanel form = new JPanel(new GridLayout(0, 2, 15, 18));
    form.setMaximumSize(new Dimension(660, 230));
    form.add(new JLabel("아이디"));
    form.add(user);
    form.add(new JLabel("비밀번호"));
    form.add(password);
    JButton enter =
        Theme.primary(
            "로그인",
            () -> {
              String u = user.getText().strip();
              char[] pass = password.getPassword();
              work(
                  () -> {
                    try {
                      service.login(u, pass);
                      return service.repository.settings(u);
                    } finally {
                      Arrays.fill(pass, '\0');
                    }
                  },
                  s -> {
                    settings = s;
                    midi.volume(s.volume());
                    library();
                  });
              password.setText("");
            });
    JPanel c = Theme.column();
    c.add(Box.createVerticalStrut(40));
    c.add(form);
    c.add(Theme.row(message));
    c.add(Theme.row(enter, Theme.button("회원가입", this::signup)));
    p.add(c);
    show("S02", p);
    getRootPane().setDefaultButton(enter);
  }

  private void signup() {
    JPanel p = Theme.page("S03", "나의 작은 기록을 시작해요.", service.remote() ? "서버 계정 만들기 · " + service.storageDescription() : "로컬 계정 · 외부 서버 전송 없음");
    JTextField id = new JTextField(20), nick = new JTextField(20);
    JPasswordField pw = new JPasswordField(20), confirm = new JPasswordField(20);
    JPanel form = new JPanel(new GridLayout(0, 2, 12, 12));
    form.setMaximumSize(new Dimension(650, 280));
    form.add(new JLabel("아이디 · 영문/숫자/_ 3~24자"));
    form.add(id);
    form.add(new JLabel("닉네임 · 20자"));
    form.add(nick);
    form.add(new JLabel("비밀번호 · 8자 이상"));
    form.add(pw);
    form.add(new JLabel("비밀번호 확인"));
    form.add(confirm);
    JLabel validation = Theme.muted("모든 항목을 입력해 주세요.");
    Runnable validate =
        () -> {
          char[] a = pw.getPassword(), b = confirm.getPassword();
          try {
            validation.setText(
                !id.getText().matches("[A-Za-z0-9_]{3,24}")
                    ? "아이디: 영문·숫자·밑줄 3~24자"
                    : nick.getText().isBlank()
                        ? "닉네임을 입력해 주세요."
                        : a.length < 8
                            ? "비밀번호는 8자 이상입니다."
                            : !Arrays.equals(a, b)
                                ? "비밀번호 확인이 다릅니다."
                                : "입력 형식이 올바릅니다. 가입을 눌러 중복 여부를 확인하세요.");
          } finally {
            Arrays.fill(a, '\0');
            Arrays.fill(b, '\0');
          }
        };
    DocumentListener liveValidation =
        new DocumentListener() {
          public void insertUpdate(DocumentEvent e) {
            validate.run();
          }

          public void removeUpdate(DocumentEvent e) {
            validate.run();
          }

          public void changedUpdate(DocumentEvent e) {
            validate.run();
          }
        };
    for (JTextField input : new JTextField[] {id, nick, pw, confirm})
      input.getDocument().addDocumentListener(liveValidation);
    form.add(new JLabel("입력 확인"));
    form.add(validation);

    JPanel c = Theme.column();
    c.add(form);
    c.add(
        Theme.row(
            Theme.primary(
                "가입",
                () -> {
                  String i = id.getText().strip(), n = nick.getText().strip();
                  char[] a = pw.getPassword(), b = confirm.getPassword();
                  work(
                      () -> {
                        try {
                          service.register(i, n, a, b);
                          return i;
                        } finally {
                          Arrays.fill(a, '\0');
                          Arrays.fill(b, '\0');
                        }
                      },
                      this::login);
                }),
            Theme.button("취소", () -> login(id.getText()))));
    p.add(c);
    show("S03", p);
  }

  private java.nio.file.Path guideFile() { return dataPath.resolve("guide-seen-" + service.user()); }

  private boolean guideSeen() {
    return service.user() == null || java.nio.file.Files.exists(guideFile());
  }

  /** Three steps for a first visit, shown in the library until the user closes it. */
  private JComponent firstRunGuide(JPanel holder) {
    JPanel guide = new JPanel(new BorderLayout(24, 0)) {
      @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Theme.SURFACE);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g2.setColor(Theme.LINE);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
      }
    };
    guide.setOpaque(false);
    guide.setName("first-run-guide");
    guide.setBorder(new EmptyBorder(14, 20, 14, 14));
    JLabel title = new JLabel("<html><b>처음이라면</b><br><span style='color:#6b6b6b'>세 단계면 충분해요</span></html>");
    title.setFont(Theme.font(14, false));
    guide.add(title, BorderLayout.WEST);
    JPanel steps = new JPanel(new GridLayout(1, 3, 18, 0));
    steps.setOpaque(false);
    String[][] text = {
      {"곡 만들기", "오른쪽 위 ‘새 곡 만들기’. 친구와 함께라면 ‘함께 곡’을 골라요."},
      {"오늘 한 마디 연주", "악기를 누르거나 키보드 A–K로 쳐요. 기타는 숫자 1–0이 코드예요."},
      {"하루 저장", "저장한 한 마디가 주간 표에 쌓여 일주일이 한 곡이 돼요."}
    };
    for (int n = 0; n < text.length; n++) {
      final int number = n + 1;
      JPanel step = new JPanel(new BorderLayout(10, 0));
      step.setOpaque(false);
      JComponent badge = new JComponent() {
        @Override protected void paintComponent(Graphics g) {
          Graphics2D g2 = (Graphics2D) g;
          g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
          g2.setColor(Theme.ACCENT_LIGHT);
          g2.fillOval(0, 2, 24, 24);
          g2.setColor(Theme.ACCENT_INK);
          g2.setFont(Theme.font(12, true));
          String t = Integer.toString(number);
          g2.drawString(t, 12 - g2.getFontMetrics().stringWidth(t) / 2, 19);
        }
      };
      badge.setPreferredSize(new Dimension(26, 28));
      JPanel badgeBox = new JPanel(new BorderLayout());
      badgeBox.setOpaque(false);
      badgeBox.add(badge, BorderLayout.NORTH);
      step.add(badgeBox, BorderLayout.WEST);
      JLabel body = new JLabel("<html><b>" + text[n][0] + "</b><br><span style='color:#5f6064'>" + text[n][1] + "</span></html>");
      body.setFont(Theme.font(13, false));
      step.add(body);
      steps.add(step);
    }
    guide.add(steps);
    JButton close = Theme.button("닫기", () -> {
      try {
        java.nio.file.Files.createDirectories(dataPath);
        java.nio.file.Files.writeString(guideFile(), "seen");
      } catch (java.io.IOException ignored) {
        // still hide it for now
      }
      holder.remove(guide);
      holder.revalidate();
      holder.repaint();
    });
    close.setToolTipText("다시 보지 않아요 · 도움말에서 언제든 볼 수 있어요");
    JButton more = Theme.button("1분 도움말", this::help);
    JPanel actions = new JPanel(new GridLayout(2, 1, 0, 6));
    actions.setOpaque(false);
    actions.add(more);
    actions.add(close);
    JPanel actionBox = new JPanel(new BorderLayout());
    actionBox.setOpaque(false);
    actionBox.add(actions, BorderLayout.NORTH);
    guide.add(actionBox, BorderLayout.EAST);
    return guide;
  }

  private void library() {
    if (service.user() == null) {
      login(service.demo ? "demo" : "");
      return;
    }
    work(
        () -> {
          List<Song> songs = service.songs();
          libraryRecords.clear();
          for (Song song : songs) libraryRecords.put(song.id(), service.phrases(song.id()));
          return songs;
        },
        songs -> {
          JPanel p = Theme.page("S04", "곡 보관함", service.user() + " 님의 소리가 한 주씩 쌓이는 곳");
          JTabbedPane tabs = new JTabbedPane();
          tabs.addTab("개인 곡", songList(songs, false));
          tabs.addTab("함께 곡", songList(songs, true));
          tabs.setSelectedIndex(libraryTab);
          tabs.addChangeListener(e->libraryTab=tabs.getSelectedIndex());
          JPanel libraryActions = Theme.row(
              Theme.secondary("새 곡 만들기", this::createDialog),
              Theme.button("초대 코드로 참여", () -> inviteDialog(null)),
              Theme.button("곡 삭제", () -> chooseSongToDelete(songs)));
          libraryActions.setName("library-actions");
          JPanel libraryTop = new JPanel(new BorderLayout());
          libraryTop.setBorder(new EmptyBorder(0, 0, 8, 0));
          libraryTop.add(libraryActions, BorderLayout.EAST);
          if (!guideSeen()) libraryTop.add(firstRunGuide(libraryTop), BorderLayout.SOUTH);
          p.add(libraryTop, BorderLayout.NORTH);
          p.add(tabs);
          show("S04", p);
        });
  }

  private JPanel songList(List<Song> songs, boolean shared) {
    JPanel p = new JPanel(new BorderLayout(12, 12));
    p.setBorder(new EmptyBorder(18, 18, 18, 18));
    JTextField search = new JTextField(20);
    JComboBox<String> sort = new JComboBox<>(new String[] {"이름 오름차순", "이름 내림차순"});
    DefaultListModel<Song> model = new DefaultListModel<>();
    JList<Song> list = new JList<>(model);
    list.setFixedCellHeight(122);
    list.setCellRenderer(new SongCell(libraryRecords));
    list.setFont(list.getFont().deriveFont(20f));
    Runnable filter =
        () -> {
          model.clear();
          songs.stream()
              .filter(s -> s.shared() == shared && s.name().contains(search.getText()))
              .sorted(
                  sort.getSelectedIndex() == 0
                      ? Comparator.comparing(Song::name)
                      : Comparator.comparing(Song::name).reversed())
              .forEach(model::addElement);
          if (!model.isEmpty()) list.setSelectedIndex(0);
        };
    filter.run();
    search
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              public void insertUpdate(DocumentEvent e) {
                filter.run();
              }

              public void removeUpdate(DocumentEvent e) {
                filter.run();
              }

              public void changedUpdate(DocumentEvent e) {
                filter.run();
              }
            });
    sort.addActionListener(e -> filter.run());
    p.add(Theme.row(new JLabel("검색"), search, sort), BorderLayout.NORTH);
    Runnable openSong =
        () -> {
          if (list.getSelectedValue() != null) {
            current = list.getSelectedValue();
            week = Model.monday(service.today());
            week();
          }
        };
    list.addMouseListener(
        new MouseAdapter() {
          public void mouseClicked(MouseEvent event) {
            int at = list.locationToIndex(event.getPoint());
            if (at >= 0 && list.getCellBounds(at, at).contains(event.getPoint())) {
              list.setSelectedIndex(at);
              openSong.run();
            }
          }
        });
    list.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "open-song");
    list.getActionMap()
        .put(
            "open-song",
            new AbstractAction() {
              public void actionPerformed(ActionEvent e) {
                openSong.run();
              }
            });
    JScrollPane songsScroll = new JScrollPane(list);
    songsScroll.setBorder(null);
    p.add(songsScroll);
    JLabel hint = new JLabel(
        songs.stream().noneMatch(s -> s.shared() == shared)
            ? "아직 곡이 없어요. 오른쪽 위 '새 곡 만들기'로 첫 곡을 만들어 보세요."
            : "곡을 누르면 바로 열려요 · 개인 곡과 함께 곡은 따로 보관돼요.");
    hint.setForeground(Theme.MUTED);
    p.add(hint, BorderLayout.SOUTH);
    return p;
  }

  public void week() {
    if (editor != null && editor.dirty) {
      guard(this::week);
      return;
    }
    if (current == null) {
      library();
      return;
    }
    work(
        () -> {
          current = service.access(current.id());
          currentMembers = service.participants(current.id());
          return service.phrases(current.id());
        },
        records ->
            show(
                current.shared() ? "S08" : "S05",
                current.shared()
                    ? new SharedWeekPanel(this, current, records, currentMembers, week)
                    : new PersonalWeekPanel(this, current, records, week)));
  }

  boolean canSyncSharedWeek(SharedWeekPanel panel) {
    return !busy && service.remote() && service.user()!=null && isDisplayable()
        && screen.equals("S08") && panel.isShowing() && panel.getParent()==cards;
  }

  void sharedWeekUpdated(SharedWeekPanel panel,Song song,List<EnsembleData.Member> members) {
    if(!canSyncSharedWeek(panel)||current==null||!current.id().equals(song.id()))return;
    current=song;currentMembers=List.copyOf(members);breadcrumb.setText(song.name());
  }

  void joinSharedSong(String code) {
    joinSharedSong(code, -1);
  }

  /** Joins with an invite code; a program of 0 or more becomes my instrument in that song. */
  void joinSharedSong(String code, int program) {
    work(()->service.join(code),joined->{
      if (program >= 0) setMyInstrument(joined, program);
      current=joined;
      week=Model.monday(service.today());
      selectedDay=service.today();selectedAuthor=service.user();libraryTab=1;
      week();
    });
  }

  void showJournal(List<Phrase> records) {
    show("S14", new JournalPanel(this, current, records, currentMembers, week, this::week));
  }

  /** Opens the editor for one of my past days (today and future are excluded). */
  void editPastDay(List<Phrase> records) {
    LocalDate today = service.today();
    List<LocalDate> days = new ArrayList<>();
    for (int back = 1; back <= 14; back++) days.add(today.minusDays(back));
    String[] names = {"월", "화", "수", "목", "금", "토", "일"};
    JComboBox<String> pick = new JComboBox<>(days.stream()
        .map(d -> d.getMonthValue() + "월 " + d.getDayOfMonth() + "일 (" + names[d.getDayOfWeek().getValue() - 1] + ")"
            + (find(records, service.user(), d) != null ? " · 기록 있음" : ""))
        .toArray(String[]::new));
    JPanel p = Theme.column();
    p.add(new JLabel("기록할 지난 날을 고르세요. 최근 2주까지 고를 수 있어요."));
    p.add(pick);
    if (JOptionPane.showConfirmDialog(this, p, "지난 날 기록", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION)
      return;
    LocalDate day = days.get(pick.getSelectedIndex());
    work(() -> service.phrases(current.id()), all -> edit(find(all, service.user(), day), day));
  }

  void showScore() {
    score();
  }

  public void playFrom(
      List<MidiEngine.Part> parts,
      int length,
      int bpm,
      Map<Integer, Integer> levels,
      long startTick) {
    try {
      midi.playFrom(parts, length, bpm, levels, startTick);
    } catch (Exception e) {
      error(e);
    }
  }

  private Phrase find(List<Phrase> records, String user, LocalDate date) {
    return records.stream()
        .filter(f -> f.author().equals(user) && f.date().equals(date))
        .findFirst()
        .orElse(null);
  }

  void edit(Phrase value, LocalDate date) {
    if (date.isAfter(service.today()) || (value != null && !value.author().equals(service.user()))) {
      error(new IllegalArgumentException("본인의 오늘 또는 지난 날 기록만 편집할 수 있습니다."));
      return;
    }
    Phrase draft =
        value == null
            ? new Phrase(
                current.id(),
                service.user(),
                date,
                0,
                current.bpm(),
                current.shared() ? myInstrument(current) : current.instrument(),
                "",
                List.of())
            : current.shared()
                ? new Phrase(
                    value.songId(),
                    value.author(),
                    value.date(),
                    value.version(),
                    current.bpm(),
                    value.instrument(),
                    value.memo(),
                    value.notes(), value.rests(), value.expressions())
                : value;
    EditorPanel next = new EditorPanel(this, current, draft);
    show("S06", next);
    editor = next;
  }

  public void saveEditor(Runnable after) {
    if (editor == null || busy) return;
    editor.stop();
    final Phrase draft;
    try {
      draft = editor.snapshot();
    } catch (Exception e) {
      error(e);
      return;
    }
    JPanel confirm = Theme.column();
    confirm.add(
        new JLabel(
            current.name()
                + " · "
                + draft.date()
                + " · "
                + INSTRUMENT_NAMES[instrumentIndex(draft.instrument())]));
    confirm.add(
        new JLabel(
            "음 "
                + draft.notes().size()
                + "개 · 쉼 " + draft.rests().size() + "개 · "
                + draft.bpm()
                + " BPM · 기존 버전 "
                + draft.version()));
    JTextArea memo = new JTextArea(draft.memo(), 2, 28);
    memo.setEditable(false);
    confirm.add(memo);
    confirm.add(new JLabel(service.storageDescription()));
    if (JOptionPane.showConfirmDialog(this, confirm, "저장 확인", JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    work(
        () -> service.save(draft),
        saved -> {
          editor.saved(saved);
          after.run();
        });
  }

  private void detail(Phrase value, LocalDate date, String author) {
    inspectRecord(value, date, author, this::week);
  }

  void inspectRecord(Phrase value, LocalDate date, String author, Runnable backAction) {
    detailBack = backAction;
    detailOrigin = pendingBack == null ? visibleLocation : null;
    EnsembleData.Member member =
        currentMembers.stream()
            .filter(m -> m.id().equals(author))
            .findFirst()
            .orElse(new EnsembleData.Member(author, author, false));
    Phrase phrase =
        value == null
            ? new Phrase(
                current.id(),
                author,
                date,
                0,
                current.bpm(),
                current.instrument(),
                "기록 없음 · 쉼 한 마디",
                List.of())
            : value;
    JPanel p =
        Theme.page(
            "S07",
            member.nickname() + "의 한 마디",
            date
                + " · "
                + author
                + " · "
                + ArtAssets.instrumentName(phrase.instrument())
                + " · 읽기 전용");
    RecordInspector inspector = new RecordInspector(this);
    inspector.setRecord(value, date, member, current.bpm(), current.instrument());
    p.add(new JScrollPane(inspector));
    JPanel footer = Theme.column();
    footer.add(
        new Transport(
            this,
            "감상하기",
            () -> play(List.of(new MidiEngine.Part(phrase, 0, 0, 100)), Model.BAR, phrase.bpm())));
    footer.add(
        Theme.row(
            Theme.button(
                "MIDI 내보내기",
                () ->
                    exportMidi(
                        List.of(new MidiEngine.Part(phrase, 0, 0, 100)),
                        Model.BAR,
                        phrase.bpm()))));
    p.add(footer, BorderLayout.SOUTH);
    p.putClientProperty("mmm.viewedRecord", new ViewedRecord(date, author));
    show("S07", p);
    viewerTimer =
        new javax.swing.Timer(
            40,
            e -> {
              inspector.updatePlayback(midi.position());
            });
    viewerTimer.start();
  }

  void moveWeek(int amount) {
    week = amount == 0 ? Model.monday(service.today()) : week.plusWeeks(amount);
    week();
  }

  void rememberSelection(LocalDate date, String author) {
    selectedDay = date;
    selectedAuthor = author;
  }

  void rememberSelection(LocalDate date, String author, JPanel source) {
    rememberSelection(date, author);
    // A panel being constructed must not overwrite the previous page's saved selection.
    if (cards.getComponentCount() > 0 && cards.getComponent(0) == source)
      visibleLocation = location(screen, source);
  }

  LocalDate selectedDate(LocalDate monday) {
    return selectedDay != null && !selectedDay.isBefore(monday) && selectedDay.isBefore(monday.plusDays(7))
        ? selectedDay : !service.today().isBefore(monday) && service.today().isBefore(monday.plusDays(7))
            ? service.today() : monday;
  }

  String selectedAuthor() { return selectedAuthor == null ? service.user() : selectedAuthor; }

  void showInvite(Song song) {
    inviteDialog(song);
  }

  void showManagement() {
    manageSong();
  }

  void showEnsemble(List<Phrase> records, LocalDate date) {
    ensemble(records, date);
  }

  public void play(List<MidiEngine.Part> parts, int length, int bpm) {
    try {
      midi.play(parts, length, bpm);
    } catch (Exception e) {
      error(e);
    }
  }

  private void playWeek(List<Phrase> records) {
    List<MidiEngine.Part> parts = new ArrayList<>();
    for (int d = 0; d < 7; d++) {
      Phrase f = find(records, service.user(), week.plusDays(d));
      if (f != null) parts.add(new MidiEngine.Part(f, d * Model.BAR, 0, 100));
    }
    play(parts, 7 * Model.BAR, current.bpm());
  }

  private void ensemble(List<Phrase> records) {
    ensemble(records, service.today());
  }

  private void ensemble(List<Phrase> records, LocalDate date) {
    show("S09", new EnsemblePanel(this, current, records, currentMembers, week, date));
  }

  public void playMix(
      List<MidiEngine.Part> parts, int length, int bpm, Map<Integer, Integer> levels) {
    try {
      midi.play(parts, length, bpm, levels);
    } catch (Exception ex) {
      error(ex);
    }
  }

  private void placeholder(boolean management) {
    if (management) manageSong();
    else score();
  }

  private void chooseSongToDelete(List<Song> songs) {
    List<Song> mine = songs.stream().filter(x -> x.owner().equals(service.user())).toList();
    if (mine.isEmpty()) {
      JOptionPane.showMessageDialog(this, "내가 만든 곡이 없어요. 곡은 만든 사람만 삭제할 수 있어요.", "곡 삭제", JOptionPane.INFORMATION_MESSAGE);
      return;
    }
    JComboBox<String> pick = new JComboBox<>(mine.stream().map(x -> (x.shared() ? "함께 곡 · " : "개인 곡 · ") + x.name()).toArray(String[]::new));
    JPanel p = Theme.column();
    p.add(new JLabel("삭제할 곡을 고르세요. 내가 만든 곡만 보여요."));
    p.add(pick);
    if (JOptionPane.showConfirmDialog(this, p, "곡 삭제", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION)
      deleteSongDialog(mine.get(pick.getSelectedIndex()));
  }

  private void deleteSongDialog(Song song) {
    JPanel p = Theme.column();
    p.add(new JLabel("‘" + song.name() + "’을(를) 삭제할까요?"));
    p.add(Theme.muted(song.shared()
        ? "모든 참여자의 소리 기록과 초대 코드가 함께 지워지고, 되돌릴 수 없어요."
        : "이 곡의 모든 소리 기록이 지워지고, 되돌릴 수 없어요."));
    p.add(Theme.muted("확인하려면 아래에 곡 이름을 그대로 입력하세요."));
    JTextField confirm = new JTextField(24);
    p.add(confirm);
    Object[] options = {"취소", "삭제"};
    int choice = JOptionPane.showOptionDialog(this, p, "곡 삭제", JOptionPane.DEFAULT_OPTION,
        JOptionPane.WARNING_MESSAGE, null, options, options[0]);
    if (choice != 1) return;
    if (!confirm.getText().strip().equals(song.name().strip())) {
      JOptionPane.showMessageDialog(this, "곡 이름이 달라서 삭제하지 않았어요.", "곡 삭제", JOptionPane.INFORMATION_MESSAGE);
      return;
    }
    String id = song.id();
    work(
        () -> {
          service.deleteSong(id);
          return null;
        },
        v -> {
          current = null;
          library();
        });
  }

  private void manageSong() {
    Song expected = current;
    JPanel p =
        Theme.page(
            "S10", "곡·참여자 관리", "만든 사람: " + current.owner() + " · 저장해야 바뀐 내용이 적용돼요.");
    JTextField name = new JTextField(current.name(), 26);
    JSpinner bpm = new JSpinner(new SpinnerNumberModel(current.bpm(), 40, 200, 1));
    JComboBox<String> instrument = new JComboBox<>(INSTRUMENT_NAMES);
    selectInstrument(instrument,current.instrument());
    boolean owner = current.owner().equals(service.user());
    name.setEnabled(owner);
    bpm.setEnabled(owner);
    instrument.setEnabled(owner);
    JPanel c = new JPanel(new BorderLayout(12, 12));
    c.add(
        Theme.row(new JLabel("곡 이름"), name, new JLabel("공통 BPM"), bpm, instrument),
        BorderLayout.NORTH);
    Object[][] rows =
        current.members().stream()
            .sorted()
            .map(
                u ->
                    new Object[] {
                      u,
                      u.equals(current.owner()) ? "소유자" : "참여자",
                      u.equals(service.user()) ? "나" : "함께하는 사람"
                    })
            .toArray(Object[][]::new);
    JTable table =
        new JTable(rows, new String[] {"계정", "권한", "구분"}) {
          public boolean isCellEditable(int r, int col) {
            return false;
          }
        };
    table.setRowHeight(36);
    c.add(new JScrollPane(table));
    c.add(tempoInfo(bpm), BorderLayout.SOUTH);
    p.add(c);
    JButton save =
        Theme.primary(
            "곡 설정 저장",
            () -> {
              String title = name.getText();
              int tempo = (int) bpm.getValue(), program = instrumentProgram(instrument);
              work(
                  () -> service.updateSong(expected, title, tempo, program),
                  song -> {
                    current = song;
                    week();
                  });
            });
    save.setEnabled(owner);
    JButton invite = Theme.button("초대 코드 만들기", () -> inviteDialog(current));
    invite.setEnabled(owner && current.shared());
    JButton leave =
        Theme.button(
            "함께 곡 탈퇴",
            () -> {
              Object[] options = {"취소", "탈퇴"};
              if (JOptionPane.showOptionDialog(
                      this,
                      "이 곡의 접근 권한을 내려놓습니다. 기존 소리 기록은 곡에 남습니다.",
                      "함께 곡 탈퇴",
                      JOptionPane.DEFAULT_OPTION,
                      JOptionPane.WARNING_MESSAGE,
                      null,
                      options,
                      options[0])
                  == 1) {
                String id = current.id();
                work(
                    () -> {
                      service.leave(id);
                      return null;
                    },
                    v -> {
                      current = null;
                      library();
                    });
              }
            });
    leave.setEnabled(!owner && current.shared());
    JButton delete = Theme.button("곡 삭제", () -> deleteSongDialog(expected));
    delete.setForeground(new Color(150, 52, 40));
    delete.setVisible(owner);
    delete.setToolTipText("이 곡과 모든 기록을 지워요. 되돌릴 수 없어요.");
    JPanel actions = new JPanel(new BorderLayout());
    actions.add(Theme.row(save, invite, leave, Theme.button("취소 · 주간으로", this::week)));
    actions.add(Theme.row(delete), BorderLayout.EAST);
    p.add(actions, BorderLayout.SOUTH);
    show("S10", p);
  }

  private JLabel tempoInfo(JSpinner bpm) {
    JLabel info = Theme.muted("");
    Runnable update =
        () ->
            info.setText(
                "한 마디 약 "
                    + String.format(Locale.ROOT, "%.1f", 240.0 / (int) bpm.getValue())
                    + "초 · 저장하면 공통 BPM에 적용 · 기존 음·메모는 보존");
    bpm.addChangeListener(e -> update.run());
    update.run();
    return info;
  }

  private void score() {
    score(service.user());
  }

  /** Score of one person's week; in a 함께 곡 any member's part can be shown and the whole band exported. */
  private void score(String author) {
    work(
        () -> service.phrases(current.id()),
        records -> {
          List<Phrase> bars = new ArrayList<>();
          boolean band = author == null;
          for (int d = 0; d < 7 && band; d++) {
            LocalDate day = week.plusDays(d);
            int before = bars.size();
            for (EnsembleData.Member m : currentMembers) {
              Phrase f = find(records, m.id(), day);
              if (f != null) bars.add(f);
            }
            if (bars.size() == before)
              bars.add(new Phrase(current.id(), "모두", day, 0, current.bpm(), current.instrument(), "쉼 한 마디", List.of()));
          }
          for (int d = 0; d < 7 && !band; d++) {
            LocalDate day = week.plusDays(d);
            Phrase f = find(records, author, day);
            bars.add(
                f != null
                    ? f
                    : new Phrase(
                        current.id(),
                        author,
                        day,
                        0,
                        current.bpm(),
                        current.instrument(),
                        "쉼 한 마디",
                        List.of()));
          }
          String who = band ? "전체 합주" : memberName(author);
          String title = current.shared() ? current.name() + " · " + who : current.name();
          ScorePanel sheet = new ScorePanel(title, bars);
          JPanel p = Theme.page("S11", "악보·출력",
              (band ? "전체 합주 · 날짜마다 참여자 파트를 차례로" : current.shared() ? who + "의 주간 파트" : "내 주간 기록")
                  + " · 시간 비례 오선보 · 선과 숫자는 실제 음 길이, 빈 시간은 쉼");
          p.add(new JScrollPane(sheet));
          JComboBox<String> zoom = new JComboBox<>(new String[] {"75%", "100%", "125%", "150%"});
          zoom.setSelectedIndex(1);
          zoom.addActionListener(
              e -> sheet.zoom(new double[] {.75, 1, 1.25, 1.5}[zoom.getSelectedIndex()]));
          JPanel controls = Theme.row();
          if (current.shared() && !currentMembers.isEmpty()) {
            List<String> labels = new ArrayList<>();
            labels.add("전체 합주");
            for (EnsembleData.Member m : currentMembers) labels.add(memberName(m.id()));
            JComboBox<String> part = new JComboBox<>(labels.toArray(String[]::new));
            for (int k = 0; k < currentMembers.size(); k++)
              if (currentMembers.get(k).id().equals(author)) part.setSelectedIndex(k + 1);
            part.setName("score-part");
            part.addActionListener(e -> score(part.getSelectedIndex() == 0 ? null : currentMembers.get(part.getSelectedIndex() - 1).id()));
            controls.add(new JLabel("파트"));
            controls.add(part);
          }
          controls.add(new JLabel("확대"));
          controls.add(zoom);
          controls.add(
              Theme.button(
                  "인쇄 / PDF",
                  () -> {
                    PrinterJob printer = PrinterJob.getPrinterJob();
                    printer.setJobName("MMM - " + title);
                    printer.setPrintable(new ScorePanel(title, bars));
                    if (printer.printDialog())
                      work(
                          () -> {
                            printer.print();
                            return null;
                          },
                          v -> {});
                  }));
          controls.add(
              Theme.button(
                  current.shared() ? "이 파트 MIDI" : "MIDI 내보내기",
                  () -> exportMidi(weekParts(records, author), 7 * Model.BAR, current.bpm())));
          if (band) controls.remove(controls.getComponentCount() - 1);
          if (!band)
            controls.add(
                Theme.button(
                    current.shared() ? "이 파트 WAV" : "WAV 내보내기",
                    () -> exportWav(weekParts(records, author), 7 * Model.BAR, current.bpm())));
          if (current.shared())
            controls.add(
                Theme.button(
                    "전체 합주 MIDI",
                    () -> {
                      List<MidiEngine.Part> all = new ArrayList<>();
                      for (EnsembleData.Member m : currentMembers) all.addAll(weekParts(records, m.id()));
                      exportMidi(all, 7 * Model.BAR, current.bpm());
                    }));
          if (current.shared())
            controls.add(
                Theme.button(
                    "전체 합주 WAV",
                    () -> {
                      List<MidiEngine.Part> all = new ArrayList<>();
                      for (EnsembleData.Member m : currentMembers) all.addAll(weekParts(records, m.id()));
                      exportWav(all, 7 * Model.BAR, current.bpm());
                    }));
          controls.add(Theme.button("주간으로", this::week));
          p.add(controls, BorderLayout.SOUTH);
          show("S11", p);
        });
  }

  private String memberName(String id) {
    if (id.equals(service.user())) return "나 (" + id + ")";
    for (EnsembleData.Member m : currentMembers)
      if (m.id().equals(id)) return m.nickname() == null || m.nickname().isBlank() ? id : m.nickname();
    return id;
  }

  private List<MidiEngine.Part> weekParts(List<Phrase> records) {
    return weekParts(records, service.user());
  }

  private List<MidiEngine.Part> weekParts(List<Phrase> records, String author) {
    List<MidiEngine.Part> parts = new ArrayList<>();
    for (int d = 0; d < 7; d++) {
      Phrase f = find(records, author, week.plusDays(d));
      if (f != null) parts.add(new MidiEngine.Part(f, d * Model.BAR, 0, 100));
    }
    return parts;
  }

  /** Saves the week as a WAV sound file that plays anywhere (phones, messengers). */
  public void exportWav(List<MidiEngine.Part> parts, int length, int bpm) {
    stopSound();
    if (parts.isEmpty()) {
      JOptionPane.showMessageDialog(this, "이 주에는 아직 소리 기록이 없어요.", "소리 파일 내보내기", JOptionPane.INFORMATION_MESSAGE);
      return;
    }
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle("소리 파일(WAV) 내보내기");
    chooser.setSelectedFile(new java.io.File((current == null ? "MMM" : current.name()) + ".wav"));
    chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("소리 파일 (*.wav)", "wav"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path chosen = chooser.getSelectedFile().toPath();
    if (!chosen.toString().toLowerCase(Locale.ROOT).endsWith(".wav"))
      chosen = chosen.resolveSibling(chosen.getFileName() + ".wav");
    final Path path = chosen;
    if (Files.exists(path)
        && JOptionPane.showConfirmDialog(this, "같은 이름의 소리 파일을 덮어쓸까요?", "파일 확인", JOptionPane.OK_CANCEL_OPTION)
            != JOptionPane.OK_OPTION) return;
    work(
        () -> {
          WavExport.export(path, parts, length, bpm);
          return null;
        },
        v -> JOptionPane.showMessageDialog(this, "소리 파일을 저장했어요. 휴대폰이나 메신저에서도 바로 들을 수 있어요.\n" + path,
            "내보내기 완료", JOptionPane.INFORMATION_MESSAGE));
  }

  public void exportMidi(List<MidiEngine.Part> parts, int length, int bpm) {
    stopSound();
    JFileChooser chooser = new JFileChooser();
    chooser.setDialogTitle("MIDI 내보내기");
    chooser.setSelectedFile(new java.io.File("MMM.mid"));
    chooser.setFileFilter(
        new javax.swing.filechooser.FileNameExtensionFilter("MIDI 파일 (*.mid)", "mid"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path chosen = chooser.getSelectedFile().toPath();
    if (!chosen.toString().toLowerCase(Locale.ROOT).endsWith(".mid"))
      chosen = chosen.resolveSibling(chosen.getFileName() + ".mid");
    final Path path = chosen;
    if (Files.exists(path)
        && JOptionPane.showConfirmDialog(
                this, "같은 이름의 MIDI 파일을 덮어쓸까요?", "파일 확인", JOptionPane.OK_CANCEL_OPTION)
            != JOptionPane.OK_OPTION) return;
    work(
        () -> {
          MidiEngine.export(path, parts, length, bpm);
          return null;
        },
        v ->
            JOptionPane.showMessageDialog(
                this,
                "MIDI 파일을 저장했습니다.\n" + path,
                "내보내기 완료",
                JOptionPane.INFORMATION_MESSAGE));
  }

  private void createDialog() {
    JTextField name = new JTextField(24);
    JRadioButton personal = new JRadioButton("개인", true), shared = new JRadioButton("함께 곡");
    ButtonGroup group = new ButtonGroup();
    group.add(personal);
    group.add(shared);
    JSpinner bpm = new JSpinner(new SpinnerNumberModel(90, 40, 200, 1));
    JComboBox<String> inst = new JComboBox<>(INSTRUMENT_NAMES);
    selectInstrument(inst,settings.instrument());
    JPanel p = Theme.column();
    p.add(Theme.row(new JLabel("곡 이름"), name));
    p.add(Theme.row(personal, shared));
    p.add(Theme.row(new JLabel("BPM"), bpm, new JLabel("악기"), inst));
    JLabel validation = Theme.muted("곡 이름을 입력해 주세요.");
    JLabel illustration = new JLabel(ArtAssets.instrument(instrumentProgram(inst), 70));
    p.add(Theme.row(illustration, validation));
    Runnable validate =
        () ->
            validation.setText(
                name.getText().isBlank()
                    ? "곡 이름을 입력해 주세요."
                    : "한 마디 약 "
                        + String.format(java.util.Locale.ROOT, "%.1f", 240.0 / (int) bpm.getValue())
                        + "초 · "
                        + (shared.isSelected() ? "함께 곡" : "개인 곡"));
    name.getDocument()
        .addDocumentListener(
            new DocumentListener() {
              public void insertUpdate(DocumentEvent e) {
                validate.run();
              }

              public void removeUpdate(DocumentEvent e) {
                validate.run();
              }

              public void changedUpdate(DocumentEvent e) {
                validate.run();
              }
            });
    bpm.addChangeListener(e -> validate.run());
    shared.addItemListener(e -> validate.run());
    inst.addItemListener(
        e -> {
          if (e.getStateChange() == ItemEvent.SELECTED)
            illustration.setIcon(ArtAssets.instrument(instrumentProgram(inst), 70));
        });

    if (JOptionPane.showConfirmDialog(this, p, "새 곡 만들기", JOptionPane.OK_CANCEL_OPTION)
        == JOptionPane.OK_OPTION) {
      String title = name.getText();
      boolean joint = shared.isSelected();
      int tempo = (int) bpm.getValue(), program = instrumentProgram(inst);
      work(
          () -> service.create(title, joint, tempo, program),
          s -> {
            current = s;
            week = Model.monday(service.today());
            week();
          });
    }
  }

  private void inviteDialog(Song song) {
    if (song != null) {
      String id = song.id();
      work(
          () -> service.invite(id),
          value -> {
            JTextField code = new JTextField(value, 28);
            code.setEditable(false);
            JPanel p = Theme.column();
            p.add(new JLabel(("이 곡에 초대 · ") + "발급일부터 7일간 유효"));
            p.add(code);
            if (service.repository instanceof RemoteRepository remote) {
              JTextField serverAddress = new JTextField(remote.endpoint(),42);
              serverAddress.setName("invite-server-address");
              serverAddress.setEditable(false);
              p.add(Box.createVerticalStrut(10));
              p.add(Theme.muted("상대방도 이 서버 주소에 연결해야 초대 코드를 사용할 수 있어요."));
              p.add(serverAddress);
              p.add(Theme.button("서버 주소와 코드 함께 복사", () ->
                  Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                      new java.awt.datatransfer.StringSelection("MMM 공동 곡 초대\n서버 주소: " + remote.endpoint()
                          + "\n초대 코드: " + value + "\njoin-server.cmd를 실행해 위 주소에 연결한 뒤, 곡 보관함에서 초대 코드를 입력하세요."), null)));
            }
            p.add(
                Theme.button(
                    "코드 복사",
                    () -> {
                      Toolkit.getDefaultToolkit()
                          .getSystemClipboard()
                          .setContents(new java.awt.datatransfer.StringSelection(value), null);
                      code.selectAll();
                    }));
            JOptionPane.showMessageDialog(this, p, "초대 코드", JOptionPane.INFORMATION_MESSAGE);
          });
      return;
    }
    JTextField code = new JTextField(28);
    code.setName("invite-code-input");
    JPanel p = Theme.column();
    p.add(new JLabel("곡을 만든 사람에게 받은 초대 코드를 입력하세요."));
    p.add(code);
    JComboBox<String> myInst = new JComboBox<>(INSTRUMENT_NAMES);
    selectInstrument(myInst, settings.instrument());
    p.add(Theme.row(new JLabel("내 악기"), myInst));
    p.add(Theme.muted("들어온 뒤에도 곡 화면에서 언제든 바꿀 수 있어요."));
    if (JOptionPane.showConfirmDialog(this, p, "초대 참여", JOptionPane.OK_CANCEL_OPTION)
        == JOptionPane.OK_OPTION) {
      String value = code.getText().strip();
      joinSharedSong(value, instrumentProgram(myInst));
    }
  }

  private void settings() {
    if (service.user() == null) {
      login(service.demo ? "demo" : "");
      return;
    }
    JPanel p = Theme.page("S12", "나에게 맞는 소리", "설정은 계정별로 이 기기에 저장됩니다.");
    JSlider volume = new JSlider(0, 100, settings.volume());
    JComboBox<String> inst = new JComboBox<>(INSTRUMENT_NAMES);
    selectInstrument(inst,settings.instrument());
    JCheckBox count = new JCheckBox("실시간 녹음 전 카운트인", settings.countIn());
    JCheckBox metronome = new JCheckBox("카운트인·녹음 중 메트로놈 소리", settings.metronome());
    JSpinner countBeats = new JSpinner(new SpinnerNumberModel(settings.countInBeats(), 1, 8, 1));
    JTabbedPane tabs = new JTabbedPane();
    JPanel sound = Theme.column();
    JLabel level = Theme.muted(volume.getValue() + "%");
    volume.addChangeListener(e -> level.setText(volume.getValue() + "%"));
    sound.add(Theme.row(new JLabel("전체 음량"), volume, level));
    sound.add(Theme.row(new JLabel("기본 악기"), inst));
    sound.add(Theme.row(count, new JLabel("준비 박 수"), countBeats));
    sound.add(Theme.row(metronome));
    tabs.addTab("소리", sound);
    JTextArea account =
        new JTextArea(
            (service.remote() ? "서버 계정: " : "이 기기 계정: ")
                + service.user()
                + "\n\n저장 위치: "
                + (service.remote() ? service.storageDescription() : dataPath)
                + "\n\n"
                + (service.demo
                    ? "명시적 시연 기준일: " + service.today() + "\n실제 날짜와 분리된 데모 데이터입니다."
                    : service.remote() ? "날짜: 서버의 Asia/Seoul 오늘. 저장 시 서버가 다시 검사합니다." : "날짜: 기기의 Asia/Seoul 오늘.")
                + (service.remote() ? "\n\n서버 세션 인증 / HTTP API / PostgreSQL 저장" : "\n\n원격 모드는 --server=HTTPS주소로 실행합니다."));
    account.setEditable(false);
    account.setLineWrap(true);
    tabs.addTab("계정·데이터", account);
    p.add(tabs);
    p.add(
        Theme.row(
            Theme.primary(
                "설정 저장",
                () -> {
                  Settings next =
                      new Settings(
                          volume.getValue(),
                          instrumentProgram(inst),
                          count.isSelected(),
                          metronome.isSelected(),
                          (int) countBeats.getValue());
                  String u = service.user();
                  work(
                      () -> {
                        service.repository.settings(u, next);
                        return next;
                      },
                      s -> {
                        settings = s;
                        midi.volume(s.volume());
                        library();
                      });
                }),
            Theme.button("취소", this::library),
            Theme.button(
                "로그아웃",
                () -> {
                  if (JOptionPane.showConfirmDialog(
                          this, "계정에서 로그아웃할까요?", "로그아웃", JOptionPane.OK_CANCEL_OPTION)
                      == JOptionPane.OK_OPTION) {
                    work(()->{service.logout();return null;},ignored->start());
                  }
                })),
        BorderLayout.SOUTH);
    show("S12", p);
  }

  private void help() {
    show("S13", new HelpPanel(this, this::library));
  }

  public static void main(String[] args) throws Exception {
    try {
      if (ClientLauncher.relaunchIfNeeded(args)) return;
    } catch (Exception error) {
      ClientLauncher.report(error);
      return;
    }
    if (args.length == 1 && args[0].equals("--emotion-palette")) {
      EmotionPalette.main(new String[0]);
      return;
    }
    Path root = Path.of(System.getProperty("user.home"), ".mmm");
    LocalDate demoDate = null;
    boolean connect = false;
    String server=System.getenv("MMM_SERVER_URL");
    for (String a : args) {
      if (a.startsWith("--data=")) root = Path.of(a.substring(7));
      else if (a.equals("--connect")) connect = true;
      else if (a.startsWith("--demo-date=")) demoDate = LocalDate.parse(a.substring(12));
      else if (a.startsWith("--server=")) server=a.substring(9);
      else throw new IllegalArgumentException("알 수 없는 실행 옵션: " + a);
    }
    boolean demo = demoDate != null;
    boolean remote=connect || server!=null&&!server.isBlank();
    if(demo&&remote)throw new IllegalArgumentException("시연 모드와 원격 모드는 함께 사용할 수 없습니다.");
    Clock clock =
        demo
            ? Clock.fixed(
                demoDate.atTime(12, 0).atZone(ZoneId.of("Asia/Seoul")).toInstant(),
                ZoneId.of("Asia/Seoul"))
            : Clock.system(ZoneId.of("Asia/Seoul"));
    Path directory = root.resolve(remote ? "remote" : demo ? "demo-" + demoDate : "local");
    if (connect) {
      String initial = server;
      SwingUtilities.invokeLater(() -> {
        Theme.install();
        new ServerConnection(directory,initial,endpoint ->
            new MMM(new MusicService(new RemoteRepository(endpoint),clock,false),directory));
      });
      return;
    }
    Repository repository=remote?new RemoteRepository(java.net.URI.create(server)):new LocalRepository(directory);
    MusicService service = new MusicService(repository, clock, demo);
    SwingUtilities.invokeLater(
        () -> {
          Theme.install();
          new MMM(service, directory);
        });
  }
}
