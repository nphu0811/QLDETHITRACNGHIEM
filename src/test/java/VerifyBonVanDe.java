import baocao.XemKetQua;
import com.github.lgooddatepicker.components.DatePicker;
import connectionSQLServer.QuanLyDAO;
import connectionSQLServer.ThiDAO;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import models.BaiThi;
import models.CaThi;
import models.MonHoc;
import session.PhienGiaoVien;
import session.PhienSinhVien;
import thi.ChonCaThi;
import thi.LamBaiThi;

/** Kiểm thử tích hợp thật; tuyệt đối không chạy trên database ứng dụng. */
public class VerifyBonVanDe {
    static String admin(String sql) throws Exception {
        Process p = new ProcessBuilder("sqlcmd", "-S", "lpc:.\\SQLEXPRESS", "-E", "-C", "-b", "-l", "5", "-t", "15",
                "-d", "THITRACNGHIEM_VERIFY", "-h", "-1", "-W", "-w", "65535", "-Q", "SET NOCOUNT ON; " + sql)
                .redirectErrorStream(true).start();
        String result = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (p.waitFor() != 0) throw new AssertionError(result);
        return result;
    }

    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    static <T> T edt(Callable<T> work) throws Exception {
        Object[] result = new Object[1]; Throwable[] error = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try { result[0] = work.call(); } catch (Throwable e) { error[0] = e; }
        });
        if (error[0] != null) throw new AssertionError(error[0]);
        @SuppressWarnings("unchecked") T value = (T) result[0];
        return value;
    }

    static void await(Callable<Boolean> condition, String message) throws Exception {
        long limit = System.nanoTime() + 20_000_000_000L;
        while (System.nanoTime() < limit) {
            if (edt(condition)) return;
            Thread.sleep(50);
        }
        throw new AssertionError(message);
    }

    static CaThi caThi() { CaThi c = new CaThi(); c.setMaMH("VFY01"); c.setLanThi(1); return c; }

    static void clear(String id) throws Exception {
        admin("DELETE dbo.CT_TRANGTHAITHI WHERE MASV=N'" + id + "'; DELETE dbo.TRANGTHAITHI WHERE MASV=N'" + id
                + "'; DELETE dbo.CHITIETBAITHI WHERE MASV=N'" + id + "'; DELETE dbo.BANGDIEM WHERE MASV=N'" + id + "';");
    }

    static void testDaoAndConcurrentSubmit() throws Exception {
        clear("VFY00005");
        PhienSinhVien sv = ThiDAO.dangNhap("VFY00005");
        check(sv != null && "VFY_THI".equals(sv.getMaLop()), "SV login/session phải dùng database kiểm thử");
        BaiThi b = ThiDAO.moBaiThi(sv, caThi());
        check(b.danhSachCauHoi.size() == 10 && b.thoiGianDaThiMillis == 0, "Bài mới đủ câu và chưa tính thời gian");
        check(b.danhSachCauHoi.stream().allMatch(c -> c.getDapAn() == null), "Không được trả đáp án đúng trước khi nộp");
        List<String> ids = b.danhSachCauHoi.stream().map(c -> c.getMaCauHoi()).toList();
        ThiDAO.luuTienDoThi(sv, b.caThi, 2, "A", 600000);
        ThiDAO.tamDungBaiThi(sv, b.caThi, 600000);
        long daThi = Long.parseLong(admin("SELECT THOIGIANDATHI_MS FROM dbo.TRANGTHAITHI WHERE MASV=N'VFY00005';"));
        admin("UPDATE dbo.TRANGTHAITHI SET NGAYTHI=DATEADD(day,-3,CONVERT(date,DATEADD(hour,7,SYSUTCDATETIME()))) WHERE MASV=N'VFY00005';");
        BaiThi tiep = ThiDAO.moBaiThi(sv, caThi());
        check(tiep.danhSachCauHoi.stream().map(c -> c.getMaCauHoi()).toList().equals(ids), "Mở lại không đổi đề/thứ tự");
        check(!tiep.daNop && tiep.thoiGianDaThiMillis == 600000 && tiep.thoiGianConLaiMillis == 1200000,
                "Qua ba ngày vẫn còn đúng 20 phút, không tự nộp");
        check("A".equals(tiep.danhSachCauHoi.get(2).getCauTraLoi()) && tiep.chiSoCauDangXem == 2, "Giữ lựa chọn và câu đang xem");
        check(Long.parseLong(admin("SELECT THOIGIANDATHI_MS FROM dbo.TRANGTHAITHI WHERE MASV=N'VFY00005';")) == daThi,
                "Không cộng thời gian máy sập");
        try {
            ThiDAO.luuTienDoThi(sv, b.caThi, 0, "B", 599999);
            throw new AssertionError("Thời gian đã thi bị giảm");
        } catch (SQLException e) { check(e.getErrorCode() == 50008, "Không nhận thời gian thấp hơn đã lưu"); }
        for (long invalid : new long[]{-1, 1800001}) {
            try {
                ThiDAO.dongBoThoiGianThi(sv, tiep.caThi, invalid);
                throw new AssertionError("Nhận thời gian ngoài thời lượng");
            } catch (SQLException e) { check(e.getErrorCode() == 50005, "Kiểm tra thời gian đầu vào"); }
        }
        ThiDAO.luuTienDoThi(sv, tiep.caThi, 2, "A", 602000);
        check(ThiDAO.moBaiThi(sv, caThi()).thoiGianDaThiMillis == 602000, "Tiếp tục lưu sau khi qua ngày");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<BaiThi> a = pool.submit(() -> ThiDAO.nopBaiThi(sv, tiep.caThi, 602000));
            Future<BaiThi> c = pool.submit(() -> ThiDAO.nopBaiThi(sv, tiep.caThi, 602000));
            check(a.get().diem == 1 && c.get().diem == 1, "Hai lần nộp phải trả cùng kết quả");
        } finally { pool.shutdownNow(); }
        check("1".equals(admin("SELECT COUNT(*) FROM dbo.BANGDIEM WHERE MASV=N'VFY00005';")), "Một dòng điểm duy nhất");
        check("0".equals(admin("SELECT COUNT(*) FROM dbo.CT_TRANGTHAITHI WHERE MASV=N'VFY00005';")), "Dọn chi tiết tạm sau nộp");
        BaiThi xem = ThiDAO.xemBaiThiDaNop(sv, "VFY01", 1);
        check(xem.daNop && xem.danhSachCauHoi.stream().allMatch(c -> c.getNoiDung() != null && "A".equals(c.getDapAn())),
                "Xem lại JOIN BODE trả đủ nội dung và đáp án");
        System.out.println("PASS JDBC: đăng nhập, ẩn đáp án, tiếp tục qua ba ngày còn đúng 20 phút, kiểm tra thời gian, nộp đồng thời, xem lại.");
    }

    static void testChooser() throws Exception {
        PhienSinhVien sv = ThiDAO.dangNhap("VFY00004");
        ChonCaThi f = edt(() -> { ChonCaThi x = new ChonCaThi(sv); x.addNotify(); x.validate(); return x; });
        try {
            await(() -> ((JTable) field(f, "tblCaThi")).getRowCount() == 3
                    && !((Boolean) field(f, "dangNapMonHoc")), "Không tải được các ca và môn");
            int tai = edt(() -> (Integer) field(f, "maLanTaiCaThiMoiNhat"));
            edt(() -> {
                JTable t = (JTable) field(f, "tblCaThi");
                t.getRowSorter().toggleSortOrder(1);
                t.getRowSorter().toggleSortOrder(1);
                for (int row = 0; row < t.getRowCount(); row++) {
                    int m = t.convertRowIndexToModel(row);
                    if ("2".equals(t.getModel().getValueAt(m, 2).toString())) {
                        t.setRowSelectionInterval(row, row);
                        JComboBox<?> mon = (JComboBox<?>) field(f, "cboMonHoc");
                        check("VFY01".equals(((MonHoc) mon.getSelectedItem()).getMaMH()), "Chọn môn theo mã");
                        check("2".equals(((JComboBox<?>) field(f, "cboLanThi")).getSelectedItem()), "Điền lần thi");
                        check(((DatePicker) field(f, "lichNgayThi")).getDate() != null, "Điền ngày vào DatePicker");
                        check(((AbstractButton) field(f, "btnBatDauThi")).isEnabled(), "Giữ ca chọn để bắt đầu");
                        break;
                    }
                }
                check((Integer) field(f, "maLanTaiCaThiMoiNhat") == tai && t.getSelectedRow() >= 0,
                        "Điền ba ô không được lọc lại hoặc mất dòng chọn");
                return null;
            });
            Thread.sleep(300);
            check(edt(() -> (Integer) field(f, "maLanTaiCaThiMoiNhat")) == tai, "Sự kiện điền ô không sinh tải SQL muộn");
            edt(() -> {
                ((DatePicker) field(f, "lichNgayThi")).clear();
                ((JComboBox<?>) field(f, "cboLanThi")).setSelectedItem("1");
                return null;
            });
            await(() -> ((JTable) field(f, "tblCaThi")).getRowCount() == 1, "Đổi bộ lọc thủ công phải tải lại");
            System.out.println("PASS Swing chọn ca: chọn sau sắp xếp, đồng bộ ba ô, không tải vòng, bộ lọc thủ công hoạt động.");
        } finally { edt(() -> { f.dispose(); return null; }); }
    }

    static void capture(JFrame f, String file) throws Exception {
        edt(() -> {
            f.setSize(1360, 800); f.validate();
            BufferedImage picture = new BufferedImage(f.getContentPane().getWidth(), f.getContentPane().getHeight(), BufferedImage.TYPE_INT_RGB);
            var g = picture.createGraphics(); f.getContentPane().printAll(g); f.getContentPane().printAll(g); g.dispose();
            ImageIO.write(picture, "png", new File(file));
            return null;
        });
    }

    static void testReview() throws Exception {
        PhienSinhVien sv = ThiDAO.dangNhap("VFY00005");
        BaiThi b = ThiDAO.xemBaiThiDaNop(sv, "VFY01", 1);
        XemKetQua f = edt(() -> { XemKetQua x = new XemKetQua(sv, b); x.addNotify(); x.validate(); return x; });
        try {
            edt(() -> {
                JTable t = (JTable) field(f, "tblChiTietBaiThi");
                check(t.getColumnCount() == 9 && t.getRowCount() == 10, "Chi tiết đủ chín cột và các câu đã thi");
                check(t.getValueAt(0, 2).toString().contains("Nội dung"), "Hiện nội dung câu");
                for (int c = 3; c <= 6; c++) check(!t.getValueAt(0, c).toString().isBlank(), "Hiện đủ A/B/C/D");
                check("A".equals(t.getValueAt(2, 7)) && "A".equals(t.getValueAt(2, 8)), "Lựa chọn và đáp án đúng đúng cột");
                for (int row = 0; row < t.getRowCount(); row++) for (int c = 0; c < 9; c++)
                    check(!t.isCellEditable(row, c), "Bảng chi tiết phải chỉ đọc");
                check(t.getAutoResizeMode() == JTable.AUTO_RESIZE_OFF, "Cho cuộn ngang đọc đủ phương án");
                return null;
            });
            capture(f, "target/verify-bon-van-de/chi-tiet-bai-thi.png");
            System.out.println("PASS Swing chi tiết: STT/mã câu, nội dung, A/B/C/D, lựa chọn, đáp án đúng, chỉ đọc, xuống dòng.");
        } finally { edt(() -> { f.dispose(); return null; }); }
    }

    static void testExamHeartbeat() throws Exception {
        clear("VFY00004");
        PhienSinhVien sv = ThiDAO.dangNhap("VFY00004");
        BaiThi initial = ThiDAO.moBaiThi(sv, caThi());
        ThiDAO.tamDungBaiThi(sv, initial.caThi, 600000);
        admin("UPDATE dbo.TRANGTHAITHI SET NGAYTHI=DATEADD(day,-1,CONVERT(date,DATEADD(hour,7,SYSUTCDATETIME()))) WHERE MASV=N'VFY00004';");
        LamBaiThi f = edt(() -> { LamBaiThi x = new LamBaiThi(sv, caThi()); x.addNotify(); x.validate(); return x; });
        try {
            await(() -> field(f, "baiThi") != null, "Form không mở được bài");
            await(() -> !((Boolean) field(f, "dangDongBoThoiGian")) && ((AbstractButton) field(f, "rdoA")).isEnabled(), "Form chưa sẵn sàng");
            check(edt(() -> !((BaiThi) field(f, "baiThi")).daNop
                    && ((BaiThi) field(f, "baiThi")).thoiGianDaThiMillis == 600000
                    && ((javax.swing.JLabel) field(f, "lblThoiGianConLai")).getText().matches(".*(20:00|19:5[0-9])")),
                    "Form qua ngày tiếp tục từ 20 phút còn lại");
            edt(() -> { ((AbstractButton) field(f, "rdoA")).doClick(); return null; });
            await(() -> !((Boolean) field(f, "dangLuuTienDo")), "Không lưu được lựa chọn");
            Thread.sleep(2400);
            check(Long.parseLong(admin("SELECT THOIGIANDATHI_MS FROM dbo.TRANGTHAITHI WHERE MASV=N'VFY00004';")) >= 601500,
                    "Không trả lời vẫn phải lưu nhịp thời gian");
            capture(f, "target/verify-bon-van-de/lam-bai-thi.png");
            edt(() -> { f.dispose(); return null; });
            ((ExecutorService) field(f, "hangDoiLuuTienDoVaNopBai")).awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS);
            long saved = Long.parseLong(admin("SELECT THOIGIANDATHI_MS FROM dbo.TRANGTHAITHI WHERE MASV=N'VFY00004';"));
            Thread.sleep(1100);
            BaiThi tiep = ThiDAO.moBaiThi(sv, caThi());
            check(1_800_000L - tiep.thoiGianConLaiMillis == saved && "A".equals(tiep.danhSachCauHoi.get(0).getCauTraLoi()),
                    "Đóng/mở form giữ đáp án và không trừ thời gian đóng ứng dụng");
            ThiDAO.tamDungBaiThi(sv, tiep.caThi, tiep.thoiGianDaThiMillis);
            System.out.println("PASS Swing làm bài: tiếp tục qua ngày, lưu đáp án, nhịp hai giây khi đang đọc, đóng/mở giữ thời gian.");
        } finally { edt(() -> { f.dispose(); return null; }); }
    }

    static void testPassword() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        String login = "ttn_vfy_" + suffix, khac = "ttn_khac_" + suffix;
        String cu = "Vfy!Cu_" + suffix, moi = "Vfy!Moi_" + suffix;
        admin("INSERT dbo.GIAOVIEN(MAGV,HO,TEN) VALUES(N'VFYPWD01',N'Kiểm',N'Mật khẩu'),(N'VFYPWD02',N'Kiểm',N'Khác');"
                + "EXEC dbo.SP_TaoTaiKhoanQuanLy N'VFYPWD01',N'" + login + "',N'" + cu + "';"
                + "EXEC dbo.SP_TaoTaiKhoanQuanLy N'VFYPWD02',N'" + khac + "',N'" + cu + "';");
        try {
            PhienGiaoVien gv = QuanLyDAO.dangNhap(login, cu);
            check(gv != null && "VFYPWD01".equals(gv.getMaGV()), "Login SQL khác mã giáo viên");
            try (Connection cn = gv.moKetNoi(); var cs = cn.prepareCall("{call dbo.SP_DoiMatKhauQuanLy(?,?)}")) {
                cs.setString(1, khac); cs.setString(2, moi);
                try { cs.execute(); throw new AssertionError("Đổi được mật khẩu người khác"); }
                catch (SQLException e) { check(e.getErrorCode() == 51112, "SP kiểm tra login với ORIGINAL_LOGIN"); }
            }
            QuanLyDAO.doiMatKhau(gv, moi);
            check(QuanLyDAO.dangNhap(login, moi) != null, "Mật khẩu mới đăng nhập được");
            try { QuanLyDAO.dangNhap(login, cu); throw new AssertionError("Mật khẩu cũ còn dùng được"); }
            catch (SQLException e) { check(e.getErrorCode() == 18456, "Mật khẩu cũ bị từ chối"); }
            check(QuanLyDAO.dangNhap(khac, cu) != null, "Mật khẩu người khác không thay đổi");
            System.out.println("PASS mật khẩu: truyền login/new, login khác MAGV, chữ ký đủ quyền, không đổi tài khoản khác.");
        } finally {
            admin("DROP USER IF EXISTS [VFYPWD01]; DROP USER IF EXISTS [VFYPWD02];"
                    + " DELETE dbo.GIAOVIEN WHERE MAGV IN(N'VFYPWD01',N'VFYPWD02');"
                    + " DROP LOGIN [" + login + "]; DROP LOGIN [" + khac + "];");
        }
    }

    public static void main(String[] args) throws Exception {
        check("THITRACNGHIEM_VERIFY".equals(System.getProperty("thitracnghiem.database")), "Chỉ chạy trên database kiểm thử");
        new File("target/verify-bon-van-de").mkdirs();
        UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        try {
            testPassword();
            testDaoAndConcurrentSubmit();
            testChooser();
            testReview();
            testExamHeartbeat();
            System.out.println("PASS tất cả bốn vấn đề (SQL + JDBC + Swing).");
        } finally {
            edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
        }
    }
}
