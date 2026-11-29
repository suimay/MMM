package mmm;

import java.awt.*;
import javax.swing.*;

/** Flow rows reserve their wrapped height instead of clipping controls in smaller windows. */
public final class WrapLayout extends FlowLayout {
  public WrapLayout(int horizontal, int vertical) { super(FlowLayout.LEFT,horizontal,vertical); }
  @Override public Dimension preferredLayoutSize(Container target) { return size(target); }
  @Override public Dimension minimumLayoutSize(Container target) { return size(target); }
  private Dimension size(Container target) {
    synchronized(target.getTreeLock()) {
      int width=target.getWidth();
      if(width<=0) {
        Container parent=target.getParent();
        while(parent!=null && parent.getWidth()<=0)parent=parent.getParent();
        width=parent==null?1200:Math.max(300,parent.getWidth()-60);
      }
      Insets in=target.getInsets();int available=Math.max(1,width-in.left-in.right-2*getHgap());
      int rowWidth=0,rowHeight=0,totalHeight=0,maxWidth=0;
      for(Component c:target.getComponents())if(c.isVisible()) {
        Dimension d=c.getPreferredSize();int gap=rowWidth==0?0:getHgap();
        if(rowWidth>0 && rowWidth+gap+d.width>available){
          maxWidth=Math.max(maxWidth,rowWidth);totalHeight+=rowHeight+getVgap();rowWidth=0;rowHeight=0;gap=0;
        }
        rowWidth+=gap+d.width;rowHeight=Math.max(rowHeight,d.height);
      }
      return new Dimension(Math.max(maxWidth,rowWidth)+in.left+in.right+2*getHgap(),
          totalHeight+rowHeight+in.top+in.bottom+2*getVgap());
    }
  }
}
