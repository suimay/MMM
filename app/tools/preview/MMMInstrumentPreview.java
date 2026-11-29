package mmm;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Actual instrument components in a fixed review layout, not a full application screenshot. */
public final class MMMInstrumentPreview {
  private static void layout(Container c) {
    c.doLayout();
    for(Component child:c.getComponents()) if(child instanceof Container nested) layout(nested);
  }
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(()->{
      try {
        Theme.install();
        BufferedImage image=new BufferedImage(1200,1100,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        g.setColor(Theme.PAPER);g.fillRect(0,0,1200,1100);
        g.setColor(Theme.INK);g.setFont(Theme.font(30,true));g.drawString("이전 악기 화면 복원",36,54);
        g.setFont(Theme.font(14,false));g.setColor(Theme.MUTED);
        g.drawString("실제 Swing 컴포넌트 렌더 · 악기 배치와 입력 영역 유지",36,84);
        JComponent[] instruments={new StringInstrument(false,n->{},n->{}),
            new StringInstrument(true,n->{},n->{}),new DrumKit(n->{},n->{})};
        int[] heights={270,270,412};int y=108;
        for(int i=0;i<instruments.length;i++) {
          JComponent component=instruments[i];component.setSize(1128,heights[i]);layout(component);
          Graphics2D cell=(Graphics2D)g.create(36,y,1128,heights[i]);component.printAll(cell);cell.dispose();
          y+=heights[i]+14;
        }
        g.dispose();ImageIO.write(image,"png",Path.of(args[0]).toFile());
      } catch(Exception e){throw new RuntimeException(e);}
    });
  }
}
