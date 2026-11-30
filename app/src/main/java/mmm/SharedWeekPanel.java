package mmm;

import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.util.List;
import java.util.Objects;
import javax.swing.*;
import javax.swing.table.*;
import mmm.Model.*;

/** S08: participant × day scorecard, with an actual record inspector. */
public final class SharedWeekPanel extends JPanel {
  private final MMM app;
  private Song song;
  private List<Phrase> records;
  private List<EnsembleData.Member> members;
  private final LocalDate week;
  public final JTable table;
  public final RecordInspector inspector;
  private final JLabel status = Theme.muted("날짜 칸을 눌러 작성자의 소리와 메모를 확인하세요.");
  private JButton selectedPlay, selectedDetail;
  private LocalDate selectedDate;
  private EnsembleData.Member selectedMember;
  private Phrase selectedPhrase;
  private String playingAuthor;
  private LocalDate playingDate;
  private boolean playingWeek, playingAll;
  public final DayPlaybackBar dayBar;
  private javax.swing.Timer timer;
  static final int SYNC_INTERVAL_MS=2000;
  private final JLabel syncStatus=Theme.muted("자동 갱신");
  private final JLabel songTitle=Theme.label("",26),songSubtitle=Theme.muted("");
  private javax.swing.Timer syncTimer;
  private SwingWorker<MusicService.SharedWeekSnapshot,Void> syncWorker;
  private boolean syncActive,updating;
  private int syncFailures,syncGeneration;
  private LocalDate displayedToday;

  public SharedWeekPanel(
      MMM app, Song song, List<Phrase> records, List<EnsembleData.Member> members, LocalDate week) {
    super(new BorderLayout(12, 12));
    this.app = app;
    this.song = song;
    this.records = List.copyOf(records);
    this.members = List.copyOf(members);
    this.week = week;
    displayedToday=app.service.today();
    setBorder(BorderFactory.createEmptyBorder(24, 30, 20, 30));
    JPanel heading = new JPanel(new BorderLayout());
    JPanel title = Theme.column();
    title.add(songTitle);title.add(songSubtitle);updateHeading();
    heading.add(title);
    heading.add(
        Theme.row(
            Theme.button("악보·출력", app::showScore),
            Theme.button("초대", () -> app.showInvite(this.song)),
            Theme.button("곡 관리", app::showManagement)),
        BorderLayout.EAST);
    add(heading, BorderLayout.NORTH);
    JPanel body = new JPanel(new BorderLayout(8, 12));
    JPanel weekTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    JPanel recordActions = Theme.row(
        Theme.primary("내 오늘 기록", () -> {
          Phrase own = EnsembleData.find(this.records, app.service.user(), app.service.today());
          app.edit(own, app.service.today());
        }),
        Theme.button("소리 일기장", () -> app.showJournal(this.records)),
        small(Theme.button("지난 날 기록", () -> app.editPastDay(this.records))));
    recordActions.setName("shared-record-actions");
    JPanel weekNavigation = Theme.row(
            Theme.muted("주간"),
            Theme.button("← 지난주", () -> app.moveWeek(-1)),
            Theme.button("이번 주", () -> app.moveWeek(0)),
            Theme.button("다음주 →", () -> app.moveWeek(1)),
            Theme.button("새로고침", app::week),syncStatus);
    weekNavigation.setName("shared-week-navigation");
    syncStatus.setName("shared-sync-status");
    syncStatus.setVisible(app.service.remote());
    syncStatus.setToolTipText("약 2초마다 참여자와 현재 주간 기록을 자동으로 확인합니다.");
    weekTools.add(recordActions);
    weekTools.add(Box.createHorizontalStrut(24));
    weekTools.add(weekNavigation);
    weekTools.add(Box.createHorizontalStrut(24));
    JComboBox<String> myInstrument = new JComboBox<>(MMM.INSTRUMENT_NAMES);
    MMM.selectInstrument(myInstrument, app.myInstrument(song));
    myInstrument.setName("my-instrument");
    myInstrument.setToolTipText("이 곡에서 내가 연주할 악기예요. 새 기록부터 이 악기로 시작해요. 오늘 기록이 이미 있으면 편집 화면에서 바꿀 수 있어요.");
    myInstrument.addActionListener(
        e -> {
          int program = MMM.instrumentProgram(myInstrument);
          app.setMyInstrument(song, program);
          status.setText("내 악기 · " + ArtAssets.instrumentName(program) + " · 새 기록부터 이 악기로 시작해요");
        });
    weekTools.add(Theme.row(Theme.muted("내 악기"), myInstrument));
    body.add(weekTools, BorderLayout.NORTH);
    table = new JTable(new BoardModel());
    table.setName("participant-week-table");
    table.setRowHeight(104);
    table.setCellSelectionEnabled(true);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setShowGrid(false);
    table.setIntercellSpacing(new Dimension(6, 6));
    table.setDefaultRenderer(Phrase.class, new PhraseCell());
    table.getColumnModel().getColumn(0).setCellRenderer(new MemberCell());
    table.getColumnModel().getColumn(0).setCellEditor(new MemberEditor());
    table.getColumnModel().getColumn(0).setMinWidth(145);
    table.getColumnModel().getColumn(0).setPreferredWidth(170);
    for (int i = 1; i < 8; i++) {
      table.getColumnModel().getColumn(i).setMinWidth(62);
      table.getColumnModel().getColumn(i).setPreferredWidth(83);
    }
    table.getTableHeader().setReorderingAllowed(false);
    table.getTableHeader().setDefaultRenderer(new DayHeaderCell());
    table.getTableHeader().setToolTipText("요일을 누르면 그 날의 모든 참여자를 함께 재생합니다.");
    table
        .getTableHeader()
        .addMouseListener(
            new MouseAdapter() {
              public void mouseClicked(MouseEvent e) {
                int col = table.columnAtPoint(e.getPoint());
                if (SwingUtilities.isLeftMouseButton(e) && col > 0) playDay(week.plusDays(col - 1));
              }
            });
    table
        .getSelectionModel()
        .addListSelectionListener(
            e -> {
              if (!e.getValueIsAdjusting()) selection();
            });
    table
        .getColumnModel()
        .getSelectionModel()
        .addListSelectionListener(
            e -> {
              if (!e.getValueIsAdjusting()) selection();
            });
    table.addMouseListener(
        new MouseAdapter() {
          public void mouseClicked(MouseEvent e) {
            if (e.getClickCount() == 2 && table.columnAtPoint(e.getPoint()) > 0) openDetail();
          }
        });
    table.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "record-detail");
    table
        .getActionMap()
        .put(
            "record-detail",
            new AbstractAction() {
              public void actionPerformed(ActionEvent e) {
                openDetail();
              }
            });
    inspector = new RecordInspector(app, true);
    inspector.onAudition =
        () -> {
          playingAuthor = null;
          playingAll = false;
        };

