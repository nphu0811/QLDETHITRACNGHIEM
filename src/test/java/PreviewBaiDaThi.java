import baocao.XemKetQua;
import connectionSQLServer.ThiDAO;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Chỉ đọc một bài đã nộp để kiểm tra hiển thị sau chuyển đổi; không mở bài đang thi. */
public class PreviewBaiDaThi {
    public static void main(String[] args) throws Exception {
        UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        var sv = ThiDAO.dangNhap(args.length > 0 ? args[0] : "001");
        if (sv == null) throw new AssertionError("Không tìm thấy sinh viên");
        var bai = ThiDAO.xemBaiThiDaNop(sv);
        SwingUtilities.invokeAndWait(() -> {
            XemKetQua f = new XemKetQua(sv, bai);
            try {
                f.addNotify(); f.setSize(1360,800); f.validate();
                var c = f.getContentPane();
                var picture = new BufferedImage(c.getWidth(),c.getHeight(),BufferedImage.TYPE_INT_RGB);
                var g = picture.createGraphics(); c.printAll(g); c.printAll(g); g.dispose();
                new File("target/verify-bon-van-de").mkdirs();
                ImageIO.write(picture,"png",new File("target/verify-bon-van-de/chi-tiet-du-lieu-cu.png"));
                System.out.println("PASS live read-only review: " + bai.danhSachCauHoi.size() + " questions; grade " + bai.diem);
            } catch (Exception e) { throw new RuntimeException(e); }
            finally { for (Window w : Window.getWindows()) w.dispose(); }
        });
    }
}
