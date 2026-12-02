package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import mmm.Model.*;

/** In-app, hands-on guide. All practice notes stay in this panel, never in a repository. */
public final class HelpPanel extends JPanel {
  private static final String[] TOPICS = {
    "처음 시작하기", "악기와 연주", "소리 다듬기", "저장과 기록", "함께 만들기", "궁금한 점"
  };
  private static final String[] HINTS = {
    "한 마디의 흐름", "직접 눌러 들어보기", "모양으로 소리 읽기", "하루가 한 주가 되도록", "여러 사람, 하나의 곡", "단축키와 사용 팁"
  };
  private final MMM app;
  private int topic, instrument;
  /** The practice area's four playing surfaces, in card order: keys, bass, guitar, drums. */
  static final int[] PRACTICE = {0, 33, 24, Model.DRUMS};
  private final JPanel pages = new JPanel(new CardLayout());
  private final List<JToggleButton> topics = new ArrayList<>();
  private final JButton previous = Theme.button("‹ 이전", () -> showTopic(topic - 1));
  private final JButton next = Theme.dark("다음 ›", () -> showTopic((topic + 1) % TOPICS.length));
  private final JLabel progress = Theme.muted("");
  private final List<JScrollPane> scrolls = new ArrayList<>();
  private final JPanel instruments = new JPanel(new CardLayout());
  final Piano piano;
  final StringInstrument bass, guitar;
  final DrumKit drums;
  final List<NoteEvent> practice = new ArrayList<>(List.of(new NoteEvent(0, 960, 60, 80)));
  final JSlider duration = new JSlider(1, 16, 8), pitch = new JSlider(Model.MIN_PITCH, Model.MAX_PITCH, 60), velocity = new JSlider(1, 127, 80);
  final NoteCanvas canvas;
  private final JLabel soundValue = Theme.muted("");
  private boolean updating;
  private final Overview overview = new Overview();
  private final WeekPicture weekPicture = new WeekPicture();
  private final EnsemblePicture ensemble = new EnsemblePicture();
  private final javax.swing.Timer animation;
  private boolean ensemblePlaying;