    JPanel preview = new JPanel(new BorderLayout());
    JScrollPane inspectorScroll = new JScrollPane(inspector);
    inspectorScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    inspectorScroll.setBorder(null);
    inspectorScroll.getVerticalScrollBar().setUnitIncrement(18);
    preview.add(inspectorScroll);
    selectedDetail = Theme.button("기록 자세히", this::openDetail);
    selectedPlay = Theme.secondary("▶ 이 기록 듣기", this::playSelected);
    JPanel selectionActions = Theme.row(selectedPlay, selectedDetail);
    selectionActions.setName("shared-selection-actions");
    selectionActions.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
    preview.add(selectionActions, BorderLayout.SOUTH);
    JScrollPane weekScroll = new JScrollPane(table);
    weekScroll.setMinimumSize(new Dimension(600, 160));
    preview.setMinimumSize(new Dimension(280, 160));
    JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, weekScroll, preview);
    split.setResizeWeight(.63);
    split.setDividerLocation(740);
    split.addComponentListener(new ComponentAdapter() {
      private boolean positioned;
      public void componentResized(ComponentEvent e) {
        if (!positioned && split.getWidth() > 0) {
          split.setDividerLocation(Math.max(600, (int)(split.getWidth() * .63)));
          positioned = true;
        }
      }
    });
    split.setBorder(null);
    split.setContinuousLayout(true);
    JPanel board = new JPanel(new BorderLayout(0, 7));
    dayBar = new DayPlaybackBar(week, app.service.today(), this::playDay);
    // The table header is the only day row: each day is a ▶ button that plays that day together.
    // dayBar keeps the selected-day state (and stays reachable for tests) but is not shown.
    board.add(Theme.muted("요일 ▶ = 그날 함께 합주 · 이름 아래 ▶ = 한 주 듣기 · 칸을 누르면 오른쪽에서 확인"), BorderLayout.NORTH);
    board.add(split);
    body.add(board);
    add(body);
    JPanel footer = new JPanel(new BorderLayout(14, 4));
    footer.setName("shared-playback");
    footer.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
        BorderFactory.createEmptyBorder(9, 0, 0, 0)));
    footer.add(new Transport(app, "이번 주 전체 듣기", this::playWholeWeek));
    JButton mixer = Theme.button("파트별 음량", () -> app.showEnsemble(this.records, selectedDate));
    mixer.setToolTipText("참여자별 음량을 맞추고 소리를 끌 수 있는 합주 화면");
    JPanel mixerTools = Theme.row(mixer);
    footer.add(mixerTools, BorderLayout.EAST);
    status.setBorder(BorderFactory.createEmptyBorder(2, 8, 0, 8));
    footer.add(status, BorderLayout.SOUTH);
    add(footer, BorderLayout.SOUTH);
    int own = 0;
    for (int i = 0; i < members.size(); i++)
      if (members.get(i).id().equals(app.selectedAuthor())) own = i;
    int day = app.selectedDate(week).getDayOfWeek().getValue();
    table.changeSelection(own, day, false, false);
    selection();
    timer =
        new javax.swing.Timer(
            40,
            e -> {
              long pos = app.midi.position();
              LocalDate active =
                  playingWeek && pos >= 0 ? week.plusDays(pos / Model.BAR) : playingDate;
              if (playingWeek && pos >= 0) markDay(active);
              inspector.updatePlayback(
                  pos >= 0
                          && selectedMember != null
                          && (playingAll || selectedMember.id().equals(playingAuthor))
                          && selectedDate.equals(active)
                      ? pos % Model.BAR
                      : -1);
            });
    if(app.service.remote()) {
      syncTimer=new javax.swing.Timer(SYNC_INTERVAL_MS,e->syncNow());
    }
  }

  /** A quieter, smaller button for occasional actions. */
  static JButton small(JButton b) {
    b.setFont(b.getFont().deriveFont(12f));
    b.setForeground(Theme.MUTED);
    b.setToolTipText("오늘이 아닌 최근 2주 안의 날짜에 내 기록을 남기거나 고쳐요");
    return b;
  }

  private void markDay(LocalDate day) {
    dayBar.select(day);
    table.getTableHeader().repaint();
  }

  /** Day headers read as play buttons: ▶ on playable days, the playing day tinted. */
  private final class DayHeaderCell extends javax.swing.table.DefaultTableCellRenderer {
    @Override
    public Component getTableCellRendererComponent(
        JTable t, Object value, boolean selected, boolean focus, int row, int col) {
      super.getTableCellRendererComponent(t, value, false, false, row, col);
      setHorizontalAlignment(SwingConstants.CENTER);
      setFont(Theme.font(13, col > 0));
      setOpaque(true);
      setBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, Theme.LINE));
      boolean day = col > 0;
      boolean future = day && week.plusDays(col - 1).isAfter(app.service.today());
      boolean active = day && col - 1 < dayBar.buttons.size() && dayBar.buttons.get(col - 1).isSelected();
      setBackground(active ? Theme.ACCENT_LIGHT : Theme.WASH);
      setForeground(future ? Theme.MUTED : active ? Theme.ACCENT_INK : Theme.INK);
      if (day && !future) setText(value + " ▶");
      return this;
    }
  }

  private void selection() {
    selection(false);
  }

  private void selection(boolean preserveSound) {
    if(updating)return;
    int row = table.getSelectedRow(), col = table.getSelectedColumn();
    if (row < 0 || row >= members.size() || inspector == null) return;
    selectedMember = members.get(row);
    selectedDate = week.plusDays(Math.max(0, col - 1));
    app.rememberSelection(selectedDate, selectedMember.id(), this);
    selectedPhrase = EnsembleData.find(records, selectedMember.id(), selectedDate);
    boolean future = selectedDate.isAfter(app.service.today());
    if (selectedDetail != null) selectedDetail.setEnabled(!future);
    if (selectedPlay != null) selectedPlay.setEnabled(!future && selectedPhrase != null);
    status.setText(
        future
            ? "미래 기록은 열 수 없습니다."
            : selectedMember.nickname()
                + " · "
                + selectedDate
                + (selectedPhrase == null
                    ? " · 쉼"
                    : " · " + ArtAssets.instrumentName(selectedPhrase.instrument())));
    if(preserveSound)inspector.refreshRecord(future?null:selectedPhrase,selectedDate,selectedMember,song.bpm(),song.instrument());
    else inspector.setRecord(future?null:selectedPhrase,selectedDate,selectedMember,song.bpm(),song.instrument());
  }

  private void updateHeading() {
    songTitle.setText(song.name());
    songSubtitle.setText("함께 곡 · "+week+" — "+week.plusDays(6)+" · 공통 "+song.bpm()+" BPM");
  }

  /** One nonblocking request at a time; no glass pane, navigation, focus change or playback reset. */
  void syncNow() {
    if(!syncActive||!app.canSyncSharedWeek(this)||syncWorker!=null)return;
    final int generation=syncGeneration;
    final String user=app.service.user(),songId=song.id();
    syncWorker=new SwingWorker<>() {
      protected MusicService.SharedWeekSnapshot doInBackground() throws Exception {
        return app.service.sharedWeek(songId,week);
      }
      protected void done() {
        if(syncWorker!=this)return;
        syncWorker=null;
        if(isCancelled()||!syncActive||generation!=syncGeneration||!Objects.equals(user,app.service.user())
            ||!app.canSyncSharedWeek(SharedWeekPanel.this))return;
        try {
          applySnapshot(get());syncFailures=0;syncTimer.setDelay(SYNC_INTERVAL_MS);
          syncStatus.setText("자동 갱신");syncStatus.setToolTipText("연결됨 · 참여자 "+members.size()+"명 · 약 2초마다 자동 확인");
        } catch(Exception error) {
          Throwable cause=error.getCause()==null?error:error.getCause();
          boolean expired=cause instanceof RemoteRepository.RemoteException remote&&(remote.status==401||remote.status==403);
          syncStatus.setText(expired?"연결 확인 필요":"재연결 중");
          syncStatus.setToolTipText(expired?"로그인 또는 참여 권한을 확인해 주세요. 새로고침으로 다시 연결할 수 있어요."
              :"저장된 화면은 유지됩니다. 서버 연결을 자동으로 다시 확인하고 있어요.");
          if(expired)syncTimer.stop();
          else syncTimer.setDelay(Math.min(30000,SYNC_INTERVAL_MS*(1<<Math.min(++syncFailures,4))));
        }
      }
    };
    syncWorker.execute();
  }

  private void applySnapshot(MusicService.SharedWeekSnapshot snapshot) {
    if(!song.id().equals(snapshot.song().id()))return;
    List<Phrase> nextRecords=java.util.stream.Stream.concat(
        records.stream().filter(p->p.date().isBefore(week)||p.date().isAfter(week.plusDays(6))),
        snapshot.records().stream()).sorted(java.util.Comparator.comparing(Phrase::date).thenComparing(Phrase::author)).toList();
    LocalDate today=app.service.today();
    boolean dayChanged=!today.equals(displayedToday);
    if(!song.equals(snapshot.song())||!members.equals(snapshot.members())||!records.equals(nextRecords)||dayChanged) {
      String selectedUser=selectedMember==null?app.service.user():selectedMember.id();
      int column=Math.max(0,table.getSelectedColumn());
      EnsembleData.Member previousMember=selectedMember;
      Phrase previousPhrase=selectedPhrase;
      Song previousSong=song;
      song=snapshot.song();members=snapshot.members();records=nextRecords;displayedToday=today;
      int selectedRow=0;
      for(int i=0;i<members.size();i++)if(members.get(i).id().equals(app.service.user()))selectedRow=i;
      for(int i=0;i<members.size();i++)if(members.get(i).id().equals(selectedUser))selectedRow=i;
      updating=true;
      try {
        if(table.isEditing())table.getCellEditor().cancelCellEditing();
        ((AbstractTableModel)table.getModel()).fireTableDataChanged();
        if(!members.isEmpty()) {
          // Selection intervals preserve the viewport instead of scrolling to a reordered row.
          table.setRowSelectionInterval(selectedRow,selectedRow);
          table.setColumnSelectionInterval(column,column);
        }
      } finally {updating=false;}
      boolean selectionChanged=!members.isEmpty()&&(!Objects.equals(previousMember,members.get(selectedRow))
          ||!Objects.equals(previousPhrase,EnsembleData.find(records,members.get(selectedRow).id(),selectedDate))
          ||previousSong.bpm()!=song.bpm()||previousSong.instrument()!=song.instrument()||dayChanged);
      if(selectionChanged)selection(true);
      updateHeading();
      for(int i=0;i<7;i++)dayBar.buttons.get(i).setEnabled(!week.plusDays(i).isAfter(today));
      table.repaint();
    }
    app.sharedWeekUpdated(this,song,members);
  }

  public void selectRecord(String user, LocalDate date) {
    for (int row = 0; row < members.size(); row++)
      if (members.get(row).id().equals(user)) {
        int col = (int) java.time.temporal.ChronoUnit.DAYS.between(week, date) + 1;
        if (col >= 1 && col <= 7) table.changeSelection(row, col, false, false);
      }
  }

  public void openDetail() {
    if (selectedMember == null || selectedDate.isAfter(app.service.today())) return;
    app.inspectRecord(
        selectedPhrase, selectedDate, selectedMember.id(), () -> app.show("S08", this));
  }

  private void playSelected() {
    playingAuthor = selectedMember == null ? null : selectedMember.id();
    playingDate = selectedDate;
    playingWeek = false;
    playingAll = false;
    if (selectedPhrase != null && !selectedDate.isAfter(app.service.today()))
      app.play(
          List.of(new MidiEngine.Part(selectedPhrase, 0, 0, 100)), Model.BAR, selectedPhrase.bpm());
  }

  public void playDay(LocalDate date) {
    if (date.isBefore(week) || date.isAfter(week.plusDays(6)) || date.isAfter(app.service.today()))
      return;
    if (members.size() > 15) {
      app.error(new IllegalStateException("전체 합주는 최대 15파트까지 들을 수 있어요. 참여자별 듣기를 사용해 주세요."));
      return;
    }
    int row = Math.max(0, table.getSelectedRow());
    table.changeSelection(row, date.getDayOfWeek().getValue(), false, false);
    markDay(date);
    playingDate = date;
    playingWeek = false;
    playingAll = true;
    java.util.Map<String, Integer> levels = new java.util.LinkedHashMap<>();
    members.forEach(m -> levels.put(m.id(), 100));
    app.play(EnsembleData.parts(records, members, levels, date, false), Model.BAR, song.bpm());
    status.setText(date + " · 전체 " + members.size() + "파트 합주 · 반복은 이 날만");
  }

  public void playMemberWeek() {
    if (selectedMember == null) return;
    playingAuthor = selectedMember.id();
    playingWeek = true;
    playingAll = false;
    List<MidiEngine.Part> parts =
        EnsembleData.parts(
            records,
            List.of(selectedMember),
            java.util.Map.of(selectedMember.id(), 100),
            week,
            true);
    app.play(parts, 7 * Model.BAR, song.bpm());
  }

  public void playWholeWeek() {
    app.stopSound();
    int days = (int) Math.min(7, java.time.temporal.ChronoUnit.DAYS.between(week, app.service.today()) + 1);
    if (days <= 0) {
      status.setText("미래 주간의 기록은 재생할 수 없습니다.");
      return;
    }
    if (members.size() > 15) {
      app.error(new IllegalStateException("전체 합주는 최대 15파트까지 들을 수 있어요. 참여자별 듣기를 사용해 주세요."));
      return;
    }
    java.util.Map<String, Integer> levels = new java.util.LinkedHashMap<>();
    members.forEach(m -> levels.put(m.id(), 100));
    List<MidiEngine.Part> parts = EnsembleData.parts(
        records.stream().filter(p -> !p.date().isAfter(app.service.today())).toList(),
        members, levels, week, true);
    if (parts.isEmpty()) {
      status.setText("이 주에는 아직 공동 기록이 없습니다.");
      return;
    }
    playingAuthor = null;
    playingDate = week;
    playingWeek = true;
    playingAll = true;
    markDay(week);
    app.play(parts, days * Model.BAR, song.bpm());
    status.setText(week + "부터 " + week.plusDays(days - 1) + "까지 · 전체 " + members.size() + "파트 이어 듣기 · 빈 날짜는 쉼");
  }

  @Override
  public void addNotify() {
    super.addNotify();
    if (timer != null) timer.start();
    syncActive=true;
    if(syncTimer!=null){syncTimer.setInitialDelay(SYNC_INTERVAL_MS);syncTimer.start();}
  }

  @Override
  public void removeNotify() {
    syncActive=false;syncGeneration++;
    if(syncTimer!=null)syncTimer.stop();
    if(syncWorker!=null){syncWorker.cancel(true);syncWorker=null;}
    if (timer != null) timer.stop();
    super.removeNotify();
  }

  private final class BoardModel extends AbstractTableModel {
    public int getRowCount() {
      return members.size();
    }

    public int getColumnCount() {
      return 8;
    }

    public String getColumnName(int c) {
      return c == 0
          ? "참여자 · 파트 듣기"
          : new String[] {"월", "화", "수", "목", "금", "토", "일"}[c - 1]
              + " "
              + week.plusDays(c - 1).getDayOfMonth();
    }

    public Class<?> getColumnClass(int c) {
      return c == 0 ? EnsembleData.Member.class : Phrase.class;
    }

    public boolean isCellEditable(int r, int c) {
      return c == 0;
    }

    public Object getValueAt(int r, int c) {
      return c == 0
          ? members.get(r)
          : EnsembleData.find(records, members.get(r).id(), week.plusDays(c - 1));
    }
  }

  private final class PhraseCell extends JPanel implements TableCellRenderer {
    private Phrase value;
    private boolean selected, future, today;

    public Component getTableCellRendererComponent(
        JTable t, Object value, boolean selected, boolean focus, int r, int c) {
      this.value = (Phrase) value;
      this.selected = selected;
      LocalDate day = week.plusDays(c - 1);
      future = day.isAfter(app.service.today());
      today = day.equals(app.service.today());
      setToolTipText(
          this.value == null
              ? day + " · 쉼"
              : members.get(r).nickname()
                  + " · "
                  + ArtAssets.instrumentName(this.value.instrument())
                  + " · "
                  + this.value.memo());
      return this;
    }

    protected void paintComponent(Graphics raw) {
      Graphics2D g = (Graphics2D) raw.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setColor(selected ? Theme.WASH : Theme.SURFACE);
      g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
      g.setColor(selected || today ? Theme.ORANGE : Theme.LINE);
      g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
      if (future) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, .35f));
      if (value != null) {
        SoundShape.miniature(g, value.visualNotes(), 7, 18, getWidth() - 14, 40, value.instrument());
        g.setColor(Theme.MUTED);
        g.setFont(Theme.font(11, false));
        g.drawString(ArtAssets.instrumentName(value.instrument()), 7, getHeight() - 20);
        g.drawString(value.notes().size() + "개 음", 7, getHeight() - 5);
      } else {
        g.setColor(Theme.MUTED);
        g.setFont(Theme.font(12, false));
        g.drawString(future ? "미래" : "쉼", Math.max(5, getWidth() / 2 - 10), getHeight() / 2);
      }
      g.dispose();
    }
  }

  private final class MemberCell extends JPanel implements TableCellRenderer {
    private EnsembleData.Member member;

    public Component getTableCellRendererComponent(
        JTable t, Object value, boolean selected, boolean focus, int r, int c) {
      member = (EnsembleData.Member) value;
      return this;
    }

    protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = (Graphics2D) raw.create();
      ArtAssets.avatar(member.id(), 32).paintIcon(this, g, 8, 12);
      g.setFont(Theme.font(13, true));
      g.setColor(Theme.INK);
      g.drawString(member.nickname(), 47, 29);
      Phrase latest =
          records.stream()
              .filter(f -> f.author().equals(member.id()))
              .max(java.util.Comparator.comparing(Phrase::date))
              .orElse(null);
      g.setFont(Theme.font(11, false));
      g.setColor(Theme.MUTED);
      g.drawString(
          latest == null ? "아직 기록 없음" : ArtAssets.instrumentName(latest.instrument()), 47, 47);
      g.setColor(Theme.ORANGE);
      g.drawString("▶ 한 주 듣기", 12, 80);
      g.dispose();
    }
  }

  private final class MemberEditor extends AbstractCellEditor implements TableCellEditor {
    private final JButton button = new JButton();
    private EnsembleData.Member member;

    MemberEditor() {
      button.addActionListener(
          e -> {
            selectedMember = member;
            fireEditingStopped();
            playMemberWeek();
          });
    }

    public Object getCellEditorValue() {
      return member;
    }

    public Component getTableCellEditorComponent(
        JTable t, Object value, boolean selected, int row, int col) {
      member = (EnsembleData.Member) value;
      button.setText(member.nickname() + " · 주간 듣기");
      button.setIcon(ArtAssets.avatar(member.id(), 30));
      return button;
    }
  }
}
