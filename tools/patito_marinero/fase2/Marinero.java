import com.pixelpals.app.core.domain.PetType;
import com.pixelpals.app.core.stage.PetStage;
import com.pixelpals.app.core.motion.DuckHop;
import com.pixelpals.app.core.motion.DuckGait;
import com.pixelpals.app.core.motion.PetArtworkScale;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Hoja de ensayo a escala de la cámara original. Solo escribe en docs y build. */
class Marinero {
    static final File DIR = new File("docs/companion/patito-marinero/fase2");
    static final File QA = new File("build/patito-marinero/fase2");
    static final String[] AGE = {"bebe","adulto"};
    static final int S = 256;
    static final BufferedImage[][] poses = new BufferedImage[2][20];
    static final StringBuilder measurements = new StringBuilder("etapa,pose,x,y,ancho,alto,margen,base,bordadoX,bordadoY,alturaEscritorio,alturaInicio\n");
    static BufferedImage blank(int w,int h) { return new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE); }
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
    // Elimina el ruido de alfa del generador. Conserva también gotas separadas en el nado.
    static BufferedImage extract(BufferedImage src,boolean water) {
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
            if(length<(water?18:100)) continue;
            for(int q=0;q<length;q++) {
                int x=queue[q]%w,y=queue[q]/w;
                check(x>0 && x<w-1 && y>0 && y<h-1,"El dibujo toca el corte de origen");
                out.setRGB(x,y,src.getRGB(x,y));
            }
        }
        Rectangle r=bounds(out,0);
        return out.getSubimage(r.x,r.y,r.width,r.height);
    }
    static void load(int stage,String name,int cols,int... order) throws IOException {
        var sheet=ImageIO.read(new File(DIR,"fuentes/"+name+"-"+AGE[stage]+".png"));
        int[] cuts=new int[cols+1];
        for(int i=0;i<=cols;i++) cuts[i]=sheet.getWidth()*i/cols;
        if(stage==0 && cols==4) cuts[3]=1290; // entre la última onda y las gotas del chapuzón
        for(int n=0;n<order.length;n++) {
            int c=n%cols, r=n/cols, id=order[n];
            var source=extract(sheet.getSubimage(cuts[c],sheet.getHeight()*r/2,
                cuts[c+1]-cuts[c],sheet.getHeight()/2), id<4);
            register(stage,id,source);
        }
    }
    // Alturas de diseño en unidades de cámara. No se escala el cuerpo durante la reproducción.
    static final int[][] HEIGHT = {
        {193,177,170,160,225,225,222,215,222,215,222,222,222,222,222,222,205,163,142,139},
        {165,158,150,129,207,197,196,182,190,204,190,190,190,190,190,190,173,140,118,116}
    };
    static int base(int age) {return age==0?239:235;}
    static PetStage stage(int j) {return j==0?PetStage.BABY:PetStage.ADULT;}
    static float gaitSize(int j) {return 240*PetArtworkScale.INSTANCE.speciesSize(PetType.PATITO,stage(j));}
    static double scale(int age,boolean home) {
        var art=PetArtworkScale.INSTANCE;
        return home ? 290*.94*art.speciesSize(PetType.PATITO,stage(age))*art.stageArtworkScale(PetType.PATITO,stage(age))/S
                    : 240.*art.forPet(PetType.PATITO,stage(age))/S;
    }
    // Localiza el ancla bordada, independiente de la extensión de las alas y patas.
    static Point anchor(BufferedImage image) {
        Rectangle r=bounds(image,12);
        int sx=0,sy=0,count=0;
        for(int y=r.y;y<r.y+min(21,r.height/8);y++) for(int x=r.x;x<r.x+r.width;x++) {
            int p=image.getRGB(x,y);
            if((p>>>24)>150 && (p>>16&255)>165 && (p>>8&255)>65 && (p&255)<68) {
                sx+=x; sy+=y; count++;
            }
        }
        return count==0?new Point(-1,-1):new Point(round((float)sx/count), round((float)sy/count));
    }
    static void register(int age,int id,BufferedImage sprite) {
        int h=HEIGHT[age][id],w=(int)round((double)h*sprite.getWidth()/sprite.getHeight());
        int x=(S-w)/2, y=base(age)-h;
        if(id==9) y=age==0?13:28;
        if(id==4) y=age==0?14:28;
        if(id>=16) y=238-h;
        // Registro horizontal según el bordado. Centrar por el ancho del ala
        // movería la cabeza en cada aleteo. M0–3 se alinean por el nivel del agua.
        int[][] offset={{0,0,-1,-3,8,8,3,5,4,-4,-3,-4,-2,-2,-2,-3,4,0,3,-4},
                        {5,0,0,-1,-2,10,7,0,-4,-4,1,1,0,0,1,0,5,0,-2,2}};
        x+=offset[age][id];
        if (id<4) y+=age==0 ? new int[]{5,-6,-17,-12}[id] : new int[]{5,-2,-11,-6}[id];
        var cell=blank(S,S);
        var g=graphics(cell);
        g.drawImage(sprite,x,y,w,h,null);
        g.dispose();
        poses[age][id]=cell;
        Rectangle r=bounds(cell,0);
        int margin=min(min(r.x,r.y),min(S-r.x-r.width,S-r.y-r.height));
        Point a=anchor(cell);
        int bottom=r.y+r.height;
        measurements.append(String.format(Locale.ROOT,"%s,%s%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
            AGE[age],id<16?"M":"C",id,r.x,r.y,r.width,r.height,margin,bottom,a.x,a.y,
            round(r.height*scale(age,false)),round(r.height*scale(age,true))));
        check(margin>=6 && x>=6 && x+w<=250,"Margen insuficiente "+AGE[age]+" "+id+" "+r);
    }
    static void export(int j) throws IOException {
        load(j,"aire",3,8,4,9,6,7,5);
        load(j,"paso",3,10,11,12,13,14,15);
        load(j,"agua",4,0,1,2,3,16,17,18,19);
        var atlas=blank(4*S,5*S);
        var g=graphics(atlas);
        for(int i=0;i<20;i++) g.drawImage(poses[j][i],i%4*S,i/4*S,null);
        g.dispose();
        ImageIO.write(atlas,"png",new File(DIR,"atlas-"+AGE[j]+".png"));
    }
    static final Color NAVY=new Color(0x132941), PAPER=new Color(0xfff8e9),
        SEA=new Color(0x96e3d6), INK=new Color(0x183143), GOLD=new Color(0xffcd6a);
    static final String[] TITLES={"Marcha","Vuelo","Aterrizaje","Natación","Descanso"};
    static String label(int id) {return (id>=16?"C":"M")+id;}
    static void text(Graphics2D g,String str,int x,int y,int size,Color color,boolean center) {
        g.setFont(new Font("Lato",Font.BOLD,size));
        g.setColor(color);
        g.drawString(str,center?x-g.getFontMetrics().stringWidth(str)/2:x,y);
    }
    static void draw(Graphics2D g,int age,int id,double x,double y,double zoom,boolean home) {
        int side=(int)round(S*scale(age,home)*zoom);
        int l=(int)round(x-side*.5);
        int top=(int)round(y-(id>=16?238:base(age))*side/(double)S);
        g.drawImage(poses[age][id],l,top,side,side,null);
    }
    static void validate() {
        checkMotion();
        for(int age=0;age<2;age++) {
            var badge=anchor(poses[age][10]);
            for(int i=0;i<20;i++) {
                var cell=poses[age][i];
                var b=bounds(cell,12);
                if (i==6 || i==7 || i==8 || i>=10)
                    check(b.y+b.height==(i>=16?238:base(age)),"Apoyo "+i);
                if (i==8 || (i>=10 && i<16))
                    check(badge.distance(anchor(cell))<=1.5 && badge.x>0,"Gorro "+i);
                if (i==9) check(anchor(cell).distance(anchor(poses[age][4]))<=1.5,"Aleteo");
                if (i<16) check(b.y>=10,"Borde del gorro "+i);
                if(age==1) {
                    var small=bounds(poses[0][i],12);
                    check(small.height*scale(0,false)<.85*b.height*scale(1,false),"Proporción "+i);
                }
            }
        }
    }
    static void board(boolean home) throws IOException {
        int[][] rows={{10,11,12,13,14,15},{8,4,9,6,7,8},{0,1,2,3,16,17},{17,18,19,18,16,8}};
        var canvas=blank(1440,1900);
        var g=graphics(canvas);
        Color bg=home?PAPER:NAVY,fg=home?INK:PAPER;
        g.setColor(bg);g.fillRect(0,0,1440,1900);
        text(g,"Patito Marinero",36,54,38,fg,false);
        text(g,home?"INICIO   /   290 unidades":"ESCRITORIO   /   240 px",1120,51,21,fg,false);
        for(int r=0;r<rows.length;r++) {
            int y=90+450*r;
            for(int col=0;col<6;col++) {
                int id=rows[r][col],x=222+218*col;
                text(g,label(id),x,y+21,18,home?new Color(0x31776d):SEA,true);
                for(int age=0;age<2;age++) {
                    int floor=y+190+215*age;
                    if(col==0) text(g,age==0?"Bebé":"Adulto",60,floor-50,18,fg,true);
                    g.setColor(home?new Color(0xdcd6cc):new Color(0x274159));
                    g.drawLine(x-108,floor,x+108,floor);
                    draw(g,age,id,x,floor,1,home);
                }
            }
        }
        g.dispose();
        ImageIO.write(canvas,"png",new File(DIR,(home?"inicio":"escritorio")+".png"));
    }
    static void cover() throws IOException {
        int[] ids={14,9,6,3,18};
        var canvas=blank(1360,668);
        var g=graphics(canvas);
        g.setColor(NAVY);g.fillRect(0,0,1360,668);
        text(g,"Patito Marinero",38,60,40,PAPER,false);
        text(g,"02    /    MOVIMIENTO",1089,54,19,SEA,false);
        g.setColor(PAPER);g.fillRoundRect(22,367,1316,278,28,28);
        for(int i=0;i<5;i++){
            int x=224+244*i;
            text(g,TITLES[i],x,124,23,SEA,true);
            for (int j=0;j<2;j++) {
                if(i==0)text(g,j==0?"Bebé":"Adulto",74,261+265*j,20,j==0?PAPER:INK,true);
                draw(g,j,ids[i],x,333+269*j,1.08,false);
            }
        }
        g.dispose();
        ImageIO.write(canvas,"png",new File(DIR,"previa.png"));
    }

    // Reloj de la previsualización, en milisegundos. La cadencia de marcha en el
    // juego depende de la distancia; aquí una vuelta recorre media talla de especie.
    static final int FPS=30;
    static final int[] LENGTH={3120,1080,700,3000,5000};
    static final int[] REST={16,17,18,18,19,19,19,19,19,19};
    static DuckHop hop(int age,boolean left,float headroom) {
        return new DuckHop(0,-500,500,gaitSize(age),stage(age),left,headroom,null,false);
    }
    static void checkMotion() {
        for(int age=0;age<2;age++) {
            for(int i=0;i<6;i++) {
                float distance=(i+.5f)*gaitSize(age)/12;
                check(DuckGait.INSTANCE.cycleIndexAt(distance,gaitSize(age))==i,"Orden de marcha");
            }
            for(float room:new float[]{0,32,260}) {
                DuckHop right=hop(age,false,room),left=hop(age,true,room);
                var frames=new ArrayList<Integer>();
                for(int tick=0;tick<240;tick++) {
                    int id=right.getFrame();
                    if(frames.isEmpty() || frames.get(frames.size()-1)!=id) frames.add(id);
                    check(id==left.getFrame() && abs(left.getX()+right.getX())<.01,"Simetría");
                    check(right.getLift()<=room+.001 && right.getLift()>=0,"Altura");
                    boolean flying=right.advance(.01f);
                    check(left.advance(.01f)==flying,"Duración");
                    if(!flying) break;
                }
                check(frames.equals(Arrays.asList(8,4,9,4,9,4,9,4,9,4,6,7,8)),"Trayectoria "+frames);
                check(right.getLift()<.01 && left.getLift()<.01,"Contacto");
            }
        }
    }
    static void movie(boolean slow) throws IOException {
        int width=1280,height=720;
        var canvas=new BufferedImage(width,height,BufferedImage.TYPE_3BYTE_BGR);
        var bytes=((java.awt.image.DataBufferByte)canvas.getRaster().getDataBuffer()).getData();
        var out=new BufferedOutputStream(System.out,4*1024*1024);
        DuckHop[] flights={hop(0,false,260),hop(1,false,260)};
        int last=0;
        for(int scene=0;scene<5;scene++) {
            int duration=slow?new int[]{1560,1080,700,1000,2500}[scene]:LENGTH[scene];
            int frames=(int)round(duration*(slow?4:1)*FPS/1000.);
            for(int f=0;f<frames;f++) {
                int ms=(int)(1000L*f/(FPS*(slow?4:1)));
                if(scene==1 || scene==2) {
                    int now=scene==1?ms:ms+LENGTH[1];
                    for(var flight:flights) flight.advance((now-last)/1000f);
                    last=now;
                }
                var g=graphics(canvas);
                g.setColor(new Color(0x0b1c2b));g.fillRect(0,0,width,height);
                text(g,"Patito Marinero",44,75,46,PAPER,false);
                text(g,"0"+(scene+1)+"   /   "+TITLES[scene],910,72,32,SEA,false);
                for(int age=0;age<2;age++) {
                    int x=36+612*age,cx=x+298;
                    Color panel=age==0?PAPER:NAVY, label=age==0?INK:PAPER;
                    g.setColor(panel);g.fillRoundRect(x,116,596,486,36,36);
                    text(g,age==0?"Bebé":"Adulto",x+30,168,26,label,false);
                    float distance=ms/780f*gaitSize(age)*.5f;
                    var flight=flights[age];
                    int id=switch(scene) {
                        case 0 -> 10+DuckGait.INSTANCE.cycleIndexAt(distance,gaitSize(age));
                        case 1,2 -> flight.getFrame();
                        case 3 -> (ms/250)%4;
                        case 4 -> REST[ms/500];
                        default -> throw new IllegalStateException();
                    };
                    text(g,label(id),x+538,166,22,label,true);
                    double zoom=1.56;
                    // La cámara sigue parte del recorrido para conservar el encuadre.
                    double dist=zoom*distance;
                    double progress=ms/(double)duration;
                    double move=switch(scene) {
                        case 0 -> -110+48*progress;
                        case 1,2 -> -62+zoom*.4*flight.getX();
                        case 3 -> 60*(progress-1);
                        default -> 0;
                    };
                    double lift=scene==1||scene==2?zoom*flight.getLift():0;
                    int floor=557;
                    if(scene!=3) {
                        g.setColor(age==0?new Color(0xddcfb4):new Color(0x35526a));
                        g.drawLine(x+27,floor,x+568,floor);
                        if(scene==0) for(int n=0;n<10;n++){
                            int tick=x+35+n*53+(int)((move+110-dist)%53);
                            if(tick>x+23) g.drawLine(tick,floor+5,tick,floor+11);
                        }
                    }
                    draw(g,age,id,cx+move,floor-lift,zoom,false);
                }
                text(g,slow?"0,25×":"1×",46,667,25,GOLD,false);
                int bar=1080;
                g.setColor(new Color(0x345268));g.fillRoundRect(150,653,bar,8,8,8);
                g.setColor(SEA);g.fillRoundRect(150,653,round(bar*(f+1f)/frames),8,8,8);
                g.dispose();
                out.write(bytes);
            }
        }
        out.flush();
    }
    public static void main(String[] args) throws Exception {
        QA.mkdirs();
        export(0);
        export(1);
        validate();
        if(args.length>0) { movie(args[0].equals("lento")); return; }
        board(false);board(true);cover();
        Files.writeString(DIR.toPath().resolve("medidas.csv"),measurements);
    }
}
