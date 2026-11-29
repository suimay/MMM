package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import mmm.Model.*;

/** Three tactile sound objects teach the same pitch and duration mapping as the editor. */
public final class ProloguePanel extends JPanel {

  private final MMM app;
  private final int[] pitches = {60, 64, 67}, lengths = {480, 480, 480};
  private int selected;
  private boolean updating;
  private final JLabel caption = Theme.muted("첫 번째 음 · 도 C4 · 1박"), lengthLabel = new JLabel();
  public final JSlider pitch = new JSlider(48, 84, 60), duration = new JSlider(1, 8, 4);
  public final LogoCanvas logo = new LogoCanvas();
  private final javax.swing.Timer timer;
  private boolean sequencePlaying;

  public ProloguePanel(MMM app, Runnable begin, Runnable sample, Runnable help) {
    super(new BorderLayout(12, 12));
    this.app = app;
    putClientProperty("screenId", "S01");
    setBorder(BorderFactory.createEmptyBorder(18, 30, 14, 30));
    JPanel title = Theme.column();
    title.add(Theme.muted("mmm / 소리로 읽는 나의 하루"));
    title.add(Box.createVerticalStrut(4));
    title.add(Theme.label("소리로 남기는, 나의 하루.", 24));
    title.add(Theme.muted("세 개의 소리를 눌러 듣고, 높이와 길이를 바꿔 나만의 시작을 만들어 보세요."));
    JPanel header = new JPanel(new BorderLayout());
    header.add(title);
    JPanel account = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    boolean signedIn = app.service.user() != null;
    account.add(Theme.secondary(
        signedIn ? "내 보관함" : app.service.demo ? "샘플 바로 듣기" : "로그인",
        signedIn ? begin : sample));
    header.add(account, BorderLayout.EAST);
    add(header, BorderLayout.NORTH);
    JPanel body = new JPanel(new BorderLayout(8, 8));
    body.add(logo);
    JPanel lower = Theme.column();
    JPanel editor = new JPanel(new BorderLayout(8, 4));
    editor.add(
        Theme.row(
            caption,
            Theme.button("선택 음 듣기", this::playSelected),
            Theme.dark("세 음 이어 듣기", this::playSequence)),
        BorderLayout.NORTH);
    JPanel sliders = new JPanel(new GridLayout(1, 2, 26, 0));
    sliders.add(sliderGroup("위아래 위치 ↔ 음높이", pitch, new JLabel("낮게                        높게")));
    sliders.add(sliderGroup("덩어리 너비 ↔ 음의 길이", duration, lengthLabel));
    editor.add(sliders);
    lower.add(editor);
    lower.add(Theme.muted("위에 있을수록 높은 음, 길수록 오래 들려요 · 오늘의 한 마디도 이렇게 만듭니다."));
    for (Component c : lower.getComponents())
      if (c instanceof JComponent j) j.setAlignmentX(Component.LEFT_ALIGNMENT);
    body.add(lower, BorderLayout.SOUTH);
    add(body);
    add(
        Theme.row(
            Theme.primary("오늘 기록 시작", begin),
            Theme.button("처음이라면 · 1분 도움말", help)),
        BorderLayout.SOUTH);
    pitch.setName("logo-pitch");
    duration.setName("logo-duration");
    Theme.slider(pitch);
    Theme.slider(duration);
    pitch.addChangeListener(
        e -> {
          if (!updating) {
            if (app.midi.playing() || app.midi.paused()) app.midi.stop();
            pitches[selected] = pitch.getValue();
            refresh();
          }
        });
    duration.addChangeListener(
        e -> {
          if (!updating) {
            if (app.midi.playing() || app.midi.paused()) app.midi.stop();
            lengths[selected] = duration.getValue() * 120;
            refresh();
          }
        });
    timer = new javax.swing.Timer(40, e -> logo.repaint());
    select(0);
  }

  private JPanel sliderGroup(String label, JSlider value, JLabel ends) {
    JPanel p = new JPanel(new BorderLayout(0, 2));
    p.add(new JLabel(label), BorderLayout.NORTH);
    p.add(value);
    p.add(ends, BorderLayout.SOUTH);
    return p;
  }

  public void select(int index) {
    selected = Math.max(0, Math.min(2, index));
    updating = true;
    pitch.setValue(pitches[selected]);
    duration.setValue(lengths[selected] / 120);
    updating = false;
    refresh();
  }

  private void refresh() {
    caption.setText(
        new String[] {"첫 번째", "두 번째", "세 번째"}[selected]
            + " 음 · "
            + Piano.solfege(pitches[selected])
            + " "
            + NoteCanvas.noteName(pitches[selected]));
    lengthLabel.setText("짧게       " + lengths[selected] / 480.0 + "박       길게");
    logo.repaint();
  }

