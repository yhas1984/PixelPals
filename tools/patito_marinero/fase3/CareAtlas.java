import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Assemble full-costume animation banks without writing in app/src. */
class CareAtlas {
    static final File DIR = new File("docs/companion/patito-marinero/fase3");
    static final String[] AGE = {"bebe","adulto"};
    static final int S = 256;
    static BufferedImage blank(int w,int h) { return new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB); }
    static Graphics2D graphics(BufferedImage canvas) {
        Graphics2D g=canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }
    static void check(boolean ok,String message) { if(!ok) throw new IllegalStateException(message); }
    static Rectangle bounds(BufferedImage image,int threshold) {
        Rectangle r=new Rectangle(-1,-1);
        for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++)
            if((image.getRGB(x,y)>>>24)>threshold) r.add(new Rectangle(x,y,1,1));
        check(!r.isEmpty(),"Celda vacía");
        return r;
    }
    // Keep only the connected character, without stray particles.
    static BufferedImage extract(BufferedImage src) {
        int w=src.getWidth(),h=src.getHeight();
        var out=blank(w,h);
        boolean[] seen=new boolean[w*h];
        int[] queue=new int[w*h];
        for(int p=0;p<seen.length;p++) seen[p]=(src.getRGB(p%w,p/w)>>>24)<=12;
        for(int p=0;p<seen.length;p++) if(!seen[p]) {
            int length=1;
            queue[0]=p; seen[p]=true;
            for(int q=0;q<length;q++) {
                int x=queue[q]%w,y=queue[q]/w;
                for(int v=max(0,y-1);v<=min(h-1,y+1);v++) for(int u=max(0,x-1);u<=min(w-1,x+1);u++) {
                    int n=v*w+u;
                    if(!seen[n]) { seen[n]=true; queue[length++]=n; }
                }
            }
            if(length<w*h/10) continue;
            for(int q=0;q<length;q++) {
                int x=queue[q]%w,y=queue[q]/w;
                check(x>0 && x<w-1 && y>0 && y<h-1,"El dibujo toca el corte de origen");
                out.setRGB(x,y,src.getRGB(x,y));
            }
        }
        Rectangle r=bounds(out,0);
        return out.getSubimage(r.x,r.y,r.width,r.height);
    }
    static final int[][] HEIGHT = {
        {201,182,222,222,203,209,221,204,222,218,216,222,222,218,211,222,0,0,0,0,218,222,222,222},
        {165,190,190,190,136,172,196,190,190,182,182,190,190,186,174,190,0,0,0,0,174,174,190,190}
    };
    static final int[][] SHIFT = {
        {19,20,1,1,17,0,3,0,1,1,1,1,1,1,4,1,0,0,0,0,0,1,1,1},
        {18,1,1,1,18,0,0,0,1,1,0,1,1,1,4,1,0,0,0,0,1,1,1,1}
    };

    static void render(int age, PrintWriter report) throws IOException {
        String name=AGE[age];
        var prior=ImageIO.read(new File(DIR,"../fase2/atlas-"+name+".png"));
        var motion=prior.getSubimage(0,0,4*S,4*S);
        var care=blank(4*S,6*S);
        var g=graphics(care);
        g.setComposite(AlphaComposite.Src);
        g.drawImage(prior.getSubimage(0,4*S,4*S,S),0,4*S,null);
        for(int bank=0;bank<3;bank++){
            String file=(bank==2?"salud":name)+"-"+bank+".png";
            var sheet=ImageIO.read(new File(DIR,"fuentes/"+file));
            for(int i=0;i<(bank==2?4:8);i++){
                int id=bank==2?20+i:bank*8+i;
                int col=i%4,row=bank==2?age:i/4;
                int left=col*sheet.getWidth()/4,top=row*sheet.getHeight()/2;
                var sprite=extract(sheet.getSubimage(left,top,(col+1)*sheet.getWidth()/4-left,sheet.getHeight()/2));
                int h=HEIGHT[age][id],w=round(sprite.getWidth()*(float)h/sprite.getHeight());
                int x=(S-w)/2+SHIFT[age][id],y=238-h;
                check(min(x,S-x-w)>=16 && y>=16,name+" C"+id+" x="+x+" w="+w);
                g.drawImage(sprite,col*S+x,id/4*S+y,w,h,null);
            }
        }
        g.dispose();
        for(int i=0;i<40;i++){
            int n=i<16?i:i-16;
            int x=n%4*S,y=n/4*S;
            var cell=(i<16?motion:care).getSubimage(x,y,S,S);
            var r=bounds(cell,0);
            int pad=min(min(r.x,r.y),min(S-r.x-r.width,S-r.y-r.height));
            check(pad>=(i<16?4:16),name+" crop "+i);
            if(i<16 || n>=16 && n<20){
                for(int v=0;v<S;v++) for(int u=0;u<S;u++)
                    check(cell.getRGB(u,v)==prior.getRGB(x+u,y+v),"Mismatch with phase 2");
            }
            report.printf("%s,%s%d,%d,%d,%d,%d,%d,%d%n",name,i<16?"M":"C",n,r.x,r.y,r.width,r.height,pad,r.y+r.height);
        }
        ImageIO.write(motion,"png",new File(DIR,"movimiento-"+name+".png"));
        ImageIO.write(care,"png",new File(DIR,"cuidados-"+name+".png"));
    }
    public static void main(String[] args) throws IOException {
        try(var report=new PrintWriter(new File(DIR,"medidas.csv"))){
            report.println("etapa,pose,x,y,ancho,alto,margen,base");
            for(int age=0;age<2;age++) render(age,report);
        }
    }
}
