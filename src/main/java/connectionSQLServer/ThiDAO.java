package connectionSQLServer;

import Helper.DateHelper;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import models.BaiThi;
import models.CaThi;
import models.CauHoi;
import models.DiemThi;
import models.MonHoc;
import session.PhienSinhVien;

// Java gửi tổng thời gian đã thi; SQL kiểm tra thời lượng, ngày bắt đầu và chấm điểm.
public class ThiDAO {
    // ĐĂNG NHẬP VÀ DANH MỤC CA THI

    public static PhienSinhVien dangNhap(String maSV) throws SQLException {
        PhienSinhVien sinhVien = new PhienSinhVien();
        sinhVien.setMaSV(maSV);
        try (Connection ketNoiSQL = sinhVien.moKetNoi();
                CallableStatement lenh = ketNoiSQL.prepareCall("{call dbo.SP_LoginSinhVien(?)}")) {
            lenh.setQueryTimeout(15);
            lenh.setString(1, maSV);
            try (ResultSet dong = lenh.executeQuery()) {
                if (!dong.next()) {
                    return null;
                }
                sinhVien.setHo(dong.getString("HO"));
                sinhVien.setTen(dong.getString("TEN"));
                String maLop = dong.getString("MALOP");
                sinhVien.setMaLop(maLop == null ? null : maLop.stripTrailing());
                sinhVien.setNgaySinh(dong.getString("NGAYSINH"));
                sinhVien.setDiaChi(dong.getString("DIACHI"));
                sinhVien.setTenLop(dong.getString("TENLOP"));
                return sinhVien;
            }
        }
    }

