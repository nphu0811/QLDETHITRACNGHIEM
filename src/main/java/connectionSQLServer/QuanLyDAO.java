package connectionSQLServer;

import com.microsoft.sqlserver.jdbc.SQLServerDataTable;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import models.CaThiQuanLy;
import models.CauHoiQuanLy;
import models.DiemMonHoc;
import models.GiaoVien;
import models.LopHoc;
import models.MonHoc;
import models.SinhVien;
import models.SoLuongCauHoiThi;
import models.TaiKhoanGiaoVien;
import session.LichSuUndo.Loai;
import session.LichSuUndo.NganXep;
import session.LichSuUndo.ThaoTacUndo;
import session.PhienGiaoVien;

/** Gọi các SP hiện có. Form gọi hàm theo nghiệp vụ; mã I/U/D chỉ dùng trong DAO. */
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

    public static void themMonHoc(PhienGiaoVien gv, List<MonHoc> danhSach) throws SQLException {
        ghi(gv, gv.getLichSuUndo().monHoc, Loai.THEM, MonHoc::tuDongBang,
                lenhMonHoc(Loai.THEM, List.of(), danhSach));
    }

    public static void capNhatMonHoc(PhienGiaoVien gv, List<MonHoc> truoc, List<MonHoc> sau) throws SQLException {
        ghi(gv, gv.getLichSuUndo().monHoc, Loai.HIEU_CHINH, MonHoc::tuDongBang,
                lenhMonHoc(Loai.HIEU_CHINH, truoc, sau));
    }

    public static void xoaMonHoc(PhienGiaoVien gv, String maMH, String tenCu) throws SQLException {
        ghi(gv, gv.getLichSuUndo().monHoc, Loai.XOA, MonHoc::tuDongBang,
                new LenhSQL("{call dbo.SP_XoaMonHoc(?, ?)}", maMH, tenCu));
    }

    public static void phucHoiMonHoc(PhienGiaoVien gv) throws SQLException {
        gv.getLichSuUndo().monHoc.phucHoi(nguoc ->
                ghiNguoc(gv, nguoc, MonHoc::tuDongBang, lenhMonHoc(nguoc.loai(), nguoc.truoc(), nguoc.sau())));
    }

    private static LenhSQL lenhMonHoc(Loai loai, List<MonHoc> truoc, List<MonHoc> sau) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongMonHocChoGhi", "MAMH", "TENMH", "TENCU");
        List<MonHoc> danhSach = loai == Loai.XOA ? truoc : sau;
        for (int i = 0; i < danhSach.size(); i++) {
            MonHoc mon = danhSach.get(i);
            String tenCu = loai == Loai.THEM ? null : truoc.get(i).getTenMH();
            bang.addRow(mon.getMaMH(), mon.getTenMH(), tenCu);
        }
        return switch (loai) {
            case THEM -> new LenhSQL("{call dbo.SP_ThemMonHoc(?, ?, ?)}", null, null, bang);
            case HIEU_CHINH -> new LenhSQL("{call dbo.SP_HieuChinhMonHoc(?, ?, ?, ?)}", null, null, null, bang);
            case XOA -> new LenhSQL("{call dbo.SP_XoaMonHoc(?, ?, ?)}", null, null, bang);
        };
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
        ghi(giaoVien, giaoVien.getLichSuUndo().lop, Loai.THEM, LopHoc::tuDongBang,
                lenhLop(Loai.THEM, danhSach));
    }

    public static void capNhatLop(PhienGiaoVien giaoVien, List<LopHoc> danhSach) throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().lop, Loai.HIEU_CHINH, LopHoc::tuDongBang,
                lenhLop(Loai.HIEU_CHINH, danhSach));
    }

    public static void xoaLop(PhienGiaoVien giaoVien, String maLop)
            throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().lop, Loai.XOA, LopHoc::tuDongBang,
                new LenhSQL("{call dbo.SP_GhiLop(?, ?)}", "D", maLop));
    }

    public static void phucHoiLop(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().lop.phucHoi(nguoc ->
                ghiNguoc(giaoVien, nguoc, LopHoc::tuDongBang, lenhLop(nguoc.loai(), nguoc.dongCanGhi())));
    }

    private static LenhSQL lenhLop(Loai loai, List<LopHoc> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongLopChoGhi", "MALOP", "TENLOP");
        for (LopHoc lop : danhSach) {
            bang.addRow(lop.maLop(), lop.tenLop());
        }
        return new LenhSQL("{call dbo.SP_GhiLop(?, ?, ?, ?)}", maLenh(loai), null, null, bang);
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
        if (danhSach.isEmpty()) {
            throw new SQLException("Chưa có sinh viên để ghi.");
        }
        String maLop = danhSach.get(0).maLop();
        ghi(giaoVien, giaoVien.getLichSuUndo().sinhVien(maLop), Loai.THEM, SinhVien::tuDongBang,
                lenhSinhVien(Loai.THEM, danhSach));
    }

    public static void capNhatSinhVien(PhienGiaoVien giaoVien, List<SinhVien> danhSach) throws SQLException {
        if (danhSach.isEmpty()) {
            throw new SQLException("Chưa có sinh viên để ghi.");
        }
        String maLop = danhSach.get(0).maLop();
        ghi(giaoVien, giaoVien.getLichSuUndo().sinhVien(maLop), Loai.HIEU_CHINH, SinhVien::tuDongBang,
                lenhSinhVien(Loai.HIEU_CHINH, danhSach));
    }

    public static void xoaSinhVien(PhienGiaoVien giaoVien, String maSV, String maLop)
            throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().sinhVien(maLop), Loai.XOA, SinhVien::tuDongBang,
                new LenhSQL("{call dbo.SP_GhiSinhVien(?, ?, ?)}", "D", maSV, maLop));
    }

    public static void phucHoiSinhVien(PhienGiaoVien giaoVien, String maLop) throws SQLException {
        giaoVien.getLichSuUndo().sinhVien(maLop).phucHoi(nguoc ->
                ghiNguoc(giaoVien, nguoc, SinhVien::tuDongBang, lenhSinhVien(nguoc.loai(), nguoc.dongCanGhi())));
    }

    private static LenhSQL lenhSinhVien(Loai loai, List<SinhVien> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongSinhVienChoGhi", "MASV", "HO", "TEN");
        bang.addColumnMetadata("NGAYSINH", Types.DATE);
        bang.addColumnMetadata("DIACHI", Types.NVARCHAR);
        bang.addColumnMetadata("MALOP", Types.NVARCHAR);
        for (SinhVien sinhVien : danhSach) {
            bang.addRow(sinhVien.maSV(), sinhVien.ho(), sinhVien.ten(),
                    sinhVien.ngaySinh(), sinhVien.diaChi(), sinhVien.maLop());
        }
        return new LenhSQL("{call dbo.SP_GhiSinhVien(?, ?, ?, ?, ?, ?, ?, ?)}",
                maLenh(loai), null, null, null, null, null, null, bang);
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
        ghi(giaoVien, giaoVien.getLichSuUndo().giaoVien, Loai.THEM, GiaoVien::tuDongBang,
                lenhGiaoVien(Loai.THEM, danhSach));
    }

    public static void capNhatGiaoVien(PhienGiaoVien giaoVien, List<GiaoVien> danhSach) throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().giaoVien, Loai.HIEU_CHINH, GiaoVien::tuDongBang,
                lenhGiaoVien(Loai.HIEU_CHINH, danhSach));
    }

    public static void xoaGiaoVien(PhienGiaoVien giaoVien, String maGV)
            throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().giaoVien, Loai.XOA, GiaoVien::tuDongBang,
                new LenhSQL("{call dbo.SP_GhiGiaoVien(?, ?)}", "D", maGV));
    }

    public static void phucHoiGiaoVien(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().giaoVien.phucHoi(nguoc ->
                ghiNguoc(giaoVien, nguoc, GiaoVien::tuDongBang, lenhGiaoVien(nguoc.loai(), nguoc.dongCanGhi())));
    }

    private static LenhSQL lenhGiaoVien(Loai loai, List<GiaoVien> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongGiaoVienChoGhi", "MAGV", "HO", "TEN", "SODTLL", "DIACHI");
        for (GiaoVien giaoVienCanGhi : danhSach) {
            bang.addRow(giaoVienCanGhi.maGV(), giaoVienCanGhi.ho(), giaoVienCanGhi.ten(),
                    giaoVienCanGhi.soDienThoai(), giaoVienCanGhi.diaChi());
        }
        return new LenhSQL("{call dbo.SP_GhiGiaoVien(?, ?, ?, ?, ?, ?, ?)}",
                maLenh(loai), null, null, null, null, null, bang);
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
        ghi(giaoVien, giaoVien.getLichSuUndo().boDe, Loai.THEM, CauHoiQuanLy::tuDongBang,
                lenhBoDe(Loai.THEM, danhSach));
    }

    public static void capNhatBoDe(PhienGiaoVien giaoVien, List<CauHoiQuanLy> danhSach) throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().boDe, Loai.HIEU_CHINH, CauHoiQuanLy::tuDongBang,
                lenhBoDe(Loai.HIEU_CHINH, danhSach));
    }

    public static void xoaCauHoi(PhienGiaoVien giaoVien, int soCau)
            throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().boDe, Loai.XOA, CauHoiQuanLy::tuDongBang,
                new LenhSQL("{call dbo.SP_GhiBoDe(?, ?)}", "D", soCau));
    }

    public static void phucHoiBoDe(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().boDe.phucHoi(nguoc ->
                ghiNguoc(giaoVien, nguoc, CauHoiQuanLy::tuDongBang, lenhBoDe(nguoc.loai(), nguoc.dongCanGhi())));
    }

    private static LenhSQL lenhBoDe(Loai loai, List<CauHoiQuanLy> danhSach) throws SQLException {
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
        return new LenhSQL("{call dbo.SP_GhiBoDe(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)}",
                maLenh(loai), null, null, null, null, null, null, null, null, null, bang);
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
        ghi(giaoVien, giaoVien.getLichSuUndo().caThi, Loai.THEM, CaThiQuanLy::tuDongBang,
                lenhCaThi(Loai.THEM, danhSach));
    }

    public static void capNhatCaThi(PhienGiaoVien giaoVien, List<CaThiQuanLy> danhSach) throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().caThi, Loai.HIEU_CHINH, CaThiQuanLy::tuDongBang,
                lenhCaThi(Loai.HIEU_CHINH, danhSach));
    }

    public static void xoaCaThi(PhienGiaoVien giaoVien, String maLop, String maMH, int lan)
            throws SQLException {
        ghi(giaoVien, giaoVien.getLichSuUndo().caThi, Loai.XOA, CaThiQuanLy::tuDongBang,
                new LenhSQL("{call dbo.SP_GhiCaThiQuanLy(?, ?, ?, ?)}", "D", maLop, maMH, lan));
    }

    public static void phucHoiCaThi(PhienGiaoVien giaoVien) throws SQLException {
        giaoVien.getLichSuUndo().caThi.phucHoi(nguoc ->
                ghiNguoc(giaoVien, nguoc, CaThiQuanLy::tuDongBang, lenhCaThi(nguoc.loai(), nguoc.dongCanGhi())));
    }

    private static LenhSQL lenhCaThi(Loai loai, List<CaThiQuanLy> danhSach) throws SQLException {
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
        return new LenhSQL("{call dbo.SP_GhiCaThiQuanLy(?, ?, ?, ?, ?, ?, ?, ?, ?)}",
                maLenh(loai), null, null, null, null, null, null, null, bang);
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

    // Cả Ghi và Phục hồi đều dùng các lệnh thêm, sửa, xóa của từng bảng.
    private record LenhSQL(String sql, Object... thamSo) {}

    private static String maLenh(Loai loai) {
        return switch (loai) {
            case THEM -> "I";
            case HIEU_CHINH -> "U";
            case XOA -> "D";
        };
    }

    private static <T> void ghi(PhienGiaoVien gv, NganXep<T> lichSu, Loai loai,
            Function<Object[], T> docDong, LenhSQL lenh) throws SQLException {
        ThaoTacUndo<T> daGhi = thucHienGhi(gv, loai, docDong, lenh, null);
        lichSu.ghiNhan(daGhi);
    }

    private static <T> void ghiNguoc(PhienGiaoVien gv, ThaoTacUndo<T> nguoc,
            Function<Object[], T> docDong, LenhSQL lenh) throws SQLException {
        // Không push khi đang Undo.
        thucHienGhi(gv, nguoc.loai(), docDong, lenh, nguoc);
    }

    private static <T> ThaoTacUndo<T> thucHienGhi(PhienGiaoVien gv, Loai loai,
            Function<Object[], T> docDong, LenhSQL lenh, ThaoTacUndo<T> mongDoi) throws SQLException {
        try (Connection ketNoi = gv.moKetNoi();
                CallableStatement cauLenh = ketNoi.prepareCall(lenh.sql())) {
            ketNoi.setAutoCommit(false);
            try {
                ganThamSo(cauLenh, lenh.thamSo());
                ThaoTacUndo<T> thucTe;
                try (ResultSet rs = cauLenh.executeQuery()) {
                    thucTe = docKetQuaGhi(rs, loai, docDong);
                }
                // SP giữ khóa đến khi JDBC commit. Nếu dòng đã đổi, hủy cả đợt.
                if (mongDoi != null && !mongDoi.equals(thucTe)) {
                    throw new SQLException("Dữ liệu đã thay đổi. Không thể phục hồi đợt này.", "S0001", 51122);
                }
                ketNoi.commit();
                return thucTe;
            } catch (SQLException | RuntimeException loi) {
                try {
                    ketNoi.rollback();
                } catch (SQLException loiHuy) {
                    loi.addSuppressed(loiHuy);
                }
                throw loi;
            }
        }
    }

    /** SP trả hai nhóm cột cùng thứ tự trên một dòng để ghép đúng dữ liệu cũ và mới. */
    private static <T> ThaoTacUndo<T> docKetQuaGhi(ResultSet rs, Loai loai,
            Function<Object[], T> docDong) throws SQLException {
        int soCot = rs.getMetaData().getColumnCount();
        if (soCot < 2 || soCot % 2 != 0) {
            throw new SQLException("Hãy cập nhật các thủ tục ghi dữ liệu trên SQL Server.");
        }
        int n = soCot / 2;
        List<T> truoc = new ArrayList<>();
        List<T> sau = new ArrayList<>();
        while (rs.next()) {
            if (loai != Loai.THEM) truoc.add(docDong.apply(docNhomCot(rs, 1, n)));
            if (loai != Loai.XOA) sau.add(docDong.apply(docNhomCot(rs, n + 1, n)));
        }
        if (truoc.isEmpty() && sau.isEmpty()) {
            throw new SQLException("Không có dòng nào được ghi.");
        }
        return new ThaoTacUndo<>(loai, truoc, sau);
    }

    private static Object[] docNhomCot(ResultSet rs, int batDau, int soCot) throws SQLException {
        Object[] dong = new Object[soCot];
        for (int i = 0; i < soCot; i++) {
            dong[i] = rs.getObject(batDau + i);
        }
        return dong;
    }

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
