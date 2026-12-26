import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// Use the original standing pose for the larger evolution camera.
class EvolutionPack {
    public static void main(String[] args) throws Exception {
        for (String age : CareAtlas.AGE) {
            var sheet = ImageIO.read(new File("docs/companion/patito-marinero/fase2/fuentes/aire-"+age+".png"));
            BufferedImage pose = CareAtlas.extract(sheet.getSubimage(0,0,sheet.getWidth()/3,sheet.getHeight()/2));
            int height = age.equals("bebe") ? 282 : 330;
            int width = Math.round(pose.getWidth() * (float)height / pose.getHeight());
            var canvas = CareAtlas.blank(384,384);
            var g = CareAtlas.graphics(canvas);
            g.drawImage(pose,(384-width)/2,376-height,width,height,null);
            g.dispose();
            ImageIO.write(canvas,"png",new File(args[0],age+".png"));
        }
    }
}
