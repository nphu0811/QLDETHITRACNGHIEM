package quanly;

import Helper.GiaoDienBang;
import connectionSQLServer.QuanLyDAO;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import models.MonHoc;
import session.PhienGiaoVien;
import session.LichSuUndo;

/**
 * Quản lý danh mục môn học.
 * Chỉnh bố cục bằng tab Design của NetBeans và giữ file .form đi kèm.
 */
public class NhapMonHoc extends javax.swing.JFrame {
    private final PhienGiaoVien nguoiDung;
    private final DefaultTableModel bangMonHoc;
    private final ChinhSuaBang chinhSuaMonHoc;
    private ArrayList<MonHoc> danhSachMonHoc = new ArrayList<>();

    public NhapMonHoc() {
        this(null);
    }

    public NhapMonHoc(PhienGiaoVien nguoiDung) {
        initComponents();

        GiaoDienBang.apDungDinhDang(tblMonHoc, scrTblMonHoc,
                new int[]{140, 320}, new int[]{0}, 1);
        this.nguoiDung = nguoiDung;
        bangMonHoc = (DefaultTableModel) tblMonHoc.getModel();
        tblMonHoc.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        getContentPane().setBackground(new java.awt.Color(245, 246, 248));
        setLocationRelativeTo(null);

        chinhSuaMonHoc = new ChinhSuaBang(
                tblMonHoc,
                new ChinhSuaBang.CacNutChucNang(btnThem, btnHieuChinh, btnXoa, btnGhi, btnPhucHoi, btnTim, txtTim),
                this::docVaKiemTraMonHocTuONhap,
                this::hienThiMonHocLenONhap,
                List.of(txtMaMH, txtTenMH),
                List.of(txtMaMH),
                0);
        if (nguoiDung != null && nguoiDung.coThongTinDangNhap()) {
            taiDanhSachMonHoc();
        }
        capNhatTrangThaiNutVaONhap();
    }

    // XỬ LÝ NÚT BẤM VÀ CHỌN DÒNG

