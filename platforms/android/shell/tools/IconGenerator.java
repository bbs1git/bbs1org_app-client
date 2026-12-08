import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;

public final class IconGenerator {
    private static final int MASTER = 1024;
    private static final int[] DENSITIES = {48, 72, 96, 144, 192};
    private static final String[] DENSITY_DIRS = {
            "mipmap-mdpi", "mipmap-hdpi", "mipmap-xhdpi", "mipmap-xxhdpi", "mipmap-xxxhdpi"
    };
    private static final int[] NOTIFY_SIZES = {24, 36, 48, 72, 96};
    private static final String[] NOTIFY_DIRS = {
            "drawable-mdpi", "drawable-hdpi", "drawable-xhdpi", "drawable-xxhdpi", "drawable-xxxhdpi"
    };

    private IconGenerator() {
    }

    public static void main(String[] args) throws Exception {
        File res = args.length > 0 ? new File(args[0]) : new File("res");
        BufferedImage master = loadMaster(res);
        for (int i = 0; i < DENSITIES.length; i++) {
            File dir = new File(res, DENSITY_DIRS[i]);
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IllegalStateException("无法创建目录: " + dir);
            }
            BufferedImage scaled = scale(master, DENSITIES[i]);
            ImageIO.write(scaled, "png", new File(dir, "ic_launcher.png"));
        }
        BufferedImage notify = renderNotificationMask(master);
        for (int i = 0; i < NOTIFY_SIZES.length; i++) {
            File dir = new File(res, NOTIFY_DIRS[i]);
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IllegalStateException("无法创建目录: " + dir);
            }
            ImageIO.write(scale(notify, NOTIFY_SIZES[i]), "png", new File(dir, "ic_stat_notify.png"));
        }
    }

    // Android small icons use only alpha; remove the green launcher background.
    // Keep the white brand mark, including its antialiased edges.
    private static BufferedImage renderNotificationMask(BufferedImage source) {
        BufferedImage mask = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int pixel = source.getRGB(x, y);
                int alpha = (pixel >>> 24) & 255;
                int white = Math.min((pixel >>> 16) & 255,
                        Math.min((pixel >>> 8) & 255, pixel & 255));
                int coverage = Math.max(0, Math.min(255, (white - 160) * 255 / 95));
                mask.setRGB(x, y, ((alpha * coverage / 255) << 24) | 0x00FFFFFF);
            }
        }
        return mask;
    }

    private static BufferedImage loadMaster(File res) throws Exception {
        File custom = new File(res.getParentFile(), "tools/icon-master.png");
        if (custom.isFile()) {
            BufferedImage image = ImageIO.read(custom);
            if (image != null) return image;
        }
        return renderMaster();
    }

    private static BufferedImage renderMaster() {
        BufferedImage image = new BufferedImage(MASTER, MASTER, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        RoundRectangle2D background = new RoundRectangle2D.Float(32, 32, 960, 960, 224, 224);
        g.setPaint(new GradientPaint(96, 64, new Color(0x22B76A), 928, 960, new Color(0x0E7B43)));
        g.fill(background);

        g.setColor(new Color(255, 255, 255, 255));
        RoundRectangle2D bubble = new RoundRectangle2D.Float(220, 238, 584, 472, 144, 144);
        g.fill(bubble);

        Path2D tail = new Path2D.Float();
        tail.moveTo(320, 646);
        tail.lineTo(320, 790);
        tail.lineTo(486, 670);
        tail.closePath();
        g.fill(tail);

        g.setColor(new Color(0x149A55));
        g.setStroke(new BasicStroke(74, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int centerX = 512;
        int centerY = 474;
        g.drawLine(centerX - 108, centerY, centerX + 108, centerY);
        g.drawLine(centerX, centerY - 108, centerX, centerY + 108);

        g.dispose();
        return image;
    }

    private static BufferedImage scale(BufferedImage source, int size) {
        BufferedImage output = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();
        return output;
    }
}