  public HelpPanel(MMM app, Runnable library) {
    super(new BorderLayout(20, 18));
    this.app = app;
    setName("visual-help");
    putClientProperty("screenId", "S13");
    setBorder(BorderFactory.createEmptyBorder(22, 28, 18, 28));
    JPanel heading = new JPanel(new BorderLayout(12, 0));
    JPanel title = Theme.column();
    title.add(Theme.label("사용 가이드", 25));
    title.add(Box.createVerticalStrut(5));
    title.add(Theme.muted("소리를 누르고, 모양을 다듬고, 하루를 남겨요."));
    heading.add(title);
    heading.add(chip("직접 눌러 익히기"), BorderLayout.EAST);
    add(heading, BorderLayout.NORTH);

    JPanel side = new JPanel(new BorderLayout(0, 16));
    side.setPreferredSize(new Dimension(186, 400));
    JPanel choices = Theme.column();
    choices.add(Theme.muted("MMM 사용하기"));
    choices.add(Box.createVerticalStrut(10));
    ButtonGroup group = new ButtonGroup();
    for (int i = 0; i < TOPICS.length; i++) {
      int index = i;
      JToggleButton choice = new JToggleButton("<html><b>" + TOPICS[i] + "</b><br><small>" + HINTS[i] + "</small></html>");
      choice.setName("help-topic-" + i);
      choice.setHorizontalAlignment(SwingConstants.LEFT);
      choice.setIcon(new TopicIcon(i));
      choice.setIconTextGap(10);
      choice.setMaximumSize(new Dimension(220, 55));
      choice.setPreferredSize(new Dimension(186, 55));
      choice.addActionListener(e -> showTopic(index));
      group.add(choice); topics.add(choice); choices.add(choice);
      choices.add(Box.createVerticalStrut(3));
    }
    side.add(choices, BorderLayout.NORTH);
    JPanel links = Theme.column();
    links.add(Theme.muted("연습 내용은 내 곡에 저장되지 않아요."));
    links.add(Box.createVerticalStrut(10));
    links.add(Theme.button("곡 보관함 열기", library));
    side.add(links, BorderLayout.SOUTH);
    add(side, BorderLayout.WEST);

    piano = new Piano(() -> false, p -> press(new int[]{p}), p -> app.midi.off(p));
    Consumer<int[]> release = notes -> { for (int note : notes) app.midi.off(note); };
    bass = new StringInstrument(true, this::press, release);
    guitar = new StringInstrument(false, this::press, release);
    drums = new DrumKit(this::press, release);
    canvas = new NoteCanvas(() -> List.copyOf(practice), true,
        (index, note) -> { practice.set(0, note); updateControls(); },
        index -> { canvasSelection(index); });
    canvas.setName("help-practice-canvas");
    canvas.selected = 0;
    canvas.setToolTipText("연습용 소리예요. 몸통을 끌어 위치와 높이를, 끝을 끌어 길이를 바꿔보세요.");

    JPanel content = new JPanel(new BorderLayout(0, 12));
    page(0, intro()); page(1, playing()); page(2, editing());
    page(3, saving()); page(4, together()); page(5, questions());
    content.add(pages);
    JPanel footer = new JPanel(new BorderLayout());
    footer.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
        BorderFactory.createEmptyBorder(10, 0, 0, 0)));
    footer.add(Theme.row(previous, progress), BorderLayout.WEST);
    footer.add(next, BorderLayout.EAST);
    content.add(footer, BorderLayout.SOUTH);
    add(content);
    animation = new javax.swing.Timer(40, e -> {
      canvas.playhead = topic == 2 ? app.midi.position() : -1;
      if (topic == 2) canvas.repaint();
      if (topic == 4) ensemble.repaint();
    });
    updateControls();
    showTopic(0);
  }

  private void canvasSelection(int index) { canvas.selected = index; canvas.repaint(); }

  private void page(int index, JPanel body) {
    JPanel column = new JPanel(new BorderLayout(0, 18));
    column.setBorder(BorderFactory.createEmptyBorder(7, 9, 14, 13));
    JPanel heading = Theme.column();
    heading.add(Theme.muted(String.format("가이드  /  %02d", index + 1)));
    heading.add(Box.createVerticalStrut(9));
    heading.add(Theme.label(TOPICS[index], 27));
    heading.add(Box.createVerticalStrut(6));
    heading.add(Theme.muted(HINTS[index]));
    column.add(heading, BorderLayout.NORTH);
    column.add(body, BorderLayout.CENTER);
    WidthView view = new WidthView();
    view.setLayout(new BorderLayout()); view.add(column, BorderLayout.NORTH);
    JScrollPane scroll = new JScrollPane(view);
    scroll.setBorder(null);
    scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
    scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(24);
    scrolls.add(scroll); pages.add(scroll, Integer.toString(index));
  }

  public void showTopic(int index) {
    if (index < 0 || index >= TOPICS.length) return;
    stopPractice();
    topic = index;
    topics.get(index).setSelected(true);
    topics.get(index).requestFocusInWindow();
    ((CardLayout) pages.getLayout()).show(pages, Integer.toString(index));
    progress.setText((index + 1) + " / " + TOPICS.length);
    previous.setEnabled(index > 0);
    next.setText(index < TOPICS.length - 1 ? "다음 · " + TOPICS[index + 1] + " ›" : "처음부터 보기 ↺");
    next.setEnabled(true);
    scrolls.get(index).getVerticalScrollBar().setValue(0);
  }

  int selectedTopic() { return topic; }

  private JPanel intro() {
    JPanel flow = Theme.card(new BorderLayout(0, 12));
    flow.add(Theme.label("한 마디는 이렇게 만들어져요", 20), BorderLayout.NORTH);
    overview.setName("help-overview");
    overview.setPreferredSize(new Dimension(700, 190)); flow.add(overview);
    flow.add(body("연주한 소리가 눈에 보이는 모양이 됩니다. 마음에 들게 다듬고 저장하면, 하루하루가 한 곡으로 이어져요.", 2), BorderLayout.SOUTH);
    JPanel steps = new JPanel(new GridLayout(1, 3, 12, 0));
    steps.add(step("01", "짧게 연주해요", "악기를 고르고 네 박 안에 오늘의 소리를 담아요.", "악기 눌러보기", () -> showTopic(1)));
    steps.add(step("02", "눈으로 다듬어요", "음의 길이, 높낮이, 세기를 모양으로 확인해요.", "소리 모양 만져보기", () -> showTopic(2)));
    steps.add(step("03", "하루를 남겨요", "짧은 메모와 함께 저장하고 한 주를 다시 들어요.", "저장 흐름 보기", () -> showTopic(3)));
    return stack(flow, steps, notice("어디서든 왼쪽 위 mmm 로고를 누르면 홈으로, ‹ 뒤로가기를 누르면 이전 화면으로 돌아가요."));
  }

  private JPanel playing() {
    JPanel card = Theme.card(new BorderLayout(0, 12));
    JPanel top = new JPanel(new BorderLayout());
    top.add(Theme.label("악기를 골라 직접 눌러보세요", 20)); top.add(chip("연습용"), BorderLayout.EAST);
    card.add(top, BorderLayout.NORTH);
    JPanel center = new JPanel(new BorderLayout(0, 12));
    JPanel choices = new JPanel(new WrapLayout(4, 3));
    ButtonGroup group = new ButtonGroup();
    for (int i = 0; i < 4; i++) { // the practice area has the four playing surfaces
      int selected = i;
      JToggleButton b = new JToggleButton(ArtAssets.instrumentName(PRACTICE[i]), ArtAssets.instrument(PRACTICE[i], 22));
      b.setSelected(i == 0); group.add(b); choices.add(b);
      b.addActionListener(e -> { stopPractice(); instrument = selected; ((CardLayout)instruments.getLayout()).show(instruments, Integer.toString(selected)); });
    }
    center.add(choices, BorderLayout.NORTH);
    JPanel keyboard = new JPanel(new BorderLayout(6, 10));
    keyboard.add(piano); keyboard.add(Theme.row(
        Theme.button("‹ 낮은 음", () -> piano.shiftOctave(-1)),
        Theme.muted("흰 건반 A S D F G H J K · 검은 건반 W E T Y U"),
        Theme.button("높은 음 ›", () -> piano.shiftOctave(1))), BorderLayout.SOUTH);
    instruments.add(keyboard, "0"); instruments.add(bass, "1"); instruments.add(guitar, "2"); instruments.add(drums, "3");
    instruments.setPreferredSize(new Dimension(680, 265)); center.add(instruments);
    card.add(center);
    card.add(body("클릭하지 않아도 키보드로 바로 연주돼요. 피아노는 A–K와 W E T Y U, 드럼은 A–L이에요. "
        + "기타·베이스는 글자가 한 음, 숫자 1–0이 코드(C D E F G A B Bb F# C#)예요. 숫자와 함께 - 를 누르면 마이너, = 는 7th, 둘 다 누르면 m7이에요(예: 6 + - = Am). "
        + "코드를 치면 지판에 손가락 자리가 표시돼요.", 3), BorderLayout.SOUTH);
    JPanel modes = new JPanel(new GridLayout(1, 3, 12, 0));
    modes.add(info("누른 길이대로", "누르는 동안 모양이 자라고, 손을 떼면 음의 길이가 정해져요. 기본 입력 방식이에요."));
    modes.add(info("단계 입력", "한 번 누를 때마다 1박씩. 시간 제한 없이 네 박을 채워요."));
    modes.add(info("4박 녹음", "카운트인 뒤 네 박 동안 연주해요. 입력 방식은 편집기의 ‘연주 설정’에서 바꿔요."));
    return stack(card, modes,
        info("음 세기 노브", "편집기 왼쪽 위의 노브로 새로 찍는 음의 세기를 정해요. 위아래로 끌거나 휠·방향키로 돌리고, 두 번 누르면 기본값으로 돌아와요."),
        notice("편집기에서는 악기를 연주한 뒤 오른쪽 위 ‘음 편집’을 눌러 소리 모양을 다듬을 수 있어요."));
  }

  private JPanel editing() {
    JPanel card = Theme.card(new BorderLayout(0, 12));
    JPanel heading = new JPanel(new BorderLayout());
    heading.add(Theme.label("소리 모양을 직접 바꿔보세요", 20)); heading.add(chip("연습용"), BorderLayout.EAST);
    card.add(heading, BorderLayout.NORTH);
    canvas.setPreferredSize(new Dimension(680, 240)); card.add(canvas);
    JPanel controls = new JPanel(new GridLayout(1, 3, 16, 0));
    controls.add(slider("길이 · 가로로 길게", duration));
    controls.add(slider("높낮이 · 위아래로", pitch));
    controls.add(slider("세기 · 두껍고 얇게", velocity));
    JPanel lower = stack(controls, Theme.row(Theme.dark("▶ 바꾼 소리 듣기", this::playPractice),
        Theme.button("정지", this::stopPractice), Theme.button("처음 모양으로", this::resetPractice), soundValue));
    card.add(lower, BorderLayout.SOUTH);
    return stack(card,
        info("몸통은 위치, 끝부분은 길이", "소리 전체를 끌면 시작 시점과 음높이가 바뀝니다. 오른쪽 끝을 끌면 길이를 바꿀 수 있어요. 슬라이더로도 조절해보세요."),
        info("여러 음을 한 번에 지우기", "편집기에서 빈 곳을 드래그하면 상자 안의 음과 쉼이 함께 선택돼요. Delete 또는 Backspace로 한 번에 지우고, 실수하면 Ctrl/⌘ + Z로 되돌려요. Ctrl/⌘ + A는 전체 선택이에요."),
        info("쉼과 표현도 남길 수 있어요", "‘쉼 1박’은 소리가 없는 시간을 기록합니다. ‘표현 ···’에서는 짧게 끊기, 점점 세게, 쉼으로 바꾸기를 선택할 수 있어요."),
        notice("이 모양은 녹음 파형이 아니라 음의 길이·높이·세기를 보여주는 그림이에요."));
  }

  private JPanel saving() {
    JPanel card = Theme.card(new BorderLayout(0, 12));
    card.add(Theme.label("오늘 한 마디가, 나의 일주일로", 20), BorderLayout.NORTH);
    weekPicture.setPreferredSize(new Dimension(680, 215)); card.add(weekPicture);
    card.add(body("‘하루 저장’ → 저장 내용 확인 → 주간 기록에서 다시 듣기. 메모는 선택 사항이고 공백을 포함해 20자까지 남길 수 있어요.", 2), BorderLayout.SOUTH);
    JPanel dates = new JPanel(new GridLayout(1, 3, 12, 0));
    dates.add(info("지난날 · 감상과 편집", "지난 소리를 다시 듣고, ‘지난 날 기록’에서 최근 2주의 내 기록을 만들거나 고칠 수 있어요."));
    dates.add(info("오늘 · 편집", "오늘의 기록은 새로 만들거나 고칠 수 있어요. 저장 전에는 내용을 확인해요."));
    dates.add(info("다음날 · 기다림", "미래 날짜에는 아직 기록하지 않아요. 하루 한 마디씩 차곡차곡 쌓아가요."));
    return stack(card, dates,
        info("주간 기록과 소리 일기장", "개인 곡은 요일의 ▶를 누르면 그날부터 이어 들을 수 있어요. ‘소리 일기장’에서는 날짜·메모로 기록을 찾고 모아서 볼 수 있어요."),
        notice("이동할 때 저장·버리기·계속 편집을 선택할 수 있어요. 저장에 실패하면 초안은 남아 있으니 문제를 해결한 뒤 다시 저장하세요."));
  }

  private JPanel together() {
    JPanel card = Theme.card(new BorderLayout(0, 12));
    JPanel heading = new JPanel(new BorderLayout());
    heading.add(Theme.label("같은 날은 함께, 다음 날은 이어서", 20)); heading.add(chip("3일 합주 예시"), BorderLayout.EAST);
    card.add(heading, BorderLayout.NORTH);
    ensemble.setPreferredSize(new Dimension(680, 245)); card.add(ensemble);
    card.add(Theme.row(Theme.dark("▶ 같은 날 함께 듣기", () -> playEnsemble(false)),
        Theme.button("▶ 세 날 이어 듣기", () -> playEnsemble(true)), Theme.button("정지", this::stopPractice)), BorderLayout.SOUTH);
    JPanel options = new JPanel(new GridLayout(1, 3, 12, 0));
    options.add(info("요일 ▶", "선택한 날의 모든 참여자를 동시에 들어요. 날짜 칸은 한 사람의 소리와 메모를 보여줘요."));
    options.add(info("이번 주 전체 듣기", "같은 날짜의 파트는 합주하고 날짜는 순서대로 이어요. 이번 주는 오늘까지, 지난주는 일곱 날을 들어요."));
    options.add(info("참여자별 듣기", "참여자의 ‘한 주 듣기’로 그 사람만 들어요. ‘파트별 음량’에서 각 파트의 음량과 음소거도 조절해요."));
    return stack(card, options,
        info("함께 곡으로 모여요", "함께 곡을 만들고 초대 코드를 나눠요. 친구는 보관함의 초대 참여에서 들어올 수 있어요. 각자 오늘의 한 마디를 저장한 뒤 새로고침하면 함께 볼 수 있어요."),
        notice(app.service.remote()
            ? "현재 원격 모드예요. 같은 서버에 연결한 참여자끼리 기록을 공유해요. 빈 날짜는 쉼으로 남아요."
            : "현재 로컬 모드예요. 공동 곡은 이 기기의 예시로 체험하고, 초대 코드도 이 기기 안에서만 통해요. 서로 다른 기기에서 함께 쓰려면 같은 원격 서버에 연결해야 해요."));
  }

  private JPanel questions() {
    JPanel shortcuts = Theme.card(new BorderLayout(0, 12));
    shortcuts.add(Theme.label("손에 익으면 더 간편해져요", 20), BorderLayout.NORTH);
    JPanel keys = new JPanel(new GridLayout(5, 2, 18, 10));
    keys.add(key("Ctrl / ⌘ + Z", "실행 취소")); keys.add(key("Ctrl / ⌘ + Shift + Z", "다시 실행"));
    keys.add(key("Ctrl / ⌘ + S", "하루 저장")); keys.add(key("Esc", "모든 소리 정지"));
    keys.add(key("Alt + ←", "이전 화면")); keys.add(key("Alt + Home", "홈으로 이동"));
    keys.add(key("빈 곳 드래그 → Delete", "여러 음 지우기")); keys.add(key("Ctrl / ⌘ + A", "모든 음 선택"));
    keys.add(key("A–K · W E T Y U", "한 음씩 연주")); keys.add(key("1–0 · + - · + =", "코드 · 마이너 · 7th"));
    shortcuts.add(keys);
    JPanel answers = stack(
        disclosure("소리가 나지 않아요", "기기 음량과 앱 설정의 음량을 확인해주세요. 메모·BPM 입력칸에 커서가 있으면 키가 글자로 들어가니, 빈 곳을 한 번 누른 뒤 연주해보세요. 피아노 음역이 너무 낮으면 건반을 누르고 Home으로 기본 음역에 돌아와요. 화면 아래에 소리 장치를 열 수 없다는 안내가 있으면 다른 오디오 앱을 닫고 다시 실행해보세요."),
        disclosure("어제 기록을 고칠 수 있나요?", "곡의 주간 화면에서 ‘지난 날 기록’을 누르고 날짜를 고르세요. 최근 2주의 내 기록을 만들거나 고칠 수 있어요. 원격으로 저장하려면 이 기능이 적용된 공유 서버에 연결하세요."),
        disclosure("저장은 어디에 되나요?", app.service.remote() ? "현재 원격 모드이므로 계정과 곡의 기록은 연결된 서버에 저장됩니다. 다른 기기도 같은 서버 주소로 연결해야 같은 기록을 볼 수 있어요." : "현재 로컬 모드이므로 기록은 이 기기에 저장됩니다. 개발 미리보기·시연 모드·일반 모드는 저장 공간이 나뉘어 있어요. 원격 모드는 서버에 기록합니다."),
        disclosure("감정으로 고른 화음은 내 감정인가요?", "감정 태그는 화음의 분위기를 찾는 참고 표현이에요. 내 감정을 자동으로 진단하지 않으며, 사람과 음색·음역·연주 방식에 따라 다르게 들릴 수 있어요."));
    JTabbedPane details = new JTabbedPane();
    details.addTab("앱 안내", body("MMM은 악기 연주, 소리 모양 편집, 하루 저장, 주간 감상을 제공해요. 악보·출력에서 인쇄와 MIDI 내보내기를 사용할 수 있어요. 도움말의 연습 소리와 합주 예시는 실제 곡의 기록을 바꾸지 않아요.", 5));
    details.addTab("수업 요소 안내", new ComponentGuide());
    details.setPreferredSize(new Dimension(680, 340));
    return stack(shortcuts, answers, details);
  }

  private void press(int[] notes) {
    if (app.midi.playing() || app.midi.paused()) app.midi.stop();
    for (int note : notes) app.midi.on(note, PRACTICE[instrument], 85);
  }

  void stopPractice() {
    piano.releaseAll(); bass.releaseAll(); guitar.releaseAll(); drums.releaseAll();
    ensemblePlaying = false;
    app.midi.stop();
    canvas.playhead = -1;
    canvas.repaint(); ensemble.repaint();
  }

  private void updateControls() {
    updating = true;
    NoteEvent note = practice.get(0);
    duration.setValue(note.duration() / Model.GRID); pitch.setValue(note.pitch()); velocity.setValue(note.velocity());
    soundValue.setText(NoteCanvas.noteName(note.pitch()) + " · " + note.duration() / 480.0 + "박 · 세기 " + note.velocity());
    updating = false; canvas.repaint();
  }

  private JPanel slider(String name, JSlider value) {
    Theme.slider(value);
    value.setName("help-" + (value == duration ? "duration" : value == pitch ? "pitch" : "velocity"));
    JPanel group = new JPanel(new BorderLayout(0, 8));
    group.add(Theme.muted(name), BorderLayout.NORTH); group.add(value);
    value.addChangeListener(e -> {
      if (updating) return;
      stopPractice();
      NoteEvent old = practice.get(0);
      int length = Math.min(duration.getValue() * Model.GRID, Model.BAR - old.start());
      practice.set(0, new NoteEvent(old.start(), length, pitch.getValue(), velocity.getValue()));
      updateControls();
    });
    return group;
  }

  private void resetPractice() {
    stopPractice(); practice.set(0, new NoteEvent(0, 960, 60, 80)); canvas.selected = 0; updateControls();
  }

  private Phrase sample(String author, int program, List<NoteEvent> notes) {
    return new Phrase("help-practice", author, app.service.today(), 0, 90, program, "", notes);
  }

  private void playPractice() {
    stopPractice();
    app.play(List.of(new MidiEngine.Part(sample("guide", 0, List.copyOf(practice)), 0, 0, 100)), Model.BAR, 90);
  }

  List<MidiEngine.Part> ensembleParts(boolean whole) {
    List<MidiEngine.Part> parts = new ArrayList<>();
    for (int day = 0; day < (whole ? 3 : 1); day++) {
      int root = new int[]{60, 65, 67}[day];
      parts.add(new MidiEngine.Part(sample("piano", 0, List.of(new NoteEvent(0, 480, root, 75), new NoteEvent(960, 720, root + 4, 85))), day * Model.BAR, 0, 85));
      parts.add(new MidiEngine.Part(sample("bass", 33, List.of(new NoteEvent(0, 960, root - 24, 80), new NoteEvent(960, 960, root - 17, 80))), day * Model.BAR, 1, 85));
      parts.add(new MidiEngine.Part(sample("drums", Model.DRUMS, List.of(new NoteEvent(0, 120, 36, 80), new NoteEvent(480, 120, 38, 70), new NoteEvent(960, 120, 36, 80), new NoteEvent(1440, 120, 38, 70))), day * Model.BAR, 2, 85));
    }
    return List.copyOf(parts);
  }

  private void playEnsemble(boolean whole) {
    stopPractice(); ensemblePlaying = true;
    app.play(ensembleParts(whole), (whole ? 3 : 1) * Model.BAR, 90);
  }

  /** On the instrument page the keyboard plays the chosen practice instrument without clicking it first. */
  private boolean swallowTyped;
  private final KeyEventDispatcher keyRouter = this::routeKey;
  private boolean routeKey(KeyEvent e) {
    if (e.getID() == KeyEvent.KEY_TYPED) { boolean swallow = swallowTyped; swallowTyped = false; return swallow; }
    if (topic != 1 || !isShowing()) return false;
    Component owner = e.getComponent();
    if (owner == null || SwingUtilities.getWindowAncestor(owner) != SwingUtilities.getWindowAncestor(this)) return false;
    KeyPlayable surface = instrument == 1 ? bass : instrument == 2 ? guitar : instrument == 3 ? drums : piano;
    if (owner == surface) return false;
    if (e.getID() == KeyEvent.KEY_RELEASED) return surface.keyUp(e.getKeyCode());
    if (e.getID() != KeyEvent.KEY_PRESSED || owner instanceof javax.swing.text.JTextComponent
        || e.isControlDown() || e.isAltDown() || e.isMetaDown()) return false;
    if (!surface.keyDown(e.getKeyCode())) return false;
    swallowTyped = true;
    return true;
  }
  @Override public void addNotify() {
    super.addNotify(); if (animation != null) animation.start();
    KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyRouter);
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keyRouter);
  }
  @Override public void removeNotify() {
    KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keyRouter);
    animation.stop(); stopPractice(); super.removeNotify();
  }

  private static JPanel stack(Component... children) {
    JPanel stack = new JPanel(new ColumnLayout());
    for (Component child : children) stack.add(child);
    return stack;
  }

  /** Keep natural card heights when the viewport narrows; overflow belongs in the scroll pane. */
  private static class ColumnLayout implements LayoutManager {
    public void addLayoutComponent(String name, Component c) {}
    public void removeLayoutComponent(Component c) {}
    public Dimension preferredLayoutSize(Container parent) {
      Insets in = parent.getInsets(); int width = 0, height = 0;
      for (Component c : parent.getComponents()) if (c.isVisible()) {
        Dimension size = c.getPreferredSize(); width = Math.max(width, size.width); height += size.height + 14;
      }
      return new Dimension(width + in.left + in.right, height + in.top + in.bottom);
    }
    public Dimension minimumLayoutSize(Container parent) {
      return new Dimension(0, preferredLayoutSize(parent).height);
    }
    public void layoutContainer(Container parent) {
      Insets in = parent.getInsets(); int y = in.top, width = Math.max(0, parent.getWidth() - in.left - in.right);
      for (Component c : parent.getComponents()) if (c.isVisible()) {
        int height = c.getPreferredSize().height; c.setBounds(in.left, y, width, height); y += height + 14;
      }
    }
  }

  private static JTextArea body(String text, int rows) {
    JTextArea body = new JTextArea(text, rows, 0);
    body.setFont(Theme.font(14, false)); body.setForeground(Theme.MUTED);
    body.setEditable(false); body.setFocusable(false); body.setOpaque(false);
    body.setLineWrap(true); body.setWrapStyleWord(true);
    body.setBorder(null); return body;
  }

  private static JLabel chip(String text) {
    JLabel label = Theme.muted(text);
    label.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
    return label;
  }

  private static JPanel info(String title, String text) {
    JPanel card = Theme.card(new BorderLayout(0, 9));
    card.add(Theme.label(title, 16), BorderLayout.NORTH); card.add(body(text, 4)); return card;
  }

  private static JPanel step(String number, String title, String text, String action, Runnable run) {
    JPanel card = Theme.card(new BorderLayout(0, 10));
    JPanel heading = Theme.column(); heading.add(Theme.muted(number)); heading.add(Box.createVerticalStrut(8)); heading.add(Theme.label(title, 18));
    card.add(heading, BorderLayout.NORTH); card.add(body(text, 3)); card.add(Theme.button(action, run), BorderLayout.SOUTH); return card;
  }

  private static JPanel notice(String text) {
    JPanel note = new JPanel(new BorderLayout(12, 0));
    note.setBorder(BorderFactory.createEmptyBorder(8, 5, 4, 5));
    note.add(Theme.label("i", 18), BorderLayout.WEST); note.add(body(text, 2)); return note;
  }

  private static JPanel key(String keys, String action) {
    JPanel row = new JPanel(new BorderLayout(12, 0));
    row.add(Theme.label(keys, 13)); row.add(Theme.muted(action), BorderLayout.EAST); return row;
  }

  private static JPanel disclosure(String question, String answer) {
    JPanel card = Theme.card(new BorderLayout(0, 9));
    JTextArea text = body(answer, 4); text.setVisible(false);
    JButton toggle = Theme.button(question + "  +", () -> {});
    toggle.setHorizontalAlignment(SwingConstants.LEFT);
    toggle.addActionListener(e -> {
      boolean open = !text.isVisible(); text.setVisible(open); toggle.setText(question + (open ? "  −" : "  +"));
      card.revalidate(); card.repaint();
    });
    card.add(toggle, BorderLayout.NORTH); card.add(text); return card;
  }

  private static class WidthView extends JPanel implements Scrollable {
    WidthView() { setOpaque(true); setBackground(Theme.PAPER); }
    public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    public int getScrollableUnitIncrement(Rectangle r, int axis, int direction) { return 24; }
    public int getScrollableBlockIncrement(Rectangle r, int axis, int direction) { return Math.max(24, r.height - 40); }
    public boolean getScrollableTracksViewportWidth() { return true; }
    public boolean getScrollableTracksViewportHeight() { return false; }
  }

  private static class TopicIcon implements Icon {
    private final int topic;
    TopicIcon(int topic) { this.topic = topic; }
    public int getIconWidth() { return 24; }
    public int getIconHeight() { return 28; }
    public void paintIcon(Component c, Graphics raw, int x, int y) {
      Graphics2D g = Theme.graphics(raw); g.translate(x, y + 2); g.setColor(Theme.MUTED); g.setStroke(new BasicStroke(1.3f));
      g.drawRoundRect(1, 1, 21, 21, 7, 7); g.setFont(Theme.font(11, true));
      g.drawString(Integer.toString(topic + 1), 8, 16); g.dispose();
    }
  }

  private static void text(Graphics2D g, String text, int x, int y, int size, boolean bold) {
    g.setColor(bold ? Theme.INK : Theme.MUTED); g.setFont(Theme.font(size, bold)); g.drawString(text, x, y);
  }

  /** Diagram gaps reveal the card below; repaint that background before each animation frame. */
  private static class GuidePicture extends JPanel {
    GuidePicture() { setOpaque(false); }
  }

  private static class Overview extends GuidePicture {
    protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = Theme.graphics(raw); int w = getWidth(), h = getHeight();
      int gap = 35, cell = Math.max(1, (w - gap * 2) / 3);
      for (int i = 0; i < 3; i++) {
        int x = i * (cell + gap);
        Theme.surface(g, x + 2, 3, cell - 6, h - 10, 18, true, false);
        text(g, new String[]{"연주", "다듬기", "기록"}[i], x + 17, 31, 13, true);
        if (i == 0) {
          int kw = Math.max(1, (cell - 34) / 7), top = 64;
          for (int k = 0; k < 7; k++) {
            Theme.surface(g, x + 16 + k * kw, top, kw - 2, 80, 5, false, k == 2);
            if (k != 2 && k != 6) { g.setColor(Theme.INK); g.fillRoundRect(x + 16 + (k + 1) * kw - kw / 3, top, kw * 2 / 3, 46, 4, 4); }
          }
        } else if (i == 1) {
          for (int k = 1; k <= 3; k++) { g.setColor(Theme.LINE); g.drawLine(x + 16, 58 + k * 26, x + cell - 18, 58 + k * 26); }
          SoundShape.paint(g, SoundShape.contour(x + 19, 118, cell * .38, 12), false, false, false);
          SoundShape.paint(g, SoundShape.contour(x + cell * .49, 84, cell * .39, 19), true, false, false);
        } else {
          for (int k = 0; k < 4; k++) {
            int xx = x + 17 + k * (cell - 34) / 4;
            Theme.surface(g, xx, 61, (cell - 45) / 4, 83, 8, k == 2, false);
            SoundShape.paint(g, SoundShape.contour(xx + 5, 102 - k * 5, Math.max(9, (cell - 70) / 4), 7), false, false, false);
          }
        }
        if (i < 2) text(g, "→", x + cell + 8, h / 2 + 5, 18, false);
      }
      g.dispose();
    }
  }

  private final class WeekPicture extends GuidePicture {
    protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = Theme.graphics(raw); int w = getWidth();
      LocalDate today = app.service.today(), monday = Model.monday(today);
      for (int d = 0; d < 7; d++) {
        LocalDate day = monday.plusDays(d); int x = d * w / 7, width = w / 7 - 8;
        Theme.surface(g, x + 2, 6, width, 168, 14, day.equals(today), false);
        text(g, new String[]{"월", "화", "수", "목", "금", "토", "일"}[d], x + 14, 34, 12, false);
        text(g, Integer.toString(day.getDayOfMonth()), x + 14, 61, 21, true);
        if (!day.isAfter(today)) {
          SoundShape.paint(g, SoundShape.contour(x + 12, 101, Math.max(12, width - 23), 11 + d % 3 * 3), day.equals(today), false, false);
          text(g, day.equals(today) ? "오늘 · 편집" : "감상", x + 12, 149, 11, day.equals(today));
        } else { text(g, "아직", x + 13, 104, 12, false); }
      }
      text(g, "하루 저장    →    저장 확인    →    주간 기록", 8, 205, 13, true); g.dispose();
    }
  }

  private final class EnsemblePicture extends GuidePicture {
    protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = Theme.graphics(raw); int w = getWidth(), left = 94, column = Math.max(1, (w - left - 8) / 3);
      List<MidiEngine.Part> samples = ensembleParts(true);
      long tick = ensemblePlaying ? app.midi.position() : -1; int active = tick < 0 ? -1 : (int)(tick / Model.BAR);
      for (int day = 0; day < 3; day++) {
        int x = left + day * column;
        Theme.surface(g, x + 3, 3, column - 9, 225, 12, day == active, false);
        text(g, new String[]{"첫째 날", "둘째 날", "셋째 날"}[day], x + 15, 29, 13, true);
        for (int row = 0; row < 3; row++) {
          int yy = 67 + row * 65;
          Phrase phrase = samples.get(day * 3 + row).phrase();
          SoundShape.miniature(g, phrase.notes(), x + 14, yy - 18, column - 32, 42, phrase.instrument());
        }
        if (day == active) {
          int playhead = x + 14 + (int)((tick % Model.BAR) * (column - 32) / Model.BAR);
          g.setColor(Theme.INK); g.setStroke(new BasicStroke(1.5f)); g.drawLine(playhead, 43, playhead, 216);
        }
      }
      for (int row = 0; row < 3; row++) {
        ArtAssets.instrument(new int[]{0, 33, Model.DRUMS}[row], 25).paintIcon(this, g, 2, 51 + row * 65);
        text(g, new String[]{"나", "친구 A", "친구 B"}[row], 35, 69 + row * 65, 12, true);
      }
      g.dispose();
    }
  }
}