    private void tblMonHocMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblMonHocMouseClicked
        int dong = tblMonHoc.rowAtPoint(evt.getPoint());
        if (!chinhSuaMonHoc.dangThemHoacSua() && dong >= 0) {
            hienThiMonHocLenONhap(new Object[]{tblMonHoc.getValueAt(dong, 0), tblMonHoc.getValueAt(dong, 1)});
        }
    }//GEN-LAST:event_tblMonHocMouseClicked

    private void btnThemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnThemActionPerformed
        chinhSuaMonHoc.xuLyNutThem();
        capNhatTrangThaiNutVaONhap();
        txtMaMH.requestFocusInWindow();
    }//GEN-LAST:event_btnThemActionPerformed

    private void btnXoaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnXoaActionPerformed
        int dong = tblMonHoc.getSelectedRow();
        if (dong < 0) {
            thongBao("Vui lòng chọn môn học để xóa.");
            return;
        }
        int dongModel = tblMonHoc.convertRowIndexToModel(dong);
        String maMH = (String) bangMonHoc.getValueAt(dongModel, 0);
        String tenMH = (String) bangMonHoc.getValueAt(dongModel, 1);
        int chon = JOptionPane.showConfirmDialog(pnlNoiDung, "Xóa môn học " + maMH + "?",
                "Xóa môn học", JOptionPane.YES_NO_OPTION);
        if (chon != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            QuanLyDAO.xoaMonHoc(nguoiDung, maMH, tenMH);
            taiDanhSachMonHoc();
            txtMaMH.setText("");
            txtTenMH.setText("");
        } catch (SQLException e) {
            baoLoi(e);
        }
    }//GEN-LAST:event_btnXoaActionPerformed

    private void btnHieuChinhActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnHieuChinhActionPerformed
        chinhSuaMonHoc.xuLyNutHieuChinh();
        capNhatTrangThaiNutVaONhap();
        txtTenMH.requestFocusInWindow();
    }//GEN-LAST:event_btnHieuChinhActionPerformed

    private void btnPhucHoiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnPhucHoiActionPerformed
        if (chinhSuaMonHoc.dangThemHoacSua()) {
            chinhSuaMonHoc.phucHoiThayDoiChuaGhi();
        } else {
            try {
                QuanLyDAO.phucHoiMonHoc(nguoiDung);
                chinhSuaMonHoc.ketThucSauKhiGhiThanhCong();
                taiDanhSachMonHoc();
            } catch (SQLException e) {
                baoLoi(e);
            }
        }
        capNhatTrangThaiNutVaONhap();
    }//GEN-LAST:event_btnPhucHoiActionPerformed

    private void btnTimActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnTimActionPerformed
        if (chinhSuaMonHoc.dangThemHoacSua()) {
            chinhSuaMonHoc.huyThayDoiChuaGhi();
            capNhatTrangThaiNutVaONhap();
            return;
        }
        String tuKhoa = txtTim.getText().strip();
        if (tuKhoa.isEmpty()) {
            taiDanhSachMonHoc();
        } else {
            try {
                napBangMonHoc(QuanLyDAO.timMonHoc(nguoiDung, tuKhoa));
            } catch (SQLException e) {
                baoLoi(e);
                return;
            }
        }
        hienThiMonHocLenONhap(null);
    }//GEN-LAST:event_btnTimActionPerformed

    private void btnGhiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGhiActionPerformed
        if (!chinhSuaMonHoc.dangThemHoacSua()) {
            return;
        }
        try {
            chinhSuaMonHoc.kiemTraDuLieuTruocKhiGhi();
            if (!chinhSuaMonHoc.xacNhanGhiDuLieu()) {
                return;
            }

            List<MonHoc> danhSachCanGhi = new ArrayList<>();
            for (Object[] dong : chinhSuaMonHoc.layCacDongCanGhi()) {
                danhSachCanGhi.add(MonHoc.tuDongBang(dong));
            }

            if (chinhSuaMonHoc.dangOCheDoThemMoi()) {
                QuanLyDAO.themMonHoc(nguoiDung, danhSachCanGhi);
            } else {
                List<MonHoc> cacMonHocTruocKhiSua = new ArrayList<>();
                for (Object[] dongGoc : chinhSuaMonHoc.layDuLieuGocCuaCacDongDaSua()) {
                    cacMonHocTruocKhiSua.add(MonHoc.tuDongBang(dongGoc));
                }
                QuanLyDAO.capNhatMonHoc(nguoiDung, cacMonHocTruocKhiSua, danhSachCanGhi);
            }

            chinhSuaMonHoc.ketThucSauKhiGhiThanhCong();
            taiDanhSachMonHoc();
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(pnlNoiDung, e.getMessage());
        } catch (SQLException e) {
            baoLoi(e);
        }
        capNhatTrangThaiNutVaONhap();
    }//GEN-LAST:event_btnGhiActionPerformed

    // CÁC BƯỚC XỬ LÝ DỮ LIỆU VÀ HIỂN THỊ

    private void capNhatTrangThaiNutVaONhap() {
        chinhSuaMonHoc.capNhatGiaoDien(nguoiDung != null && nguoiDung.coThongTinDangNhap(),
                nguoiDung != null && nguoiDung.getLichSuUndo().coThePhucHoi(
                        new LichSuUndo.PhamVi(LichSuUndo.Bang.MON_HOC)));
    }

    private void taiDanhSachMonHoc() {
        try {
            danhSachMonHoc = QuanLyDAO.layMonHoc(nguoiDung);
        } catch (SQLException e) {
            baoLoi(e);
            return;
        }

        txtTim.setText("");
        napBangMonHoc(danhSachMonHoc);
    }

    private void napBangMonHoc(List<MonHoc> danhSach) {
        bangMonHoc.setRowCount(0);
        for (MonHoc mon : danhSach) {
            bangMonHoc.addRow(new Object[]{mon.getMaMH(), mon.getTenMH()});
        }
        capNhatTrangThaiNutVaONhap();
    }

    // Kiểm tra mã trên cả danh sách, kể cả môn không hiện trong kết quả tìm.
    private int timDongTheoMa(String maMH) {
        for (int dong = 0; dong < danhSachMonHoc.size(); dong++) {
            if (maMH.equalsIgnoreCase(danhSachMonHoc.get(dong).getMaMH())) {
                return dong;
            }
        }
        return -1;
    }

    private Object[] docVaKiemTraMonHocTuONhap() {
        String maMH = txtMaMH.getText().strip();
        String tenMH = txtTenMH.getText().strip();
        if (maMH.isEmpty() || maMH.length() > 5) {
            txtMaMH.requestFocusInWindow();
            throw new IllegalArgumentException("Mã môn học phải có từ 1 đến 5 ký tự.");
        }
        if (chinhSuaMonHoc.dangOCheDoThemMoi() && timDongTheoMa(maMH) >= 0) {
            throw new IllegalArgumentException("Mã môn học đã có.");
        }
        if (tenMH.isEmpty() || tenMH.length() > 50) {
            txtTenMH.requestFocusInWindow();
            throw new IllegalArgumentException("Tên môn học phải có từ 1 đến 50 ký tự.");
        }
        return new Object[]{maMH, tenMH};
    }

    private void hienThiMonHocLenONhap(Object[] dong) {
        txtMaMH.setText(ChinhSuaBang.layChuoiTaiCot(dong, 0));
        txtTenMH.setText(ChinhSuaBang.layChuoiTaiCot(dong, 1));
    }

    private void thongBao(String noiDung) {
        JOptionPane.showMessageDialog(pnlNoiDung, noiDung);
    }

    private void baoLoi(SQLException e) {
        String noiDung = switch (e.getErrorCode()) {
            case 2601, 2627 -> "Mã môn học đã có.";
            case 547 -> "Không thể xóa môn học đang được sử dụng.";
            default -> e.getMessage();
        };
        thongBao(noiDung);
    }

    public static void main(String[] args) {
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(NhapMonHoc.class.getName()).log(java.util.logging.Level.WARNING, null, ex);
        }
        java.awt.EventQueue.invokeLater(() -> new NhapMonHoc().setVisible(true));
    }

    // GIAO DIỆN NETBEANS — chỉnh bố cục bằng file .form đi kèm.

    @SuppressWarnings({"unchecked", "rawtypes"})
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        pnlNoiDung = new javax.swing.JPanel();
        pnlNoiDung.setBackground(new java.awt.Color(255, 255, 255));
        pnlNoiDung.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 24, 24, 24));
        lblTieuDe = new javax.swing.JLabel();
        lblTieuDe.setText("QUẢN LÝ MÔN HỌC");
        lblTieuDe.setFont(new java.awt.Font("Segoe UI", 1, 24));
        lblTieuDe.setForeground(new java.awt.Color(205, 32, 45));
        lblMoTa = new javax.swing.JLabel();
        lblMoTa.setText("Danh mục môn học dùng trong bộ đề và các kỳ thi");
        lblMoTa.setFont(new java.awt.Font("Segoe UI", 0, 13));
        lblMoTa.setForeground(new java.awt.Color(107, 114, 128));
        pnlTxtMaMH = new javax.swing.JPanel();
        pnlTxtMaMH.setBackground(new java.awt.Color(255, 255, 255));
        lblTxtMaMH = new javax.swing.JLabel();
        lblTxtMaMH.setText("Mã môn học");
        lblTxtMaMH.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblTxtMaMH.setForeground(new java.awt.Color(36, 43, 54));
        txtMaMH = new javax.swing.JTextField();
        txtMaMH.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtMaMH.setForeground(new java.awt.Color(36, 43, 54));
        txtMaMH.setBackground(new java.awt.Color(255, 255, 255));
        txtMaMH.setEditable(true);
        txtMaMH.setToolTipText("MAMH · tối đa 5 ký tự");
        javax.swing.GroupLayout pnlTxtMaMHLayout = new javax.swing.GroupLayout(pnlTxtMaMH);
        pnlTxtMaMH.setLayout(pnlTxtMaMHLayout);
        pnlTxtMaMHLayout.setHorizontalGroup(pnlTxtMaMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtMaMHLayout.createSequentialGroup()
                .addComponent(lblTxtMaMH, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlTxtMaMHLayout.createSequentialGroup()
                .addComponent(txtMaMH, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlTxtMaMHLayout.setVerticalGroup(pnlTxtMaMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtMaMHLayout.createSequentialGroup()
                .addGroup(pnlTxtMaMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTxtMaMH, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlTxtMaMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtMaMH, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        pnlTxtTenMH = new javax.swing.JPanel();
        pnlTxtTenMH.setBackground(new java.awt.Color(255, 255, 255));
        lblTxtTenMH = new javax.swing.JLabel();
        lblTxtTenMH.setText("Tên môn học");
        lblTxtTenMH.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblTxtTenMH.setForeground(new java.awt.Color(36, 43, 54));
        txtTenMH = new javax.swing.JTextField();
        txtTenMH.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtTenMH.setForeground(new java.awt.Color(36, 43, 54));
        txtTenMH.setBackground(new java.awt.Color(255, 255, 255));
        txtTenMH.setEditable(true);
        txtTenMH.setToolTipText("TENMH · tối đa 40 ký tự");
        javax.swing.GroupLayout pnlTxtTenMHLayout = new javax.swing.GroupLayout(pnlTxtTenMH);
        pnlTxtTenMH.setLayout(pnlTxtTenMHLayout);
        pnlTxtTenMHLayout.setHorizontalGroup(pnlTxtTenMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenMHLayout.createSequentialGroup()
                .addComponent(lblTxtTenMH, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlTxtTenMHLayout.createSequentialGroup()
                .addComponent(txtTenMH, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlTxtTenMHLayout.setVerticalGroup(pnlTxtTenMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenMHLayout.createSequentialGroup()
                .addGroup(pnlTxtTenMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTxtTenMH, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlTxtTenMHLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtTenMH, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        btnThem = new javax.swing.JButton();
        btnThem.setText("Thêm");
        btnThem.setFont(new java.awt.Font("Segoe UI", 0, 14));
        btnThem.setBackground(new java.awt.Color(245, 246, 248));
        btnThem.setForeground(new java.awt.Color(36, 43, 54));
        btnThem.setOpaque(true);
        btnThem.setContentAreaFilled(true);
        btnThem.setFocusPainted(false);
        btnThem.addActionListener(this::btnThemActionPerformed);
        btnXoa = new javax.swing.JButton();
        btnXoa.setText("Xóa");
        btnXoa.setFont(new java.awt.Font("Segoe UI", 0, 14));
        btnXoa.setBackground(new java.awt.Color(245, 246, 248));
        btnXoa.setForeground(new java.awt.Color(36, 43, 54));
        btnXoa.setOpaque(true);
        btnXoa.setContentAreaFilled(true);
        btnXoa.setFocusPainted(false);
        btnXoa.addActionListener(this::btnXoaActionPerformed);
        btnHieuChinh = new javax.swing.JButton();
        btnHieuChinh.setText("Hiệu chỉnh");
        btnHieuChinh.setFont(new java.awt.Font("Segoe UI", 0, 14));
        btnHieuChinh.setBackground(new java.awt.Color(245, 246, 248));
        btnHieuChinh.setForeground(new java.awt.Color(36, 43, 54));
        btnHieuChinh.setOpaque(true);
        btnHieuChinh.setContentAreaFilled(true);
        btnHieuChinh.setFocusPainted(false);
        btnHieuChinh.addActionListener(this::btnHieuChinhActionPerformed);
        btnPhucHoi = new javax.swing.JButton();
        btnPhucHoi.setText("Phục hồi");
        btnPhucHoi.setFont(new java.awt.Font("Segoe UI", 0, 14));
        btnPhucHoi.setBackground(new java.awt.Color(245, 246, 248));
        btnPhucHoi.setForeground(new java.awt.Color(36, 43, 54));
        btnPhucHoi.setOpaque(true);
        btnPhucHoi.setContentAreaFilled(true);
        btnPhucHoi.setFocusPainted(false);
        btnPhucHoi.addActionListener(this::btnPhucHoiActionPerformed);
        btnTim = new javax.swing.JButton();
        btnTim.setText("Tìm");
        btnTim.setFont(new java.awt.Font("Segoe UI", 0, 14));
        btnTim.setBackground(new java.awt.Color(245, 246, 248));
        btnTim.setForeground(new java.awt.Color(36, 43, 54));
        btnTim.setOpaque(true);
        btnTim.setContentAreaFilled(true);
        btnTim.setFocusPainted(false);
        btnTim.addActionListener(this::btnTimActionPerformed);
        btnGhi = new javax.swing.JButton();
        btnGhi.setText("Ghi");
        btnGhi.setFont(new java.awt.Font("Segoe UI", 1, 14));
        btnGhi.setBackground(new java.awt.Color(205, 32, 45));
        btnGhi.setForeground(new java.awt.Color(255, 255, 255));
        btnGhi.setOpaque(true);
        btnGhi.setContentAreaFilled(true);
        btnGhi.setFocusPainted(false);
        btnGhi.addActionListener(this::btnGhiActionPerformed);
        txtTim = new javax.swing.JTextField();
        txtTim.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtTim.setForeground(new java.awt.Color(36, 43, 54));
        txtTim.setBackground(new java.awt.Color(255, 255, 255));
        txtTim.setEditable(true);
        txtTim.setToolTipText("Nhập mã hoặc tên môn học để tìm (để trống để tải lại tất cả)");
        lblDanhSach = new javax.swing.JLabel();
        lblDanhSach.setText("Danh sách môn học");
        lblDanhSach.setFont(new java.awt.Font("Segoe UI", 1, 16));
        lblDanhSach.setForeground(new java.awt.Color(205, 32, 45));
        scrTblMonHoc = new javax.swing.JScrollPane();
        tblMonHoc = new javax.swing.JTable();
        tblMonHoc.setFont(new java.awt.Font("Segoe UI", 0, 13));
        tblMonHoc.setRowHeight(44);
        tblMonHoc.setShowVerticalLines(false);
        tblMonHoc.setAutoCreateRowSorter(true);
        tblMonHoc.setFillsViewportHeight(true);
        tblMonHoc.setModel(new javax.swing.table.DefaultTableModel(new Object[][] {}, new String[] {"Mã môn học", "Tên môn học"}) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        });
        tblMonHoc.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblMonHocMouseClicked(evt);
            }
        });
        scrTblMonHoc.setViewportView(tblMonHoc);
        javax.swing.GroupLayout pnlNoiDungLayout = new javax.swing.GroupLayout(pnlNoiDung);
        pnlNoiDung.setLayout(pnlNoiDungLayout);
        pnlNoiDungLayout.setHorizontalGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(lblTieuDe, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(lblMoTa, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(pnlTxtMaMH, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlTxtTenMH, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(btnThem, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(btnXoa, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(btnHieuChinh, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(btnPhucHoi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(btnGhi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(txtTim, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(btnTim, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(lblDanhSach, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(scrTblMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlNoiDungLayout.setVerticalGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTieuDe, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblMoTa, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlTxtMaMH, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlTxtTenMH, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btnThem, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnXoa, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnHieuChinh, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnPhucHoi, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnGhi, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtTim, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnTim, javax.swing.GroupLayout.PREFERRED_SIZE, 38, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblDanhSach, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scrTblMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, 270, Short.MAX_VALUE))));
        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addComponent(pnlNoiDung, javax.swing.GroupLayout.DEFAULT_SIZE, 1040, Short.MAX_VALUE)
                .addGap(16, 16, 16)));
        layout.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlNoiDung, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(16, 16, 16)));
        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("PTIT | QUẢN LÝ MÔN HỌC");
        setIconImage(new javax.swing.ImageIcon(getClass().getResource("/ptit-logo.png")).getImage());
        pack();
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel pnlNoiDung;
    private javax.swing.JLabel lblTieuDe;
    private javax.swing.JLabel lblMoTa;
    private javax.swing.JPanel pnlTxtMaMH;
    private javax.swing.JLabel lblTxtMaMH;
    private javax.swing.JTextField txtMaMH;
    private javax.swing.JPanel pnlTxtTenMH;
    private javax.swing.JLabel lblTxtTenMH;
    private javax.swing.JTextField txtTenMH;
    private javax.swing.JButton btnThem;
    private javax.swing.JButton btnXoa;
    private javax.swing.JButton btnHieuChinh;
    private javax.swing.JButton btnPhucHoi;
    private javax.swing.JButton btnTim;
    private javax.swing.JButton btnGhi;
    private javax.swing.JTextField txtTim;
    private javax.swing.JLabel lblDanhSach;
    private javax.swing.JScrollPane scrTblMonHoc;
    private javax.swing.JTable tblMonHoc;
    // End of variables declaration//GEN-END:variables
}
