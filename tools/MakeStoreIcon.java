import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Витринная иконка для карточки приложения (RuStore/Google Play).
 * Повторяет адаптивную иконку: белый знак рубля на тёмно-зелёном фоне,
 * фон без прозрачности (требование стора).
 *
 * Запуск: java tools/MakeStoreIcon.java store/icon-512.png 512
 */
public class MakeStoreIcon {
    public static void main(String[] args) throws Exception {
        int size = args.length > 1 ? Integer.parseInt(args[1]) : 512;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(0x2E, 0x7D, 0x32)); // тёмно-зелёный фон
            g.fillRect(0, 0, size, size);

            // Глиф ₽ штрихами; координаты как в векторе лаунчера (viewport 108)
            double s = size / 108.0;
            g.scale(s, s);
            g.translate(2, 0); // центр глифа по x (52) -> центр холста (54)

            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(42, 30, 42, 78)); // ножка
            Path2D bowl = new Path2D.Double();         // голова
            bowl.moveTo(42, 30);
            bowl.lineTo(58, 30);
            bowl.append(new Arc2D.Double(44, 30, 28, 28, 90, -180, Arc2D.OPEN), true);
            bowl.lineTo(42, 58);
            g.draw(bowl);
            g.draw(new Line2D.Double(32, 62, 64, 62));  // перекладина 1
            g.draw(new Line2D.Double(32, 76, 60, 76));  // перекладина 2
        } finally {
            g.dispose();
        }
        ImageIO.write(img, "png", new File(args[0]));
        System.out.println("OK: " + args[0] + " " + size + "x" + size);
    }
}
