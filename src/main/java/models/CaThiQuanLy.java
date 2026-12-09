package models;

import java.sql.Date;

/** Ca thi do giáo viên đăng ký; khóa là mã lớp, mã môn và lần thi. */
public record CaThiQuanLy(String maGV, String maLop, String maMH, String trinhDo,
        Date ngayThi, short lanThi, short soCauThi, short thoiGianThi) {
    public static CaThiQuanLy tuDongBang(Object[] dong) {
        return new CaThiQuanLy((String) dong[0], (String) dong[1], (String) dong[2],
                (String) dong[3], (Date) dong[4], ((Number) dong[5]).shortValue(),
                ((Number) dong[6]).shortValue(), ((Number) dong[7]).shortValue());
    }

    public Object[] thanhDongBang() {
        return new Object[]{maGV, maLop, maMH, trinhDo, ngayThi, lanThi, soCauThi, thoiGianThi};
    }
}
