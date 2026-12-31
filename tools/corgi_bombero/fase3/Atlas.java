import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

// Empaquetador de celdas. La misma transformación de cámara se aplica a los anclajes.
class Atlas {
    static final File ROOT = new File("docs/companion/corgi-bombero");
    static final File OUT = new File(ROOT,"fase-3");
    static final Map<String,BufferedImage> art = new HashMap<>();
    static String age;
    static boolean baby;
    static PrintWriter report;
    static BufferedImage sheet;
    static int base, cols;
    static String name;

    static void start(String key, int w, int h, int baseline) {
        name=key; cols=w; base=baseline;
        sheet=new BufferedImage(256*w,256*h,BufferedImage.TYPE_INT_ARGB_PRE);
    }
    static void finish() throws IOException {
        ImageIO.write(sheet,"PNG",new File(OUT,name+"-"+age+".png"));
    }
    static Rectangle box(BufferedImage im,int threshold) {
        int l=im.getWidth(),r=-1,t=im.getHeight(),b=-1;
        for(int y=0;y<im.getHeight();y++) for(int x=0;x<im.getWidth();x++) {
            if((im.getRGB(x,y)>>>24)<threshold) continue;
            l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
        }
        if(l>r)throw new IllegalStateException("empty");
        return new Rectangle(l,t,r+1-l,b+1-t);
    }
    static BufferedImage source(String key,int index) throws IOException {
        String path = switch(key) {
            case "base" -> "poses-rescate-"+age;
            case "gestos","marcha-d","marcha-i","giro-i","reposo-d" -> "fase-2/arte/"+age+"-"+key;
            case "frente","reverso" -> "fase-2/arte/"+key;
            default -> "fase-3/arte/"+age+"-"+key;
        };
        if(!art.containsKey(path)) art.put(path, ImageIO.read(new File(ROOT,path+".png")));
        var img=art.get(path);
        int n=(key.startsWith("marcha")||key.equals("frente")||key.equals("reverso"))?2:3;
        int s=img.getWidth()/n, x=index%n*s,y=index/n*s;
        int w=s,h=s;
        if(key.equals("reverso")) w=665;
        // La cola de la voltereta invade el hueco, no cortar en el centro de la cola.
        if(key.equals("mimos") && !baby && index==7) w=375;
        if(key.equals("mimos") && !baby && index==8) {x=793;w=461;}
        if(key.startsWith("salto")&& index>=6){ y=816; h=438;}
        if(key.startsWith("salto")&& index>=3&&index<6)h=398;
        var cell=img.getSubimage(x,y,w,h);
        var b=box(cell,32);
        if(b.x==0||b.y==0||b.x+b.width==w||b.y+b.height==h) throw new IllegalStateException(path+" "+index+" "+b);
        return cell;
    }

