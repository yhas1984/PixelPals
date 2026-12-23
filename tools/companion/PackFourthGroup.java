import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Run from repo root with the pre-repair app/src directory as input (e31cd97).
 * Pack offline so both Android surfaces, scaled decodes and hit masks share the same pixels.
 */
class PackFourthGroup {
    static final Path OUTPUT = Path.of("app/src");
    static final String PETS = "main/assets/pets/";
    static final String YUKI = PETS + "yuki/yuki_sheet_v1.png";
    static final String BABY = PETS + "yuki/baby/yuki_sheet_v1.png";
    static final String MOTION = PETS + "tela/tela_motion_v2.png";
    static final String REST = "carePreview/assets/pets/tela/tela_rest_v2.png";

    static BufferedImage read(Path path) throws Exception {
        return ImageIO.read(path.toFile());
    }

    // These sheets have one connected actor per cell, without separate particles.
    static void removeSpecks(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        int[] queue = new int[w*h];
        boolean[] seen = new boolean[w*h];
        int bodies=0;
        for (int i=0; i<seen.length; i++) {
            if (seen[i] || (image.getRGB(i%w,i/w)>>>24)<=16) continue;
            int count=1;
            queue[0]=i;
            seen[i]=true;
            for (int j=0; j<count; j++) {
                int x=queue[j]%w, y=queue[j]/w;
                for (int cy=Math.max(0,y-1); cy<=Math.min(h-1,y+1); cy++)
                    for (int cx=Math.max(0,x-1); cx<=Math.min(w-1,x+1); cx++) {
                        int n=cy*w+cx;
                        if (!seen[n] && (image.getRGB(cx,cy)>>>24)>16) {
                            seen[n]=true;
                            queue[count++]=n;
                        }
                    }
            }
            if (count>16) bodies++;
            else for (int j=0; j<count; j++) image.setRGB(queue[j]%w, queue[j]/w, 0);
        }
        if (bodies!=16) throw new IllegalStateException("Check disconnected poses: "+bodies);
    }

    static void save(BufferedImage image, String file) throws Exception {
        if (image.getWidth()==1024) removeSpecks(image);
        ImageIO.write(image, "png", OUTPUT.resolve(file).toFile());
        String path = OUTPUT.resolve(file).toString();
        var compress = new ProcessBuilder("magick", path, "-define", "png:compression-level=9",
            "-define", "png:compression-filter=5", "-strip", "PNG32:" + path).inheritIO().start();
        if (compress.waitFor() != 0) throw new IllegalStateException("PNG packing failed for " + file);
    }

    static Graphics2D graphics(BufferedImage target) {
        var g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    // Restrict white-background removal to the narrow borders of exposed brown twigs.
    static void clearTwigMatte(BufferedImage image) {
        int w = image.getWidth();
        int[] pixels = image.getRGB(0,0,w,image.getHeight(),null,0,w);
        for (int pass=0; pass<3; pass++) {
            int[] previous = pixels.clone();
            for (int i=0; i<pixels.length; i++) {
                int x = i%256, y = i/w%256;
                if (y<100 || y>200 || (x>76 && x<180) || previous[i]>>>24==0) continue;
                Color c = new Color(previous[i]);
                if (Math.min(c.getRed(),Math.min(c.getBlue(),c.getGreen()))<175) continue;
                boolean nearWood=false, edge=false;
                for (int dy=-3; dy<=3; dy++) for (int dx=-3; dx<=3; dx++) {
                    int n = previous[i+w*dy+dx];
                    if (Math.abs(dx)<=1 && Math.abs(dy)<=1 && n>>>24==0) edge=true;
                    int r=n>>16 & 255, g=n>>8 & 255, b=n & 255;
                    if (n>>>24>180 && r>g+18 && g>b+8 && b<90 && r<195) nearWood=true;
                }
                if (edge && (nearWood || ((x<60 || x>196) && y<171))) pixels[i]=0;
            }
        }
        image.setRGB(0,0,w,image.getHeight(),pixels,0,w);
    }

    static void packSnow(Path source) throws Exception {
        var adult = read(source.resolve(YUKI));
        var snow = read(Path.of("tools/companion/sources/fourth-group/thermal-strip.png"));
        // Only use the restored right edges and pompom. Retain the original faces and animation.
        var g = graphics(adult);
        g.translate(0, 768);
        g.drawImage(snow, 211,174,238,202, 258,213,291,247, null);
        g.drawImage(snow, 256+189,184,256+224,211, 536,225,579,258, null);
        g.drawImage(snow, 512+84,17,512+134,41, 733,20,791,48, null);
        g.dispose();
        clearTwigMatte(adult);
        save(adult, YUKI);
        // Keep the trunk planted while allowing the head to lean and the arms to extend.
        var baby = read(source.resolve(BABY));
        int[] dx = {-22,-2,19,20, -20,4,-2,10, -22,-11,2,11, -18,-5,4,18};
        var aligned = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);
        for (int i=0; i<16; i++) {
            int left = (i%4)*256, top = (i/4)*256;
            for (int y=top; y<top+256; y++) for (int x=left; x<left+256; x++) {
                int pixel = baby.getRGB(x,y);
                if ((pixel>>>24)==0) continue;
                if ((x+dx[i])/256 != i%4 || x+dx[i]<0) throw new IllegalStateException("Yuki bleed");
                aligned.setRGB(x+dx[i], y, pixel);
            }
        }
        save(aligned, BABY);
    }

