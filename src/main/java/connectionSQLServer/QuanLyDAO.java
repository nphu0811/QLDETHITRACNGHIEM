package connectionSQLServer;

import com.microsoft.sqlserver.jdbc.SQLServerDataTable;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import models.CaThiQuanLy;
import models.CauHoiQuanLy;
import models.DiemMonHoc;
import models.GiaoVien;
import models.LopHoc;
import models.MonHoc;
import models.SinhVien;
import models.SoLuongCauHoiThi;
import models.TaiKhoanGiaoVien;
import session.LichSuUndo.Bang;
import session.LichSuUndo.PhamVi;
import session.PhienGiaoVien;

/** Gọi các SP hiện có. Form gọi hàm theo nghiệp vụ; mã I/U/D/R chỉ dùng trong DAO. */
public final class QuanLyDAO {
    // ĐĂNG NHẬP VÀ TÀI KHOẢN

    private QuanLyDAO() {
    }

    public static PhienGiaoVien dangNhap(String username, String password) throws SQLException {
        PhienGiaoVien giaoVien = new PhienGiaoVien(username, () -> KetNoiSQL.moKetNoiGiaoVien(username, password));
        try (Connection ketNoi = giaoVien.moKetNoi();
                CallableStatement lenh = ketNoi.prepareCall("{call dbo.SP_LayThongTinGiaoVien()}")) {
            lenh.setQueryTimeout(15);
            try (ResultSet dong = lenh.executeQuery()) {
                if (!dong.next()) {
                    return null;
                }
                giaoVien.setMaGV(dong.getString("MAGV").trim());
                giaoVien.setHo(dong.getString("HO"));
                giaoVien.setTen(dong.getString("TEN"));
                giaoVien.setSoDTLL(dong.getString("SODTLL"));
                giaoVien.setDiaChi(dong.getString("DIACHI"));
                return giaoVien;
            }
        }
    }

