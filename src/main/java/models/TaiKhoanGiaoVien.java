package models;

/** Giáo viên và SID tài khoản SQL; SID null nghĩa là chưa có tài khoản. */
public record TaiKhoanGiaoVien(String maGV, String hoTen, byte[] sidTaiKhoan, String tenDangNhap) {
    public static TaiKhoanGiaoVien tuDongBang(Object[] dong) {
        return new TaiKhoanGiaoVien((String) dong[0], (String) dong[1], (byte[]) dong[2], (String) dong[3]);
    }

    @Override
    public String toString() {
        if (maGV == null || maGV.isEmpty()) {
            return hoTen;
        }
        return hoTen == null || hoTen.isEmpty() ? maGV : maGV + " - " + hoTen;
    }
}