    static void packClimb(Path source) throws Exception {
        // The furthest toe in the lower right pose starts at y=496 above the old y=512 seam.
        // Match the existing camera (320/435). Keep all previous eye and shadow corrections.
        var raw = read(Path.of("tools/tela/pipeline/raw/04_wall_climb.png"));
        var toe = new BufferedImage(62,28,BufferedImage.TYPE_INT_ARGB);
        for (int y=0; y<toe.getHeight(); y++) for (int x=0; x<toe.getWidth(); x++) {
            Color color = new Color(raw.getRGB(812+x,490+y));
            int chroma = color.getBlue()-color.getGreen();
            int alpha = Math.min(255, Math.max(0, (chroma-8)*6));
            toe.setRGB(x,y, (alpha<<24) | (color.getRGB() & 0xffffff));
        }
        for (String file : new String[]{MOTION, REST}) {
            var atlas = read(source.resolve(file));
            var g = graphics(atlas);
            g.translate(7*384,384);
            g.drawImage(toe,242,32,288,50,0,0,62,24,null);
            g.dispose();
            save(atlas,file);
            if (file.equals(MOTION)) save(atlas, file.replace("main/","debug/"));
        }
    }

    static void packMenta(Path source, boolean baby) throws Exception {
        String file = PETS + "menta/" + (baby ? "baby/" : "") + "menta_sheet_v1.png";
        var image = read(source.resolve(file));
        int w=image.getWidth(), h=image.getHeight();
        int[] pixels=image.getRGB(0,0,w,h,null,0,w);
        // Peel only the neutral matte connected to transparency. Never key the whole image.
        for (int layer=0; layer<(baby ? 2 : 14); layer++) {
            int[] previous=pixels.clone();
            for (int i=w+1; i<pixels.length-w-1; i++) {
                int rgba=previous[i], a=rgba>>>24;
                if (a==0) continue;
                if (a<60) { pixels[i]=0; continue; }
                boolean edge=false;
                for (int dy=-w; dy<=w && !edge; dy+=w)
                    for (int dx=-1; dx<=1; dx++)
                        if ((previous[i+dy+dx]>>>24)<60) edge=true;
                if (!edge) continue;
                int r=rgba>>16 & 255, g=rgba>>8 & 255, b=rgba & 255;
                int low=Math.min(Math.min(r,g),b), high=Math.max(Math.max(r,g),b);
                if (!baby && high-low<14 && a<210) { pixels[i]=0; continue; }
                if (low<174 || high-low>28) continue;
                int opacity = Math.max(0, (high-low-19)*20);
                pixels[i] = opacity==0 ? 0 : (Math.min(a,opacity)<<24) | (rgba & 0xffffff);
            }
        }
        image.setRGB(0,0,w,h,pixels,0,w);
        save(image,file);
    }

    public static void main(String[] args) throws Exception {
        Path source=Path.of(args[0]);
        if (Files.isSameFile(source, OUTPUT)) throw new IllegalArgumentException("Use an unmodified source tree");
        packSnow(source);
        packClimb(source);
        packMenta(source,false);
        packMenta(source,true);
    }
}
