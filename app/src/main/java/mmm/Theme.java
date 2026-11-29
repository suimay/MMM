package mmm;

import java.awt.*;
import java.awt.geom.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.*;
import javax.swing.plaf.basic.*;
import javax.swing.text.JTextComponent;

/** Shared opaque, matte instrument surfaces. No image assets or platform-specific effects. */
public final class Theme {
  private Theme() {}
  private static final Font REGULAR = loadFont("/fonts/Pretendard-Regular.otf", Font.PLAIN);
  private static final Font BOLD = loadFont("/fonts/Pretendard-Bold.otf", Font.BOLD);
  public static final Color PAPER = new Color(246, 245, 241),
      SURFACE = new Color(255, 254, 251), INK = new Color(47, 48, 50),
      ACCENT = new Color(190, 195, 235), LINE = new Color(218, 217, 211),
      MUTED = new Color(103, 104, 106), WASH = new Color(234, 233, 227),
      GRID = new Color(232, 231, 226), HIGHLIGHT = new Color(255, 255, 255);
  /** Quiet periwinkle controls; sound shapes carry their own instrument materials. */
  public static final Color ACCENT_LIGHT = new Color(232, 235, 255), ACCENT_DEEP = new Color(91, 98, 159),
      ACCENT_INK = new Color(37, 41, 67), ACCENT_EDGE = new Color(118, 125, 178);
  /** Keep the legacy alias for selection and playhead highlights. */
  public static final Color ORANGE = ACCENT_DEEP;

  private static Font loadFont(String resource, int style) {
    try (var input = Theme.class.getResourceAsStream(resource)) {
      if (input != null) return Font.createFont(Font.TRUETYPE_FONT, input);
    } catch (Exception ignored) { }
    return new Font("Dialog", style, 14);
  }
  public static Font font(int size, boolean bold) {
    return (bold ? BOLD : REGULAR).deriveFont((float) size);
  }
  public static Graphics2D graphics(Graphics raw) {
    Graphics2D g = (Graphics2D) raw.create();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    return g;
  }

  /** Flat paper surfaces; existing bounds and spacing are shared by every caller. */
  public static void surface(Graphics2D g, int x, int y, int w, int h, int radius,
                             boolean inset, boolean dark) {
    surface(g, x, y, w, h, radius, inset, dark, false);
  }
  /** Same matte surface filled with the shared point colour. */
  public static void accentSurface(Graphics2D g, int x, int y, int w, int h, int radius, boolean inset) {
    surface(g, x, y, w, h, radius, inset, false, true);
  }
  private static void surface(Graphics2D g, int x, int y, int w, int h, int radius,
                              boolean inset, boolean dark, boolean accent) {
    Color fill = accent ? (inset ? ACCENT_LIGHT : ACCENT)
        : dark ? (inset ? MUTED : INK) : inset ? WASH : SURFACE;
    Color edge = accent ? ACCENT_EDGE : dark ? INK : LINE;
    flatSurface(g, x, y, w, h, radius, fill, edge);
  }
  private static void flatSurface(Graphics2D g, int x, int y, int w, int h, int radius,
                                  Color fill, Color edge) {
    if (w <= 1 || h <= 1) return;
    Shape face = new RoundRectangle2D.Double(x, y, w, h, radius, radius);
    g.setColor(fill);
    g.fill(face);
    g.setStroke(new BasicStroke(1f));
    g.setColor(edge);
    g.draw(face);
  }
  public static void focus(Graphics2D g, int w, int h, int radius) {
    g.setColor(INK);
    g.setStroke(new BasicStroke(1.4f));
    g.drawRoundRect(2, 2, Math.max(0,w-5), Math.max(0,h-5), radius, radius);
  }

