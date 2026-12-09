package models;

// Một dòng bảng điểm của sinh viên; chi tiết câu hỏi được đọc khi bấm xem.
public class DiemThi {
    private final String maMH;
    private final String tenMH;
    private final String ngayThi;
    private final int lanThi;
    private final double diem;

    public DiemThi(String maMH, String tenMH, String ngayThi, int lanThi, double diem) {
        this.maMH = maMH;
        this.tenMH = tenMH;
        this.ngayThi = ngayThi;
        this.lanThi = lanThi;
        this.diem = diem;
    }

    public String getMaMH() {
        return maMH;
    }
    public String getTenMH() {
        return tenMH;
    }
    public String getNgayThi() {
        return ngayThi;
    }
    public int getLanThi() {
        return lanThi;
    }
    public double getDiem() {
        return diem;
    }
}
