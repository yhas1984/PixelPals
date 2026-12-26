import com.pixelpals.app.core.domain.PetType;
import com.pixelpals.app.core.stage.PetStage;
import com.pixelpals.app.core.motion.PetArtworkScale;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Banco de movimiento de Bloop. Fuentes ilustradas inmutables, salida fuera de Android. */
class Ilusionista {
    static final File DIR = new File("docs/companion/bloop-ilusionista/fase2");
    static final File QA = new File("build/bloop-ilusionista/fase2");
    static final String[] AGE = {"bebe","adulto"};
    static final String[] LABEL = {"Bebé","Adulto"};
    static final PetStage[] STAGE = {PetStage.BABY, PetStage.ADULT};
    static final PetArtworkScale SIZE = PetArtworkScale.INSTANCE;
    static final int C=362, S=384, W=1280, H=720, FPS=30;
    static final BufferedImage[][] poses = new BufferedImage[2][12];
    static final Rectangle[][] bounds = new Rectangle[2][12];
    static final String[] names={"Flotación","Asomado","¡Bu!","Risa","Timidez","Cariño","Espiral","Nube","Brisa","Vuelo","Somnolencia","Sueño"};
    // Centros de la estrella dorada del lazo en las dos láminas originales.
    static final int[][] X={{193,534,905,1259,194,538,886,1251,194,505,898,1257},
                            {173,514,876,1222,174,513,859,1226,174,475,865,1217}};
    static final int[][] Y={{237,239,231,245,606,600,586,600,952,953,966,952},
                            {176,168,173,174,540,532,520,535,885,888,890,912}};
    static final StringBuilder CSV=new StringBuilder("etapa,indice,pose,ancho,alto,margen,brocheX,brocheY,azulInicio,azulEscritorio,altoInicio,altoEscritorio,base\n");
    static BufferedImage room;
    static double growth(int j){ return SIZE.growthScale(PetType.BLOOP, STAGE[j]); }
    static double desk(int j){ return 240*SIZE.forPet(PetType.BLOOP,STAGE[j])/S; }
    static double home(int j){ return 290*.8*growth(j)*2/(j==0?504:496); }
    static void check(boolean ok,String msg) { if(!ok) throw new IllegalStateException(msg); }
    static BufferedImage blank(int w,int h){return new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);}
    static Graphics2D graphics(BufferedImage canvas){
        var g=canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
    static Rectangle box(BufferedImage img){
        var r=new Rectangle(-1,-1);
        for(int y=0;y<img.getHeight();y++) for(int x=0;x<img.getWidth();x++)
            if((img.getRGB(x,y)>>>24)>0) r.add(new Rectangle(x,y,1,1));
        check(!r.isEmpty(),"Celda vacía");
        return r;
    }
    // Segmentación por componentes. Se conservan contornos suavizados, signos, corazones,
    // partículas de magia y volutas de vuelo. Los dos reflejos sueltos del bebé se omiten.
    static BufferedImage clean(BufferedImage src,int j,int i){
        var result=blank(C,C+24);
        int[] pixels=src.getRGB(i%4*C,i/4*C,C,C,null,0,C);
        int[] queue=new int[pixels.length];
        boolean[] used=new boolean[pixels.length];
        int bodies=0,hats=0;
        for(int p=0;p<pixels.length;p++){
            if(used[p] || (pixels[p]>>>24)<118) continue;
            int n=1;
            queue[0]=p; used[p]=true;
            for(int q=0;q<n;q++){
                int x=queue[q]%C,y=queue[q]/C;
                for(int v=max(0,y-1);v<=min(C-1,y+1);v++) for(int u=max(0,x-1);u<=min(C-1,x+1);u++){
                    int k=v*C+u;
                    if(!used[k] && (pixels[k]>>>24)>=118){used[k]=true;queue[n++]=k;}
                }
            }
            boolean body=n>20000,hat=i==6 && n>2000 && !body;
            boolean fx=switch(i){
                case 2,5 -> n>100;
                case 6 -> n>40 && (j==0 || p/C<180);
                case 9 -> j==0 && n>150;
                case 10 -> j==1 && n>150;
                default -> false;
            };
            if(!body && !hat && !fx) continue;
            if(body) bodies++;
            if(hat) hats++;
            int dy=12-(hat?(j==0?6:11):0);
            for(int q=0;q<n;q++){
                int x=queue[q]%C,y=queue[q]/C;
                check(min(min(x,y),min(C-1-x,C-1-y))>=2,"Dibujo en el borde "+i);
                for(int v=y-1;v<=y+1;v++) for(int u=x-1;u<=x+1;u++){
                    int c=pixels[v*C+u];
                    if((c>>>24)>=24) result.setRGB(u,v+dy,c);
                }
            }
        }
        check(bodies==1 && hats==(i==6?1:0),"Silueta o chistera "+j+"/"+i);
        return result;
    }
    static Point brooch(BufferedImage img,int cx,int cy){
        long xsum=0,ysum=0,count=0;
        for(int y=cy-11;y<=cy+11;y++) for(int x=cx-11;x<=cx+11;x++){
            int c=img.getRGB(x,y);
            if((c>>>24)>200 && (c>>16&255)>210 && (c>>8&255)>130 && (c&255)<150){
                xsum+=x;ysum+=y;count++;
            }
        }
        check(count>25,"Broche oculto "+cx+"/"+cy);
        return new Point((int)round((double)xsum/count),(int)round((double)ysum/count));
    }
    static int cheek(BufferedImage img,Point b,double scale){
        int count=0;
        var small=blank((int)ceil(S*scale),(int)ceil(S*scale));
        var g=graphics(small);
        g.scale(scale,scale); g.drawImage(img,0,0,null); g.dispose();
        for(int y=0;y<(b.y-5)*scale;y++) for(int x=(int)((b.x+10)*scale);x<small.getWidth();x++){
            int c=small.getRGB(x,y);
            if((c>>>24)>200 && (c&255)>200 && (c&255)-(c>>16&255)>65 && (c>>8&255)>75) count++;
        }
        return count;
    }
    static void atlas(int j,boolean save) throws IOException {
        var src=ImageIO.read(new File(DIR,"fuentes/"+AGE[j]+".png"));
        check(src.getWidth()==4*C && src.getHeight()==3*C,"Dimensiones de origen");
        var sheet=blank(S*4,S*3);
        var board=graphics(sheet);
        for(int i=0;i<12;i++){
            var frame=clean(src,j,i);
            double scale=i==6 ? (j==0?.91:.80) : (j==0?.86:.74);
            var p=brooch(frame,X[j][i]%C,Y[j][i]%C+12);
            var raw=box(frame);
            double ty=(j==0?231:185)-p.y*scale;
            // Durante la transición de descanso el apoyo de la nube sustituye al broche.
            if(i==7||i>=10) ty=320-raw.getMaxY()*scale;
            var img=poses[j][i]=blank(S,S);
            var g=graphics(img);
            g.translate(S/2-p.x*scale,ty); g.scale(scale,scale);
            g.drawImage(frame,0,0,null);g.dispose();
            var b=bounds[j][i]=box(img);
            int gap=min(min(b.x,b.y),S-max(b.x+b.width,b.y+b.height));
            var center=brooch(img,S/2,(int)round(p.y*scale+ty));
            int blueH=cheek(img,center,home(j)),blueD=cheek(img,center,desk(j));
            check(gap>=24 && abs(b.width-raw.width*scale)<4 && abs(b.height-raw.height*scale)<4,"Recorte "+i);
            check(abs(center.x-S/2)<=2 && abs(center.y-round(ty+p.y*scale))<=2,"Anclaje "+i);
            check(blueH>=3 && blueD>=3,"Estrella poco visible "+j+"/"+i);
            if(i==7||i>=10) check(abs(b.getMaxY()-320)<=1,"Apoyo de sueño "+i);
            CSV.append(String.format(Locale.ROOT,"%s,%d,%s,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                AGE[j],i,names[i],b.width,b.height,gap,center.x,center.y,blueH,blueD,
                round(b.height*home(j)),round(b.height*desk(j)),b.height+b.y));
            board.drawImage(img,i%4*S,i/4*S,null);
        }
        board.dispose();
        if(save) ImageIO.write(sheet,"png",new File(DIR,"atlas-"+AGE[j]+".png"));
    }

    // Modelo de ensayo. Tiempos y gestos de la travesura de BloopBehavior,
    // ruta de vuelo determinista y poses adicionales propuestas para el look.
    static double duration(String name) {
        try {
            var code=Files.readString(Path.of("app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BloopBehavior.kt"));
            var m=Pattern.compile("const val "+name+" = ([0-9.]+)f").matcher(code);
            check(m.find(),"Duración ausente "+name);
            return Double.parseDouble(m.group(1));
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    static final double MOVE=4, PEEK=duration("INITIAL_ANTICS_DELAY"),
        OUT=PEEK+duration("PEEK_MIN_DURATION"), HIDDEN=OUT+duration("POOF_OUT_DURATION"),
        IN=HIDDEN+duration("HIDDEN_DURATION"), BOO=IN+duration("POOF_IN_DURATION"),
        LAUGH=BOO+duration("BOO_DURATION"), HEART=LAUGH+duration("GIGGLE_DURATION"),
        SETTLE=HEART+duration("TENDER_MIN_DURATION"), REST=SETTLE+1.4, WAKE=REST+3.2, END=WAKE+1.6;
    static double ease(double u){ u=min(1,max(0,u));return u*u*(3-2*u); }
    record Pose(int id,String action,double x,double dx,double dy,double angle,double sx,double sy,double alpha){}
    static Pose sample(int j,double t) {
        double g=growth(j);
        double x=85, dx=0,dy=0,angle=0,sx=1,sy=1,alpha=1;
        String action;
        int id;
        if(t<PEEK){
            double u=(t-MOVE)/(PEEK-MOVE);
            double fade=1-ease((t-PEEK+.38)/.38);
            double glide=ease(u/.19)*ease((1-u)/.19);
            x=85-170*ease(u);
            dx=cos(t*.9)*7*fade;
            dy=sin(t*1.6)*14*g*fade;
            angle=sin(t*.7)*2.5*fade-glide*4;
            sy=1+sin(t*1.2)*.02*fade;
            action=t<MOVE?"Flotación":"Desplazamiento";
            id=glide>.8?9:glide>.08||cos(t*1.6)>.38&&t<3.1?8:0;
        } else if(t<OUT){
            action="Se asoma"; id=1; x=-85;
            dy=sin(t*2.2)*5*g;angle=sin(t*1.6)*2;
            sx=.94;sy=.96+sin(t*2)*.015;
        } else if(t<BOO){
            id=6;
            if(t<HIDDEN){
                action="Desaparición"; x=-85;alpha=(HIDDEN-t)/(HIDDEN-OUT);
            } else if(t<IN){
                action="Oculto"; alpha=0;
            } else {
                action="Aparición";alpha=(t-IN)/(BOO-IN);
            }
            sx=sy=.9+.1*alpha;
        } else if(t<LAUGH){
            id=2;action="¡Bu!";
            double pop=sin(PI*(t-BOO)/(LAUGH-BOO));
            dy=-14*pop;angle=sin(16*t)*3;sx+=.08*pop;sy+=.12*pop;
        } else if(t<HEART){
            id=3;action="Risa";
            double bounce=abs(sin(2*PI*(t-LAUGH)/(HEART-LAUGH)));
            dy=-6*bounce;angle=sin(18*t)*2.5;sx=sy=1+.03*bounce;
        } else if(t<SETTLE){
            id=5;action="Cariño";
            dy=sin(t*1.8)*8*g;angle=sin(t*.9)*2;sy+=sin(t*1.3)*.02;
        } else {
            double u=(t-SETTLE)/(REST-SETTLE);
            x=85*(1-ease(u));
            if(t<REST){
                action="Desciende"; id=u<.2?0:u<.8?8:0;
                dy=32*ease(u);
            } else {
                boolean wake=t>=WAKE;
                double time=wake?.8-(t-WAKE):t-REST;
                action=wake?"Despertar":"Descanso";
                id=time<0?0:time<.4?10:time<.8?7:11;
                dy=32*(1-ease(-time/.8));
            }
        }
        return new Pose(id,action,x,dx,dy,angle,sx,sy,alpha);
    }
    static AffineTransform transform(Pose p,double x,double y,double scale,boolean mirror) {
        var a=AffineTransform.getTranslateInstance(x,y);
        a.rotate(toRadians((mirror?-1:1)*p.angle));
        a.scale(scale*p.sx*(mirror?-1:1),scale*p.sy);
        a.translate(-S/2,-S/2);
        return a;
    }
    static void draw(Graphics2D g,int j,Pose p,double x,double y,double scale,boolean mirror){
        if(p.alpha<=0) return;
        g.setComposite(AlphaComposite.SrcOver.derive((float)p.alpha));
        g.drawImage(poses[j][p.id],transform(p,x,y,scale,mirror),null);
        g.setComposite(AlphaComposite.SrcOver);
    }
    static void validate() {
        for(int i=0;i<12;i++){
            check(bounds[0][i].height*home(0)<bounds[1][i].height*home(1)*.75,"Proporción Inicio "+i);
            check(bounds[0][i].height*desk(0)<bounds[1][i].height*desk(1)*.75,"Proporción escritorio "+i);
        }
        for(int j=0;j<2;j++){
            int window=SIZE.overlayWindowSize(PetType.BLOOP,240,STAGE[j]);
            double margin=window;
            for(int frame=0;frame<round(END*120);frame++){
                double t=frame/120.;
                var p=sample(j,t);
                check(p.alpha>=0 && p.alpha<=1,"Alfa fuera de rango");
                if(t>=HIDDEN && t<IN) check(p.alpha==0,"Resto visible");
                if(t>=OUT && t<BOO){
                    double last=sample(j,t-1./120).alpha;
                    check(t<IN?p.alpha<=last:p.alpha>=last,"Fundido discontinuo");
                }
                for(boolean mirror:new boolean[]{false,true}){
                    var a=transform(p,window*.5+p.dx,window*.5+p.dy,desk(j),mirror);
                    var b=a.createTransformedShape(bounds[j][p.id]).getBounds2D();
                    margin=min(margin,min(min(b.getMinX(),b.getMinY()),window-max(b.getMaxX(),b.getMaxY())));
                }
            }
            check(margin>10,"Recorte potencial en ventana");
            System.err.printf(Locale.ROOT,"%s, ventana %d px, margen mínimo %.1f px%n",AGE[j],window,margin);
        }
    }
    static final Color INK=new Color(0x211c39), MILK=new Color(0xfff7e7), GOLD=new Color(0xffd385);
    static void text(Graphics2D g,String value,int x,int y,int size,Color color){
        g.setColor(color);g.setFont(new Font("Lato",Font.BOLD,size));
        g.drawString(value,x-g.getFontMetrics().stringWidth(value)/2,y);
    }
    static void boards() throws IOException {
        for(boolean isHome:new boolean[]{false,true}){
            int w=300,h=320;
            var sheet=blank(w*6,h*4);
            var g=graphics(sheet);
            int[] order={0,8,9,1,6,2,3,5,4,10,7,11};
            for(int k=0;k<12;k++) for(int j=0;j<2;j++){
                int i=order[k],x=k%6*w,y=(k/6*2+j)*h;
                boolean dark=(k%2==0);
                if(isHome) g.drawImage(room,x,y,x+w,y+h,350,230,650,550,null);
                else {g.setColor(dark?INK:MILK);g.fillRect(x,y,w,h);}
                if(isHome){
                    g.setColor(INK);g.fillRoundRect(x+32,y+7,w-64,28,30,30);
                }
                text(g,LABEL[j]+"   ·   "+names[i]+"   /   "+i,x+w/2,y+27,17,isHome||dark?MILK:INK);
                var pose=new Pose(i,"",0,0,0,0,1,1,1);
                draw(g,j,pose,x+w/2,y+171,isHome?home(j):desk(j),!isHome && i==9);
            }
            g.dispose();
            ImageIO.write(sheet,"png",new File(DIR,isHome?"inicio.png":"escritorio.png"));
        }
    }
    static BufferedImage scene(){
        var bg=new BufferedImage(W,H,BufferedImage.TYPE_3BYTE_BGR);
        var g=graphics(bg);
        g.drawImage(room,0,-140,W,973,null);
        g.setPaint(new GradientPaint(0,0,new Color(22,16,53,210),0,166,new Color(22,16,53,0)));
        g.fillRect(0,0,W,166);
        g.setPaint(new GradientPaint(0,543,new Color(22,16,53,0),0,H,new Color(22,16,53,195)));
        g.fillRect(0,543,W,H-543);
        text(g,"BLOOP    /    ILUSIONISTA",W/2,51,25,GOLD);
        for(int j=0;j<2;j++) text(g,LABEL[j],320+640*j,641,27,MILK);
        g.dispose();return bg;
    }
    static void paint(BufferedImage canvas,BufferedImage bg,double t,boolean slow){
        var g=graphics(canvas);
        g.drawImage(bg,0,0,null);
        var state=sample(0,t);
        g.setColor(INK); g.fillRoundRect(486,76,308,52,52,52);
        text(g,state.action,640,111,26,MILK);
        if(slow) text(g,"× 0,25",1178,53,23,MILK);
        for(int j=0;j<2;j++){
            var p=sample(j,t);
            double zoom=1.48;
            double cx=320+640*j+zoom*(p.x+p.dx);
            double cy=525-128*home(j)*zoom+zoom*p.dy;
            draw(g,j,p,cx,cy,home(j)*zoom,false);
        }
        g.dispose();
    }
    public static void main(String[] args) throws Exception {
        boolean save=args.length==0;
        room=ImageIO.read(new File(QA,"hogar.png"));
        atlas(0,save);atlas(1,save);validate();
        var bg=scene();
        var canvas=new BufferedImage(W,H,BufferedImage.TYPE_3BYTE_BGR);
        if(save){
            Files.writeString(new File(DIR,"medidas.csv").toPath(),CSV);
            boards();paint(canvas,bg,MOVE+1,false);
            ImageIO.write(canvas,"png",new File(DIR,"previa.png"));
            return;
        }
        boolean slow=args[0].equals("lento");
        double[][] segments=slow?new double[][]{{3.4,4.9},{6.25,7.3},{OUT-.38,LAUGH+.18},{REST-.5,REST+1.35},{WAKE-.22,WAKE+1.25}}:new double[][]{{0,END}};
        try(var stream=new BufferedOutputStream(new FileOutputStream(FileDescriptor.out),W*H*3)){
            for(double[] section:segments){
                double hz=FPS*(slow?4:1);
                for(int n=0;n<round((section[1]-section[0])*hz);n++){
                    paint(canvas,bg,section[0]+n/hz,slow);
                    stream.write(((DataBufferByte)canvas.getRaster().getDataBuffer()).getData());
                }
            }
        }
    }
}
