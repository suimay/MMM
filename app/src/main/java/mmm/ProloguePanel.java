package mmm;

import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JPanel;
import mmm.Model.NoteEvent;
import mmm.Model.Phrase;

/** A local sound playground; entrance experiments never become saved song data. */
public final class ProloguePanel extends JPanel {
  public final LogoPlayground logo;

  public ProloguePanel(MMM app, Runnable begin, Runnable library, Runnable help) {
    super(new BorderLayout());
    putClientProperty("screenId", "S01");
    setBackground(Theme.PAPER);
    logo = new LogoPlayground(new LogoPlayground.SoundPreview() {
      private boolean ownsPreview;
      private boolean previousLoop;

      @Override public void play(int pitch, int durationTicks) {
        if (!app.midi.ready()) return;
        if (!ownsPreview) previousLoop = app.midi.looping();
        ownsPreview = true;
        app.midi.loop(false);
        Phrase phrase = new Phrase("prologue", "trial", app.service.today(), 0, 90, 0, "",
            List.of(new NoteEvent(0, durationTicks, pitch, 78)));
        app.play(List.of(new MidiEngine.Part(phrase, 0, 0, 100)), durationTicks, 90);
      }

      @Override public void stop() {
        if (!ownsPreview) return;
        app.midi.stop();
        app.midi.loop(previousLoop);
        ownsPreview = false;
      }
    }, begin, library, help);
    add(logo, BorderLayout.CENTER);
  }
}