  public static void install() {
    // Standard Basic delegates give the same controls on macOS and Windows.
    try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
    catch (Exception ignored) { }
    FontUIResource body = new FontUIResource(font(14, false));
    for (Object key : UIManager.getDefaults().keySet().toArray())
      if (key.toString().endsWith(".font")) UIManager.put(key, body);
    for (String key : new String[]{"Panel.background", "OptionPane.background", "Viewport.background",
        "CheckBox.background", "RadioButton.background", "Slider.background", "TabbedPane.background",
        "ScrollPane.background", "MenuBar.background", "Menu.background", "MenuItem.background",
        "PopupMenu.background", "ToolBar.background", "Tree.background", "List.background",
        "Button.background", "ToggleButton.background", "ComboBox.background", "Spinner.background"})
      UIManager.put(key, new ColorUIResource(PAPER));
    for (String prefix : new String[]{"Label", "Button", "ToggleButton", "CheckBox", "RadioButton",
        "TextField", "PasswordField", "TextArea", "ComboBox", "Spinner", "List", "Table", "Tree",
        "Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem", "TabbedPane"})
      UIManager.put(prefix + ".foreground", new ColorUIResource(INK));
    for (String prefix : new String[]{"TextField", "PasswordField", "TextArea", "EditorPane", "TextPane", "Table"})
      UIManager.put(prefix + ".background", new ColorUIResource(SURFACE));
    for (String prefix : new String[]{"List", "Table", "Tree", "ComboBox", "TextField", "PasswordField", "TextArea", "TextPane"}) {
      UIManager.put(prefix + ".selectionBackground", new ColorUIResource(ACCENT_LIGHT));
      UIManager.put(prefix + ".selectionForeground", new ColorUIResource(INK));
    }
    UIManager.put("control", new ColorUIResource(PAPER));
    UIManager.put("controlHighlight", new ColorUIResource(PAPER));
    UIManager.put("controlLtHighlight", new ColorUIResource(PAPER));
    UIManager.put("controlShadow", new ColorUIResource(LINE));
    UIManager.put("controlDkShadow", new ColorUIResource(MUTED));
    UIManager.put("Table.gridColor", LINE);
    UIManager.put("TableHeader.background", PAPER);
    UIManager.put("TableHeader.foreground", INK);
    UIManager.put("TabbedPane.selected", SURFACE);
    UIManager.put("TabbedPane.contentAreaColor", PAPER);
    UIManager.put("TabbedPane.selectHighlight", ACCENT_LIGHT);
    UIManager.put("TabbedPane.borderHightlightColor", LINE);
    UIManager.put("TabbedPaneUI", QuietTabsUI.class.getName());
    UIManager.put("MenuBarUI", "javax.swing.plaf.basic.BasicMenuBarUI");
    UIManager.put("TabbedPane.focus", INK);
    UIManager.put("OptionPane.okButtonText", "확인");
    UIManager.put("OptionPane.cancelButtonText", "취소");
    UIManager.put("ButtonUI", SoftButtonUI.class.getName());
    UIManager.put("ToggleButtonUI", SoftToggleUI.class.getName());
    UIManager.put("ComboBoxUI", SoftComboUI.class.getName());
    UIManager.put("TextFieldUI", SoftFieldUI.class.getName());
    UIManager.put("PasswordFieldUI", SoftPasswordUI.class.getName());
    UIManager.put("ScrollBarUI", QuietScrollUI.class.getName());
    UIManager.put("SliderUI", SoftSliderUI.class.getName());
    UIManager.put("SpinnerUI", SoftSpinnerUI.class.getName());
    UIManager.put("TextField.border", new BorderUIResource.EmptyBorderUIResource(9,12,9,12));
    UIManager.put("PasswordField.border", new BorderUIResource.EmptyBorderUIResource(9,12,9,12));
    UIManager.put("Spinner.border", new BorderUIResource.EmptyBorderUIResource(0,0,0,0));
    UIManager.put("ComboBox.border", new BorderUIResource.EmptyBorderUIResource(5,8,7,8));
    UIManager.put("CheckBox.icon", new SelectionIcon(false));
    UIManager.put("RadioButton.icon", new SelectionIcon(true));
    UIManager.put("ScrollPane.border", new BorderUIResource.EmptyBorderUIResource(1,1,1,1));
    UIManager.put("SplitPane.border", new BorderUIResource.EmptyBorderUIResource(0,0,0,0));
    UIManager.put("SplitPane.dividerSize", 8);
    UIManager.put("ScrollBar.width", 10);
    UIManager.put("ToolTip.background", SURFACE);
    UIManager.put("ToolTip.foreground", INK);
  }

