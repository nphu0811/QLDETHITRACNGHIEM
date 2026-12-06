package baocao;

import Helper.GiaoDienBang;

import Helper.DateHelper;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.Date;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.view.JasperViewer;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.table.DefaultTableModel;
import connectionSQLServer.QuanLyDAO;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;

import session.sessionGiaoVien;
import trangchu.TrangChuGV;

/**
 * Giao diện BangDiemMonHoc. Nghiệp vụ sẽ được bổ sung trong các event handler.
 * Chỉnh bố cục bằng tab Design của NetBeans và giữ file .form đi kèm.
 */
public class BangDiemMonHoc extends javax.swing.JFrame {
    private final sessionGiaoVien nguoiDung;

    public BangDiemMonHoc() {
        this(null);
    }

    public BangDiemMonHoc(sessionGiaoVien nguoiDung) {
        initComponents();

        GiaoDienBang.apDung(tblBangDiem, scrTblBangDiem,
                new int[]{128, 180, 110, 132, 88, 88}, new int[]{0, 3, 4, 5}, 1, 2);
        this.nguoiDung = nguoiDung;
        getContentPane().setBackground(new java.awt.Color(245, 246, 248));
        setLocationRelativeTo(null);

        boolean daDangNhap = nguoiDung != null && nguoiDung.coKetNoi();
        btnXemBangDiem.setEnabled(daDangNhap);
        btnIn.setEnabled(false);
        if (daDangNhap) {
            try {
                napCombo(cboLop, QuanLyDAO.layLop(nguoiDung), "Chọn lớp");
                napCombo(cboMonHoc, QuanLyDAO.layDanhMucMonHoc(nguoiDung), "Chọn môn học");
            } catch (SQLException e) {
                baoLoi(e);
            }
        }
    }

    record BaoCao(String maLop, String maMon, String lop, String mon, String lan, List<Object[]> diem) {
    }

    private BaoCao baoCao;

    BangDiemMonHoc(sessionGiaoVien nguoiDung, BaoCao baoCao) {
        this(nguoiDung);
        if (baoCao != null) {
            chonMa(cboLop, baoCao.maLop());
            chonMa(cboMonHoc, baoCao.maMon());
            cboLanThi.setSelectedItem(baoCao.lan());
            hienThiBangDiem(baoCao);
        }
    }

