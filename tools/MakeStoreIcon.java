import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Витринная иконка для карточки приложения (RuStore/Google Play).
 * Повторяет мотив адаптивной иконки: монета с ₽ на изумрудном фоне,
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
            g.setColor(new Color(0x0E, 0x9F, 0x6E)); // изумрудный фон
            g.fillRect(0, 0, size, size);

            double c = size / 2.0;       // центр
            double coinR = size * 0.30;  // монета ~60% ширины
            g.setColor(new Color(0xEB, 0xA8, 0x3C)); // ободок
            fillCircle(g, c, c, coinR);
            g.setColor(new Color(0xFF, 0xC5, 0x3D)); // лицо монеты
            fillCircle(g, c, c, coinR * (20.0 / 22.0));

            // Глиф ₽ штрихами; единицы как в векторе лаунчера (центр монеты = 0,0, монета r22)
            double u = coinR / 22.0;
            g.translate(c, c);
            g.scale(u, u);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(-3.5, -15.5, -3.5, 13.5)); // ножка
            Path2D bowl = new Path2D.Double();                 // голова
            bowl.moveTo(-3.5, -15.5);
            bowl.lineTo(6, -15.5);
            double k = 9.5 * 0.5523; // четверть дуги r9.5
            bowl.curveTo(6 + k, -15.5, 15.5, -6 - k, 15.5, -6);
            bowl.curveTo(15.5, -6 + k, 6 + k, 3.5, 6, 3.5);
            bowl.lineTo(-3.5, 3.5);
            g.draw(bowl);
            g.draw(new Line2D.Double(-10, 8.5, 7, 8.5));         // перекладина
        } finally {
            g.dispose();
        }
        ImageIO.write(img, "png", new File(args[0]));
        System.out.println("OK: " + args[0] + " " + size + "x" + size);
    }

    private static void fillCircle(Graphics2D g, double cx, double cy, double r) {
        g.fillOval((int) Math.round(cx - r), (int) Math.round(cy - r),
                (int) Math.round(2 * r), (int) Math.round(2 * r));
    }
}