  public List<MidiEngine.Part> parts() {
    List<MidiEngine.Part> out = new ArrayList<>();
    int offset = 0;
    for (int i = 0; i < 3; i++) {
      Phrase f =
          new Phrase(
              "prologue",
              "trial",
              app.service.today(),
              0,
              90,
              0,
              "",
              List.of(new NoteEvent(0, lengths[i], pitches[i], 85)));
      out.add(new MidiEngine.Part(f, offset, 0, 100));
      offset += lengths[i];
    }
    return List.copyOf(out);
  }

  public void playSelected() {
    sequencePlaying = false;
    MidiEngine.Part part = parts().get(selected);
    app.play(List.of(new MidiEngine.Part(part.phrase(), 0, 0, 100)), lengths[selected], 90);
  }

  public void playSequence() {
    sequencePlaying = true;
    app.play(parts(), java.util.Arrays.stream(lengths).sum(), 90);
  }

  @Override
  public void addNotify() {
    super.addNotify();
    if (timer != null) timer.start();
  }

  @Override
  public void removeNotify() {
    if (timer != null) timer.stop();
    super.removeNotify();
  }

  public final class LogoCanvas extends JPanel {
    LogoCanvas() {
      setPreferredSize(new Dimension(750, 235));
      setMinimumSize(new Dimension(500, 170));
      setFocusable(true);
      getAccessibleContext().setAccessibleName("세 개의 소리 · 클릭 또는 방향키로 선택하고 Enter로 듣기");
      addMouseListener(
          new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
              if (!SwingUtilities.isLeftMouseButton(e)) return;
              requestFocusInWindow();
              double cell = Math.min(240, getWidth() / 3.0);
              double left = (getWidth() - cell * 3) / 2;
              select((int) Math.floor((e.getX() - left) / cell));
              playSelected();
            }
          });
      addMouseMotionListener(
          new MouseMotionAdapter() {
            public void mouseMoved(MouseEvent e) {
              setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
              setToolTipText("소리를 눌러 듣고 아래 슬라이더로 높이와 길이를 바꿔 보세요.");
            }
          });
      for (String key : new String[] {"LEFT", "RIGHT", "ENTER"}) {
        getInputMap().put(KeyStroke.getKeyStroke(key), key);
        getActionMap()
            .put(
                key,
                new AbstractAction() {
                  public void actionPerformed(ActionEvent e) {
                    if (key.equals("ENTER")) playSelected();
                    else select(selected + (key.equals("LEFT") ? -1 : 1));
                  }
                });
      }
    }

    protected void paintComponent(Graphics raw) {
      super.paintComponent(raw);
      Graphics2D g = (Graphics2D) raw.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      double cell = Math.min(240, getWidth()/3.0), left=(getWidth()-cell*3)/2;
      double baseline=getHeight()-60;
      g.setColor(Theme.LINE);
      for(int row=1;row<4;row++)g.drawLine((int)left,30+row*Math.max(1,getHeight()-100)/4,(int)(left+cell*3),30+row*Math.max(1,getHeight()-100)/4);
      long pos = app.midi.position();
      int offset = 0;
      for (int i = 0; i < 3; i++) {
        double w = Math.max(24,cell*.86*lengths[i]/960.0);
        double y=baseline-25-(pitches[i]-48)/36.0*Math.max(20,getHeight()-145);
        boolean active=pos>=0 && (sequencePlaying?pos>=offset && pos<offset+lengths[i]:i==selected);
        SoundShape.paint(g,SoundShape.contour(left+(i+.5)*cell-w/2,y,w,27),i==selected,active,false);
        g.setColor(Theme.MUTED);g.setFont(Theme.font(12,false));
        g.drawString(NoteCanvas.noteName(pitches[i])+" · "+lengths[i]/480.0+"박",(int)(left+(i+.5)*cell-36),(int)baseline+1);
        if (i == selected) {
          g.setColor(hasFocus() ? Theme.ORANGE : Theme.LINE);
          g.fillRoundRect((int) (left + (i + .5) * cell - 36), (int) baseline + 14, 72, 3, 3, 3);
        }
        offset += lengths[i];
      }
      g.setColor(Theme.INK);
      g.setFont(Theme.font(15, false));
      String text = "음 음 음  ·  하루 한 마디";
      g.drawString(
          text, (getWidth() - g.getFontMetrics().stringWidth(text)) / 2, (int) baseline + 44);
      g.dispose();
    }
  }
}
