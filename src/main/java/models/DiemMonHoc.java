package models;

import java.sql.Date;

/** Một dòng bảng điểm lớp/môn; ngày thi và điểm có thể null khi sinh viên chưa thi. */
public record DiemMonHoc(String maSV, String ho, String ten, Date ngaySinh, Date ngayThi, Double diem) {
    public static DiemMonHoc tuDongBang(Object[] dong) {
        Double diemThi = dong[5] == null ? null : ((Number) dong[5]).doubleValue();
        return new DiemMonHoc((String) dong[0], (String) dong[1], (String) dong[2],
                (Date) dong[3], (Date) dong[4], diemThi);
    }
}
