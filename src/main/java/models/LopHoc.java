package models;

/** Thông tin lớp học; chỉ đổi sang mảng khi làm việc với JTable. */
public record LopHoc(String maLop, String tenLop) {
    public static LopHoc tuDongBang(Object[] dong) {
        return new LopHoc((String) dong[0], (String) dong[1]);
    }

    public Object[] thanhDongBang() {
        return new Object[]{maLop, tenLop};
    }
}
