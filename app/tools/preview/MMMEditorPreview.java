package mmm;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import mmm.Model.*;

/** Review image rendered by the app's actual Swing painters; not a full app screenshot. */
public class MMMEditorPreview {
  static void layout(Container c) { c.doLayout(); for(Component child:c.getComponents()) if(child instanceof Container x) layout(x); }
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      try {
        Theme.install();
        int program=args.length>2?Integer.parseInt(args[2]):0;
        JPanel page=new JPanel(new BorderLayout(24,24));
        page.setBorder(BorderFactory.createEmptyBorder(30,34,30,34));page.setBackground(Theme.PAPER);
        JPanel head=Theme.column();head.add(Theme.label(args[1],28));head.add(Box.createVerticalStrut(8));
        head.add(Theme.muted("실제 Swing 컴포넌트 렌더 · 배치와 음 데이터는 비교용으로 동일하게 구성"));
        page.add(head,BorderLayout.NORTH);
        JPanel center=new JPanel(new BorderLayout(16,20));center.setOpaque(false);
        var notes=List.of(new NoteEvent(0,480,60,90),new NoteEvent(600,480,64,90),new NoteEvent(1200,600,67,100));
        NoteCanvas canvas=new NoteCanvas(()->notes,true,(i,n)->{},i->{});canvas.selected=0;canvas.playhead=800;canvas.programSource=()->program;
        center.add(canvas,BorderLayout.CENTER);
        JPanel states=new JPanel(new GridLayout(1,3,20,0));states.setOpaque(false);states.setPreferredSize(new Dimension(800,140));
        String[] labels={"기본 음","선택한 음","재생 중인 음"};
        for(int i=0;i<3;i++) { final int state=i;JPanel card=new JPanel(){
          protected void paintComponent(Graphics raw){super.paintComponent(raw);Graphics2D g=Theme.graphics(raw);
            g.setFont(Theme.font(15,true));g.setColor(Theme.INK);g.drawString(labels[state],20,24);
            SoundShape.paint(g,SoundShape.contour(20,77,getWidth()-40,22),state==1,state==2,false,program);g.dispose();}
        };card.setOpaque(false);states.add(card);}
        center.add(states,BorderLayout.SOUTH);page.add(center,BorderLayout.CENTER);
        JPanel controls=Theme.column();controls.setPreferredSize(new Dimension(205,400));
        controls.add(Theme.label("주요 조작",18));controls.add(Box.createVerticalStrut(18));
        controls.add(Theme.primary("하루 저장",()->{}));controls.add(Box.createVerticalStrut(16));
        controls.add(Theme.button("처음 소리와 비교",()->{}));controls.add(Box.createVerticalStrut(24));
        controls.add(new VolumeKnob(new DefaultBoundedRangeModel(90,0,1,127),90));
        controls.add(Box.createVerticalStrut(16));controls.add(Theme.label("음 길이",14));
        JSlider slider=new JSlider(1,16,9);Theme.slider(slider);controls.add(slider);
        page.add(controls,BorderLayout.EAST);
        page.setSize(1180,660);layout(page);
        BufferedImage image=new BufferedImage(1180,660,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();page.printAll(g);g.dispose();
        ImageIO.write(image,"png",Path.of(args[0]).toFile());
      }catch(Exception e){throw new RuntimeException(e);}
    });
  }
}
