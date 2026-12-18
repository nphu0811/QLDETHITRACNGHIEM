package thi;

import Helper.DateHelper;
import Helper.GiaoDienBang;
import com.github.lgooddatepicker.components.DatePickerSettings;
import connectionSQLServer.ThiDAO;
import java.awt.Component;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import models.BaiThi;
import models.CaThi;
import models.MonHoc;
import session.PhienSinhVien;
import trangchu.TrangChuSV;

/**
 * Chọn và lọc ca thi của sinh viên đang đăng nhập.
 * Chỉnh bố cục bằng tab Design của NetBeans và giữ file .form đi kèm.
 */
public class ChonCaThi extends javax.swing.JFrame {

    private static final ZoneId MUI_GIO_VIET_NAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final PhienSinhVien nguoiDung;
    private boolean dangNapMonHoc = true;
    private boolean dangDienBoLocTuDongDangChon;
    private int maLanTaiCaThiMoiNhat;

    private static boolean ngayThiHopLe(LocalDate ngay) {
        return ngay != null && ngay.getYear() <= 9999 && !ngay.isBefore(LocalDate.now(MUI_GIO_VIET_NAM));
    }

    // Chữ gợi ý chỉ hiện trên ô khi chưa chọn, không nằm trong danh sách.
    private void hienThiGoiY(JComboBox<?> comboBox, String goiY) {
        comboBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (index == -1 && value == null) {
                    setText(goiY);
                }
                return this;
            }
        });
    }

    public void taiDanhSachCaThiTheoBoLoc() {
        if (nguoiDung == null || dangDienBoLocTuDongDangChon) {
            return;
        }

        // Đọc các ô trên giao diện trước khi chạy SQL ở nền.
        MonHoc monHoc = (MonHoc) cboMonHoc.getSelectedItem();
        String maMH;
        if (monHoc == null) {
            maMH = null;
        } else {
            maMH = monHoc.getMaMH();
        }

        LocalDate ngayChon = lichNgayThi.getDate();
        Date ngayThi = ngayChon == null ? null : Date.valueOf(ngayChon);
        String lanNhap = (String) cboLanThi.getSelectedItem();
        Short lanThi;
        if (lanNhap == null) {
            lanThi = null;
        } else {
            lanThi = Short.valueOf(lanNhap);
        }

        // Khi tải lại danh sách, bỏ ca đã chọn và chờ dữ liệu mới.
        int maLanTaiDangXuLy = ++maLanTaiCaThiMoiNhat;
        tblCaThi.clearSelection();
        btnBatDauThi.setEnabled(false);

        new SwingWorker<ArrayList<CaThi>, Void>() {
            @Override
            protected ArrayList<CaThi> doInBackground() throws SQLException {
                return ThiDAO.layCaThi(nguoiDung, maMH, ngayThi, lanThi);
            }

            @Override
            protected void done() {
                // Chỉ hiện kết quả của bộ lọc mới nhất nếu người dùng đổi liên tiếp.
                if (!isDisplayable() || maLanTaiDangXuLy != maLanTaiCaThiMoiNhat) {
                    return;
                }
                DefaultTableModel model = (DefaultTableModel) tblCaThi.getModel();
                tblCaThi.clearSelection();
                model.setRowCount(0);
                btnBatDauThi.setEnabled(false);
                try {
                    for (CaThi caThi : get()) {
                        model.addRow(caThi.thanhDongBang());
                    }
                } catch (ExecutionException e) {
                    JOptionPane.showMessageDialog(ChonCaThi.this,
                            "Không thể tải danh sách ca thi: " + e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    public void taiDanhSachMonHoc() {
        dangNapMonHoc = true;
        cboMonHoc.removeAllItems();
        cboMonHoc.setEnabled(false);

        // Bản xem thử chỉ đọc danh mục môn qua tài khoản SQL dùng chung.
        PhienSinhVien phienDocMon = nguoiDung != null ? nguoiDung : new PhienSinhVien();

        // Tải môn ở nền để form không bị đơ khi chờ SQL.
        new SwingWorker<ArrayList<MonHoc>, Void>() {
            @Override
            protected ArrayList<MonHoc> doInBackground() throws SQLException {
                return ThiDAO.layMonHoc(phienDocMon);
            }

            @Override
            protected void done() {
                if (!isDisplayable()) {
                    return;
                }
                cboMonHoc.setEnabled(true);
                try {
                    for (MonHoc monHoc : get()) {
                        cboMonHoc.addItem(monHoc);
                    }
                    cboMonHoc.setSelectedIndex(-1);
                } catch (ExecutionException e) {
                    JOptionPane.showMessageDialog(ChonCaThi.this,
                            "Không thể tải danh sách môn học: " + e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    dangNapMonHoc = false;
                    hienThiCaThiDangChonLenBoLoc();
                }
            }
        }.execute();
    }

    public ChonCaThi() {
        this(null);
    }

    public ChonCaThi(PhienSinhVien nguoiDung) {
        initComponents();

        GiaoDienBang.apDungDinhDang(tblCaThi, scrTblCaThi,
                new int[]{240, 128, 88, 92, 88, 116}, new int[]{1, 2, 3, 4, 5}, 0);
        this.nguoiDung = nguoiDung;
        DatePickerSettings caiDatNgayThi = new DatePickerSettings(Locale.forLanguageTag("vi-VN"));
        caiDatNgayThi.setVisibleDateTextField(false);
        caiDatNgayThi.setTranslationClear("Xóa ngày");
        caiDatNgayThi.setTranslationToday("Hôm nay");
        lichNgayThi.setSettings(caiDatNgayThi);
        caiDatNgayThi.setVetoPolicy(ngay -> dangDienBoLocTuDongDangChon || ngayThiHopLe(ngay));
        lichNgayThi.getComponentToggleCalendarButton().setText("Lịch");
        lichNgayThi.getComponentToggleCalendarButton().setToolTipText("Chọn ngày thi từ hôm nay trở đi");
        lichNgayThi.addDateChangeListener(e -> {
            LocalDate ngay = e.getNewDate();
            txtNgayThi.setText(DateHelper.dinhDang(ngay == null ? null : Date.valueOf(ngay)));
            taiDanhSachCaThiTheoBoLoc();
        });
        txtNgayThi.setDisabledTextColor(txtNgayThi.getForeground());
        tblCaThi.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                hienThiCaThiDangChonLenBoLoc();
            }
        });
        hienThiGoiY(cboMonHoc, "Chọn môn thi");
        hienThiGoiY(cboLanThi, "Chọn lần thi");
        if (nguoiDung != null) {
            txtMaSV.setText(nguoiDung.getMaSV());
            txtHoTen.setText(nguoiDung.getHo() + " " + nguoiDung.getTen());
            txtMaLop.setText(nguoiDung.getMaLop());
            txtTenLop.setText(nguoiDung.getTenLop());
        }
        getContentPane().setBackground(new java.awt.Color(245, 246, 248));
        setLocationRelativeTo(null);
        taiDanhSachMonHoc();
        taiDanhSachCaThiTheoBoLoc();
    }

    // XỬ LÝ NÚT BẤM VÀ CHỌN DÒNG

    private void cboMonHocActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cboMonHocActionPerformed
        if (!dangNapMonHoc) {
            taiDanhSachCaThiTheoBoLoc();
        }
    }//GEN-LAST:event_cboMonHocActionPerformed

    private void cboLanThiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cboLanThiActionPerformed
        taiDanhSachCaThiTheoBoLoc();
    }//GEN-LAST:event_cboLanThiActionPerformed

    private void btnBatDauThiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnBatDauThiActionPerformed
        int row = tblCaThi.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn ca thi !");
            return;
        }

        // Lấy dòng đang chọn, kể cả khi bảng đã được sắp xếp.
        row = tblCaThi.convertRowIndexToModel(row);
        DefaultTableModel model = (DefaultTableModel) tblCaThi.getModel();
        Object[] dongDuocChon = new Object[model.getColumnCount()];
        for (int cot = 0; cot < dongDuocChon.length; cot++) {
            dongDuocChon[cot] = model.getValueAt(row, cot);
        }
        CaThi caThi = CaThi.tuDongBang(dongDuocChon);
        // Để SQL kiểm tra ngày và lớp trước khi chuyển màn hình.
        setEnabled(false);
        new SwingWorker<BaiThi, Void>() {
            @Override
            protected BaiThi doInBackground() throws SQLException {
                return ThiDAO.moBaiThi(nguoiDung, caThi);
            }

            @Override
            protected void done() {
                if (!isDisplayable()) {
                    return;
                }
                setEnabled(true);
                try {
                    LamBaiThi.moBaiDaTai(nguoiDung, get());
                    dispose();
                } catch (ExecutionException e) {
                    JOptionPane.showMessageDialog(ChonCaThi.this, e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }//GEN-LAST:event_btnBatDauThiActionPerformed

    private void btnTroVeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnTroVeActionPerformed
        new TrangChuSV(nguoiDung).setVisible(true);
        dispose();
    }//GEN-LAST:event_btnTroVeActionPerformed

    private void tblCaThiMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tblCaThiMouseClicked
        hienThiCaThiDangChonLenBoLoc();
    }//GEN-LAST:event_tblCaThiMouseClicked

    // CÁC BƯỚC XỬ LÝ DỮ LIỆU VÀ HIỂN THỊ

    private void hienThiCaThiDangChonLenBoLoc() {
        if (dangDienBoLocTuDongDangChon) {
            return;
        }
        int dong = tblCaThi.getSelectedRow();
        btnBatDauThi.setEnabled(nguoiDung != null && !dangNapMonHoc && dong >= 0);
        if (dong < 0) {
            return;
        }
        dong = tblCaThi.convertRowIndexToModel(dong);
        DefaultTableModel model = (DefaultTableModel) tblCaThi.getModel();
        MonHoc mon = (MonHoc) model.getValueAt(dong, 0);
        dangDienBoLocTuDongDangChon = true;
        try {
            for (int i = 0; i < cboMonHoc.getItemCount(); i++) {
                if (cboMonHoc.getItemAt(i) instanceof MonHoc muc
                        && muc.getMaMH().trim().equalsIgnoreCase(mon.getMaMH().trim())) {
                    cboMonHoc.setSelectedIndex(i);
                    break;
                }
            }
            lichNgayThi.setDate(DateHelper.chuyenChuoiThanhNgay(model.getValueAt(dong, 1).toString()).toLocalDate());
            txtNgayThi.setText(model.getValueAt(dong, 1).toString());
            cboLanThi.setSelectedItem(model.getValueAt(dong, 2).toString());
        } finally {
            dangDienBoLocTuDongDangChon = false;
        }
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
            java.util.logging.Logger.getLogger(ChonCaThi.class.getName()).log(java.util.logging.Level.WARNING, null, ex);
        }
        java.awt.EventQueue.invokeLater(() -> new ChonCaThi().setVisible(true));
    }

    // GIAO DIỆN NETBEANS — chỉnh bố cục bằng file .form đi kèm.

    @SuppressWarnings({"unchecked", "rawtypes"})
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        pnlNoiDung = new javax.swing.JPanel();
        lblTieuDe = new javax.swing.JLabel();
        lblMoTa = new javax.swing.JLabel();
        pnlTxtMaSV = new javax.swing.JPanel();
        lblTxtMaSV = new javax.swing.JLabel();
        txtMaSV = new javax.swing.JTextField();
        pnlTxtHoTen = new javax.swing.JPanel();
        lblTxtHoTen = new javax.swing.JLabel();
        txtHoTen = new javax.swing.JTextField();
        pnlTxtMaLop = new javax.swing.JPanel();
        lblTxtMaLop = new javax.swing.JLabel();
        txtMaLop = new javax.swing.JTextField();
        pnlTxtTenLop = new javax.swing.JPanel();
        lblTxtTenLop = new javax.swing.JLabel();
        txtTenLop = new javax.swing.JTextField();
        pnlCboMonHoc = new javax.swing.JPanel();
        lblCboMonHoc = new javax.swing.JLabel();
        cboMonHoc = new javax.swing.JComboBox();
        pnlTxtNgayThi = new javax.swing.JPanel();
        lblTxtNgayThi = new javax.swing.JLabel();
        txtNgayThi = new javax.swing.JFormattedTextField();
        lichNgayThi = new com.github.lgooddatepicker.components.DatePicker();
        pnlCboLanThi = new javax.swing.JPanel();
        lblCboLanThi = new javax.swing.JLabel();
        cboLanThi = new javax.swing.JComboBox();
        scrTblCaThi = new javax.swing.JScrollPane();
        tblCaThi = new javax.swing.JTable();
        btnBatDauThi = new javax.swing.JButton();
        btnTroVe = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("PTIT | CHỌN CA THI");
        setIconImage(new javax.swing.ImageIcon(getClass().getResource("/ptit-logo.png")).getImage());

        pnlNoiDung.setBackground(new java.awt.Color(255, 255, 255));
        pnlNoiDung.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 24, 24, 24));

        lblTieuDe.setText("CHỌN CA THI");
        lblTieuDe.setFont(new java.awt.Font("Segoe UI", 1, 24)); // NOI18N
        lblTieuDe.setForeground(new java.awt.Color(205, 32, 45));

        lblMoTa.setText("Thông tin sinh viên và ca thi đã được chuẩn bị");
        lblMoTa.setFont(new java.awt.Font("Segoe UI", 0, 13)); // NOI18N
        lblMoTa.setForeground(new java.awt.Color(107, 114, 128));

        pnlTxtMaSV.setBackground(new java.awt.Color(255, 255, 255));

        lblTxtMaSV.setText("Mã sinh viên");
        lblTxtMaSV.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblTxtMaSV.setForeground(new java.awt.Color(36, 43, 54));

        txtMaSV.setEditable(false);
        txtMaSV.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        txtMaSV.setForeground(new java.awt.Color(36, 43, 54));

        javax.swing.GroupLayout pnlTxtMaSVLayout = new javax.swing.GroupLayout(pnlTxtMaSV);
        pnlTxtMaSV.setLayout(pnlTxtMaSVLayout);
        pnlTxtMaSVLayout.setHorizontalGroup(
            pnlTxtMaSVLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblTxtMaSV, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(txtMaSV)
        );
        pnlTxtMaSVLayout.setVerticalGroup(
            pnlTxtMaSVLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtMaSVLayout.createSequentialGroup()
                .addComponent(lblTxtMaSV)
                .addGap(8, 8, 8)
                .addComponent(txtMaSV, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        pnlTxtHoTen.setBackground(new java.awt.Color(255, 255, 255));

        lblTxtHoTen.setText("Họ tên");
        lblTxtHoTen.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblTxtHoTen.setForeground(new java.awt.Color(36, 43, 54));

        txtHoTen.setEditable(false);
        txtHoTen.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        txtHoTen.setForeground(new java.awt.Color(36, 43, 54));

        javax.swing.GroupLayout pnlTxtHoTenLayout = new javax.swing.GroupLayout(pnlTxtHoTen);
        pnlTxtHoTen.setLayout(pnlTxtHoTenLayout);
        pnlTxtHoTenLayout.setHorizontalGroup(
            pnlTxtHoTenLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblTxtHoTen, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(txtHoTen)
        );
        pnlTxtHoTenLayout.setVerticalGroup(
            pnlTxtHoTenLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtHoTenLayout.createSequentialGroup()
                .addComponent(lblTxtHoTen)
                .addGap(8, 8, 8)
                .addComponent(txtHoTen, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        pnlTxtMaLop.setBackground(new java.awt.Color(255, 255, 255));

        lblTxtMaLop.setText("Mã lớp");
        lblTxtMaLop.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblTxtMaLop.setForeground(new java.awt.Color(36, 43, 54));

        txtMaLop.setEditable(false);
        txtMaLop.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        txtMaLop.setForeground(new java.awt.Color(36, 43, 54));

        javax.swing.GroupLayout pnlTxtMaLopLayout = new javax.swing.GroupLayout(pnlTxtMaLop);
        pnlTxtMaLop.setLayout(pnlTxtMaLopLayout);
        pnlTxtMaLopLayout.setHorizontalGroup(
            pnlTxtMaLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblTxtMaLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(txtMaLop)
        );
        pnlTxtMaLopLayout.setVerticalGroup(
            pnlTxtMaLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtMaLopLayout.createSequentialGroup()
                .addComponent(lblTxtMaLop)
                .addGap(8, 8, 8)
                .addComponent(txtMaLop, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        pnlTxtTenLop.setBackground(new java.awt.Color(255, 255, 255));

        lblTxtTenLop.setText("Tên lớp");
        lblTxtTenLop.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblTxtTenLop.setForeground(new java.awt.Color(36, 43, 54));

        txtTenLop.setEditable(false);
        txtTenLop.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        txtTenLop.setForeground(new java.awt.Color(36, 43, 54));

        javax.swing.GroupLayout pnlTxtTenLopLayout = new javax.swing.GroupLayout(pnlTxtTenLop);
        pnlTxtTenLop.setLayout(pnlTxtTenLopLayout);
        pnlTxtTenLopLayout.setHorizontalGroup(
            pnlTxtTenLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblTxtTenLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(txtTenLop)
        );
        pnlTxtTenLopLayout.setVerticalGroup(
            pnlTxtTenLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenLopLayout.createSequentialGroup()
                .addComponent(lblTxtTenLop)
                .addGap(8, 8, 8)
                .addComponent(txtTenLop, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        pnlCboMonHoc.setBackground(new java.awt.Color(255, 255, 255));

        lblCboMonHoc.setText("Môn thi");
        lblCboMonHoc.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblCboMonHoc.setForeground(new java.awt.Color(36, 43, 54));

        cboMonHoc.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        cboMonHoc.setForeground(new java.awt.Color(36, 43, 54));
        cboMonHoc.addActionListener(this::cboMonHocActionPerformed);

        javax.swing.GroupLayout pnlCboMonHocLayout = new javax.swing.GroupLayout(pnlCboMonHoc);
        pnlCboMonHoc.setLayout(pnlCboMonHocLayout);
        pnlCboMonHocLayout.setHorizontalGroup(
            pnlCboMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblCboMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(pnlCboMonHocLayout.createSequentialGroup()
                .addComponent(cboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, 161, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        pnlCboMonHocLayout.setVerticalGroup(
            pnlCboMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboMonHocLayout.createSequentialGroup()
                .addComponent(lblCboMonHoc)
                .addGap(8, 8, 8)
                .addComponent(cboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        pnlTxtNgayThi.setBackground(new java.awt.Color(255, 255, 255));

        lblTxtNgayThi.setText("Ngày thi");
        lblTxtNgayThi.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblTxtNgayThi.setForeground(new java.awt.Color(36, 43, 54));

        txtNgayThi.setEditable(false);
        txtNgayThi.setEnabled(false);
        txtNgayThi.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        txtNgayThi.setForeground(new java.awt.Color(36, 43, 54));
        txtNgayThi.setToolTipText("dd/MM/yyyy");

        lichNgayThi.setOpaque(false);

        javax.swing.GroupLayout pnlTxtNgayThiLayout = new javax.swing.GroupLayout(pnlTxtNgayThi);
        pnlTxtNgayThi.setLayout(pnlTxtNgayThiLayout);
        pnlTxtNgayThiLayout.setHorizontalGroup(
            pnlTxtNgayThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblTxtNgayThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(pnlTxtNgayThiLayout.createSequentialGroup()
                .addComponent(txtNgayThi, javax.swing.GroupLayout.DEFAULT_SIZE, 279, Short.MAX_VALUE)
                .addGap(6, 6, 6)
                .addComponent(lichNgayThi, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
        pnlTxtNgayThiLayout.setVerticalGroup(
            pnlTxtNgayThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtNgayThiLayout.createSequentialGroup()
                .addComponent(lblTxtNgayThi)
                .addGap(8, 8, 8)
                .addGroup(pnlTxtNgayThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtNgayThi, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lichNgayThi, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );

        pnlCboLanThi.setBackground(new java.awt.Color(255, 255, 255));

        lblCboLanThi.setText("Lần thi");
        lblCboLanThi.setFont(new java.awt.Font("Segoe UI", 1, 13)); // NOI18N
        lblCboLanThi.setForeground(new java.awt.Color(36, 43, 54));

        cboLanThi.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "1", "2" }));
        cboLanThi.setSelectedIndex(-1);
        cboLanThi.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        cboLanThi.setForeground(new java.awt.Color(36, 43, 54));
        cboLanThi.addActionListener(this::cboLanThiActionPerformed);

        javax.swing.GroupLayout pnlCboLanThiLayout = new javax.swing.GroupLayout(pnlCboLanThi);
        pnlCboLanThi.setLayout(pnlCboLanThiLayout);
        pnlCboLanThiLayout.setHorizontalGroup(
            pnlCboLanThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblCboLanThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(cboLanThi, 0, 295, Short.MAX_VALUE)
        );
        pnlCboLanThiLayout.setVerticalGroup(
            pnlCboLanThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboLanThiLayout.createSequentialGroup()
                .addComponent(lblCboLanThi)
                .addGap(8, 8, 8)
                .addComponent(cboLanThi, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        tblCaThi.setAutoCreateRowSorter(true);
        tblCaThi.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Môn thi", "Ngày thi", "Lần thi", "Trình độ", "Số câu", "Thời gian"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tblCaThi.setFillsViewportHeight(true);
        tblCaThi.setFont(new java.awt.Font("Segoe UI", 0, 13)); // NOI18N
        tblCaThi.setRowHeight(44);
        tblCaThi.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tblCaThiMouseClicked(evt);
            }
        });
        scrTblCaThi.setViewportView(tblCaThi);

        btnBatDauThi.setText("Bắt đầu thi");
        btnBatDauThi.setBackground(new java.awt.Color(205, 32, 45));
        btnBatDauThi.setFocusPainted(false);
        btnBatDauThi.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        btnBatDauThi.setForeground(new java.awt.Color(255, 255, 255));
        btnBatDauThi.setOpaque(true);
        btnBatDauThi.addActionListener(this::btnBatDauThiActionPerformed);

        btnTroVe.setText("Trở về");
        btnTroVe.setBackground(new java.awt.Color(245, 246, 248));
        btnTroVe.setFocusPainted(false);
        btnTroVe.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        btnTroVe.setForeground(new java.awt.Color(36, 43, 54));
        btnTroVe.setOpaque(true);
        btnTroVe.addActionListener(this::btnTroVeActionPerformed);

        javax.swing.GroupLayout pnlNoiDungLayout = new javax.swing.GroupLayout(pnlNoiDung);
        pnlNoiDung.setLayout(pnlNoiDungLayout);
        pnlNoiDungLayout.setHorizontalGroup(
            pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lblTieuDe, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(lblMoTa, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(pnlTxtMaSV, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlTxtHoTen, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(pnlTxtMaLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlTxtTenLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(pnlCboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(pnlTxtNgayThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlCboLanThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addComponent(scrTblCaThi)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(btnBatDauThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnTroVe, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        pnlNoiDungLayout.setVerticalGroup(
            pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(lblTieuDe)
                .addGap(8, 8, 8)
                .addComponent(lblMoTa)
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlTxtMaSV, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlTxtHoTen, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlTxtMaLop, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlTxtTenLop, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlCboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlTxtNgayThi, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlCboLanThi, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addComponent(scrTblCaThi, javax.swing.GroupLayout.PREFERRED_SIZE, 180, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btnBatDauThi, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnTroVe, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addComponent(pnlNoiDung, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(16, 16, 16))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(16, 16, 16)
                .addComponent(pnlNoiDung, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(16, 16, 16))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBatDauThi;
    private javax.swing.JButton btnTroVe;
    private javax.swing.JComboBox cboLanThi;
    private javax.swing.JComboBox cboMonHoc;
    private javax.swing.JLabel lblCboLanThi;
    private javax.swing.JLabel lblCboMonHoc;
    private javax.swing.JLabel lblMoTa;
    private javax.swing.JLabel lblTieuDe;
    private javax.swing.JLabel lblTxtHoTen;
    private javax.swing.JLabel lblTxtMaLop;
    private javax.swing.JLabel lblTxtMaSV;
    private javax.swing.JLabel lblTxtNgayThi;
    private javax.swing.JLabel lblTxtTenLop;
    private com.github.lgooddatepicker.components.DatePicker lichNgayThi;
    private javax.swing.JPanel pnlCboLanThi;
    private javax.swing.JPanel pnlCboMonHoc;
    private javax.swing.JPanel pnlNoiDung;
    private javax.swing.JPanel pnlTxtHoTen;
    private javax.swing.JPanel pnlTxtMaLop;
    private javax.swing.JPanel pnlTxtMaSV;
    private javax.swing.JPanel pnlTxtNgayThi;
    private javax.swing.JPanel pnlTxtTenLop;
    private javax.swing.JScrollPane scrTblCaThi;
    private javax.swing.JTable tblCaThi;
    private javax.swing.JTextField txtHoTen;
    private javax.swing.JTextField txtMaLop;
    private javax.swing.JTextField txtMaSV;
    private javax.swing.JFormattedTextField txtNgayThi;
    private javax.swing.JTextField txtTenLop;
    // End of variables declaration//GEN-END:variables
}
