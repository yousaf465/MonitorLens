package pk.yousaf.monitorlens;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.Arrays;
public class Check{
 public static void main(String[] args)throws Exception{
  for(int n=0;n<3;n++){
   int[] flat=new int[765];Arrays.fill(flat,0xff4f8095);
   Filter.apply(flat,17,45,n);
   for(int p:flat)if(p!=0xff4f8095)throw new AssertionError();
   int[] grid=new int[10000];
   for(int i=0;i<grid.length;i++)grid[i]=(i+i/100)%2==0?-1:0xff000000;
   Filter.apply(grid,100,100,n);
   int diff=Math.abs(Filter.lum(grid[5050])-Filter.lum(grid[5051]));
   System.out.println("Level "+n+" checkerboard contrast "+diff);
   if(n==0?diff!=255:diff>30)throw new AssertionError();
  }
  int w=1200,h=280;
  BufferedImage img=new BufferedImage(w,h,1);Graphics2D g=img.createGraphics();
  g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",1,64));g.drawString("MonitorLens 12345",64,150);g.dispose();
  int[] a=img.getRGB(0,0,w,h,null,0,w);
  for(int i=0;i<a.length;i++)a[i]=(a[i]&255)>128?0xffeeeeee:(i%3==0?0xff393039:0xff101020);
  Filter.apply(a,w,h,1);Filter.forText(a);img.setRGB(0,0,w,h,a,0,w);ImageIO.write(img,"png",new File("sample.png"));
 }
}
