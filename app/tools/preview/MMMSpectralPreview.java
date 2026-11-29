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
        g.setColor(new Color(247,247,245));g.fillRect(0,0,1280,1000);
        g.setFont(Theme.font(34,true));g.setColor(Theme.INK);g.drawString("음마다 다른 빛과 질감",46,64);
        g.setFont(Theme.font(15,false));g.setColor(Theme.MUTED);g.drawString("실제 Swing 렌더링 · 동일한 음 길이와 윤곽, 악기에 따라 달라지는 내부 색층",46,99);
        String[] names={"PIANO  /  피아노","BASS  /  베이스","GUITAR  /  기타","DRUMS  /  드럼"};
        String[] words={"오팔 · 푸른빛 · 라일락","벨벳 · 잉크 블루 · 보랏빛","살구 · 코랄 · 핑크 리본","버터 옐로 · 코랄 · 빛의 점"};
        int[] programs={0,33,24,Model.DRUMS};
        for(int i=0;i<4;i++){
          int x=36+(i%2)*624,y=135+(i/2)*408;
          g.setColor(new Color(255,255,254));g.fillRoundRect(x,y,600,382,26,26);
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
