package models;

import java.util.ArrayList;

// Dữ liệu một bài thi đọc từ SQL; không thay thế session người đăng nhập.
public class BaiThi {
    public CaThi caThi;
    public ArrayList<CauHoi> cauHoi = new ArrayList<>();
    public int viTriCau; // Java bắt đầu từ 0, THUTU trong SQL bắt đầu từ 1.
    public long conLaiMillis;
    public long daThiMillis; // Tổng thời gian làm bài đã được lưu trong SQL.
    public boolean daNop;
    public int soCauDung;
    public double diem;
}
