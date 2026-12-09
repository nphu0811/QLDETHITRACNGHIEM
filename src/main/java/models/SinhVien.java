package models;

import java.sql.Date;

/** Một sinh viên trong danh sách quản lý. */
public record SinhVien(String maSV, String ho, String ten, Date ngaySinh, String diaChi, String maLop) {
    public static SinhVien tuDongBang(Object[] dong) {
        return new SinhVien((String) dong[0], (String) dong[1], (String) dong[2],
                (Date) dong[3], (String) dong[4], (String) dong[5]);
    }

    public Object[] thanhDongBang() {
        return new Object[]{maSV, ho, ten, ngaySinh, diaChi, maLop};
    }
}