  private static void configureButton(AbstractButton b) {
    b.setOpaque(false); b.setContentAreaFilled(false); b.setRolloverEnabled(true);
    b.setBorder(new EmptyBorder(9, 14, 11, 14)); b.setForeground(INK);
    b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  }
  private static void paintButton(Graphics raw, AbstractButton b) {
    Graphics2D g = graphics(raw);
    boolean primary = Boolean.TRUE.equals(b.getClientProperty("mmm.primary"));
    boolean down = b.getModel().isPressed() || b.isSelected();
    boolean hover = b.getModel().isRollover() && b.isEnabled();
    if (!b.isEnabled()) g.setComposite(AlphaComposite.SrcOver.derive(.48f));
    Color fill = primary ? (down || hover ? ACCENT_LIGHT : ACCENT)
        : b.isSelected() ? ACCENT_LIGHT : down || hover ? WASH : SURFACE;
    Color edge = primary || b.isSelected() ? ACCENT_EDGE : LINE;
    flatSurface(g, 3, 2, b.getWidth()-7, b.getHeight()-7, 18, fill, edge);
    if (b.hasFocus() && b.isFocusPainted()) focus(g,b.getWidth(),b.getHeight(),19);
    g.dispose();
  }
  public static class SoftButtonUI extends BasicButtonUI {
    public static ComponentUI createUI(JComponent c) { return new SoftButtonUI(); }
    @Override public void installUI(JComponent c) { super.installUI(c); configureButton((AbstractButton)c); }
    @Override public void paint(Graphics g,JComponent c) { paintButton(g,(AbstractButton)c); super.paint(g,c); }
    @Override protected void paintFocus(Graphics g, AbstractButton b, Rectangle v, Rectangle t, Rectangle i) { }
  }
  public static class SoftToggleUI extends BasicToggleButtonUI {
    public static ComponentUI createUI(JComponent c) { return new SoftToggleUI(); }
    @Override public void installUI(JComponent c) { super.installUI(c); configureButton((AbstractButton)c); }
    @Override public void paint(Graphics g,JComponent c) { paintButton(g,(AbstractButton)c); super.paint(g,c); }
    @Override protected void paintButtonPressed(Graphics g, AbstractButton b) { }
    @Override protected void paintFocus(Graphics g, AbstractButton b, Rectangle v, Rectangle t, Rectangle i) { }
  }
  public static class QuietTabsUI extends BasicTabbedPaneUI {
    public static ComponentUI createUI(JComponent c) { return new QuietTabsUI(); }
    @Override protected void installDefaults() {
      super.installDefaults();tabInsets=new Insets(10,16,10,16);
      contentBorderInsets=new Insets(12,0,0,0);tabAreaInsets=new Insets(0,0,0,0);
    }
    @Override protected void paintTabBackground(Graphics raw,int placement,int index,int x,int y,int w,int h,boolean selected) {
      if(selected){Graphics2D g=graphics(raw);accentSurface(g,x+2,y+2,w-5,h-5,14,true);g.dispose();}
    }
    @Override protected void paintTabBorder(Graphics g,int p,int i,int x,int y,int w,int h,boolean s) { }
    @Override protected void paintContentBorder(Graphics g,int p,int i) { }
    @Override protected void paintFocusIndicator(Graphics raw,int p,Rectangle[] r,int i,Rectangle icon,Rectangle text,boolean selected) {
      if(selected && tabPane.hasFocus()){Graphics2D g=graphics(raw);g.setColor(INK);g.drawRoundRect(r[i].x+2,r[i].y+2,r[i].width-5,r[i].height-5,14,14);g.dispose();}
    }
  }
  public static class SoftFieldUI extends BasicTextFieldUI {
    public static ComponentUI createUI(JComponent c) { return new SoftFieldUI(); }
    @Override protected void paintBackground(Graphics raw) { fieldBackground(raw,getComponent()); }
  }
  public static class SoftPasswordUI extends BasicPasswordFieldUI {
    public static ComponentUI createUI(JComponent c) { return new SoftPasswordUI(); }
    @Override protected void paintBackground(Graphics raw) { fieldBackground(raw,getComponent()); }
  }
  private static void fieldBackground(Graphics raw,JTextComponent c) {
    Graphics2D g=graphics(raw);g.setColor(PAPER);g.fillRect(0,0,c.getWidth(),c.getHeight());
    surface(g,2,2,c.getWidth()-5,c.getHeight()-5,14,true,false);
    if(c.hasFocus())focus(g,c.getWidth(),c.getHeight(),14);g.dispose();
  }
  public static class SoftComboUI extends BasicComboBoxUI {
    public static ComponentUI createUI(JComponent c) { return new SoftComboUI(); }
    @Override protected JButton createArrowButton() {
      return arrowButton(false);
    }
    @Override public void paint(Graphics raw,JComponent c) {
      Graphics2D g=graphics(raw);surface(g,2,2,c.getWidth()-6,c.getHeight()-7,16,false,false);
      if(comboBox.hasFocus())focus(g,c.getWidth(),c.getHeight(),16);g.dispose();super.paint(raw,c);
    }
    @Override public void paintCurrentValueBackground(Graphics g,Rectangle b,boolean focus) { }
  }
  public static class SoftSpinnerUI extends BasicSpinnerUI {
    public static ComponentUI createUI(JComponent c) { return new SoftSpinnerUI(); }
    @Override protected Component createNextButton() {
      JButton b=arrowButton(true);installNextButtonListeners(b);return b;
    }
    @Override protected Component createPreviousButton() {
      JButton b=arrowButton(false);installPreviousButtonListeners(b);return b;
    }

  }
  /** Painted chevrons avoid relying on symbol coverage in the bundled Korean font. */
  private static JButton arrowButton(boolean up) {
    JButton b = new JButton() {
      @Override protected void paintComponent(Graphics raw) {
        Graphics2D g=graphics(raw);
        g.setColor(isEnabled()?INK:LINE);
        g.setStroke(new BasicStroke(1.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        int x=getWidth()/2,y=getHeight()/2,d=up?-2:2;
        g.drawLine(x-3,y-d/2,x,y+d/2);
        g.drawLine(x,y+d/2,x+3,y-d/2);g.dispose();
      }
    };
    b.setUI(new BasicButtonUI());b.setOpaque(false);b.setContentAreaFilled(false);
    b.setBorder(new EmptyBorder(0,5,0,5));b.setPreferredSize(new Dimension(20,12));
    return b;
  }
  private static final class SelectionIcon implements Icon, UIResource {
    private final boolean radio;
    SelectionIcon(boolean radio){this.radio=radio;}
    public int getIconWidth(){return 22;} public int getIconHeight(){return 22;}
    public void paintIcon(Component c,Graphics raw,int x,int y){
      Graphics2D g=graphics(raw);boolean selected=((AbstractButton)c).isSelected();
      if(selected)accentSurface(g,x+2,y+2,16,16,radio?16:6,true);
      else surface(g,x+2,y+2,16,16,radio?16:6,false,false);
      if(selected){
        g.setColor(c.isEnabled()?INK:MUTED);g.setStroke(new BasicStroke(2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        if(radio)g.fillOval(x+7,y+7,6,6);else{g.drawLine(x+6,y+10,x+9,y+13);g.drawLine(x+9,y+13,x+15,y+7);}
      }
      if(c.hasFocus()){g.setColor(INK);g.drawRoundRect(x,y,20,20,radio?20:6,radio?20:6);}g.dispose();
    }
  }
  public static class QuietScrollUI extends BasicScrollBarUI {
    public static ComponentUI createUI(JComponent c){return new QuietScrollUI();}
    @Override protected JButton createDecreaseButton(int orientation){return noArrow();}
    @Override protected JButton createIncreaseButton(int orientation){return noArrow();}
    private JButton noArrow(){JButton b=new JButton();b.setPreferredSize(new Dimension(0,0));return b;}
    @Override protected void paintTrack(Graphics g,JComponent c,Rectangle r){g.setColor(PAPER);g.fillRect(r.x,r.y,r.width,r.height);}
    @Override protected void paintThumb(Graphics raw,JComponent c,Rectangle r){Graphics2D g=graphics(raw);g.setColor(LINE.darker());g.fillRoundRect(r.x+2,r.y+2,Math.max(3,r.width-4),Math.max(3,r.height-4),6,6);g.dispose();}
  }
  public static class SoftSliderUI extends BasicSliderUI {
    public SoftSliderUI(JSlider s){super(s);}
    public static ComponentUI createUI(JComponent c){return new SoftSliderUI((JSlider)c);}
    @Override protected Dimension getThumbSize(){return new Dimension(18,20);}
    @Override public void paintTrack(Graphics raw){
      Graphics2D g=graphics(raw);
      if(slider.getOrientation()==SwingConstants.HORIZONTAL){
        int y=trackRect.y+trackRect.height/2-2;
        g.setColor(LINE);g.fillRoundRect(trackRect.x,y,trackRect.width,5,5,5);
        g.setColor(ACCENT_DEEP);int value=xPositionForValue(slider.getValue());
        int start=slider.getInverted()?value:trackRect.x;
        int end=slider.getInverted()?trackRect.x+trackRect.width:value;
        g.fillRoundRect(start,y,Math.max(0,end-start),3,3,3);
      }else{g.setColor(LINE);g.fillRoundRect(trackRect.x+trackRect.width/2-2,trackRect.y,4,trackRect.height,4,4);}
      g.dispose();
    }
    @Override public void paintThumb(Graphics raw){Graphics2D g=graphics(raw);surface(g,thumbRect.x+2,thumbRect.y+2,14,14,14,slider.getValueIsAdjusting(),false);g.dispose();}
    @Override public void paintFocus(Graphics raw){Graphics2D g=graphics(raw);focus(g,slider.getWidth(),slider.getHeight(),8);g.dispose();}
  }

  public static JPanel row(Component... components) {
    JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,8,5));p.setOpaque(false);
    for(Component c:components)p.add(c);return p;
  }
  public static JPanel column(){JPanel p=new JPanel();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));return p;}
  public static JLabel label(String text,int size){JLabel l=new JLabel(text);l.setFont(font(size,true));l.setForeground(INK);return l;}
  public static JLabel muted(String text){JLabel l=new JLabel(text);l.setForeground(MUTED);l.setFont(font(12,false));return l;}
  public static JButton button(String text,Runnable action){return makeButton(text,action,false);}
  public static JButton secondary(String text,Runnable action){return makeButton(text,action,false);}
  public static JButton primary(String text,Runnable action){return makeButton(text,action,true);}
  public static JButton dark(String text,Runnable action){return makeButton(text,action,true);}
  private static JButton makeButton(String text,Runnable action,boolean primary){
    JButton b=new JButton(text);b.putClientProperty("mmm.primary",primary);
    b.setForeground(primary?ACCENT_INK:INK);b.setFont(font(14,primary));b.addActionListener(e->action.run());return b;
  }
  public static JPanel card(LayoutManager layout){
    return new JPanel(layout){
      {setOpaque(false);setBorder(new EmptyBorder(17,19,19,19));}
      @Override protected void paintComponent(Graphics raw){Graphics2D g=graphics(raw);surface(g,3,2,getWidth()-8,getHeight()-9,22,false,false);g.dispose();super.paintComponent(raw);}
    };
  }
  public static JPanel page(String id,String title,String subtitle){
    JPanel p=new JPanel(new BorderLayout(16,20));p.setBorder(new EmptyBorder(24,30,22,30));
    p.putClientProperty("screenId",id);p.getAccessibleContext().setAccessibleDescription(id);
    JPanel heading=column();heading.add(label(title,25));heading.add(Box.createVerticalStrut(5));heading.add(muted(subtitle));
    p.add(heading,BorderLayout.NORTH);return p;
  }
  public static void slider(JSlider slider){slider.setOpaque(false);slider.setUI(new SoftSliderUI(slider));}
  /** Generic layout panels let one continuous material show through. Custom canvases still paint. */
  public static void prepare(Component c){
    if(c.getClass()==JPanel.class)((JPanel)c).setOpaque(false);
    if(c instanceof JScrollPane s){s.setOpaque(false);s.getViewport().setOpaque(false);}
    if(c instanceof Container parent)for(Component child:parent.getComponents())prepare(child);
  }
}