    // Los puntos indicados son coordenadas nativas de la ilustración, antes del ajuste de cámara.
    static void put(int slot,String bank,int index,double scale,double... points) throws IOException {
        var src=source(bank,index);
        var b=box(src,96);
        double cx=b.getCenterX(),bottom=b.y+b.height;
        scale=Math.min(scale,Math.min((base-14.)/b.height,224./b.width));
        double dx=128-cx*scale;
        if(points.length>=7) dx=Math.max(11-b.x*scale,Math.min(245-(b.x+b.width)*scale,points[6]-points[0]*scale));
        double dy=base-bottom*scale;
        var dst=sheet.getSubimage(slot%cols*256,slot/cols*256,256,256);
        var g=dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.translate(dx,dy);g.scale(scale,scale);
        g.drawImage(src,0,0,null);
        g.dispose();
        var area=box(dst,16);
        int margin=Math.min(Math.min(area.x,256-area.x-area.width),Math.min(area.y,256-area.y-area.height));
        if(margin<6) throw new IllegalArgumentException(age+name+slot+" "+area);
        for(int i=0;i<256;i++) {
            for(int pixel:new int[]{dst.getRGB(0,i),dst.getRGB(255,i),dst.getRGB(i,0),dst.getRGB(i,255)}) {
                if((pixel>>>24)>2) throw new IllegalStateException("Residuo en el borde "+age+name+slot);
            }
        }
        report.printf("%s,%s,%d,%s,%d,%d,%d,%d,%d,%d,%d",age,name,slot,bank,index,area.x,area.y,area.width,area.height,margin,base);
        for(int i=0;i<6;i+=2){
            double x=points.length>=i+2&&points[i]!=0?points[i]:cx;
            double y=points.length>=i+2&&points[i+1]!=0?points[i+1]:b.getCenterY();
            report.printf(Locale.ROOT,",%.2f,%.2f",dx+x*scale,dy+y*scale);
        }
        report.println();
    }
    static void motion() throws IOException {
        start("movimiento",4,6,247);
        double standing=baby?.478:.466;
        put(0,"base",0,standing,baby?344:356,baby?285:281,0,0,0,0,baby?174:184,0);
        put(1,"salto",1,.49);
        put(2,"gestos",2,baby?.462:.446,baby?370:358,baby?342:374,0,0,0,0,baby?179:187,0);
        put(3,"gestos",3,baby?.419:.448,baby?378:374,baby?385:376,0,0,0,0,baby?178:188,0);
        put(4,"cuidados",8,.477);
        put(5,"salto",6,.48);
        put(6,"reposo-d",6,.557);
        put(7,"reposo-d",7,.557);
        put(8,"mimos",8,.49);
        put(9,"salto",2,.49);
        int[][] mouth=baby?new int[][]{{454,311},{440,310},{458,313},{442,312}}:
                          new int[][]{{501,305},{461,305},{505,279},{462,279}};
        for(int i=0;i<4;i++)put(10+i,"marcha-d",i,baby?.42:.501,mouth[i][0],mouth[i][1],0,0,0,0,baby?186:203,0);
        put(14,"base",0,standing);
        for(int i=0;i<5;i++)put(15+i,"reposo-d",i,.48);
        put(20,"base",1,standing,baby?313:299,baby?302:289,0,0,0,0,baby?160:166,0);
        put(21,"frente",baby?2:0,baby?.331:.313,baby?405:394,baby?301:320,0,0,0,0,baby?144:146,0);
        put(22,"base",2,standing,baby?260:224,baby?296:283,0,0,0,0,128,0);
        finish();
        // Costado opuesto de la búsqueda. M21 está dibujado hacia la izquierda.
        start("opuesto",3,3,247);
        put(0,"giro-i",0,standing,baby?344:356,baby?285:281,0,0,0,0,baby?174:184);
        put(1,"reverso",baby?2:0,baby?.310:.304,baby?494:530,baby?419:428,0,0,0,0,baby?179:187);
        put(2,"gestos",4,baby?.419:.448,baby?378:366,baby?385:376,0,0,0,0,baby?178:188);
        for(int i=0;i<4;i++)put(3+i,"marcha-i",i,baby?.42:.501,mouth[i][0],mouth[i][1],0,0,0,0,baby?186:203);
        put(7,"giro-i",1,standing,baby?313:299,baby?302:289,0,0,0,0,baby?160:166);
        put(8,"frente",baby?3:1,baby?.331:.313,baby?242:252,baby?302:320,0,0,0,0,baby?112:110);
        finish();
    }
    static void care() throws IOException {
        start("cuidados",4,6,238);
        int[][] mouths=baby?new int[][]{{277,346},{300,237},{284,196},{300,190},{278,255},{287,177},{236,143},{280,182}}:
                            new int[][]{{309,341},{329,267},{331,219},{329,184},{313,247},{309,156},{257,143},{286,181}};
        for(int i=0;i<8;i++){
            int[] p=mouths[i];
            put(i<4?i:16+i,"cuidados",i,baby?.601:.593,p[0],p[1],p[0]-35,p[1]-103,181,244);
        }
        put(4,"gestos",3,.53,baby?378:374,baby?385:376,285,182,193,298);
        put(5,"gestos",2,.526,baby?370:358,baby?342:374,280,188,193,280);
        put(6,"base",0,.555,baby?344:356,baby?285:281,281,140,188,328);
        put(7,"salto",7,.552,baby?280:291,baby?190:198,220,75,191,276);
        int[][] heads=baby?new int[][]{{211,84},{225,95},{216,83},{187,80}}:
                           new int[][]{{238,86},{220,96},{229,88},{202,82}};
        for(int i=0;i<4;i++){
            put(8+i,"mimos",i,.571,285,175,heads[i][0],heads[i][1],187,278);
            put(12+i,"mimos",4+i,baby?.594:.57,310,193,257,100,baby?140:132,(i==1?258:238));
            put(16+i,"reposo-d",5+i,.49,303,223,235,121,174,265);
        }
        finish();
        for(String side:new String[]{"salto","salto-i"}){
            start(side,3,3,238);
            for(int i=0;i<9;i++) put(i,side,i,baby?.497:.484);
            finish();
        }
    }
    public static void main(String[] args) throws Exception {
        try(var writer=new PrintWriter(new File(OUT,"medidas.csv"))){
            report=writer;
            report.println("etapa,banco,celda,origen,indice,x,y,ancho,alto,margen,suelo,bocaX,bocaY,cabezaX,cabezaY,cuerpoX,cuerpoY");
            for(String a:new String[]{"bebe","adulto"}) {
                age=a; baby=age.equals("bebe");motion();care();art.clear();
            }
        }
    }
}
