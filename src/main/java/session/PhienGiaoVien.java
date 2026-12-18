package session;

import java.sql.Connection;
import java.sql.SQLException;

public class PhienGiaoVien {
    @FunctionalInterface
    public interface CachMoKetNoi {
        Connection moKetNoi() throws SQLException;
    }

    private final LichSuUndo lichSuUndo = new LichSuUndo();

    public LichSuUndo getLichSuUndo() {
        return lichSuUndo;
    }

    private final CachMoKetNoi cachMoKetNoi;
    private final String tenDangNhap;
    private String maGV;
    private String ho;
    private String ten;
    private String soDTLL;
    private String diaChi;

    public String getMaGV() {
        return maGV;
    }

    public String getTenDangNhap() {
        return tenDangNhap;
    }

    public void setMaGV(String maGV) {
        this.maGV = maGV;
    }

    public String getHo() {
        return ho;
    }

    public void setHo(String ho) {
        this.ho = ho;
    }

    public String getTen() {
        return ten;
    }

    public void setTen(String ten) {
        this.ten = ten;
    }

    public String getSoDTLL() {
        return soDTLL;
    }

    public void setSoDTLL(String soDTLL) {
        this.soDTLL = soDTLL;
    }

    public String getDiaChi() {
        return diaChi;
    }

    public void setDiaChi(String diaChi) {
        this.diaChi = diaChi;
    }

    public PhienGiaoVien() {
        this("", null);
    }

    public PhienGiaoVien(String tenDangNhap, CachMoKetNoi cachMoKetNoi) {
        this.tenDangNhap = tenDangNhap;
        this.cachMoKetNoi = cachMoKetNoi;
    }

    /** Có thông tin đăng nhập để mở kết nối mới; không phải phép kiểm tra SQL đang online. */
    public boolean coThongTinDangNhap() {
        return cachMoKetNoi != null;
    }

    public Connection moKetNoi() throws SQLException {
        if (!coThongTinDangNhap()) {
            throw new SQLException("Vui lòng đăng nhập bằng tài khoản giảng viên.");
        }
        return cachMoKetNoi.moKetNoi();
    }
}
