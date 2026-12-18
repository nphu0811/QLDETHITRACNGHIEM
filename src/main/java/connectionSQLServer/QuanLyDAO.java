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
import session.LichSuUndo.Loai;
import session.LichSuUndo.ThaoTacUndo;
import session.PhienGiaoVien;

/** Mỗi thao tác dùng cùng một SP khi ghi bình thường và khi phục hồi. */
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

    public static void themMonHoc(PhienGiaoVien gv, List<MonHoc> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<MonHoc>(Loai.THEM, List.of(), danhSach);
        thucHienMonHoc(gv, buoc);
        gv.getLichSuUndo().monHoc.ghiNhan(buoc);
    }

    public static void hieuChinhMonHoc(PhienGiaoVien gv, List<MonHoc> truoc, List<MonHoc> sau) throws SQLException {
        var buoc = new ThaoTacUndo<MonHoc>(Loai.HIEU_CHINH, truoc, sau);
        thucHienMonHoc(gv, buoc);
        gv.getLichSuUndo().monHoc.ghiNhan(buoc);
    }

    public static void xoaMonHoc(PhienGiaoVien gv, List<MonHoc> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<MonHoc>(Loai.XOA, danhSach, List.of());
        thucHienMonHoc(gv, buoc);
        gv.getLichSuUndo().monHoc.ghiNhan(buoc);
    }

    public static void phucHoiMonHoc(PhienGiaoVien gv) throws SQLException {
        gv.getLichSuUndo().monHoc.phucHoi(nguoc -> thucHienMonHoc(gv, nguoc));
    }

    private static void thucHienMonHoc(PhienGiaoVien gv, ThaoTacUndo<MonHoc> buoc) throws SQLException {
        switch (buoc.loai()) {
            case THEM -> thucThiStoredProcedure(gv, "{call dbo.SP_ThemMonHoc(?)}", bangMonHoc(buoc.sau()));
            case HIEU_CHINH -> thucThiStoredProcedure(gv, "{call dbo.SP_HieuChinhMonHoc(?, ?)}",
                    bangMonHoc(buoc.truoc()), bangMonHoc(buoc.sau()));
            case XOA -> thucThiStoredProcedure(gv, "{call dbo.SP_XoaMonHoc(?)}", bangMonHoc(buoc.truoc()));
        }
    }

    private static SQLServerDataTable bangMonHoc(List<MonHoc> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongMonHocChoGhi", "MAMH", "TENMH");
        for (MonHoc mon : danhSach) {
            bang.addRow(mon.getMaMH(), mon.getTenMH());
        }
        return bang;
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

    public static void themLop(PhienGiaoVien gv, List<LopHoc> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<LopHoc>(Loai.THEM, List.of(), danhSach);
        thucHienLop(gv, buoc);
        gv.getLichSuUndo().lop.ghiNhan(buoc);
    }

    public static void hieuChinhLop(PhienGiaoVien gv, List<LopHoc> truoc, List<LopHoc> sau) throws SQLException {
        var buoc = new ThaoTacUndo<LopHoc>(Loai.HIEU_CHINH, truoc, sau);
        thucHienLop(gv, buoc);
        gv.getLichSuUndo().lop.ghiNhan(buoc);
    }

    public static void xoaLop(PhienGiaoVien gv, List<LopHoc> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<LopHoc>(Loai.XOA, danhSach, List.of());
        thucHienLop(gv, buoc);
        gv.getLichSuUndo().lop.ghiNhan(buoc);
    }

    public static void phucHoiLop(PhienGiaoVien gv) throws SQLException {
        gv.getLichSuUndo().lop.phucHoi(nguoc -> thucHienLop(gv, nguoc));
    }

    private static void thucHienLop(PhienGiaoVien gv, ThaoTacUndo<LopHoc> buoc) throws SQLException {
        switch (buoc.loai()) {
            case THEM -> thucThiStoredProcedure(gv, "{call dbo.SP_ThemLop(?)}", bangLop(buoc.sau()));
            case HIEU_CHINH -> thucThiStoredProcedure(gv, "{call dbo.SP_HieuChinhLop(?, ?)}",
                    bangLop(buoc.truoc()), bangLop(buoc.sau()));
            case XOA -> thucThiStoredProcedure(gv, "{call dbo.SP_XoaLop(?)}", bangLop(buoc.truoc()));
        }
    }

    private static SQLServerDataTable bangLop(List<LopHoc> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongLopChoGhi", "MALOP", "TENLOP");
        for (LopHoc lop : danhSach) {
            bang.addRow(lop.maLop(), lop.tenLop());
        }
        return bang;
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

    public static void themSinhVien(PhienGiaoVien gv, List<SinhVien> danhSach) throws SQLException {
        var lichSu = gv.getLichSuUndo().sinhVien(maLopCua(danhSach));
        var buoc = new ThaoTacUndo<SinhVien>(Loai.THEM, List.of(), danhSach);
        thucHienSinhVien(gv, buoc);
        lichSu.ghiNhan(buoc);
    }

    public static void hieuChinhSinhVien(PhienGiaoVien gv, List<SinhVien> truoc, List<SinhVien> sau) throws SQLException {
        var lichSu = gv.getLichSuUndo().sinhVien(maLopCua(truoc));
        var buoc = new ThaoTacUndo<SinhVien>(Loai.HIEU_CHINH, truoc, sau);
        thucHienSinhVien(gv, buoc);
        lichSu.ghiNhan(buoc);
    }

    public static void xoaSinhVien(PhienGiaoVien gv, List<SinhVien> danhSach) throws SQLException {
        var lichSu = gv.getLichSuUndo().sinhVien(maLopCua(danhSach));
        var buoc = new ThaoTacUndo<SinhVien>(Loai.XOA, danhSach, List.of());
        thucHienSinhVien(gv, buoc);
        lichSu.ghiNhan(buoc);
    }

    public static void phucHoiSinhVien(PhienGiaoVien gv, String maLop) throws SQLException {
        gv.getLichSuUndo().sinhVien(maLop).phucHoi(nguoc -> thucHienSinhVien(gv, nguoc));
    }

    private static void thucHienSinhVien(PhienGiaoVien gv, ThaoTacUndo<SinhVien> buoc) throws SQLException {
        switch (buoc.loai()) {
            case THEM -> thucThiStoredProcedure(gv, "{call dbo.SP_ThemSinhVien(?)}", bangSinhVien(buoc.sau()));
            case HIEU_CHINH -> thucThiStoredProcedure(gv, "{call dbo.SP_HieuChinhSinhVien(?, ?)}",
                    bangSinhVien(buoc.truoc()), bangSinhVien(buoc.sau()));
            case XOA -> thucThiStoredProcedure(gv, "{call dbo.SP_XoaSinhVien(?)}", bangSinhVien(buoc.truoc()));
        }
    }

    private static String maLopCua(List<SinhVien> danhSach) throws SQLException {
        if (danhSach.isEmpty() || danhSach.get(0).maLop() == null) {
            throw new SQLException("Vui lòng chọn lớp và sinh viên.");
        }
        return danhSach.get(0).maLop();
    }

    private static SQLServerDataTable bangSinhVien(List<SinhVien> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongSinhVienChoGhi", "MASV", "HO", "TEN");
        bang.addColumnMetadata("NGAYSINH", Types.DATE);
        bang.addColumnMetadata("DIACHI", Types.NVARCHAR);
        bang.addColumnMetadata("MALOP", Types.NVARCHAR);
        for (SinhVien sinhVien : danhSach) {
            bang.addRow(sinhVien.maSV(), sinhVien.ho(), sinhVien.ten(),
                    sinhVien.ngaySinh(), sinhVien.diaChi(), sinhVien.maLop());
        }
        return bang;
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

    public static void themGiaoVien(PhienGiaoVien gv, List<GiaoVien> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<GiaoVien>(Loai.THEM, List.of(), danhSach);
        thucHienGiaoVien(gv, buoc);
        gv.getLichSuUndo().giaoVien.ghiNhan(buoc);
    }

    public static void hieuChinhGiaoVien(PhienGiaoVien gv, List<GiaoVien> truoc, List<GiaoVien> sau) throws SQLException {
        var buoc = new ThaoTacUndo<GiaoVien>(Loai.HIEU_CHINH, truoc, sau);
        thucHienGiaoVien(gv, buoc);
        gv.getLichSuUndo().giaoVien.ghiNhan(buoc);
    }

    public static void xoaGiaoVien(PhienGiaoVien gv, List<GiaoVien> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<GiaoVien>(Loai.XOA, danhSach, List.of());
        thucHienGiaoVien(gv, buoc);
        gv.getLichSuUndo().giaoVien.ghiNhan(buoc);
    }

    public static void phucHoiGiaoVien(PhienGiaoVien gv) throws SQLException {
        gv.getLichSuUndo().giaoVien.phucHoi(nguoc -> thucHienGiaoVien(gv, nguoc));
    }

    private static void thucHienGiaoVien(PhienGiaoVien gv, ThaoTacUndo<GiaoVien> buoc) throws SQLException {
        switch (buoc.loai()) {
            case THEM -> thucThiStoredProcedure(gv, "{call dbo.SP_ThemGiaoVien(?)}", bangGiaoVien(buoc.sau()));
            case HIEU_CHINH -> thucThiStoredProcedure(gv, "{call dbo.SP_HieuChinhGiaoVien(?, ?)}",
                    bangGiaoVien(buoc.truoc()), bangGiaoVien(buoc.sau()));
            case XOA -> thucThiStoredProcedure(gv, "{call dbo.SP_XoaGiaoVien(?)}", bangGiaoVien(buoc.truoc()));
        }
    }

    private static SQLServerDataTable bangGiaoVien(List<GiaoVien> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongGiaoVienChoGhi", "MAGV", "HO", "TEN", "SODTLL", "DIACHI");
        for (GiaoVien giaoVienCanGhi : danhSach) {
            bang.addRow(giaoVienCanGhi.maGV(), giaoVienCanGhi.ho(), giaoVienCanGhi.ten(),
                    giaoVienCanGhi.soDienThoai(), giaoVienCanGhi.diaChi());
        }
        return bang;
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

    public static void themBoDe(PhienGiaoVien gv, List<CauHoiQuanLy> danhSach) throws SQLException {
        List<CauHoiQuanLy> daThem = themVaLayMaCauHoi(gv, danhSach);
        gv.getLichSuUndo().boDe.ghiNhan(new ThaoTacUndo<>(Loai.THEM, List.of(), daThem));
    }

    public static void hieuChinhBoDe(PhienGiaoVien gv, List<CauHoiQuanLy> truoc, List<CauHoiQuanLy> sau) throws SQLException {
        var buoc = new ThaoTacUndo<CauHoiQuanLy>(Loai.HIEU_CHINH, truoc, sau);
        thucHienBoDe(gv, buoc);
        gv.getLichSuUndo().boDe.ghiNhan(buoc);
    }

    public static void xoaBoDe(PhienGiaoVien gv, List<CauHoiQuanLy> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<CauHoiQuanLy>(Loai.XOA, danhSach, List.of());
        thucHienBoDe(gv, buoc);
        gv.getLichSuUndo().boDe.ghiNhan(buoc);
    }

    public static void phucHoiBoDe(PhienGiaoVien gv) throws SQLException {
        gv.getLichSuUndo().boDe.phucHoi(nguoc -> thucHienBoDe(gv, nguoc));
    }

    private static void thucHienBoDe(PhienGiaoVien gv, ThaoTacUndo<CauHoiQuanLy> buoc) throws SQLException {
        switch (buoc.loai()) {
            case THEM -> themVaLayMaCauHoi(gv, buoc.sau());
            case HIEU_CHINH -> thucThiStoredProcedure(gv, "{call dbo.SP_HieuChinhBoDe(?, ?)}",
                    bangBoDe(buoc.truoc()), bangBoDe(buoc.sau()));
            case XOA -> thucThiStoredProcedure(gv, "{call dbo.SP_XoaBoDe(?)}", bangBoDe(buoc.truoc()));
        }
    }

    /** SQL trả mã theo thứ tự nhập để lần Undo sau đó xóa đúng câu hỏi. */
    private static List<CauHoiQuanLy> themVaLayMaCauHoi(PhienGiaoVien gv, List<CauHoiQuanLy> danhSach)
            throws SQLException {
        List<Object[]> cacMa = docCacDongTuStoredProcedure(gv, "{call dbo.SP_ThemBoDe(?)}", bangBoDe(danhSach));
        if (cacMa.size() != danhSach.size()) {
            throw new SQLException("SQL Server trả thiếu mã câu hỏi.");
        }
        List<CauHoiQuanLy> daThem = new ArrayList<>();
        for (int i = 0; i < danhSach.size(); i++) {
            int ma = ((Number) cacMa.get(i)[0]).intValue();
            daThem.add(danhSach.get(i).voiMaCauHoi(ma));
        }
        return daThem;
    }

    private static SQLServerDataTable bangBoDe(List<CauHoiQuanLy> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongCauHoiChoGhi");
        bang.addColumnMetadata("STT", Types.INTEGER);
        bang.addColumnMetadata("CAUHOI", Types.INTEGER);
        for (String cot : List.of("MAMH", "TRINHDO", "NOIDUNG", "A", "B", "C", "D", "DAP_AN", "MAGV")) {
            bang.addColumnMetadata(cot, Types.NVARCHAR);
        }
        int soThuTu = 1;
        for (CauHoiQuanLy cauHoi : danhSach) {
            bang.addRow(soThuTu++, cauHoi.maCauHoi(), cauHoi.maMH(), cauHoi.trinhDo(),
                    cauHoi.noiDung(), cauHoi.phuongAnA(), cauHoi.phuongAnB(),
                    cauHoi.phuongAnC(), cauHoi.phuongAnD(), cauHoi.dapAn(), cauHoi.maGV());
        }
        return bang;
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

    public static void themCaThi(PhienGiaoVien gv, List<CaThiQuanLy> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<CaThiQuanLy>(Loai.THEM, List.of(), danhSach);
        thucHienCaThi(gv, buoc);
        gv.getLichSuUndo().caThi.ghiNhan(buoc);
    }

    public static void hieuChinhCaThi(PhienGiaoVien gv, List<CaThiQuanLy> truoc, List<CaThiQuanLy> sau) throws SQLException {
        var buoc = new ThaoTacUndo<CaThiQuanLy>(Loai.HIEU_CHINH, truoc, sau);
        thucHienCaThi(gv, buoc);
        gv.getLichSuUndo().caThi.ghiNhan(buoc);
    }

    public static void xoaCaThi(PhienGiaoVien gv, List<CaThiQuanLy> danhSach) throws SQLException {
        var buoc = new ThaoTacUndo<CaThiQuanLy>(Loai.XOA, danhSach, List.of());
        thucHienCaThi(gv, buoc);
        gv.getLichSuUndo().caThi.ghiNhan(buoc);
    }

    public static void phucHoiCaThi(PhienGiaoVien gv) throws SQLException {
        gv.getLichSuUndo().caThi.phucHoi(nguoc -> thucHienCaThi(gv, nguoc));
    }

    private static void thucHienCaThi(PhienGiaoVien gv, ThaoTacUndo<CaThiQuanLy> buoc) throws SQLException {
        switch (buoc.loai()) {
            case THEM -> thucThiStoredProcedure(gv, "{call dbo.SP_ThemCaThi(?)}", bangCaThi(buoc.sau()));
            case HIEU_CHINH -> thucThiStoredProcedure(gv, "{call dbo.SP_HieuChinhCaThi(?, ?)}",
                    bangCaThi(buoc.truoc()), bangCaThi(buoc.sau()));
            case XOA -> thucThiStoredProcedure(gv, "{call dbo.SP_XoaCaThi(?)}", bangCaThi(buoc.truoc()));
        }
    }

    private static SQLServerDataTable bangCaThi(List<CaThiQuanLy> danhSach) throws SQLException {
        SQLServerDataTable bang = taoBangThamSoChoStoredProcedure("DongCaThiChoGhi", "MALOP", "MAMH");
        bang.addColumnMetadata("LAN", Types.SMALLINT);
        bang.addColumnMetadata("TRINHDO", Types.NVARCHAR);
        bang.addColumnMetadata("NGAYTHI", Types.DATE);
        bang.addColumnMetadata("SOCAUTHI", Types.SMALLINT);
        bang.addColumnMetadata("THOIGIAN", Types.SMALLINT);
        bang.addColumnMetadata("MAGV", Types.NVARCHAR);
        for (CaThiQuanLy caThi : danhSach) {
            bang.addRow(caThi.maLop(), caThi.maMH(), caThi.lanThi(), caThi.trinhDo(),
                    caThi.ngayThi(), caThi.soCauThi(), caThi.thoiGianThi(), caThi.maGV());
        }
        return bang;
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