    public static ArrayList<MonHoc> layMonHoc(PhienSinhVien sinhVien) throws SQLException {
        ArrayList<MonHoc> danhSach = new ArrayList<>();
        try (Connection ketNoiSQL = sinhVien.moKetNoi();
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_LayMonHoc}")) {
            lenhSQL.setQueryTimeout(15);
            try (ResultSet ketQuaSQL = lenhSQL.executeQuery()) {
                while (ketQuaSQL.next()) {
                    String maMH = ketQuaSQL.getString("MAMH").trim();
                    String tenMH = ketQuaSQL.getString("TENMH");
                    danhSach.add(new MonHoc(maMH, tenMH == null ? maMH : tenMH.trim()));
                }
            }
        }
        return danhSach;
    }

    public static ArrayList<CaThi> layCaThi(PhienSinhVien sinhVien, String maMH, Date ngayThi, Short lanThi)
            throws SQLException {
        ArrayList<CaThi> danhSach = new ArrayList<>();
        try (Connection ketNoiSQL = sinhVien.moKetNoi();
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_LayCaThiSinhVien(?,?,?,?)}")) {
            lenhSQL.setQueryTimeout(15);
            lenhSQL.setString(1, sinhVien.getMaSV());
            if (maMH == null) {
                lenhSQL.setNull(2, Types.NCHAR);
            } else {
                lenhSQL.setString(2, maMH);
            }
            if (ngayThi == null) {
                lenhSQL.setNull(3, Types.DATE);
            } else {
                lenhSQL.setDate(3, ngayThi);
            }
            if (lanThi == null) {
                lenhSQL.setNull(4, Types.SMALLINT);
            } else {
                lenhSQL.setShort(4, lanThi);
            }

            try (ResultSet ketQuaSQL = lenhSQL.executeQuery()) {
                while (ketQuaSQL.next()) {
                    Date ngay = ketQuaSQL.getDate("NGAYTHI");
                    if (ngay == null) {
                        continue;
                    }
                    danhSach.add(docCaThiTuKetQuaSQL(ketQuaSQL));
                }
            }
        }
        return danhSach;
    }

    // MỞ BÀI, XEM KẾT QUẢ, LƯU TIẾN ĐỘ VÀ NỘP BÀI

    public static BaiThi moBaiThi(PhienSinhVien sinhVien, CaThi caThi) throws SQLException {
        return thucThiVaDocBaiThi("{call dbo.SP_MoBaiThi(?,?,?)}", sinhVien, caThi.getMaMH(), caThi.getLanThi());
    }

    public static BaiThi nopBaiThi(PhienSinhVien sinhVien, CaThi caThi, long thoiGianDaThiMillis) throws SQLException {
        return thucThiVaDocBaiThi("{call dbo.SP_NopBaiThi(?,?,?,?)}", sinhVien, caThi.getMaMH(), caThi.getLanThi(), thoiGianDaThiMillis);
    }

    public static BaiThi xemBaiThiDaNop(PhienSinhVien sinhVien) throws SQLException {
        BaiThi baiThi = thucThiVaDocBaiThi("{call dbo.SP_DocBaiThi(?,?,?)}", sinhVien, null, null);
        if (!baiThi.daNop) {
            throw new SQLException("Bài thi chưa được nộp.");
        }
        return baiThi;
    }

    public static BaiThi xemBaiThiDaNop(PhienSinhVien sinhVien, String maMH, int lan) throws SQLException {
        BaiThi baiThi = thucThiVaDocBaiThi("{call dbo.SP_DocBaiThi(?,?,?)}", sinhVien, maMH, lan);
        if (!baiThi.daNop) {
            throw new SQLException("Bài thi chưa được nộp.");
        }
        return baiThi;
    }

    public static ArrayList<DiemThi> layBangDiem(PhienSinhVien sinhVien) throws SQLException {
        ArrayList<DiemThi> danhSach = new ArrayList<>();
        try (Connection ketNoiSQL = moKetNoiSinhVien(sinhVien);
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_LayBangDiemSinhVien(?)}")) {
            lenhSQL.setQueryTimeout(15);
            lenhSQL.setString(1, sinhVien.getMaSV());
            try (ResultSet ketQuaSQL = lenhSQL.executeQuery()) {
                while (ketQuaSQL.next()) {
                    danhSach.add(new DiemThi(ketQuaSQL.getString("MAMH").trim(), ketQuaSQL.getString("TENMH"),
                            DateHelper.dinhDang(ketQuaSQL.getDate("NGAYTHI")),
                            ketQuaSQL.getInt("LAN"), ketQuaSQL.getDouble("DIEM")));
                }
            }
        }
        return danhSach;
    }

    public static void luuTienDoThi(PhienSinhVien sinhVien, CaThi caThi, int viTri, String luaChon, long thoiGianDaThiMillis) throws SQLException {
        try (Connection ketNoiSQL = moKetNoiSinhVien(sinhVien);
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_LuuTienDoThi(?,?,?,?,?,?,?)}")) {
            lenhSQL.setQueryTimeout(15);
            lenhSQL.setString(1, sinhVien.getMaSV());
            lenhSQL.setString(2, caThi.getMaMH());
            lenhSQL.setInt(3, caThi.getLanThi());
            lenhSQL.setInt(4, viTri + 1);
            if (luaChon == null) {
                lenhSQL.setNull(5, Types.NVARCHAR);
            } else {
                lenhSQL.setString(5, luaChon);
            }
            lenhSQL.setInt(6, viTri + 1);
            lenhSQL.setLong(7, thoiGianDaThiMillis);
            lenhSQL.execute();
        }
    }

    public static long dongBoThoiGianThi(PhienSinhVien sinhVien, CaThi caThi, long thoiGianDaThiMillis) throws SQLException {
        try (Connection ketNoiSQL = moKetNoiSinhVien(sinhVien);
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_DongBoThoiGianThi(?,?,?,?)}")) {
            ganThamSoBaiThiVaThoiGian(lenhSQL, sinhVien, caThi, thoiGianDaThiMillis);
            try (ResultSet ketQuaSQL = lenhSQL.executeQuery()) {
                if (!ketQuaSQL.next()) {
                    throw new SQLException("Không đọc được thời gian bài thi.");
                }
                return Math.max(0, ketQuaSQL.getLong("CONLAI_MS"));
            }
        }
    }

    public static void tamDungBaiThi(PhienSinhVien sinhVien, CaThi caThi, long thoiGianDaThiMillis) throws SQLException {
        try (Connection ketNoiSQL = moKetNoiSinhVien(sinhVien);
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_TamDungBaiThi(?,?,?,?)}")) {
            ganThamSoBaiThiVaThoiGian(lenhSQL, sinhVien, caThi, thoiGianDaThiMillis);
            lenhSQL.execute();
        }
    }

    public static CaThi layBaiThiDangDo(PhienSinhVien sinhVien) throws SQLException {
        try (Connection ketNoiSQL = moKetNoiSinhVien(sinhVien);
                CallableStatement lenhSQL = ketNoiSQL.prepareCall("{call dbo.SP_LayBaiThiDangDo(?)}")) {
            lenhSQL.setQueryTimeout(15);
            lenhSQL.setString(1, sinhVien.getMaSV());
            try (ResultSet ketQuaSQL = lenhSQL.executeQuery()) {
                if (ketQuaSQL.next()) {
                    return docCaThiTuKetQuaSQL(ketQuaSQL);
                }
                return null;
            }
        }
    }

    // MỞ KẾT NỐI, ÁNH XẠ KẾT QUẢ VÀ GÁN THAM SỐ SQL

    private static Connection moKetNoiSinhVien(PhienSinhVien sinhVien) throws SQLException {
        Connection ketNoiSQL = sinhVien.moKetNoi();
        // Có thể chọn database khác khi chạy bản kiểm thử, mặc định vẫn là database app.
        String database = System.getProperty("thitracnghiem.database");
        if (database != null) {
            try {
                ketNoiSQL.setCatalog(database);
            } catch (SQLException e) {
                ketNoiSQL.close();
                throw e;
            }
        }
        return ketNoiSQL;
    }

    private static CaThi docCaThiTuKetQuaSQL(ResultSet ketQuaSQL) throws SQLException {
        CaThi caThi = new CaThi();
        caThi.setMaMH(ketQuaSQL.getString("MAMH").trim());
        caThi.setTenMH(ketQuaSQL.getString("TENMH"));
        caThi.setNgayThi(DateHelper.dinhDang(ketQuaSQL.getDate("NGAYTHI")));
        caThi.setLanThi(ketQuaSQL.getInt("LAN"));
        caThi.setTrinhDo(ketQuaSQL.getString("TRINHDO").trim());
        caThi.setSoCauThi(ketQuaSQL.getInt("SOCAUTHI"));
        caThi.setThoiLuongPhut(ketQuaSQL.getInt("THOIGIAN"));
        return caThi;
    }

    /** Gọi SP mở/nộp/đọc bài rồi ánh xạ cùng cấu trúc kết quả; SP nộp có ghi dữ liệu. */
    private static BaiThi thucThiVaDocBaiThi(String lenh, PhienSinhVien sinhVien, String maMH, Integer lan, long... thoiGian) throws SQLException {
        try (Connection ketNoiSQL = moKetNoiSinhVien(sinhVien); CallableStatement lenhSQL = ketNoiSQL.prepareCall(lenh)) {
            lenhSQL.setQueryTimeout(15);
            lenhSQL.setString(1, sinhVien.getMaSV());
            if (maMH == null) {
                lenhSQL.setNull(2, Types.NCHAR);
            } else {
                lenhSQL.setString(2, maMH);
            }
            if (lan == null) {
                lenhSQL.setNull(3, Types.SMALLINT);
            } else {
                lenhSQL.setInt(3, lan);
            }
            if (thoiGian.length > 0) {
                lenhSQL.setLong(4, thoiGian[0]);
            }

            BaiThi baiThi = new BaiThi();
            try (ResultSet ketQuaSQL = lenhSQL.executeQuery()) {
                while (ketQuaSQL.next()) {
                    if (baiThi.caThi == null) {
                        baiThi.caThi = docCaThiTuKetQuaSQL(ketQuaSQL);
                        baiThi.chiSoCauDangXem = ketQuaSQL.getInt("CAUDANGXEM") - 1;
                        baiThi.thoiGianConLaiMillis = Math.max(0, ketQuaSQL.getLong("CONLAI_MS"));
                        baiThi.thoiGianDaThiMillis = ketQuaSQL.getLong("THOIGIANDATHI_MS");
                        baiThi.daNop = ketQuaSQL.getBoolean("DANOP");
                        baiThi.soCauDung = ketQuaSQL.getInt("SOCAUDUNG");
                        baiThi.diem = ketQuaSQL.getDouble("DIEM");
                    }
                    CauHoi cau = new CauHoi();
                    cau.setThuTu(ketQuaSQL.getInt("THUTU"));
                    cau.setMaCauHoi(String.valueOf(ketQuaSQL.getInt("CAUHOI")));
                    cau.setNoiDung(ketQuaSQL.getString("NOIDUNG"));
                    cau.setNoiDungA(ketQuaSQL.getString("A"));
                    cau.setNoiDungB(ketQuaSQL.getString("B"));
                    cau.setNoiDungC(ketQuaSQL.getString("C"));
                    cau.setNoiDungD(ketQuaSQL.getString("D"));
                    cau.setDapAn(ketQuaSQL.getString("DAP_AN"));
                    cau.setCauTraLoi(ketQuaSQL.getString("CAUTRALOI").trim());
                    baiThi.danhSachCauHoi.add(cau);
                }
            }
            if (baiThi.caThi == null) {
                throw new SQLException("Chưa có bài thi để hiển thị.");
            }
            return baiThi;
        }
    }

    private static void ganThamSoBaiThiVaThoiGian(CallableStatement lenhSQL, PhienSinhVien sinhVien, CaThi caThi, long thoiGianDaThiMillis)
            throws SQLException {
        lenhSQL.setQueryTimeout(5);
        lenhSQL.setString(1, sinhVien.getMaSV());
        lenhSQL.setString(2, caThi.getMaMH());
        lenhSQL.setInt(3, caThi.getLanThi());
        lenhSQL.setLong(4, thoiGianDaThiMillis);
    }
}
