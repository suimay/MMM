package mmm;

import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import mmm.Model.*;

/** Literature-backed candidates: choosing and auditioning never mutate the editor. */
public final class EmotionPalette extends JPanel {
  public record Placement(int start, int duration) {
    public Placement { new NoteEvent(start, duration, 60, 72); }
  }

  private final EmotionCatalog catalog;
  private final MidiEngine midi;
  private final boolean previousLoop;
  private final BiConsumer<EmotionCatalog.Chord, Placement> insert;
  private final Map<String, JToggleButton> tagButtons = new LinkedHashMap<>();
  private final List<ChordCard> cards = new ArrayList<>();
  private final CandidateGrid grid = new CandidateGrid();
  private final JScrollPane candidatesScroll = new JScrollPane(grid);
  private final JTabbedPane tabs = new JTabbedPane();
  private List<EmotionCatalog.Chord> candidates = List.of();
  private EmotionCatalog.Chord selectedChord;
  private String playingId = "";
  final JSpinner startBeat = new JSpinner(new SpinnerNumberModel(1.0, 1.0, 4.75, 0.25));
  final JSpinner durationBeats = new JSpinner(new SpinnerNumberModel(1.0, 0.25, 4.0, 0.25));
  private final JLabel selection = Theme.label("선택한 코드", 17);
  private final JLabel candidateHeading = Theme.label("모든 코드", 18);
  private final JEditorPane evidence = new JEditorPane("text/html", "");
  private final JLabel status = Theme.muted("느낌을 고르고 코드를 들어보세요.");
  private final JButton add = Theme.primary("이 코드 넣기", this::insertSelected);
  private final javax.swing.Timer playbackTimer;

