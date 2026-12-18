package quanly;

import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/** Kiểm tra trạng thái chỉnh sửa thật trên Swing EDT, không mở hộp thoại hoặc kết nối SQL. */
public final class KiemTraChinhSuaBang {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            kiemTraThemNhieuDongVaPhucHoi();
            kiemTraSuaSauKhiSapXepVaGiuKhoa();
            kiemTraONhapChuaChot();
        });
        System.out.println("PASS ChinhSuaBang: thêm nhiều dòng, undo, sửa sau sắp xếp, giữ khóa, dữ liệu gốc và chốt ô nhập.");
    }

    private static void kiemTraThemNhieuDongVaPhucHoi() {
        ManHinhThu manHinh = new ManHinhThu();
        manHinh.chinhSua.xuLyNutThem();
        kiemTra(manHinh.chinhSua.dangOCheDoThemMoi(), "Mở chế độ thêm");
        kiemTra(!manHinh.nutGhi.isEnabled(), "Dữ liệu cũ không làm bật nút Ghi trong chế độ thêm");
        manHinh.nhapVaChot("MH03", "Môn thứ ba");
        manHinh.nhapVaChot("MH04", "Môn thứ tư");
        List<Object[]> canGhi = manHinh.chinhSua.layCacDongCanGhi();
        kiemTra(canGhi.size() == 2, "Chỉ gửi hai dòng mới, không gửi lại dòng cũ");
        kiemTra(Arrays.equals(canGhi.get(0), new Object[]{"MH03", "Môn thứ ba"}), "Giữ thứ tự thêm");
        manHinh.chinhSua.kiemTraDuLieuTruocKhiGhi();

        manHinh.chinhSua.phucHoiThayDoiChuaGhi();
        kiemTra(manHinh.duLieu.getRowCount() == 3, "Undo bỏ đúng dòng vừa thêm");
        manHinh.nhapVaChot("MH05", "Môn thứ năm");
        canGhi = manHinh.chinhSua.layCacDongCanGhi();
        kiemTra(canGhi.size() == 2 && "MH03".equals(canGhi.get(0)[0]) && "MH05".equals(canGhi.get(1)[0]),
                "Chỉ ghi dòng đầu và dòng mới chốt sau Undo");
        manHinh.bang.setRowSelectionInterval(2, 2);
        manHinh.bang.getActionMap().get("boDongThemMoiKhoiBang").actionPerformed(null);
        kiemTra(manHinh.duLieu.getRowCount() == 3, "Delete bỏ dòng mới đang chọn");
        manHinh.chinhSua.phucHoiThayDoiChuaGhi();
        kiemTra(manHinh.duLieu.getRowCount() == 4, "Undo khôi phục dòng mới vừa bỏ");

        manHinh.chinhSua.ketThucSauKhiGhiThanhCong();
        kiemTra(!manHinh.chinhSua.dangThemHoacSua(), "Ghi thành công trở lại chế độ xem");
        kiemTra(manHinh.duLieu.getRowCount() == 0, "Xóa bảng chờ để form tải lại SQL");
    }

    private static void kiemTraSuaSauKhiSapXepVaGiuKhoa() {
        ManHinhThu manHinh = new ManHinhThu();
        manHinh.bang.setAutoCreateRowSorter(true);
        manHinh.bang.getRowSorter().toggleSortOrder(0);
        manHinh.bang.getRowSorter().toggleSortOrder(0);
        manHinh.bang.setRowSelectionInterval(0, 0);
        manHinh.chinhSua.xuLyNutHieuChinh();
        kiemTra("MH02".equals(manHinh.oMa.getText()), "Đọc dòng model đúng sau sắp xếp");
        manHinh.oMa.setText("KHAC");
        manHinh.oTen.setText("Tên đã sửa");
        manHinh.chinhSua.xuLyNutHieuChinh();
        manHinh.oTen.setText("Tên lần hai");
        manHinh.chinhSua.xuLyNutHieuChinh();
        manHinh.chinhSua.phucHoiThayDoiChuaGhi();
        Object[] sauKhiSua = manHinh.chinhSua.layCacDongCanGhi().get(0);
        Object[] truocKhiSua = manHinh.chinhSua.layDuLieuGocCuaCacDongDaSua().get(0);
        kiemTra(Arrays.equals(sauKhiSua, new Object[]{"MH02", "Tên đã sửa"}), "Không sửa cột khóa");
        kiemTra(Arrays.equals(truocKhiSua, new Object[]{"MH02", "Môn thứ hai"}), "Giữ dữ liệu gốc cho SP hiệu chỉnh");
        manHinh.chinhSua.phucHoiThayDoiChuaGhi();
        kiemTra(manHinh.chinhSua.layCacDongCanGhi().isEmpty(), "Undo sửa trở về bản gốc thì không còn dòng cần ghi");
        kiemTra("Môn thứ hai".equals(manHinh.oTen.getText()), "Undo hiển thị lại tên cũ");
    }

    private static void kiemTraONhapChuaChot() {
        ManHinhThu manHinh = new ManHinhThu();
        manHinh.chinhSua.xuLyNutThem();
        manHinh.oMa.setText("MH03");
        manHinh.oTen.setText("Chưa chốt");
        try {
            manHinh.chinhSua.kiemTraDuLieuTruocKhiGhi();
            throw new AssertionError("Không được ghi ô chưa chốt vào bảng");
        } catch (IllegalArgumentException expected) {
            kiemTra(expected.getMessage().contains("chưa chốt"), "Giải thích cần chốt dòng");
        }
        manHinh.chinhSua.phucHoiThayDoiChuaGhi();
        kiemTra(manHinh.oMa.getText().isEmpty(), "Undo phần đang nhập chưa thay đổi bảng");
        kiemTra(manHinh.duLieu.getRowCount() == 2, "Giữ dữ liệu ban đầu");
    }

    private static void kiemTra(boolean dung, String thongBao) {
        if (!dung) {
            throw new AssertionError(thongBao);
        }
    }

    private static final class ManHinhThu {
        final DefaultTableModel duLieu = new DefaultTableModel(
                new Object[][]{{"MH01", "Môn thứ nhất"}, {"MH02", "Môn thứ hai"}},
                new String[]{"Mã", "Tên"});
        final JTable bang = new JTable(duLieu);
        final JTextField oMa = new JTextField();
        final JTextField oTen = new JTextField();
        final JButton nutGhi = new JButton();
        final ChinhSuaBang chinhSua = new ChinhSuaBang(bang,
                new ChinhSuaBang.CacNutChucNang(new JButton(), new JButton(), new JButton(),
                        nutGhi, new JButton(), new JButton()),
                () -> new Object[]{oMa.getText(), oTen.getText()},
                dong -> {
                    oMa.setText(dong == null ? "" : dong[0].toString());
                    oTen.setText(dong == null ? "" : dong[1].toString());
                }, List.of(oMa, oTen), List.of(oMa), 0);

        void nhapVaChot(String ma, String ten) {
            oMa.setText(ma);
            oTen.setText(ten);
            chinhSua.xuLyNutThem();
        }
    }
}
