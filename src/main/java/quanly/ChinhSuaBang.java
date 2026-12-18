package quanly;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;

/**
 * Giữ các thay đổi trên JTable cho đến khi người dùng bấm Ghi.
 * Lớp này không gọi DAO. Form chịu trách nhiệm thêm, cập nhật và phục hồi trong SQL.
 * Object[] chỉ biểu diễn một dòng JTable; số thứ tự cột bắt đầu từ 0.
 */
final class ChinhSuaBang {
    private enum CheDoChinhSua {
        XEM_DANH_SACH,
        THEM_MOI,
        HIEU_CHINH
    }

    record CacNutChucNang(JButton them, JButton hieuChinh, JButton xoa, JButton ghi, JButton phucHoi, JButton tim, JTextField oTim) {
        CacNutChucNang(JButton them, JButton hieuChinh, JButton xoa, JButton ghi, JButton phucHoi, JButton tim) {
            this(them, hieuChinh, xoa, ghi, phucHoi, tim, null);
        }
    }

    private record ThayDoiChuaGhi(int dong, Object[] duLieuDongTruocKhiSua, Object[] duLieuDongSauKhiSua) {}

    private final JTable bang;
    private final DefaultTableModel duLieuBang;
    private final CacNutChucNang cacNut;
    private final List<JComponent> cacONhap;
    private final List<JComponent> cacOKhongChoSuaKhoa;
    private final int[] cacCotKhoa;
    private final Supplier<Object[]> docVaKiemTraONhap;
    private final Consumer<Object[]> hienThiDuLieuLenONhap;
    private final Deque<ThayDoiChuaGhi> lichSuThayDoiChuaGhi = new ArrayDeque<>();
    private final Set<Integer> cacDongDaSua = new LinkedHashSet<>();
    private CheDoChinhSua cheDo = CheDoChinhSua.XEM_DANH_SACH;
    private List<Object[]> duLieuBangTruocKhiChinhSua = List.of();
    private List<Object> giaTriONhapKhiChonDong = List.of();
    private int dongDuocChonTruocKhiChinhSua = -1;
    private int dongDangChinhSua = -1;
    private boolean dangCapNhatBangTuChuongTrinh;