  public EmotionPalette(EmotionCatalog catalog, MidiEngine midi,
      BiConsumer<EmotionCatalog.Chord, Placement> insert) {
    super(new BorderLayout(12, 16));
    this.catalog = catalog;
    this.midi = midi;
    this.insert = insert;
    previousLoop = midi.looping();
    playbackTimer = new javax.swing.Timer(100, event -> {
      if (!midi.playing()) {
        playingId = "";
        refreshCards();
        ((javax.swing.Timer) event.getSource()).stop();
        status.setText("다 들었어요. 다른 코드와 비교하거나 선택한 코드를 넣어 보세요.");
      }
    });
    setBorder(BorderFactory.createEmptyBorder(22, 26, 18, 26));
    setPreferredSize(new Dimension(1040, 720));
    JPanel heading = new JPanel(new BorderLayout(0, 12));
    JPanel introduction = Theme.column();
    introduction.add(Theme.label("어떤 느낌을 담을까요?", 27));
    introduction.add(Box.createVerticalStrut(7));
    introduction.add(Theme.muted("느낌을 고르고, 직접 들어본 뒤 소리로 더해 보세요."));
    heading.add(introduction, BorderLayout.NORTH);
    JPanel feelings = new JPanel(new WrapLayout(6, 2));
    ButtonGroup group = new ButtonGroup();
    addTag(feelings, group, "", "전체");
    for (EmotionCatalog.Tag tag : catalog.tags())
      if (tag.availability().equals("candidate")) addTag(feelings, group, tag.id(), tag.labelKo());
    heading.add(feelings);
    add(heading, BorderLayout.NORTH);

    JPanel browse = new JPanel(new BorderLayout(0, 10));
    JPanel section = new JPanel(new BorderLayout(8, 0));
    section.add(candidateHeading);
    section.add(Theme.muted("피아노 · 4초 비교 듣기"), BorderLayout.EAST);
    browse.add(section, BorderLayout.NORTH);
    candidatesScroll.setBorder(null);
    candidatesScroll.getVerticalScrollBar().setUnitIncrement(24);
    browse.add(candidatesScroll);
    JPanel explanation = Theme.column();
    explanation.add(Theme.muted("문헌에서 연결한 후보예요. 나열 순서는 추천 순위가 아니에요."));
    explanation.add(Theme.muted("느낌은 사람마다 달라요. 앱 소리의 청취 검증은 아직 진행 전이에요."));
    browse.add(explanation, BorderLayout.SOUTH);
    tabs.addTab("코드 고르기", browse);
    evidence.setEditable(false);
    evidence.setBackground(Theme.SURFACE);
    evidence.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
    evidence.setFont(Theme.font(13, false));
    evidence.addHyperlinkListener(event -> {
      if (event.getEventType() != HyperlinkEvent.EventType.ACTIVATED) return;
      stopPreview();
      try {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))
          throw new IllegalStateException("이 환경에서는 링크를 직접 열 수 없습니다.");
        Desktop.getDesktop().browse(URI.create(event.getURL().toString()));
      } catch (Exception ex) { status.setText("논문 주소: " + event.getURL()); }
    });
    tabs.addTab("추천 근거", new JScrollPane(evidence));
    tabs.addChangeListener(event -> stopPreview());
    add(tabs);

    JPanel footer = new JPanel(new BorderLayout(0, 7));
    status.setName("emotion-status");
    footer.add(status, BorderLayout.NORTH);
    JPanel placement = Theme.card(new WrapLayout(8, 2));
    placement.setBorder(BorderFactory.createEmptyBorder(9, 10, 10, 10));
    placement.add(selection);
    startBeat.setName("chord-start-beat");
    durationBeats.setName("chord-duration-beats");
    startBeat.addChangeListener(event -> constrainDuration());
    if (insert != null) {
      placement.add(new JLabel("시작 박")); placement.add(startBeat);
      placement.add(new JLabel("길이(박)")); placement.add(durationBeats);
    }
    placement.add(Theme.button("정지", this::stopPreview));
    if (insert != null) placement.add(add);
    footer.add(placement);
    footer.add(Theme.muted(insert != null
        ? "기존 소리에 더해져요. 편집기의 악기·BPM이 적용되며 실행 취소할 수 있어요."
        : "오늘 편집 → 어떤 느낌을 담을까요?에서 선택한 코드를 기록에 넣을 수 있어요."), BorderLayout.SOUTH);
    add(footer, BorderLayout.SOUTH);
    getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "stop-preview");
    getActionMap().put("stop-preview", new AbstractAction() {
      public void actionPerformed(ActionEvent event) { stopPreview(); }
    });
    selectTag("");
    Theme.prepare(this);
    setOpaque(true);
  }

  private void addTag(JPanel row, ButtonGroup group, String id, String label) {
    JToggleButton button = new JToggleButton(label);
    button.setName("emotion-tag-" + (id.isEmpty() ? "all" : id));
    button.getAccessibleContext().setAccessibleName(label + " 코드 후보");
    button.addActionListener(event -> selectTag(id));
    group.add(button); row.add(button); tagButtons.put(id, button);
  }

  public List<EmotionCatalog.Chord> candidates() { return candidates; }
  public EmotionCatalog.Chord selectedChord() { return selectedChord; }

  public void selectTag(String id) {
    String next = id == null ? "" : id;
    if (!tagButtons.containsKey(next))
      throw new IllegalArgumentException("선택할 수 없는 태그입니다: " + id);
    stopPreview();
    tagButtons.forEach((tag, button) -> {
      boolean selected = tag.equals(next);
      button.setSelected(selected);
      button.putClientProperty("mmm.primary", selected);
      button.setForeground(selected ? Theme.ACCENT_INK : Theme.INK);
    });
    candidateHeading.setText(next.isEmpty() ? "모든 코드 · 먼저 느낌을 골라도 좋아요"
        : catalog.tag(next).labelKo() + "에 연결된 코드");
    String previous = selectedChord == null ? "" : selectedChord.id();
    candidates = catalog.candidates(next);
    cards.clear(); grid.removeAll();
    for (EmotionCatalog.Chord chord : candidates) {
      ChordCard card = new ChordCard(chord);
      cards.add(card); grid.add(card);
    }
    selectedChord = candidates.stream().filter(chord -> chord.id().equals(previous))
        .findFirst().orElse(candidates.isEmpty() ? null : candidates.getFirst());
    tabs.setSelectedIndex(0);
    showSelected();
    Theme.prepare(grid);
    grid.revalidate(); grid.repaint();
    candidatesScroll.getViewport().setViewPosition(new Point(0, 0));
  }

  public void selectChord(String id) {
    EmotionCatalog.Chord chord = candidates.stream().filter(c -> c.id().equals(id))
        .findFirst().orElseThrow(() -> new IllegalArgumentException("현재 후보에 없는 코드입니다: " + id));
    stopPreview();
    selectedChord = chord;
    showSelected();
  }

  private void showSelected() {
    add.setEnabled(selectedChord != null);
    selection.setText(selectedChord == null ? "코드를 골라 주세요" : "선택한 코드  " + selectedChord.symbol());
    evidence.setText(selectedChord == null ? "" : evidenceHtml(selectedChord));
    evidence.setCaretPosition(0);
    status.setText(selectedChord == null ? "이 느낌에 연결된 후보가 없어요."
        : "선택: " + selectedChord.symbol() + " · 카드의 듣기 버튼으로 비교해 보세요.");
    refreshCards();
  }

  private void refreshCards() {
    for (ChordCard card : cards) card.refresh();
  }

  private final class ChordCard extends JPanel {
    private final EmotionCatalog.Chord chord;
    private final JToggleButton choose = new JToggleButton("선택");
    private final JButton listen;

    ChordCard(EmotionCatalog.Chord chord) {
      super(new BorderLayout(0, 8));
      this.chord = chord;
      setName("chord-card-" + chord.id());
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder(16, 16, 13, 16));
      setPreferredSize(new Dimension(280, 270));
      JPanel heading = new JPanel(new BorderLayout(4, 0));
      heading.add(Theme.label(chord.symbol(), 27));
      choose.setName("chord-select-" + chord.id());
      choose.setFont(Theme.font(12, false));
      choose.getAccessibleContext().setAccessibleName(chord.symbol() + " 선택");
      choose.addActionListener(event -> selectChord(chord.id()));
      heading.add(choose, BorderLayout.EAST);
      JPanel title = new JPanel(new BorderLayout(0, 3));
      title.add(heading, BorderLayout.NORTH);
      title.add(Theme.muted(chord.displayName()));
      add(title, BorderLayout.NORTH);
      ChordSketch sketch = new ChordSketch(chord);
      sketch.addMouseListener(new MouseAdapter() {
        @Override public void mousePressed(MouseEvent event) {
          if (SwingUtilities.isLeftMouseButton(event)) { selectChord(chord.id()); choose.requestFocusInWindow(); }
        }
      });
      add(sketch);
      JPanel bottom = new JPanel(new BorderLayout(0, 4));
      JLabel notes = new JLabel(chord.notes().stream().map(NoteCanvas::noteName).collect(Collectors.joining(" · ")), JLabel.CENTER);
      notes.setFont(Theme.font(13, false));
      bottom.add(notes, BorderLayout.NORTH);
      listen = Theme.secondary("▶ 들어보기", () -> {
        if (playingId.equals(chord.id()) && midi.playing()) stopPreview();
        else { selectChord(chord.id()); preview(); }
      });
      listen.setName("chord-listen-" + chord.id());
      listen.getAccessibleContext().setAccessibleName(chord.symbol() + " 비교 듣기");
      bottom.add(listen);
      add(bottom, BorderLayout.SOUTH);
    }

    void refresh() {
      boolean selected = selectedChord != null && chord.id().equals(selectedChord.id());
      choose.setSelected(selected); choose.setText(selected ? "선택됨" : "선택");
      listen.setText(playingId.equals(chord.id()) ? "■ 듣기 정지" : "▶ 들어보기");
      repaint();
    }

    @Override protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = Theme.graphics(raw);
      Theme.surface(g, 3, 2, getWidth()-8, getHeight()-9, 20, false, false);
      if (selectedChord != null && chord.id().equals(selectedChord.id())) {
        g.setColor(Theme.INK); g.setStroke(new BasicStroke(1.3f));
        g.drawRoundRect(3, 2, getWidth()-8, getHeight()-9, 20, 20);
      }
      g.dispose();
    }
  }

  /** All cards share one pitch scale computed from this catalog, never octave-spaced decoration. */
  private final class ChordSketch extends JPanel {
    private final EmotionCatalog.Chord chord;
    ChordSketch(EmotionCatalog.Chord chord) {
      this.chord = chord; setOpaque(false);
      getAccessibleContext().setAccessibleName(chord.symbol() + " 구성음 그림");
      getAccessibleContext().setAccessibleDescription(chord.notes().stream().map(NoteCanvas::noteName).collect(Collectors.joining(", ")));
      setToolTipText("위로 갈수록 높은 음 · 모든 음을 동시에 " + seconds(chord) + "초 재생");
    }
    @Override protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = Theme.graphics(raw);
      int low = catalog.chords().stream().flatMap(c -> c.notes().stream()).mapToInt(Integer::intValue).min().orElse(60);
      int high = catalog.chords().stream().flatMap(c -> c.notes().stream()).mapToInt(Integer::intValue).max().orElse(71);
      int top = 12, bottom = Math.max(top+1, getHeight()-15), left = 29, right = Math.max(left+1, getWidth()-7);
      g.setFont(Theme.font(10, false));
      for (int pitch = low; pitch <= high; pitch++) {
        int y = top + (high-pitch)*(bottom-top)/Math.max(1, high-low);
        g.setColor(pitch%12==0 ? Theme.LINE : Theme.GRID); g.drawLine(left,y,right,y);
        if (pitch == low || pitch == high) { g.setColor(Theme.MUTED); g.drawString(NoteCanvas.noteName(pitch),0,y+3); }
      }
      double halfHeight = Math.min(8.5, (bottom-top)*1.1/Math.max(1,high-low));
      for (int pitch : chord.notes()) {
        double y = top + (high-pitch)*(bottom-top)/(double)Math.max(1,high-low);
        Shape shape = SoundShape.contour(left,y,right-left,halfHeight);
        SoundShape.paint(g,shape,false,playingId.equals(chord.id()),true,chord.program());
      }
      g.dispose();
    }
  }

  private static final class CandidateGrid extends JPanel implements Scrollable {
    CandidateGrid() { super(new GridLayout(0,3,12,12)); setOpaque(false); }
    private int width() {
      return getParent() instanceof JViewport viewport ? viewport.getExtentSize().width : 980;
    }
    private int columns() { return width() >= 840 ? 3 : 2; }
    @Override public Dimension getPreferredSize() {
      int rows = Math.max(1,(getComponentCount()+columns()-1)/columns());
      return new Dimension(width(),rows*270+(rows-1)*12+4);
    }
    @Override public void doLayout() { ((GridLayout)getLayout()).setColumns(columns()); super.doLayout(); }
    public Dimension getPreferredScrollableViewportSize() { return new Dimension(980,290); }
    public boolean getScrollableTracksViewportWidth() { return true; }
    public boolean getScrollableTracksViewportHeight() { return false; }
    public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction) { return 24; }
    public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction) { return Math.max(24,r.height-24); }
  }

  private String evidenceHtml(EmotionCatalog.Chord chord) {
    StringBuilder out = new StringBuilder(
        "<html><body style='margin:14px;color:#2f3032'>"
            + "<h2>" + html(chord.symbol()) + " · 연구 근거</h2>"
            + "<p><b>문헌에 근거한 후보 · 앱 청취 검증 전</b></p>"
            + "<p>아래 수치는 원문의 화음별 연구 조건에 걸쳐 집계한 평균입니다. "
            + "현재 피아노 샘플의 점수·확률·추천 순위가 아닙니다.</p>");
    for (EmotionCatalog.Link link : catalog.linksFor(chord.id())) {
      EmotionCatalog.Tag tag = catalog.tag(link.tagId());
      EmotionCatalog.Evidence finding = catalog.evidence(link.evidenceId());
      EmotionCatalog.Source source = catalog.source(finding.sourceId());
      String doi = source.doi().startsWith("https://") ? source.doi() : "https://doi.org/" + source.doi();
      out.append("<h3>").append(html(tag.labelKo())).append("</h3><p>")
          .append(html(tag.definitionKo())).append("</p><p>원문 평균 ")
          .append(number(finding.mean())).append(" · 표준편차 ")
          .append(number(finding.sd())).append(" · ")
          .append(number(finding.scaleMin())).append("–")
          .append(number(finding.scaleMax())).append("점 척도<br>")
          .append(finding.measure().equals("valence") ? "부정적인 → 긍정적인"
              : finding.measure().equals("tension") ? "이완된 → 긴장된" : "거의 없거나 전혀 없음 → 매우 강함")
          .append("</p><p>").append(html(aggregationLabel(finding.aggregation()))).append("</p><p>")
          .append(html(source.authors())).append(" (").append(source.year()).append(") · N=")
          .append(source.participantsN()).append("<br>")
          .append(html(source.title())).append("<br><a href='").append(html(doi))
          .append("'>논문 DOI 열기</a> · ").append(html(finding.locator())).append("</p>");
    }
    out.append("<hr><p>그리움 후보 Cm·Cmaj7·Cm7의 작은 평균 차이로 순위를 매기지 않습니다.</p>")
        .append("<p>음색·음역·전위·앞뒤 화음과 듣는 사람의 경험에 따라 인상이 달라질 수 있습니다. ")
        .append("이 태그는 사용자의 현재 감정을 추정하지 않습니다.</p>")
        .append("<p>앱 샘플: GM ").append(chord.program()).append(" ")
        .append(html(instrumentName(chord.program()))).append(", ")
        .append(html(NoteCanvas.noteName(chord.notes().getFirst()))).append(" 기본위치 밀집배치, BPM ")
        .append(chord.bpm()).append(", ").append(chord.durationTicks()).append(" tick, 입력 velocity ")
        .append(chord.velocity()).append("(전체 음량 설정 적용). 기기별 MIDI 음색은 다를 수 있으며 ")
        .append("연구 원본 음원과 동일하지 않습니다.</p></body></html>");
    return out.toString();
  }

  private static String number(Double value) {
    return value == null ? "미보고" : String.format(Locale.ROOT, "%.2f", value);
  }

  private static String seconds(EmotionCatalog.Chord chord) {
    double value = chord.durationTicks() * 60.0 / (Model.PPQ * chord.bpm());
    return value == (int) value ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.2f", value);
  }

  private static String instrumentName(int program) {
    for (int i = 0; i < MMM.PROGRAMS.length; i++)
      if (MMM.PROGRAMS[i] == program) return MMM.INSTRUMENT_NAMES[i];
    return "악기 " + (program + 1);
  }

  private static String aggregationLabel(String value) {
    return value.replace("timbres=", "음색: ").replace("inversions=", "전위: ")
        .replace("piano", "피아노").replace("strings", "현악")
        .replace("root_position", "기본위치").replace("first_inversion", "제1전위")
        .replace("second_inversion", "제2전위").replace("third_inversion", "제3전위")
        .replace(";", " / ").replace(",", " · ");
  }

  private static String html(String value) {
    return value.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
  }

  private void constrainDuration() {
    double remaining = 5.0 - ((Number) startBeat.getValue()).doubleValue();
    SpinnerNumberModel model = (SpinnerNumberModel) durationBeats.getModel();
    if (((Number) model.getValue()).doubleValue() > remaining) model.setValue(remaining);
    model.setMaximum(remaining);
  }

  public void preview() {
    EmotionCatalog.Chord chord = selectedChord;
    if (chord == null) return;
    try {
      Phrase phrase = new Phrase("emotion-preview", "preview", LocalDate.of(2000, 1, 1),
          0, chord.bpm(), chord.program(), "", catalog.previewNotes(chord.id()));
      midi.loop(false);
      midi.play(List.of(new MidiEngine.Part(phrase, 0, 0, 100)), chord.durationTicks(), chord.bpm());
      playingId = chord.id();
      refreshCards();
      playbackTimer.start();
      status.setText(chord.symbol() + " · " + seconds(chord) + "초 비교 듣기 · Esc로 정지");
    } catch (Exception ex) {
      status.setText("소리를 재생할 수 없어요. " + midi.status());
    }
  }

  private void insertSelected() {
    EmotionCatalog.Chord chord = selectedChord;
    if (insert == null || chord == null) return;
    try {
      startBeat.commitEdit();
      durationBeats.commitEdit();
      int start = (int) Math.round((((Number) startBeat.getValue()).doubleValue() - 1) * Model.PPQ);
      int duration = (int) Math.round(((Number) durationBeats.getValue()).doubleValue() * Model.PPQ);
      Placement placement = new Placement(start, duration);
      stopPreview();
      insert.accept(chord, placement);
    } catch (Exception ex) {
      status.setText("화음을 넣지 못했어요. " + ex.getMessage());
    }
  }

  public void stopPreview() {
    playbackTimer.stop();
    midi.stop();
    playingId = "";
    refreshCards();
    status.setText("듣기를 멈췄어요. 다른 코드와 비교해 보세요.");
  }

  public void close() {
    stopPreview();
    midi.loop(previousLoop);
  }

  public static void showFor(MMM app, EditorPanel editor) {
    editor.stop();
    try {
      JDialog dialog = new JDialog(app, "느낌으로 코드 추천", true);
      EmotionPalette panel = new EmotionPalette(EmotionCatalog.load(), app.midi,
          (chord, placement) -> {
            editor.insertChord(chord, placement.start(), placement.duration());
            dialog.dispose();
          });
      dialog.setContentPane(panel);
      dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
      dialog.addWindowListener(new WindowAdapter() {
        public void windowClosed(WindowEvent event) { panel.close(); }
      });
      dialog.addWindowFocusListener(new WindowAdapter() {
        public void windowLostFocus(WindowEvent event) { panel.stopPreview(); }
      });
      dialog.pack();
      dialog.setMinimumSize(new Dimension(800, 600));
      dialog.setLocationRelativeTo(app);
      dialog.setVisible(true);
    } catch (Exception ex) {
      app.error(ex);
    }
  }

  public static void main(String[] args) throws Exception {
    EmotionCatalog catalog = EmotionCatalog.load();
    SwingUtilities.invokeLater(() -> {
      Theme.install();
      JFrame frame = new JFrame("MMM · 감정과 화음 연구 노트");
      MidiEngine midi = new MidiEngine();
      EmotionPalette panel = new EmotionPalette(catalog, midi, null);
      frame.setContentPane(panel);
      frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
      frame.addWindowListener(new WindowAdapter() {
        public void windowClosed(WindowEvent event) { panel.close(); midi.close(); }
      });
      frame.addWindowFocusListener(new WindowAdapter() {
        public void windowLostFocus(WindowEvent event) { panel.stopPreview(); }
      });
      frame.pack();
      frame.setMinimumSize(new Dimension(800, 600));
      frame.setLocationRelativeTo(null);
      frame.setVisible(true);
      new SwingWorker<Void, Void>() {
        protected Void doInBackground() { midi.open(); return null; }
        protected void done() {
          panel.status.setText(midi.ready() ? "준비됐어요. 화음을 선택해 들어보세요." : midi.status());
        }
      }.execute();
    });
  }
}
