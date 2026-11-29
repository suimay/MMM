package mmm;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import javax.swing.*;

/**
 * Soft, neumorphic knob for the strength of newly entered notes.
 * Drag up/down, scroll, or use the arrow keys; double-click returns to the default.
 */
public final class VolumeKnob extends JPanel {
  private static final int DOTS = 13;
  private static final double SWEEP = 270, START = 225; // degrees, clockwise from START
  private final BoundedRangeModel model;
  private final int defaultValue;
  private int dragY, dragValue;

  public VolumeKnob(BoundedRangeModel model, int defaultValue) {
    super(null);
    this.model = model;
    this.defaultValue = defaultValue;
    setOpaque(false);
    setFocusable(true);
    setPreferredSize(new Dimension(92, 104));
    setMinimumSize(getPreferredSize());
    setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));
    getAccessibleContext().setAccessibleName("음 세기");
    model.addChangeListener(e -> {updateTip(); repaint();});
    updateTip();
    MouseAdapter mouse = new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        dragY = e.getY();
        dragValue = model.getValue();
        model.setValueIsAdjusting(true);
        repaint();
      }
      @Override public void mouseDragged(MouseEvent e) {
        double range = model.getMaximum() - model.getMinimum();
        setValue((int) Math.round(dragValue + (dragY - e.getY()) * range / 160.0));
      }
      @Override public void mouseReleased(MouseEvent e) {model.setValueIsAdjusting(false); repaint();}
      @Override public void mouseClicked(MouseEvent e) {if (e.getClickCount() == 2) setValue(defaultValue);}
      @Override public void mouseWheelMoved(MouseWheelEvent e) {setValue(model.getValue() - e.getWheelRotation() * 4);}
    };
    addMouseListener(mouse);
    addMouseMotionListener(mouse);
    addMouseWheelListener(mouse);
    bind("UP", 4); bind("RIGHT", 4); bind("DOWN", -4); bind("LEFT", -4);
    bind("PAGE_UP", 16); bind("PAGE_DOWN", -16);
    addFocusListener(new FocusAdapter() {
      @Override public void focusGained(FocusEvent e) {repaint();}
      @Override public void focusLost(FocusEvent e) {repaint();}
    });
  }

  private void bind(String key, int step) {
    getInputMap().put(KeyStroke.getKeyStroke(key), "knob-" + key);
    getActionMap().put("knob-" + key, new AbstractAction() {
      public void actionPerformed(ActionEvent e) {setValue(model.getValue() + step);}
    });
  }

  public void setValue(int value) {
    model.setValue(Math.max(model.getMinimum(), Math.min(model.getMaximum(), value)));
  }
  public int getValue() {return model.getValue();}

  private double fraction() {
    return (model.getValue() - model.getMinimum()) / (double) Math.max(1, model.getMaximum() - model.getMinimum());
  }
  private int percent() {return (int) Math.round(fraction() * 100);}
  private void updateTip() {
    setToolTipText("음 세기 " + percent() + "% · 새로 찍는 음에 적용 · 위아래로 끌기, 휠, 방향키 · 두 번 눌러 기본값");
    getAccessibleContext().setAccessibleDescription("음 세기 " + percent() + "%");
  }

  @Override protected void paintComponent(Graphics raw) {
    Graphics2D g = Theme.graphics(raw);
    int labelHeight = 20;
    int size = Math.min(getWidth(), getHeight() - labelHeight);
    double cx = getWidth() / 2.0, cy = size / 2.0;
    double ring = size / 2.0 - 5, body = ring - 11;
    double value = fraction();

    // Ring of dots: filled up to the current value, the tip in the point colour.
    int lit = (int) Math.round(value * (DOTS - 1));
    for (int i = 0; i < DOTS; i++) {
      double angle = Math.toRadians(START - SWEEP * i / (DOTS - 1));
      double x = cx + Math.cos(angle) * ring, y = cy - Math.sin(angle) * ring;
      boolean tip = i == lit, on = i < lit;
      double r = tip ? 3.4 : 2.1;
      g.setColor(tip ? Theme.ACCENT_DEEP : on ? Theme.ACCENT : Theme.LINE);
      g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
    }

    // Soft extruded body: dark shadow below-right, light glow above-left.
    Ellipse2D face = new Ellipse2D.Double(cx - body, cy - body, body * 2, body * 2);
    for (int i = 6; i >= 1; i--) {
      g.setColor(new Color(120, 112, 100, 7));
      g.fill(new Ellipse2D.Double(cx - body + i * .7, cy - body + i * .9, body * 2, body * 2));
      g.setColor(new Color(255, 255, 255, 10));
      g.fill(new Ellipse2D.Double(cx - body - i * .7, cy - body - i * .7, body * 2, body * 2));
    }
    boolean pressed = model.getValueIsAdjusting();
    g.setPaint(new GradientPaint(
        (float) (cx - body), (float) (cy - body), pressed ? Theme.PAPER : Theme.HIGHLIGHT,
        (float) (cx + body), (float) (cy + body), pressed ? Theme.HIGHLIGHT : new Color(226, 224, 220)));
    g.fill(face);
    g.setStroke(new BasicStroke(1f));
    g.setColor(new Color(255, 255, 255, 180));
    g.draw(face);

    // Indicator groove pointing at the value.
    double angle = Math.toRadians(START - SWEEP * value);
    double inner = body * .42, outer = body * .78;
    g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(Theme.ACCENT_DEEP);
    g.draw(new Line2D.Double(cx + Math.cos(angle) * inner, cy - Math.sin(angle) * inner,
        cx + Math.cos(angle) * outer, cy - Math.sin(angle) * outer));

    if (hasFocus()) {
      g.setStroke(new BasicStroke(1.2f));
      g.setColor(Theme.ACCENT_DEEP);
      g.draw(new Ellipse2D.Double(cx - body - 3, cy - body - 3, body * 2 + 6, body * 2 + 6));
    }

    g.setFont(Theme.font(11, true));
    g.setColor(Theme.INK);
    String text = "음 세기 " + percent() + "%";
    g.drawString(text, (float) (cx - g.getFontMetrics().stringWidth(text) / 2.0), size + 14f);
    g.dispose();
  }
}