    ChinhSuaBang(JTable bang, CacNutChucNang cacNut, Supplier<Object[]> docVaKiemTraONhap, Consumer<Object[]> hienThiDuLieuLenONhap,
            List<JComponent> cacONhap, List<JComponent> cacOKhongChoSuaKhoa, int... cacCotKhoa) {
        this.bang = bang;
        this.duLieuBang = (DefaultTableModel) bang.getModel();
        this.cacNut = cacNut;
        this.docVaKiemTraONhap = docVaKiemTraONhap;
        this.hienThiDuLieuLenONhap = hienThiDuLieuLenONhap;
        this.cacONhap = cacONhap;
        this.cacOKhongChoSuaKhoa = cacOKhongChoSuaKhoa;
        this.cacCotKhoa = cacCotKhoa;
        cacNut.ghi.setToolTipText("Lưu cả đợt xuống cơ sở dữ liệu.");

        bang.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && dangThemHoacSua() && !dangCapNhatBangTuChuongTrinh) {
                xuLyChonDongKhac();
            }
        });
        bang.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "boDongThemMoiKhoiBang");
        bang.getActionMap().put("boDongThemMoiKhoiBang", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (dangOCheDoThemMoi() && dongDangChinhSua >= 0) {
                    boDongThemMoiKhoiBang();
                }
            }
        });

        for (JComponent o : cacONhap) {
            if (o instanceof JTextComponent text) {
                text.getDocument().addDocumentListener(new DocumentListener() {
                    @Override
                    public void insertUpdate(DocumentEvent e) {
                        capNhatNutGhiVaPhucHoi();
                    }
                    @Override
                    public void removeUpdate(DocumentEvent e) {
                        capNhatNutGhiVaPhucHoi();
                    }
                    @Override
                    public void changedUpdate(DocumentEvent e) {
                        capNhatNutGhiVaPhucHoi();
                    }
                });
            } else if (o instanceof JComboBox<?> combo) {
                combo.addActionListener(e -> capNhatNutGhiVaPhucHoi());
            }
        }
        if (cacNut.oTim != null && cacNut.tim != null) {
            cacNut.oTim.addActionListener(e -> {
                if (!dangThemHoacSua() && cacNut.tim.isEnabled()) {
                    cacNut.tim.doClick();
                }
            });
        }
    }

    boolean dangThemHoacSua() {
        return cheDo != CheDoChinhSua.XEM_DANH_SACH;
    }

    boolean dangOCheDoThemMoi() {
        return cheDo == CheDoChinhSua.THEM_MOI;
    }

    void capNhatGiaoDien(boolean choPhep, boolean coLichSu) {
        boolean xem = choPhep && !dangThemHoacSua();
        bang.setEnabled(choPhep);
        cacNut.them.setEnabled(choPhep && cheDo != CheDoChinhSua.HIEU_CHINH);
        cacNut.them.setToolTipText(dangOCheDoThemMoi() ? "Đưa dòng đang nhập vào bảng chờ." : "Mở chế độ thêm.");
        cacNut.hieuChinh.setEnabled(choPhep && !dangOCheDoThemMoi() && duLieuBang.getRowCount() > 0);
        cacNut.hieuChinh.setToolTipText(cheDo == CheDoChinhSua.HIEU_CHINH
                ? "Chốt thay đổi của dòng đang sửa." : "Mở chế độ hiệu chỉnh.");
        cacNut.xoa.setEnabled(xem);
        if (cacNut.tim != null) {
            cacNut.tim.setEnabled(choPhep);
            cacNut.tim.setText(dangThemHoacSua() ? "Hủy" : "Tìm");
        }
        if (cacNut.oTim != null) {
            cacNut.oTim.setEnabled(xem);
        }
        cacNut.phucHoi.setEnabled(xem && coLichSu);
        cacNut.ghi.setEnabled(false);
        for (JComponent o : cacONhap) {
            boolean sua = choPhep && dangThemHoacSua() && (dangOCheDoThemMoi() || !cacOKhongChoSuaKhoa.contains(o));
            if (o instanceof JTextComponent text) {
                text.setEditable(sua);
            } else {
                o.setEnabled(sua);
            }
        }
        capNhatNutGhiVaPhucHoi();
    }

    /** Bấm lần đầu để mở nhập liệu; các lần sau đưa dòng vừa nhập vào bảng. */
    void xuLyNutThem() {
        if (!dangOCheDoThemMoi()) {
            batDauChinhSua(CheDoChinhSua.THEM_MOI);
            return;
        }
        thucHienThayDoiTrenBang(() -> {
            if (dongDangChinhSua < 0 && !oNhapCoThayDoiChuaChot()) {
                throw new IllegalArgumentException("Vui lòng nhập thông tin của dòng cần thêm.");
            }
            duaDuLieuTuONhapVaoBang();
            hienThiDongLenONhap(-1);
        });
    }

    /** Bấm lần đầu để mở sửa; các lần sau chốt dòng đang sửa trên bảng. */
    void xuLyNutHieuChinh() {
        if (cheDo == CheDoChinhSua.HIEU_CHINH) {
            thucHienThayDoiTrenBang(this::duaDuLieuTuONhapVaoBang);
        } else if (duLieuBang.getRowCount() > 0) {
            batDauChinhSua(CheDoChinhSua.HIEU_CHINH);
        }
    }

    private void batDauChinhSua(CheDoChinhSua cheDoMoi) {
        if (dangThemHoacSua()) {
            return;
        }
        duLieuBangTruocKhiChinhSua = new ArrayList<>();
        for (int i = 0; i < duLieuBang.getRowCount(); i++) {
            duLieuBangTruocKhiChinhSua.add(docDuLieuDongTrenBang(i));
        }
        dongDuocChonTruocKhiChinhSua = layChiSoDongDangChon();
        thucHienThayDoiTrenBang(() -> {
            cheDo = cheDoMoi;
            hienThiDongLenONhap(dangOCheDoThemMoi() ? -1 : Math.max(dongDuocChonTruocKhiChinhSua, 0));
        });
    }

    void huyThayDoiChuaGhi() {
        if ((oNhapCoThayDoiChuaChot() || coDuLieuChuaGhi()) && JOptionPane.showConfirmDialog(bang,
                "Bỏ các thay đổi chưa ghi?", "Hủy", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        thucHienThayDoiTrenBang(() -> {
            xoaCacDongTrenBang();
            for (Object[] dong : duLieuBangTruocKhiChinhSua) {
                duLieuBang.addRow(dong);
            }
            hienThiDongLenONhap(dongDuocChonTruocKhiChinhSua);
            xoaTrangThaiChinhSua();
        });
    }

    /** Kiểm tra ô nhập đã được chốt và bảng có ít nhất một dòng cần lưu. */
    void kiemTraDuLieuTruocKhiGhi() {
        kiemTraONhapDaDuaVaoBang();
        if (layCacDongCanGhi().isEmpty()) {
            throw new IllegalArgumentException("Chưa có thay đổi để ghi.");
        }
    }

    boolean xacNhanGhiDuLieu() {
        String tenThaoTac = dangOCheDoThemMoi() ? "thêm" : "cập nhật";
        int soDongCanGhi = layCacDongCanGhi().size();
        String[] luaChon = {"Có", "Không"};
        int ketQua = JOptionPane.showOptionDialog(bang,
                "Xác nhận " + tenThaoTac + " " + soDongCanGhi + " dòng?", "Xác nhận ghi",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, luaChon, luaChon[1]);
        return ketQua == JOptionPane.YES_OPTION;
    }

    /** Ở chế độ thêm: chỉ lấy dòng mới. Ở chế độ sửa: chỉ lấy dòng đã thay đổi. */
    List<Object[]> layCacDongCanGhi() {
        List<Object[]> cacDongCanGhi = new ArrayList<>();
        if (dangOCheDoThemMoi()) {
            for (int dong = duLieuBangTruocKhiChinhSua.size(); dong < duLieuBang.getRowCount(); dong++) {
                cacDongCanGhi.add(docDuLieuDongTrenBang(dong));
            }
        } else {
            for (int dong : cacDongDaSua) {
                cacDongCanGhi.add(docDuLieuDongTrenBang(dong));
            }
        }
        return cacDongCanGhi;
    }

    /** Cùng thứ tự với layCacDongCanGhi(), dùng để kiểm tra dữ liệu gốc và phục hồi cả đợt. */
    List<Object[]> layDuLieuGocCuaCacDongDaSua() {
        List<Object[]> cacDongGoc = new ArrayList<>();
        for (int dong : cacDongDaSua) {
            cacDongGoc.add(duLieuBangTruocKhiChinhSua.get(dong).clone());
        }
        return cacDongGoc;
    }

    /** Chỉ gọi sau khi DAO ghi hoặc phục hồi thành công. Lỗi SQL phải giữ bản đang sửa. */
    void ketThucSauKhiGhiThanhCong() {
        thucHienThayDoiTrenBang(() -> {
            xoaTrangThaiChinhSua();
            xoaCacDongTrenBang();
            hienThiDongLenONhap(-1);
        });
    }

    /** Phục hồi ô đang nhập hoặc bước chỉnh sửa gần nhất; chưa tác động đến SQL. */
    void phucHoiThayDoiChuaGhi() {
        thucHienThayDoiTrenBang(this::hoanTacThayDoiChuaGhi);
    }

    private void xoaTrangThaiChinhSua() {
        cheDo = CheDoChinhSua.XEM_DANH_SACH;
        lichSuThayDoiChuaGhi.clear();
        cacDongDaSua.clear();
        duLieuBangTruocKhiChinhSua = List.of();
        giaTriONhapKhiChonDong = List.of();
    }

    private void xuLyChonDongKhac() {
        int dongMoi = layChiSoDongDangChon();
        if (dongMoi == dongDangChinhSua) {
            return;
        }
        thucHienThayDoiTrenBang(() -> {
            if (!dangOCheDoThemMoi() && dongMoi < 0) {
                chonDongTrenBang(dongDangChinhSua);
                return;
            }
            try {
                kiemTraONhapDaDuaVaoBang();
            } catch (IllegalArgumentException e) {
                chonDongTrenBang(dongDangChinhSua);
                throw e;
            }
            hienThiDongLenONhap(dongMoi);
        });
    }

    private void kiemTraONhapDaDuaVaoBang() {
        if (oNhapCoThayDoiChuaChot()) {
            String nutChot = dangOCheDoThemMoi() ? "Thêm" : "Hiệu chỉnh";
            throw new IllegalArgumentException("Còn dòng chưa chốt. Bấm " + nutChot
                    + " để chốt dòng hoặc Phục hồi để bỏ phần đang nhập.");
        }
    }

    private void duaDuLieuTuONhapVaoBang() {
        if (!oNhapCoThayDoiChuaChot()) {
            return;
        }
        Object[] duLieuDongTruocKhiSua = dongDangChinhSua < 0 ? null : docDuLieuDongTrenBang(dongDangChinhSua);
        if (!dangOCheDoThemMoi() && duLieuDongTruocKhiSua == null) {
            throw new IllegalArgumentException("Vui lòng chọn dòng cần hiệu chỉnh.");
        }
        Object[] duLieuDongSauKhiSua = docVaKiemTraONhap.get();
        if (dangOCheDoThemMoi()) {
            kiemTraTrungKhoaTrongBang(duLieuDongSauKhiSua);
        } else {
            for (int cot : cacCotKhoa) {
                duLieuDongSauKhiSua[cot] = duLieuDongTruocKhiSua[cot];
            }
        }

        if (duLieuDongTruocKhiSua == null) {
            dongDangChinhSua = duLieuBang.getRowCount();
            duLieuBang.addRow(duLieuDongSauKhiSua);
            lichSuThayDoiChuaGhi.push(new ThayDoiChuaGhi(dongDangChinhSua, null, duLieuDongSauKhiSua));
            chonDongTrenBang(dongDangChinhSua);
        } else if (!Arrays.equals(duLieuDongTruocKhiSua, duLieuDongSauKhiSua)) {
            capNhatDuLieuDongTrenBang(dongDangChinhSua, duLieuDongSauKhiSua);
            lichSuThayDoiChuaGhi.push(new ThayDoiChuaGhi(dongDangChinhSua, duLieuDongTruocKhiSua, duLieuDongSauKhiSua));
        }
        giaTriONhapKhiChonDong = docGiaTriHienTaiCuaCacONhap();
    }

    private void kiemTraTrungKhoaTrongBang(Object[] dong) {
        for (int cot : cacCotKhoa) {
            if (dong[cot] == null) {
                return;
            }
        }
        for (int i = 0; i < duLieuBang.getRowCount(); i++) {
            if (i == dongDangChinhSua) {
                continue;
            }
            boolean trung = true;
            for (int cot : cacCotKhoa) {
                if (!layChuoiTaiCot(dong, cot).equalsIgnoreCase(Objects.toString(duLieuBang.getValueAt(i, cot), ""))) {
                    trung = false;
                    break;
                }
            }
            if (trung) {
                throw new IllegalArgumentException("Dòng này đã có trong bảng chờ.");
            }
        }
    }

    private void boDongThemMoiKhoiBang() {
        thucHienThayDoiTrenBang(() -> {
            lichSuThayDoiChuaGhi.push(new ThayDoiChuaGhi(dongDangChinhSua, docDuLieuDongTrenBang(dongDangChinhSua), null));
            chonDongTrenBang(-1);
            duLieuBang.removeRow(dongDangChinhSua);
            hienThiDongLenONhap(-1);
        });
    }

    private void hoanTacThayDoiChuaGhi() {
        if (oNhapCoThayDoiChuaChot()) {
            hienThiDongLenONhap(dongDangChinhSua);
            return;
        }
        ThayDoiChuaGhi buoc = lichSuThayDoiChuaGhi.peek();
        if (buoc == null) {
            if (cacNut.tim == null) {
                huyThayDoiChuaGhi();
            }
            return;
        }
        if (buoc.duLieuDongTruocKhiSua == null) {
            chonDongTrenBang(-1);
            duLieuBang.removeRow(buoc.dong);
            hienThiDongLenONhap(-1);
        } else {
            if (buoc.duLieuDongSauKhiSua == null) {
                duLieuBang.insertRow(buoc.dong, buoc.duLieuDongTruocKhiSua);
            } else {
                capNhatDuLieuDongTrenBang(buoc.dong, buoc.duLieuDongTruocKhiSua);
            }
            hienThiDongLenONhap(buoc.dong);
        }
        lichSuThayDoiChuaGhi.pop();
    }

    /** Ngăn listener chọn dòng chạy lại khi chương trình tự cập nhật bảng. */
    private void thucHienThayDoiTrenBang(Runnable viec) {
        dangCapNhatBangTuChuongTrinh = true;
        try {
            viec.run();
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(bang, e.getMessage());
        } finally {
            dangCapNhatBangTuChuongTrinh = false;
            capNhatNutGhiVaPhucHoi();
        }
    }

    private void capNhatNutGhiVaPhucHoi() {
        if (!dangThemHoacSua() || dangCapNhatBangTuChuongTrinh) {
            return;
        }
        cacNut.ghi.setEnabled(coDuLieuChuaGhi());
        cacNut.phucHoi.setEnabled(cacNut.tim == null || !lichSuThayDoiChuaGhi.isEmpty() || oNhapCoThayDoiChuaChot());
    }

    private boolean coDuLieuChuaGhi() {
        return dangOCheDoThemMoi()
                ? duLieuBang.getRowCount() > duLieuBangTruocKhiChinhSua.size()
                : !cacDongDaSua.isEmpty();
    }

    private boolean oNhapCoThayDoiChuaChot() {
        return !giaTriONhapKhiChonDong.equals(docGiaTriHienTaiCuaCacONhap());
    }

    private List<Object> docGiaTriHienTaiCuaCacONhap() {
        List<Object> giaTri = new ArrayList<>();
        for (JComponent o : cacONhap) {
            giaTri.add(o instanceof JTextComponent text ? text.getText() : ((JComboBox<?>) o).getSelectedItem());
        }
        return giaTri;
    }

    private int layChiSoDongDangChon() {
        int dong = bang.getSelectedRow();
        return dong < 0 ? -1 : bang.convertRowIndexToModel(dong);
    }

    private void xoaCacDongTrenBang() {
        chonDongTrenBang(-1);
        duLieuBang.setRowCount(0);
    }

    private void chonDongTrenBang(int dong) {
        if (dong < 0) {
            bang.clearSelection();
            bang.getSelectionModel().setAnchorSelectionIndex(-1);
            bang.getSelectionModel().setLeadSelectionIndex(-1);
        } else {
            int viTri = bang.convertRowIndexToView(dong);
            bang.setRowSelectionInterval(viTri, viTri);
        }
    }

    private void hienThiDongLenONhap(int dong) {
        dongDangChinhSua = dong;
        chonDongTrenBang(dong);
        hienThiDuLieuLenONhap.accept(dong < 0 ? null : docDuLieuDongTrenBang(dong));
        giaTriONhapKhiChonDong = docGiaTriHienTaiCuaCacONhap();
    }

    private Object[] docDuLieuDongTrenBang(int dong) {
        Object[] giaTri = new Object[duLieuBang.getColumnCount()];
        for (int cot = 0; cot < giaTri.length; cot++) {
            giaTri[cot] = duLieuBang.getValueAt(dong, cot);
        }
        return giaTri;
    }

    private void capNhatDuLieuDongTrenBang(int dong, Object[] giaTri) {
        for (int cot = 0; cot < giaTri.length; cot++) {
            duLieuBang.setValueAt(giaTri[cot], dong, cot);
        }
        if (cheDo == CheDoChinhSua.HIEU_CHINH) {
            if (Arrays.equals(duLieuBangTruocKhiChinhSua.get(dong), giaTri)) {
                cacDongDaSua.remove(dong);
            } else {
                cacDongDaSua.add(dong);
            }
        }
    }

    static String layChuoiTaiCot(Object[] dong, int cot) {
        return dong == null ? "" : Objects.toString(dong[cot], "");
    }
}
