package mmm;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import mmm.Model.*;

public class MMMSpectralPreview {
  public static void main(String[] args) throws Exception {
    SwingUtilities.invokeAndWait(()->{
      try {
        Theme.install();
        BufferedImage image=new BufferedImage(1280,1000,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=Theme.graphics(image.createGraphics());
        g.setColor(Theme.PAPER);g.fillRect(0,0,1280,1000);
        g.setFont(Theme.font(34,true));g.setColor(Theme.INK);g.drawString("악기에서 가져온 옅은 단색",46,64);
        g.setFont(Theme.font(15,false));g.setColor(Theme.MUTED);g.drawString("실제 Swing 렌더링 · 음 덩어리만 단색으로 · 선택·재생 중에도 같은 내부 색",46,99);
        String[] names={"PIANO  /  피아노","BASS  /  베이스","GUITAR  /  기타","DRUMS  /  드럼"};
        String[] words={"건반의 은회색 · #C5CDD6","차콜 바디를 밝힌 회색 · #B4B3BE","밝은 목재색 · #E4C49F","드럼 셸의 흐린 코럴 · #DBB2A9"};
        int[] programs={0,33,24,Model.DRUMS};
        for(int i=0;i<4;i++){
          int x=36+(i%2)*624,y=135+(i/2)*408;
          g.setColor(Theme.SURFACE);g.fillRoundRect(x,y,600,382,26,26);
          g.setColor(Theme.INK);g.setFont(Theme.font(21,true));g.drawString(names[i],x+28,y+43);
          g.setColor(Theme.MUTED);g.setFont(Theme.font(14,false));g.drawString(words[i],x+28,y+70);
          SoundShape.paint(g,SoundShape.contour(x+50,y+169,500,61),false,false,false,programs[i]);
          String[] states={"기본","선택","재생"};
          for(int k=0;k<3;k++){
            int sx=x+32+k*188;
            g.setFont(Theme.font(13,true));g.setColor(Theme.MUTED);g.drawString(states[k],sx,y+275);
            SoundShape.paint(g,SoundShape.contour(sx,y+314,156,19),k==1,k==2,false,programs[i]);
          }
        }
        g.dispose();ImageIO.write(image,"png",Path.of(args[0]).toFile());
      }catch(Exception e){throw new RuntimeException(e);}
    });
  }
}
