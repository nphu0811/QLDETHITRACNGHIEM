package models;

/** Câu hỏi của bộ đề. Mã câu hỏi để null khi thêm để SQL tự cấp mã. */
public record CauHoiQuanLy(Integer maCauHoi, String maMH, String trinhDo, String noiDung,
        String phuongAnA, String phuongAnB, String phuongAnC, String phuongAnD,
        String dapAn, String maGV) {
    public static CauHoiQuanLy tuDongBang(Object[] dong) {
        Integer ma = dong[0] == null ? null : ((Number) dong[0]).intValue();
        return new CauHoiQuanLy(ma, (String) dong[1], (String) dong[2], (String) dong[3],
                (String) dong[4], (String) dong[5], (String) dong[6], (String) dong[7],
                (String) dong[8], (String) dong[9]);
    }

    public CauHoiQuanLy voiMaCauHoi(int ma) {
        return new CauHoiQuanLy(ma, maMH, trinhDo, noiDung, phuongAnA, phuongAnB,
                phuongAnC, phuongAnD, dapAn, maGV);
    }

    public Object[] thanhDongBang() {
        return new Object[]{maCauHoi, maMH, trinhDo, noiDung, phuongAnA,
                phuongAnB, phuongAnC, phuongAnD, dapAn, maGV};
    }
}
