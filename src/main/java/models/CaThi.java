package models;

import models.MonHoc;

public class CaThi {
    private String maMH;
    private String tenMH;
    private String ngayThi;
    private int lanThi;
    private String trinhDo;

    public String getTrinhDo() {
        return trinhDo;
    }

    public void setTrinhDo(String trinhDo) {
        this.trinhDo = trinhDo;
    }
    private int soCauThi;
    private int thoiLuongPhut;

    public CaThi() {
    }

    public String getMaMH() {
        return maMH;
    }

    public void setMaMH(String maMH) {
        this.maMH = maMH;
    }

    public String getTenMH() {
        return tenMH;
    }

    public void setTenMH(String tenMH) {
        this.tenMH = tenMH;
    }

    public String getNgayThi() {
        return ngayThi;
    }

    public void setNgayThi(String ngayThi) {
        this.ngayThi = ngayThi;
    }

    public int getLanThi() {
        return lanThi;
    }

    public void setLanThi(int lanThi) {
        this.lanThi = lanThi;
    }

    public int getSoCauThi() {
        return soCauThi;
    }

    public void setSoCauThi(int soCauThi) {
        this.soCauThi = soCauThi;
    }

    public int getThoiLuongPhut() {
        return thoiLuongPhut;
    }

    public void setThoiLuongPhut(int thoiLuongPhut) {
        this.thoiLuongPhut = thoiLuongPhut;
    }

    /** Đọc đúng sáu cột của bảng chọn ca thi, kể cả khi người dùng đã sắp xếp bảng. */
    public static CaThi tuDongBang(Object[] dong) {
        MonHoc monHoc = (MonHoc) dong[0];
        CaThi caThi = new CaThi();
        caThi.setMaMH(monHoc.getMaMH());
        caThi.setTenMH(monHoc.getTenMH());
        caThi.setNgayThi(dong[1].toString());
        caThi.setLanThi(Integer.parseInt(dong[2].toString()));
        caThi.setTrinhDo(dong[3].toString());
        caThi.setSoCauThi(Integer.parseInt(dong[4].toString()));
        caThi.setThoiLuongPhut(Integer.parseInt(dong[5].toString()));
        return caThi;
    }

    public Object[] thanhDongBang() {
        return new Object[]{new MonHoc(maMH, tenMH), ngayThi, String.valueOf(lanThi),
                trinhDo, String.valueOf(soCauThi), String.valueOf(thoiLuongPhut)};
    }

}
