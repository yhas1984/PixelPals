import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Ensayo de cámaras de cuidado. Coordenadas de la boca en las ilustraciones de origen. */
class Cuidados {
    static final File dir=new File("docs/companion/bloop-ilusionista/fase3");
    static final int C=362,S=256;
    static final int[][] mx={
        {222,595,926,1266,227,595,929,1293,214,571,940,1292,
         208,546,898,1256,195,555,893,1241,206,553,899,1258},
        {186,537,897,1259,182,537,898,1248,167,526,884,1250,
         171,531,889,1249,163,522,872,1222,169,526,883,1248}};
    static final int[][] my={
        {192,166,176,185,531,519,518,513,888,894,890,899,
         188,190,179,187,552,557,577,591,899,903,900,908},
        {122,111,110,118,481,470,469,467,831,839,831,836,
         122,119,118,123,480,484,516,520,839,840,840,842}};
    // El eje de la cabeza evita que el vuelo de la capa desplace la boca.
    static final int[][] axis={
        {203,557,911,1260,200,563,918,1278,201,556,911,1274,
         202,548,899,1250,197,545,885,1240,202,548,899,1250},
        {173,514,877,1236,173,517,881,1236,154,510,866,1230,
         159,519,865,1236,156,500,871,1224,157,512,876,1234}};
    static void require(boolean b,String m){if(!b)throw new IllegalStateException(m);}
    static Rectangle box(BufferedImage img){
        var r=new Rectangle(-1,-1);
        for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++)
            if((img.getRGB(x,y)>>>24)>0)r.add(new Rectangle(x,y,1,1));
        require(!r.isEmpty(),"Celda vacía");
        return r;
    }
    static BufferedImage extract(BufferedImage src,int i){
        var out=new BufferedImage(C,C,BufferedImage.TYPE_INT_ARGB_PRE);
        int[] rgb=src.getRGB(i%4*C,i%12/4*C,C,C,null,0,C);
        int[] queue=new int[rgb.length];
        boolean[] seen=new boolean[rgb.length];
        int bodies=0;
        for(int p=0;p<rgb.length;p++){
            if(seen[p]||(rgb[p]>>>24)<125)continue;
            int n=1;
            queue[0]=p;seen[p]=true;
            for(int q=0;q<n;q++){
                int x=queue[q]%C,y=queue[q]/C;
                for(int v=max(0,y-1);v<=min(C-1,y+1);v++)for(int u=max(0,x-1);u<=min(C-1,x+1);u++){
                    int k=v*C+u;
                    if(!seen[k]&&(rgb[k]>>>24)>=125){seen[k]=true;queue[n++]=k;}
                }
            }
            if(n<1000)continue;
            require(n>16000,"Pieza aislada "+i);
            bodies++;
            for(int q=0;q<n;q++){
                int x=queue[q]%C,y=queue[q]/C;
                require(min(min(x,y),min(C-1-x,C-1-y))>=1,"Borde de la fuente "+i);
                for(int v=y-1;v<=y+1;v++)for(int u=x-1;u<=x+1;u++)
                    if((rgb[v*C+u]>>>24)>22)out.setRGB(u,v,rgb[v*C+u]);
            }
        }
        require(bodies==1,"Silueta incompleta "+i);
        return out;
    }
    public static void main(String[] args)throws Exception{
        var csv=new StringBuilder("etapa,pose,ancho,alto,margen,base,bocaX,bocaY,cabezaX,cabezaY,cuerpoX,cuerpoY\n");
        for(int j=0;j<2;j++){
            String age=j==0?"bebe":"adulto";
            var sheet=new BufferedImage(4*S,6*S,BufferedImage.TYPE_INT_ARGB_PRE);
            var board=sheet.createGraphics();
            BufferedImage src=null;
            for(int i=0;i<24;i++){
                if(i%12==0)src=ImageIO.read(new File(dir,"fuentes/"+age+"-"+i/12+".png"));
                require(src.getWidth()==4*C&&src.getHeight()==3*C,"Dimensiones");
                var image=extract(src,i);
                var raw=box(image);
                double scale=j==0?.62:.59;
                double center=j==0?128:111;
                double dx=center-(axis[j][i]%C)*scale,dy=238-raw.getMaxY()*scale;
                var cell=new BufferedImage(S,S,BufferedImage.TYPE_INT_ARGB_PRE);
                var g=cell.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.translate(dx,dy);g.scale(scale,scale);g.drawImage(image,0,0,null);g.dispose();
                var b=box(cell);
                int gap=min(min(b.x,b.y),S-max(b.x+b.width,b.y+b.height));
                require(gap>=16 && abs(b.getMaxY()-238)<=1,age+" "+i+" "+b);
                int x=(int)round(mx[j][i]%C*scale+dx),y=(int)round(my[j][i]%C*scale+dy);
                require((cell.getRGB(x,y)>>>24)>200,"Boca "+i);
                int hx=(int)center+(j==0?13:5),hy=y-(j==0?58:24);
                int bx=(int)center,by=min(207,y+(j==0?42:66));
                if(i>=8&&i<16)require((cell.getRGB(hx,hy)>>>24)>100 && (cell.getRGB(bx,by)>>>24)>100,"Contacto "+age+"/"+i);
                board.drawImage(cell,i%4*S,i/4*S,null);
                csv.append(String.format("%s,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",age,i,b.width,b.height,gap,b.y+b.height,x,y,hx,hy,bx,by));
            }
            board.dispose();
            ImageIO.write(sheet,"png",new File(dir,"cuidados-"+age+".png"));
        }
        Files.writeString(new File(dir,"medidas.csv").toPath(),csv);
    }
}
