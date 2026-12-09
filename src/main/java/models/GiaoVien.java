package models;

/** Thông tin giáo viên trong danh sách quản lý. */
public record GiaoVien(String maGV, String ho, String ten, String soDienThoai, String diaChi) {
    public static GiaoVien tuDongBang(Object[] dong) {
        return new GiaoVien((String) dong[0], (String) dong[1], (String) dong[2],
                (String) dong[3], (String) dong[4]);
    }

    public Object[] thanhDongBang() {
        return new Object[]{maGV, ho, ten, soDienThoai, diaChi};
    }
}
