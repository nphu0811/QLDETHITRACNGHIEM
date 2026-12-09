import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import session.PhienSinhVien;

/** Khởi tạo và bố trí đủ 18 màn hình; không hiển thị cửa sổ hay kết nối SQL thật. */
public final class KiemTraKhoiTaoManHinh {
    public static void main(String[] args) throws Exception {
        PhienSinhVien phienGia = new PhienSinhVien() {
            @Override
            public Connection moKetNoi() {
                return ketNoiTraDanhSachRong();
            }
        };
        List<Supplier<JFrame>> cacManHinh = List.of(
                dangNhapdangKy.DangNhap::new,
                dangNhapdangKy.DangNhapSV::new,
                quanly.NhapMonHoc::new,
                quanly.NhapLopSinhVien::new,
                quanly.NhapGiaoVien::new,
                quanly.NhapBoDe::new,
                quanly.ChuanBiThi::new,
                taikhoan.TaoTaiKhoan::new,
                taikhoan.DoiMatKhau::new,
                trangchu.TrangChuGV::new,
                trangchu.TrangChuSV::new,
                hethong.SaoLuuPhucHoi::new,
                () -> new thi.ChonCaThi(phienGia),
                thi.LamBaiThi::new,
                thi.KetQuaThi::new,
                baocao.BangDiemMonHoc::new,
                baocao.BangDiemSinhVien::new,
                baocao.XemKetQua::new);
        SwingUtilities.invokeAndWait(() -> {
            for (Supplier<JFrame> taoManHinh : cacManHinh) {
                JFrame manHinh = taoManHinh.get();
                try {
                    manHinh.addNotify();
                    manHinh.validate();
                    if (manHinh.getContentPane().getComponentCount() == 0) {
                        throw new AssertionError("Màn hình không có nội dung: " + manHinh.getClass().getName());
                    }
                } finally {
                    manHinh.dispose();
                }
            }
        });
        System.out.println("PASS: khoi tao va bo tri du 18 man hinh, khong ket noi SQL that.");
    }

    private static Connection ketNoiTraDanhSachRong() {
        ResultSet ketQua = (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(), new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> giaTriMacDinh(method.getReturnType()));
        CallableStatement lenh = (CallableStatement) Proxy.newProxyInstance(
                CallableStatement.class.getClassLoader(), new Class<?>[]{CallableStatement.class},
                (proxy, method, args) -> method.getName().equals("executeQuery")
                        ? ketQua : giaTriMacDinh(method.getReturnType()));
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> method.getName().equals("prepareCall")
                        ? lenh : giaTriMacDinh(method.getReturnType()));
    }

    private static Object giaTriMacDinh(Class<?> kieu) {
        if (kieu == boolean.class) {
            return false;
        }
        if (kieu == int.class) {
            return 0;
        }
        return null;
    }
}