    private void hienThiBangDiem(BaoCao duLieu) {
        baoCao = duLieu;
        ArrayList<Object[]> danhSach = new ArrayList<>();
        for (Object[] dong : duLieu.diem()) {
            String ngayThi = dong[4] == null ? "Chưa thi" : DateHelper.dinhDang((Date) dong[4]);
            danhSach.add(new Object[]{dong[0], dong[1], dong[2],
                ngayThi, duLieu.lan(),dong[5]});
        }
        DefaultTableModel model = (DefaultTableModel) tblBangDiem.getModel();
        model.setRowCount(0);
        for (Object[] dong : danhSach) {
            model.addRow(dong);
        }
        txtTenLop.setText(duLieu.lop());
        txtTenMonHoc.setText(duLieu.mon());
        txtSoSinhVien.setText(String.valueOf(danhSach.size()));
        boolean hienNut = !danhSach.isEmpty();

        btnIn.setEnabled(hienNut);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void napCombo(JComboBox combo, List<Object[]> danhSach, String goiY) {
        DefaultComboBoxModel<LuaChon> model = new DefaultComboBoxModel<>();
        model.addElement(new LuaChon("", goiY));
        for (Object[] dong : danhSach) {
            String ma = Objects.toString(dong[0], "");
            String ten = Objects.toString(dong[1], "");
            model.addElement(new LuaChon(ma, ten.isEmpty() ? ma : ma + " - " + ten));
        }
        combo.setModel(model);
    }

    private record LuaChon(String ma, String ten) {
        @Override
        public String toString() {
            return ten;
        }
    }

    private String maDaChon(JComboBox<?> combo) {
        return combo.getSelectedItem() instanceof LuaChon muc ? muc.ma() : "";
    }

    private void chonMa(JComboBox<?> combo, String ma) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i) instanceof LuaChon muc && muc.ma().equalsIgnoreCase(ma)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        combo.setSelectedIndex(combo.getItemCount() == 0 ? -1 : 0);
    }

    private void baoLoi(SQLException e) {
        String noiDung = switch (e.getErrorCode()) {
            case 2601, 2627 -> "Mã đã tồn tại.";
            case 547 -> "Dữ liệu đang được sử dụng hoặc thông tin liên quan không hợp lệ.";
            default -> e.getMessage();
        };
        JOptionPane.showMessageDialog(pnlNoiDung, noiDung, "Thông báo", JOptionPane.ERROR_MESSAGE);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        pnlNoiDung = new javax.swing.JPanel();
        pnlNoiDung.setBackground(new java.awt.Color(255, 255, 255));
        pnlNoiDung.setBorder(javax.swing.BorderFactory.createEmptyBorder(24, 24, 24, 24));
        lblTieuDe = new javax.swing.JLabel();
        lblTieuDe.setText("BẢNG ĐIỂM MÔN HỌC");
        lblTieuDe.setFont(new java.awt.Font("Segoe UI", 1, 24));
        lblTieuDe.setForeground(new java.awt.Color(205, 32, 45));
        lblMoTa = new javax.swing.JLabel();
        lblMoTa.setText("Tra cứu điểm thi hết môn của lớp");
        lblMoTa.setFont(new java.awt.Font("Segoe UI", 0, 13));
        lblMoTa.setForeground(new java.awt.Color(107, 114, 128));
        pnlCboLop = new javax.swing.JPanel();
        pnlCboLop.setBackground(new java.awt.Color(255, 255, 255));
        lblCboLop = new javax.swing.JLabel();
        lblCboLop.setText("Lớp");
        lblCboLop.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblCboLop.setForeground(new java.awt.Color(36, 43, 54));
        cboLop = new javax.swing.JComboBox();
        cboLop.setFont(new java.awt.Font("Segoe UI", 0, 14));
        cboLop.setForeground(new java.awt.Color(36, 43, 54));
        cboLop.setBackground(new java.awt.Color(255, 255, 255));
        cboLop.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] {"Chọn lớp"}));
        javax.swing.GroupLayout pnlCboLopLayout = new javax.swing.GroupLayout(pnlCboLop);
        pnlCboLop.setLayout(pnlCboLopLayout);
        pnlCboLopLayout.setHorizontalGroup(pnlCboLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboLopLayout.createSequentialGroup()
                .addComponent(lblCboLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlCboLopLayout.createSequentialGroup()
                .addComponent(cboLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlCboLopLayout.setVerticalGroup(pnlCboLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboLopLayout.createSequentialGroup()
                .addGroup(pnlCboLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblCboLop, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlCboLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(cboLop, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        pnlCboMonHoc = new javax.swing.JPanel();
        pnlCboMonHoc.setBackground(new java.awt.Color(255, 255, 255));
        lblCboMonHoc = new javax.swing.JLabel();
        lblCboMonHoc.setText("Môn học");
        lblCboMonHoc.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblCboMonHoc.setForeground(new java.awt.Color(36, 43, 54));
        cboMonHoc = new javax.swing.JComboBox();
        cboMonHoc.setFont(new java.awt.Font("Segoe UI", 0, 14));
        cboMonHoc.setForeground(new java.awt.Color(36, 43, 54));
        cboMonHoc.setBackground(new java.awt.Color(255, 255, 255));
        cboMonHoc.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] {"Chọn môn học"}));
        javax.swing.GroupLayout pnlCboMonHocLayout = new javax.swing.GroupLayout(pnlCboMonHoc);
        pnlCboMonHoc.setLayout(pnlCboMonHocLayout);
        pnlCboMonHocLayout.setHorizontalGroup(pnlCboMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboMonHocLayout.createSequentialGroup()
                .addComponent(lblCboMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlCboMonHocLayout.createSequentialGroup()
                .addComponent(cboMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlCboMonHocLayout.setVerticalGroup(pnlCboMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboMonHocLayout.createSequentialGroup()
                .addGroup(pnlCboMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblCboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlCboMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(cboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        pnlCboLanThi = new javax.swing.JPanel();
        pnlCboLanThi.setBackground(new java.awt.Color(255, 255, 255));
        lblCboLanThi = new javax.swing.JLabel();
        lblCboLanThi.setText("Lần thi");
        lblCboLanThi.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblCboLanThi.setForeground(new java.awt.Color(36, 43, 54));
        cboLanThi = new javax.swing.JComboBox();
        cboLanThi.setFont(new java.awt.Font("Segoe UI", 0, 14));
        cboLanThi.setForeground(new java.awt.Color(36, 43, 54));
        cboLanThi.setBackground(new java.awt.Color(255, 255, 255));
        cboLanThi.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] {"1", "2"}));
        javax.swing.GroupLayout pnlCboLanThiLayout = new javax.swing.GroupLayout(pnlCboLanThi);
        pnlCboLanThi.setLayout(pnlCboLanThiLayout);
        pnlCboLanThiLayout.setHorizontalGroup(pnlCboLanThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboLanThiLayout.createSequentialGroup()
                .addComponent(lblCboLanThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlCboLanThiLayout.createSequentialGroup()
                .addComponent(cboLanThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlCboLanThiLayout.setVerticalGroup(pnlCboLanThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlCboLanThiLayout.createSequentialGroup()
                .addGroup(pnlCboLanThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblCboLanThi, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlCboLanThiLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(cboLanThi, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        btnXemBangDiem = new javax.swing.JButton();
        btnXemBangDiem.setText("Xem bảng điểm");
        btnXemBangDiem.setFont(new java.awt.Font("Segoe UI", 1, 14));
        btnXemBangDiem.setBackground(new java.awt.Color(205, 32, 45));
        btnXemBangDiem.setForeground(new java.awt.Color(255, 255, 255));
        btnXemBangDiem.setOpaque(true);
        btnXemBangDiem.setContentAreaFilled(true);
        btnXemBangDiem.setFocusPainted(false);
        btnXemBangDiem.addActionListener(this::btnXemBangDiemActionPerformed);
        btnIn = new javax.swing.JButton();
        btnIn.setText("In bảng điểm");
        btnIn.setFont(new java.awt.Font("Segoe UI", 0, 14));
        btnIn.setBackground(new java.awt.Color(245, 246, 248));
        btnIn.setForeground(new java.awt.Color(36, 43, 54));
        btnIn.setOpaque(true);
        btnIn.setContentAreaFilled(true);
        btnIn.setFocusPainted(false);
        btnIn.addActionListener(this::btnInActionPerformed);
        scrTblBangDiem = new javax.swing.JScrollPane();
        tblBangDiem = new javax.swing.JTable();
        tblBangDiem.setFont(new java.awt.Font("Segoe UI", 0, 13));
        tblBangDiem.setRowHeight(44);
        tblBangDiem.setShowVerticalLines(false);
        tblBangDiem.setAutoCreateRowSorter(true);
        tblBangDiem.setFillsViewportHeight(true);
        tblBangDiem.setModel(new javax.swing.table.DefaultTableModel(new Object[][] {}, new String[] {"Mã sinh viên", "Họ", "Tên", "Ngày thi", "Lần thi", "Điểm"}) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        });
        scrTblBangDiem.setViewportView(tblBangDiem);
        pnlTxtTenLop = new javax.swing.JPanel();
        pnlTxtTenLop.setBackground(new java.awt.Color(255, 255, 255));
        lblTxtTenLop = new javax.swing.JLabel();
        lblTxtTenLop.setText("Tên lớp");
        lblTxtTenLop.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblTxtTenLop.setForeground(new java.awt.Color(36, 43, 54));
        txtTenLop = new javax.swing.JTextField();
        txtTenLop.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtTenLop.setForeground(new java.awt.Color(36, 43, 54));
        txtTenLop.setBackground(new java.awt.Color(255, 255, 255));
        txtTenLop.setEditable(false);
        javax.swing.GroupLayout pnlTxtTenLopLayout = new javax.swing.GroupLayout(pnlTxtTenLop);
        pnlTxtTenLop.setLayout(pnlTxtTenLopLayout);
        pnlTxtTenLopLayout.setHorizontalGroup(pnlTxtTenLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenLopLayout.createSequentialGroup()
                .addComponent(lblTxtTenLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlTxtTenLopLayout.createSequentialGroup()
                .addComponent(txtTenLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlTxtTenLopLayout.setVerticalGroup(pnlTxtTenLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenLopLayout.createSequentialGroup()
                .addGroup(pnlTxtTenLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTxtTenLop, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlTxtTenLopLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtTenLop, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        pnlTxtTenMonHoc = new javax.swing.JPanel();
        pnlTxtTenMonHoc.setBackground(new java.awt.Color(255, 255, 255));
        lblTxtTenMonHoc = new javax.swing.JLabel();
        lblTxtTenMonHoc.setText("Tên môn học");
        lblTxtTenMonHoc.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblTxtTenMonHoc.setForeground(new java.awt.Color(36, 43, 54));
        txtTenMonHoc = new javax.swing.JTextField();
        txtTenMonHoc.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtTenMonHoc.setForeground(new java.awt.Color(36, 43, 54));
        txtTenMonHoc.setBackground(new java.awt.Color(255, 255, 255));
        txtTenMonHoc.setEditable(false);
        javax.swing.GroupLayout pnlTxtTenMonHocLayout = new javax.swing.GroupLayout(pnlTxtTenMonHoc);
        pnlTxtTenMonHoc.setLayout(pnlTxtTenMonHocLayout);
        pnlTxtTenMonHocLayout.setHorizontalGroup(pnlTxtTenMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenMonHocLayout.createSequentialGroup()
                .addComponent(lblTxtTenMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlTxtTenMonHocLayout.createSequentialGroup()
                .addComponent(txtTenMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlTxtTenMonHocLayout.setVerticalGroup(pnlTxtTenMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtTenMonHocLayout.createSequentialGroup()
                .addGroup(pnlTxtTenMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTxtTenMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlTxtTenMonHocLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtTenMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        pnlTxtSoSinhVien = new javax.swing.JPanel();
        pnlTxtSoSinhVien.setBackground(new java.awt.Color(255, 255, 255));
        lblTxtSoSinhVien = new javax.swing.JLabel();
        lblTxtSoSinhVien.setText("Số sinh viên");
        lblTxtSoSinhVien.setFont(new java.awt.Font("Segoe UI", 1, 13));
        lblTxtSoSinhVien.setForeground(new java.awt.Color(36, 43, 54));
        txtSoSinhVien = new javax.swing.JTextField();
        txtSoSinhVien.setFont(new java.awt.Font("Segoe UI", 0, 14));
        txtSoSinhVien.setForeground(new java.awt.Color(36, 43, 54));
        txtSoSinhVien.setBackground(new java.awt.Color(255, 255, 255));
        txtSoSinhVien.setEditable(false);
        javax.swing.GroupLayout pnlTxtSoSinhVienLayout = new javax.swing.GroupLayout(pnlTxtSoSinhVien);
        pnlTxtSoSinhVien.setLayout(pnlTxtSoSinhVienLayout);
        pnlTxtSoSinhVienLayout.setHorizontalGroup(pnlTxtSoSinhVienLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtSoSinhVienLayout.createSequentialGroup()
                .addComponent(lblTxtSoSinhVien, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlTxtSoSinhVienLayout.createSequentialGroup()
                .addComponent(txtSoSinhVien, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlTxtSoSinhVienLayout.setVerticalGroup(pnlTxtSoSinhVienLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlTxtSoSinhVienLayout.createSequentialGroup()
                .addGroup(pnlTxtSoSinhVienLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTxtSoSinhVien, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlTxtSoSinhVienLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(txtSoSinhVien, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE))));
        javax.swing.GroupLayout pnlNoiDungLayout = new javax.swing.GroupLayout(pnlNoiDung);
        pnlNoiDung.setLayout(pnlNoiDungLayout);
        pnlNoiDungLayout.setHorizontalGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(lblTieuDe, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(lblMoTa, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(pnlCboLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlCboMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlCboLanThi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(btnXemBangDiem, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(btnIn, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(scrTblBangDiem, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addComponent(pnlTxtTenLop, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlTxtTenMonHoc, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(8, 8, 8)
                .addComponent(pnlTxtSoSinhVien, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
        pnlNoiDungLayout.setVerticalGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(pnlNoiDungLayout.createSequentialGroup()
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblTieuDe, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lblMoTa, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlCboLop, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlCboMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlCboLanThi, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(btnXemBangDiem, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnIn, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scrTblBangDiem, javax.swing.GroupLayout.PREFERRED_SIZE, 350, Short.MAX_VALUE))
                .addGap(8, 8, 8)
                .addGroup(pnlNoiDungLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(pnlTxtTenLop, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlTxtTenMonHoc, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(pnlTxtSoSinhVien, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))));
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
        setTitle("PTIT | BẢNG ĐIỂM MÔN HỌC");
        setIconImage(new javax.swing.ImageIcon(getClass().getResource("/ptit-logo.png")).getImage());
        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void btnXemBangDiemActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnXemBangDiemActionPerformed
        String maLop = maDaChon(cboLop);
        String maMon = maDaChon(cboMonHoc);
        if (maLop.isEmpty() || maMon.isEmpty()) {
            JOptionPane.showMessageDialog(pnlNoiDung, "Vui lòng chọn lớp và môn học.");
            return;
        }
        String lan = (String) cboLanThi.getSelectedItem();
        try {
            ArrayList<Object[]> diem = QuanLyDAO.layBangDiemMonHoc(nguoiDung,
                    maLop, maMon, Integer.parseInt(lan));
            hienThiBangDiem(new BaoCao(maLop, maMon, cboLop.getSelectedItem().toString(),
                    cboMonHoc.getSelectedItem().toString(), lan, diem));
        } catch (SQLException e) {
            baoLoi(e);
        }
    }//GEN-LAST:event_btnXemBangDiemActionPerformed

    private static volatile JasperReport cachedBangDiemReport;

    private static JasperReport layMauBaoCao() throws Exception {
        JasperReport report = cachedBangDiemReport;
        if (report != null) return report;
        synchronized (BangDiemMonHoc.class) {
            if (cachedBangDiemReport == null) {
                try (InputStream mauBaoCao = BangDiemMonHoc.class.getResourceAsStream("/Helper/BangDiemMonHoc.jrxml")) {
                    if (mauBaoCao == null) return null;
                    cachedBangDiemReport = JasperCompileManager.compileReport(mauBaoCao);
                }
            }
            return cachedBangDiemReport;
        }
    }

    private void btnInActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnInActionPerformed
        if (baoCao == null || baoCao.diem().isEmpty() || tblBangDiem.getRowCount() == 0) return;

        String ngayThi = "Chưa có lịch thi";
        int lanThi = Integer.parseInt(baoCao.lan());

        try {
            for (Object[] ca : QuanLyDAO.layCaThi(nguoiDung)) {
                boolean dungLop = baoCao.maLop().equalsIgnoreCase(
                        Objects.toString(ca[1], "").trim());

                boolean dungMon = baoCao.maMon().equalsIgnoreCase(
                        Objects.toString(ca[2], "").trim());

                boolean dungLan = ((Number) ca[5]).intValue() == lanThi;

                if (dungLop && dungMon && dungLan) {
                    Date ngay = (Date) ca[4];
                    ngayThi = ngay == null
                            ? "Chưa có ngày thi"
                            : DateHelper.dinhDang(ngay);
                    break;
                }
            }
        } catch (SQLException e) {
            baoLoi(e);
            return;
        }
        String tenNguoiLap = nguoiDung != null
                ? (Objects.toString(nguoiDung.getHo(), "") + " " + Objects.toString(nguoiDung.getTen(), "")).strip()
                : "";

        Map<String, Object> thamSo = new HashMap<>();
        thamSo.put("MA_LOP", baoCao.maLop());
        thamSo.put("MA_MH", baoCao.maMon());
        thamSo.put("LAN", Integer.parseInt(baoCao.lan()));
        thamSo.put("TEN_LOP", baoCao.lop());
        thamSo.put("TEN_MON", baoCao.mon());
        thamSo.put("NGAY_THI", ngayThi);
        thamSo.put("NGUOI_LAP", tenNguoiLap);
        thamSo.put("GIAO_VIEN", tenNguoiLap);

        try {
            JasperReport report = layMauBaoCao();
            if (report == null) {
                JOptionPane.showMessageDialog(pnlNoiDung, "Không tìm thấy mẫu báo cáo /Helper/BangDiemMonHoc.jrxml");
                return;
            }
            JasperPrint banIn;
            if (nguoiDung != null && nguoiDung.coKetNoi()) {
                try (Connection ketNoi = nguoiDung.moKetNoi()) {
                    banIn = JasperFillManager.fillReport(report, thamSo, ketNoi);
                }
            } else {
                Collection<Map<String, ?>> duLieu = new ArrayList<>();
                for (Object[] dong : baoCao.diem()) {
                    Map<String, Object> banGhi = new HashMap<>();
                    banGhi.put("MASV", dong[0]);
                    banGhi.put("HO", dong[1]);
                    banGhi.put("TEN", dong[2]);
                    banGhi.put("NGAYSINH", dong[3]);
                    banGhi.put("NGAYTHI", dong[4]);
                    banGhi.put("DIEM", dong[5] instanceof Number n ? n.doubleValue() : null);
                    duLieu.add(banGhi);
                }
                banIn = JasperFillManager.fillReport(report, thamSo, new JRMapCollectionDataSource(duLieu));
            }
            JasperViewer viewer = new JasperViewer(banIn, false);
            viewer.setTitle("PTIT | BẢNG ĐIỂM THI KẾT THÚC MÔN");
            viewer.setSize(950, 750);
            viewer.setLocationRelativeTo(pnlNoiDung);
            viewer.setFitPageZoomRatio();
            viewer.setVisible(true);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(pnlNoiDung, "Không in được bảng điểm: " + e.getMessage());
        }
    }//GEN-LAST:event_btnInActionPerformed

    public static void main(String[] args) {
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(BangDiemMonHoc.class.getName()).log(java.util.logging.Level.WARNING, null, ex);
        }
        java.awt.EventQueue.invokeLater(() -> new BangDiemMonHoc().setVisible(true));
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel pnlNoiDung;
    private javax.swing.JLabel lblTieuDe;
    private javax.swing.JLabel lblMoTa;
    private javax.swing.JPanel pnlCboLop;
    private javax.swing.JLabel lblCboLop;
    private javax.swing.JComboBox cboLop;
    private javax.swing.JPanel pnlCboMonHoc;
    private javax.swing.JLabel lblCboMonHoc;
    private javax.swing.JComboBox cboMonHoc;
    private javax.swing.JPanel pnlCboLanThi;
    private javax.swing.JLabel lblCboLanThi;
    private javax.swing.JComboBox cboLanThi;
    private javax.swing.JButton btnXemBangDiem;
    private javax.swing.JButton btnIn;
    private javax.swing.JScrollPane scrTblBangDiem;
    private javax.swing.JTable tblBangDiem;
    private javax.swing.JPanel pnlTxtTenLop;
    private javax.swing.JLabel lblTxtTenLop;
    private javax.swing.JTextField txtTenLop;
    private javax.swing.JPanel pnlTxtTenMonHoc;
    private javax.swing.JLabel lblTxtTenMonHoc;
    private javax.swing.JTextField txtTenMonHoc;
    private javax.swing.JPanel pnlTxtSoSinhVien;
    private javax.swing.JLabel lblTxtSoSinhVien;
    private javax.swing.JTextField txtSoSinhVien;
    // End of variables declaration//GEN-END:variables
}