    public static ArrayList<TaiKhoanGiaoVien> layTatCaGiaoVienTaiKhoan(PhienGiaoVien giaoVien)
            throws SQLException {
        ArrayList<TaiKhoanGiaoVien> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LayTatCaGiaoVienTaiKhoan}")) {
            danhSach.add(TaiKhoanGiaoVien.tuDongBang(dong));
        }
        return danhSach;
    }

    public static void taoTaiKhoan(PhienGiaoVien giaoVien, String maGV, String login, String matKhau)
            throws SQLException {
        thucThiStoredProcedure(giaoVien, "{call dbo.SP_TaoTaiKhoanQuanLy(?, ?, ?)}", maGV, login, matKhau);
    }

    public static void xoaTaiKhoan(PhienGiaoVien giaoVien, String maGV, byte[] sidTaiKhoan)
            throws SQLException {
        thucThiStoredProcedure(giaoVien, "{call dbo.SP_XoaTaiKhoanGiaoVien(?, ?)}", maGV, sidTaiKhoan);
    }

    public static void doiMatKhau(PhienGiaoVien giaoVien, String matKhauMoi) throws SQLException {
        thucThiStoredProcedure(giaoVien, "{call dbo.SP_DoiMatKhauQuanLy(?, ?)}", giaoVien.getTenDangNhap(), matKhauMoi);
    }

    // MÔN HỌC

    public static ArrayList<MonHoc> layMonHoc(PhienGiaoVien giaoVien)
            throws SQLException {
        ArrayList<MonHoc> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LayMonHoc}")) {
            danhSach.add(MonHoc.tuDongBang(dong));
        }
        return danhSach;
    }

    public static ArrayList<MonHoc> timMonHoc(PhienGiaoVien giaoVien, String tuKhoa)
            throws SQLException {
        ArrayList<MonHoc> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_TimMonHoc(?)}", chuanHoaTuKhoa(tuKhoa))) {
            danhSach.add(MonHoc.tuDongBang(dong));
        }
        return danhSach;
    }

    public static ArrayList<MonHoc> layDanhMucMonHoc(PhienGiaoVien giaoVien) throws SQLException {
        return layMonHoc(giaoVien);
    }

    public static void themMonHoc(PhienGiaoVien giaoVien, List<MonHoc> cacMonHocMoi) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongMonHocChoGhi", "MAMH", "TENMH", "TENCU");
        for (MonHoc monHoc : cacMonHocMoi) {
            bang.addRow(monHoc.getMaMH(), monHoc.getTenMH(), null);
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.MON_HOC), "{call dbo.SP_ThemMonHoc(?, ?, ?)}", null, null, bang);
    }

    public static void capNhatMonHoc(PhienGiaoVien giaoVien,
            List<MonHoc> cacMonHocTruocKhiSua, List<MonHoc> cacMonHocSauKhiSua) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongMonHocChoGhi", "MAMH", "TENMH", "TENCU");
        for (int viTri = 0; viTri < cacMonHocSauKhiSua.size(); viTri++) {
            MonHoc monHocMoi = cacMonHocSauKhiSua.get(viTri);
            MonHoc monHocCu = cacMonHocTruocKhiSua.get(viTri);
            bang.addRow(monHocMoi.getMaMH(), monHocMoi.getTenMH(), monHocCu.getTenMH());
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.MON_HOC), "{call dbo.SP_HieuChinhMonHoc(?, ?, ?, ?)}", null, null, null, bang);
    }

    public static void xoaMonHoc(PhienGiaoVien giaoVien, String maMH, String tenCu)
            throws SQLException {
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.MON_HOC), "{call dbo.SP_XoaMonHoc(?, ?)}", maMH, tenCu);
    }

    public static void phucHoiMonHoc(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().phucHoi(new PhamVi(Bang.MON_HOC), buoc ->
                thucThiStoredProcedure(giaoVien, "{call dbo.SP_PhucHoiMonHoc(?)}", buoc));
    }

    // LỚP HỌC

    public static ArrayList<LopHoc> layLop(PhienGiaoVien giaoVien)
            throws SQLException {
        ArrayList<LopHoc> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LayLopQuanLy}")) {
            danhSach.add(LopHoc.tuDongBang(dong));
        }
        return danhSach;
    }

    public static ArrayList<LopHoc> timLop(PhienGiaoVien giaoVien, String tuKhoa)
            throws SQLException {
        ArrayList<LopHoc> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_TimLopQuanLy(?)}", chuanHoaTuKhoa(tuKhoa))) {
            danhSach.add(LopHoc.tuDongBang(dong));
        }
        return danhSach;
    }

    public static void themLop(PhienGiaoVien giaoVien, List<LopHoc> danhSach) throws SQLException {
        ghiLop(giaoVien, "I", danhSach);
    }

    public static void capNhatLop(PhienGiaoVien giaoVien, List<LopHoc> danhSach) throws SQLException {
        ghiLop(giaoVien, "U", danhSach);
    }

    private static void ghiLop(PhienGiaoVien giaoVien, String thaoTac, List<LopHoc> danhSach)
            throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongLopChoGhi", "MALOP", "TENLOP");
        for (LopHoc lop : danhSach) {
            bang.addRow(lop.maLop(), lop.tenLop());
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.LOP), "{call dbo.SP_GhiLop(?, ?, ?, ?)}", thaoTac, null, null, bang);
    }

    public static void xoaLop(PhienGiaoVien giaoVien, String maLop)
            throws SQLException {
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.LOP), "{call dbo.SP_GhiLop(?, ?)}", "D", maLop);
    }

    public static void phucHoiLop(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().phucHoi(new PhamVi(Bang.LOP), buoc ->
                thucThiStoredProcedure(giaoVien, "EXEC dbo.SP_GhiLop @ThaoTac = 'R', @Buoc = ?", buoc));
    }

    // SINH VIÊN

    public static ArrayList<SinhVien> laySinhVien(PhienGiaoVien giaoVien, String maLop)
            throws SQLException {
        ArrayList<SinhVien> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LaySinhVienQuanLy(?)}", maLop)) {
            danhSach.add(SinhVien.tuDongBang(dong));
        }
        return danhSach;
    }

    public static ArrayList<SinhVien> timSinhVien(PhienGiaoVien giaoVien, String maLop, String tuKhoa)
            throws SQLException {
        ArrayList<SinhVien> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_TimSinhVienQuanLy(?, ?)}", maLop, chuanHoaTuKhoa(tuKhoa))) {
            danhSach.add(SinhVien.tuDongBang(dong));
        }
        return danhSach;
    }

    public static void themSinhVien(PhienGiaoVien giaoVien, List<SinhVien> danhSach) throws SQLException {
        ghiSinhVien(giaoVien, "I", danhSach);
    }

    public static void capNhatSinhVien(PhienGiaoVien giaoVien, List<SinhVien> danhSach) throws SQLException {
        ghiSinhVien(giaoVien, "U", danhSach);
    }

    private static void ghiSinhVien(PhienGiaoVien giaoVien, String thaoTac, List<SinhVien> danhSach)
            throws SQLException {
        if (danhSach.isEmpty()) {
            throw new SQLException("Chưa có sinh viên để ghi.");
        }
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongSinhVienChoGhi", "MASV", "HO", "TEN");
        bang.addColumnMetadata("NGAYSINH", Types.DATE);
        bang.addColumnMetadata("DIACHI", Types.NVARCHAR);
        bang.addColumnMetadata("MALOP", Types.NVARCHAR);
        for (SinhVien sinhVien : danhSach) {
            bang.addRow(sinhVien.maSV(), sinhVien.ho(), sinhVien.ten(),
                    sinhVien.ngaySinh(), sinhVien.diaChi(), sinhVien.maLop());
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.SINH_VIEN, danhSach.get(0).maLop()),
                "{call dbo.SP_GhiSinhVien(?, ?, ?, ?, ?, ?, ?, ?)}",
                thaoTac, null, null, null, null, null, null, bang);
    }

    public static void xoaSinhVien(PhienGiaoVien giaoVien, String maSV, String maLop)
            throws SQLException {
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.SINH_VIEN, maLop), "{call dbo.SP_GhiSinhVien(?, ?, ?)}", "D", maSV, maLop);
    }

    public static void phucHoiSinhVien(PhienGiaoVien giaoVien, String maLop) throws SQLException {
        giaoVien.getLichSuUndo().phucHoi(new PhamVi(Bang.SINH_VIEN, maLop), buoc ->
                thucThiStoredProcedure(giaoVien, "EXEC dbo.SP_GhiSinhVien @ThaoTac = 'R', @MaLop = ?, @Buoc = ?", maLop, buoc));
    }

    // GIÁO VIÊN

    public static ArrayList<GiaoVien> layGiaoVien(PhienGiaoVien giaoVien)
            throws SQLException {
        ArrayList<GiaoVien> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LayGiaoVienQuanLy}")) {
            danhSach.add(GiaoVien.tuDongBang(dong));
        }
        return danhSach;
    }

    public static ArrayList<GiaoVien> timGiaoVien(PhienGiaoVien giaoVien, String tuKhoa)
            throws SQLException {
        ArrayList<GiaoVien> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_TimGiaoVienQuanLy(?)}", chuanHoaTuKhoa(tuKhoa))) {
            danhSach.add(GiaoVien.tuDongBang(dong));
        }
        return danhSach;
    }

    public static void themGiaoVien(PhienGiaoVien giaoVien, List<GiaoVien> danhSach) throws SQLException {
        ghiGiaoVien(giaoVien, "I", danhSach);
    }

    public static void capNhatGiaoVien(PhienGiaoVien giaoVien, List<GiaoVien> danhSach) throws SQLException {
        ghiGiaoVien(giaoVien, "U", danhSach);
    }

    private static void ghiGiaoVien(PhienGiaoVien giaoVien, String thaoTac, List<GiaoVien> danhSach)
            throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongGiaoVienChoGhi", "MAGV", "HO", "TEN", "SODTLL", "DIACHI");
        for (GiaoVien giaoVienCanGhi : danhSach) {
            bang.addRow(giaoVienCanGhi.maGV(), giaoVienCanGhi.ho(), giaoVienCanGhi.ten(),
                    giaoVienCanGhi.soDienThoai(), giaoVienCanGhi.diaChi());
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.GIAO_VIEN), "{call dbo.SP_GhiGiaoVien(?, ?, ?, ?, ?, ?, ?)}",
                thaoTac, null, null, null, null, null, bang);
    }

    public static void xoaGiaoVien(PhienGiaoVien giaoVien, String maGV)
            throws SQLException {
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.GIAO_VIEN), "{call dbo.SP_GhiGiaoVien(?, ?)}", "D", maGV);
    }

    public static void phucHoiGiaoVien(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().phucHoi(new PhamVi(Bang.GIAO_VIEN), buoc ->
                thucThiStoredProcedure(giaoVien, "EXEC dbo.SP_GhiGiaoVien @ThaoTac = 'R', @Buoc = ?", buoc));
    }

    // BỘ ĐỀ

    public static ArrayList<CauHoiQuanLy> layBoDe(PhienGiaoVien giaoVien)
            throws SQLException {
        ArrayList<CauHoiQuanLy> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LayBoDeQuanLy}")) {
            danhSach.add(CauHoiQuanLy.tuDongBang(dong));
        }
        return danhSach;
    }

    public static ArrayList<CauHoiQuanLy> timBoDe(PhienGiaoVien giaoVien, String tuKhoa)
            throws SQLException {
        ArrayList<CauHoiQuanLy> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_TimBoDeQuanLy(?)}", chuanHoaTuKhoa(tuKhoa))) {
            danhSach.add(CauHoiQuanLy.tuDongBang(dong));
        }
        return danhSach;
    }

    public static void themBoDe(PhienGiaoVien giaoVien, List<CauHoiQuanLy> danhSach) throws SQLException {
        ghiBoDe(giaoVien, "I", danhSach);
    }

    public static void capNhatBoDe(PhienGiaoVien giaoVien, List<CauHoiQuanLy> danhSach) throws SQLException {
        ghiBoDe(giaoVien, "U", danhSach);
    }

    private static void ghiBoDe(PhienGiaoVien giaoVien, String thaoTac, List<CauHoiQuanLy> danhSach)
            throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongCauHoiChoGhi");
        bang.addColumnMetadata("STT", Types.INTEGER);
        bang.addColumnMetadata("CAUHOI", Types.INTEGER);
        for (String cot : List.of("MAMH", "TRINHDO", "NOIDUNG", "A", "B", "C", "D", "DAP_AN", "MAGV")) {
            bang.addColumnMetadata(cot, Types.NVARCHAR);
        }
        int soThuTu = 1;
        for (CauHoiQuanLy cauHoi : danhSach) {
            // SP nhận MAGV = null để dùng giáo viên của tài khoản SQL đang kết nối.
            bang.addRow(soThuTu++, cauHoi.maCauHoi(), cauHoi.maMH(), cauHoi.trinhDo(),
                    cauHoi.noiDung(), cauHoi.phuongAnA(), cauHoi.phuongAnB(),
                    cauHoi.phuongAnC(), cauHoi.phuongAnD(), cauHoi.dapAn(), null);
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.BO_DE), "{call dbo.SP_GhiBoDe(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)}",
                thaoTac, null, null, null, null, null, null, null, null, null, bang);
    }

    public static void xoaCauHoi(PhienGiaoVien giaoVien, int soCau)
            throws SQLException {
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.BO_DE), "{call dbo.SP_GhiBoDe(?, ?)}", "D", soCau);
    }

    public static void phucHoiBoDe(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().phucHoi(new PhamVi(Bang.BO_DE), buoc ->
                thucThiStoredProcedure(giaoVien, "EXEC dbo.SP_GhiBoDe @ThaoTac = 'R', @Buoc = ?", buoc));
    }

    public static SoLuongCauHoiThi demCauHoiThi(PhienGiaoVien giaoVien, String maMH, String trinhDo)
            throws SQLException {
        Object[] soLuong = docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_DemCauHoiThi(?, ?)}", maMH, trinhDo).get(0);
        return new SoLuongCauHoiThi(((Number) soLuong[0]).intValue(), ((Number) soLuong[1]).intValue());
    }

    // CA THI

    public static ArrayList<CaThiQuanLy> layCaThi(PhienGiaoVien giaoVien)
            throws SQLException {
        ArrayList<CaThiQuanLy> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_LayCaThiQuanLy}")) {
            danhSach.add(CaThiQuanLy.tuDongBang(dong));
        }
        return danhSach;
    }

    public static void themCaThi(PhienGiaoVien giaoVien, List<CaThiQuanLy> danhSach) throws SQLException {
        ghiCaThi(giaoVien, "I", danhSach);
    }

    public static void capNhatCaThi(PhienGiaoVien giaoVien, List<CaThiQuanLy> danhSach) throws SQLException {
        ghiCaThi(giaoVien, "U", danhSach);
    }

    private static void ghiCaThi(PhienGiaoVien giaoVien, String thaoTac, List<CaThiQuanLy> danhSach)
            throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongCaThiChoGhi", "MALOP", "MAMH");
        bang.addColumnMetadata("LAN", Types.SMALLINT);
        bang.addColumnMetadata("TRINHDO", Types.NVARCHAR);
        bang.addColumnMetadata("NGAYTHI", Types.DATE);
        bang.addColumnMetadata("SOCAUTHI", Types.SMALLINT);
        bang.addColumnMetadata("THOIGIAN", Types.SMALLINT);
        bang.addColumnMetadata("MAGV", Types.NVARCHAR);
        for (CaThiQuanLy caThi : danhSach) {
            bang.addRow(caThi.maLop(), caThi.maMH(), caThi.lanThi(), caThi.trinhDo(),
                    caThi.ngayThi(), caThi.soCauThi(), caThi.thoiGianThi(), null);
        }
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.CA_THI), "{call dbo.SP_GhiCaThiQuanLy(?, ?, ?, ?, ?, ?, ?, ?, ?)}",
                thaoTac, null, null, null, null, null, null, null, bang);
    }

    public static void xoaCaThi(PhienGiaoVien giaoVien, String maLop, String maMH, int lan)
            throws SQLException {
        ghiVaLuuUndo(giaoVien, new PhamVi(Bang.CA_THI), "{call dbo.SP_GhiCaThiQuanLy(?, ?, ?, ?)}", "D", maLop, maMH, lan);
    }

    public static void phucHoiCaThi(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().phucHoi(new PhamVi(Bang.CA_THI), buoc ->
                thucThiStoredProcedure(giaoVien, "EXEC dbo.SP_GhiCaThiQuanLy @ThaoTac = 'R', @Buoc = ?", buoc));
    }

    // BẢNG ĐIỂM

    public static ArrayList<DiemMonHoc> layBangDiemMonHoc(PhienGiaoVien giaoVien, String maLop, String maMH, int lan)
            throws SQLException {
        ArrayList<DiemMonHoc> danhSach = new ArrayList<>();
        for (Object[] dong : docCacDongTuStoredProcedure(giaoVien, "{call dbo.SP_BangDiemMonHocQuanLy(?, ?, ?)}", maLop, maMH, lan)) {
            danhSach.add(DiemMonHoc.tuDongBang(dong));
        }
        return danhSach;
    }

    private static void ghiVaLuuUndo(PhienGiaoVien giaoVien, PhamVi phamVi, String sql, Object... thamSo)
            throws SQLException {
        String buoc;
        try (Connection ketNoi = giaoVien.moKetNoi();
                CallableStatement lenh = ketNoi.prepareCall(sql)) {
            // Nếu DB vừa được phục hồi từ bản cũ và SP chưa trả bước Undo, hủy cả lần ghi.
            ketNoi.setAutoCommit(false);
            try {
                ganThamSo(lenh, thamSo);
                try (ResultSet ketQua = lenh.executeQuery()) {
                    if (!ketQua.next() || (buoc = ketQua.getNString("BuocUndo")) == null) {
                        throw new SQLException("Không nhận được dữ liệu phục hồi từ SQL Server.");
                    }
                }
                ketNoi.commit();
            } catch (SQLException loi) {
                try {
                    ketNoi.rollback();
                } catch (SQLException loiHuy) {
                    loi.addSuppressed(loiHuy);
                }
                throw loi;
            }
            giaoVien.getLichSuUndo().ghiNhan(phamVi, buoc);
        }
    }

    // GỌI SQL DÙNG CHUNG — I: THÊM, U: SỬA, D: XÓA, R: PHỤC HỒI

    private static String chuanHoaTuKhoa(String tuKhoa) {
        if (tuKhoa == null) {
            return null;
        }
        String sach = tuKhoa.strip();
        return sach.isEmpty() ? null : sach;
    }

    private static SQLServerDataTable taoBangThamSoChoStoredProcedure(String tenKieu, String... cotChuoi) throws SQLException {
        SQLServerDataTable bang = new SQLServerDataTable();
        bang.setTvpName("dbo." + tenKieu);
        for (String cot : cotChuoi) {
            bang.addColumnMetadata(cot, Types.NVARCHAR);
        }
        return bang;
    }

    private static ArrayList<Object[]> docCacDongTuStoredProcedure(PhienGiaoVien giaoVien, String sql, Object... thamSo)
            throws SQLException {
        ArrayList<Object[]> danhSach = new ArrayList<>();
        try (Connection ketNoi = giaoVien.moKetNoi();
                CallableStatement lenh = ketNoi.prepareCall(sql)) {
            ganThamSo(lenh, thamSo);
            try (ResultSet ketQua = lenh.executeQuery()) {
                int soCot = ketQua.getMetaData().getColumnCount();
                while (ketQua.next()) {
                    Object[] dong = new Object[soCot];
                    for (int cot = 0; cot < soCot; cot++) {
                        dong[cot] = ketQua.getObject(cot + 1);
                    }
                    danhSach.add(dong);
                }
            }
        }
        return danhSach;
    }

    private static void thucThiStoredProcedure(PhienGiaoVien giaoVien, String sql, Object... thamSo) throws SQLException {
        try (Connection ketNoi = giaoVien.moKetNoi();
                CallableStatement lenh = ketNoi.prepareCall(sql)) {
            ganThamSo(lenh, thamSo);
            lenh.execute();
        }
    }

    private static void ganThamSo(CallableStatement lenh, Object[] thamSo) throws SQLException {
        lenh.setQueryTimeout(15);
        for (int i = 0; i < thamSo.length; i++) {
            if (thamSo[i] instanceof String chuoi) {
                lenh.setNString(i + 1, chuoi);
            } else {
                lenh.setObject(i + 1, thamSo[i]);
            }
        }
    }
}
