package Helper;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.text.AttributedString;
import java.util.Arrays;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.TableColumnModelEvent;
import javax.swing.event.TableColumnModelListener;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicTextAreaUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/** Giao diện dùng chung; giữ nguyên model, sorter, editor và các sự kiện của bảng. */
public final class GiaoDienBang {
    public static final Color CHU = new Color(36, 43, 54);
    public static final Color CHU_PHU = new Color(96, 111, 130);
    public static final Color NEN_XEN_KE = new Color(248, 250, 252);
    public static final Color DUONG_KE = new Color(226, 232, 240);
    public static final Color NEN_CHON = new Color(232, 240, 252);

    private final JTable bang;
    private final JScrollPane khung;
    private final int[] rongCot;
    private final boolean[] canGiua;
    private final int[] cotXuongDong;
    private final int caoDong;
    private final ONoiDung oDungDeDoChieuCao = new ONoiDung();
    private boolean dangChoCapNhat;
    private boolean canTinhLaiDoRongCot;
    private boolean dangDieuChinhDoRongCot;

    public static void apDungDinhDang(JTable bang, JScrollPane khung, int[] rongCot,
            int[] cotCanGiua, int... cotXuongDong) {
        if (rongCot.length != bang.getColumnCount()) {
            throw new IllegalArgumentException("Cần khai báo độ rộng cho từng cột của bảng.");
        }
        if (bang.getClientProperty(GiaoDienBang.class.getName()) != null) {
            return;
        }
        GiaoDienBang giaoDien = new GiaoDienBang(bang, khung, rongCot, cotCanGiua, cotXuongDong);
        bang.putClientProperty(GiaoDienBang.class.getName(), giaoDien);
    }

    private GiaoDienBang(JTable bang, JScrollPane khung, int[] rongCot,
            int[] cotCanGiua, int[] cotXuongDong) {
        this.bang = bang;
        this.khung = khung;
        this.rongCot = rongCot.clone();
        this.cotXuongDong = cotXuongDong.clone();
        this.canGiua = new boolean[rongCot.length];
        for (int cot : cotCanGiua) {
            canGiua[cot] = true;
        }
        caoDong = Math.max(44, bang.getRowHeight());

        bang.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        bang.setFont(bang.getFont().deriveFont(14f));
        bang.setForeground(CHU);
        bang.setBackground(Color.WHITE);
        bang.setSelectionBackground(NEN_CHON);
        bang.setSelectionForeground(CHU);
        bang.setRowHeight(caoDong);
        bang.setFillsViewportHeight(true);
        bang.setIntercellSpacing(new Dimension(0, 1));
        bang.setShowHorizontalLines(true);
        bang.setShowVerticalLines(false);
        bang.setGridColor(DUONG_KE);
        bang.getTableHeader().setReorderingAllowed(false);
        bang.getTableHeader().setPreferredSize(new Dimension(0, 44));
        bang.getTableHeader().setDefaultRenderer(new OTieuDe());
        bang.getTableHeader().setBackground(NEN_XEN_KE);
        khung.setBorder(BorderFactory.createLineBorder(DUONG_KE));
        khung.getViewport().setBackground(Color.WHITE);
        khung.getVerticalScrollBar().setUnitIncrement(24);
        khung.getHorizontalScrollBar().setUnitIncrement(32);
        khung.getVerticalScrollBar().setUI(new ThanhCuon());
        khung.getHorizontalScrollBar().setUI(new ThanhCuon());
        JPanel goc = new JPanel();
        goc.setBackground(NEN_XEN_KE);
        khung.setCorner(JScrollPane.UPPER_RIGHT_CORNER, goc);
        JPanel gocDuoi = new JPanel();
        gocDuoi.setBackground(NEN_XEN_KE);
        khung.setCorner(JScrollPane.LOWER_RIGHT_CORNER, gocDuoi);

        for (int cot = 0; cot < rongCot.length; cot++) {
            var column = bang.getColumnModel().getColumn(cot);
            column.setMinWidth(rongCot[cot]);
            column.setPreferredWidth(rongCot[cot]);
            boolean ngatDong = Arrays.stream(cotXuongDong).anyMatch(c -> c == column.getModelIndex());
            if (bang.getModel().getColumnClass(cot) == Boolean.class) {
                column.setCellRenderer(new OChon());
            } else if (ngatDong) {
                column.setCellRenderer(new ONoiDung());
            } else {
                column.setCellRenderer(new OVanBan(canGiua[cot]));
            }
        }
        bang.getModel().addTableModelListener(e -> henCapNhatKichThuocBang(false));
        if (bang.getRowSorter() != null) {
            bang.getRowSorter().addRowSorterListener(e -> henCapNhatKichThuocBang(false));
        }
        bang.addPropertyChangeListener("font", e -> henCapNhatKichThuocBang(false));
        khung.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                henCapNhatKichThuocBang(true);
            }
        });
        bang.getColumnModel().addColumnModelListener(new TableColumnModelListener() {
            @Override
            public void columnMarginChanged(ChangeEvent e) {
                if (!dangDieuChinhDoRongCot) {
                    henCapNhatKichThuocBang(false);
                }
            }
            @Override
            public void columnAdded(TableColumnModelEvent e) { }
            @Override
            public void columnRemoved(TableColumnModelEvent e) { }
            @Override
            public void columnMoved(TableColumnModelEvent e) { }
            @Override
            public void columnSelectionChanged(ListSelectionEvent e) { }
        });
        henCapNhatKichThuocBang(true);
    }

    private void henCapNhatKichThuocBang(boolean yeuCauTinhLaiDoRongCot) {
        canTinhLaiDoRongCot |= yeuCauTinhLaiDoRongCot;
        if (dangChoCapNhat) {
            return;
        }
        dangChoCapNhat = true;
        SwingUtilities.invokeLater(() -> {
            dangChoCapNhat = false;
            if (canTinhLaiDoRongCot) {
                canTinhLaiDoRongCot = false;
                tinhDoRongCotTheoKhung();
            }
            for (int dong = 0; dong < bang.getRowCount(); dong++) {
                int cao = caoDong;
                for (int cot : cotXuongDong) {
                    int cotHienThi = bang.convertColumnIndexToView(cot);
                    oDungDeDoChieuCao.datNoiDung(bang.getModel().getValueAt(bang.convertRowIndexToModel(dong), cot),
                            bang.getFont(), bang.getColumnModel().getColumn(cotHienThi).getWidth());
                    cao = Math.max(cao, oDungDeDoChieuCao.getPreferredSize().height + bang.getRowMargin());
                }
                if (bang.getRowHeight(dong) != cao) {
                    bang.setRowHeight(dong, cao);
                }
            }
        });
    }

    private void tinhDoRongCotTheoKhung() {
        int rong = khung.getViewport().getExtentSize().width;
        if (rong <= 0) {
            return;
        }
        int du = Math.max(0, rong - Arrays.stream(rongCot).sum());
        int[] trongSo = new int[rongCot.length];
        for (int cot = 0; cot < rongCot.length; cot++) {
            var column = bang.getColumnModel().getColumn(cot);
            if (!canGiua[cot] && column.getMaxWidth() > rongCot[cot]) {
                trongSo[cot] = rongCot[cot];
            }
        }
        if (Arrays.stream(trongSo).sum() == 0) {
            for (int cot = 0; cot < rongCot.length; cot++) {
                if (bang.getColumnModel().getColumn(cot).getMaxWidth() > rongCot[cot]) {
                    trongSo[cot] = rongCot[cot];
                }
            }
        }
        int tongTrongSo = Arrays.stream(trongSo).sum();
        int daChia = 0;
        int trongSoDaChia = 0;
        dangDieuChinhDoRongCot = true;
        try {
            for (int cot = 0; cot < rongCot.length; cot++) {
                trongSoDaChia += trongSo[cot];
                int chiaDenCot = tongTrongSo == 0 ? 0 : (int) ((long) du * trongSoDaChia / tongTrongSo);
                int kichThuoc = rongCot[cot] + chiaDenCot - daChia;
                daChia = chiaDenCot;
                var column = bang.getColumnModel().getColumn(cot);
                column.setPreferredWidth(kichThuoc);
                column.setWidth(kichThuoc);
            }
        } finally {
            dangDieuChinhDoRongCot = false;
        }
    }

    public static Color nenDong(JTable bang, boolean chon, int dong) {
        return chon || bang.isRowSelected(dong) ? NEN_CHON : (dong % 2 == 0 ? Color.WHITE : NEN_XEN_KE);
    }

    /** Cột thứ tự hiển thị mà model vẫn giữ đối tượng nghiệp vụ gốc. */
    public static void hienThiCotSoThuTu(JTable bang, int cot) {
        bang.getColumnModel().getColumn(cot).setCellRenderer(new OVanBan(true) {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean selected, boolean focused, int row, int column) {
                return super.getTableCellRendererComponent(table, row + 1, selected, focused, row, column);
            }
        });
    }

    private static class OVanBan extends DefaultTableCellRenderer {
        private final boolean canGiua;

        OVanBan(boolean canGiua) {
            this.canGiua = canGiua;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            setFont(table.getFont());
            setHorizontalAlignment(canGiua ? SwingConstants.CENTER : SwingConstants.LEFT);
            setForeground(table.isEnabled() ? CHU : CHU_PHU);
            setBackground(nenDong(table, selected, row));
            setBorder(focused ? BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(130, 155, 194)),
                    BorderFactory.createEmptyBorder(0, 13, 0, 13)) :
                    BorderFactory.createEmptyBorder(0, 14, 0, 14));
            String text = Objects.toString(value, "");
            setToolTipText(getFontMetrics(getFont()).stringWidth(text) >
                    table.getColumnModel().getColumn(column).getWidth() - 28 ? text : null);
            return this;
        }
    }

    private final class OTieuDe extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            int cotModel = table.convertColumnIndexToModel(column);
            boolean giua = canGiua[cotModel] || Objects.toString(value, "").matches("[A-D]");
            setFont(table.getFont().deriveFont(Font.BOLD, 13f));
            setForeground(CHU);
            setBackground(NEN_XEN_KE);
            setHorizontalAlignment(giua ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, DUONG_KE),
                    BorderFactory.createEmptyBorder(10, giua ? 6 : 14, 10, giua ? 6 : 14)));
            setIcon(null);
            if (table.getRowSorter() != null && !table.getRowSorter().getSortKeys().isEmpty()) {
                var key = table.getRowSorter().getSortKeys().get(0);
                if (key.getColumn() == cotModel) {
                    if (key.getSortOrder() == SortOrder.ASCENDING) {
                        setIcon(UIManager.getIcon("Table.ascendingSortIcon"));
                    } else if (key.getSortOrder() == SortOrder.DESCENDING) {
                        setIcon(UIManager.getIcon("Table.descendingSortIcon"));
                    }
                }
            }
            setHorizontalTextPosition(SwingConstants.LEADING);
            setToolTipText(Objects.toString(value, ""));
            return this;
        }
    }

    private static final class OChon extends JCheckBox implements TableCellRenderer {
        OChon() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            setSelected(Boolean.TRUE.equals(value));
            setEnabled(table.isEnabled());
            setBackground(nenDong(table, selected, row));
            return this;
        }
    }

    private static final class ONoiDung extends JTextArea implements TableCellRenderer {
        ONoiDung() {
            setUI(new BasicTextAreaUI());
            setLineWrap(false);
            setEditable(false);
            setOpaque(true);
            setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            datNoiDung(value, table.getFont(), table.getColumnModel().getColumn(column).getWidth());
            setForeground(table.isEnabled() ? CHU : CHU_PHU);
            setBackground(nenDong(table, selected, row));
            return this;
        }

        private void datNoiDung(Object value, Font font, int width) {
            setFont(font);
            String text = Objects.toString(value, "").replace("\r\n", "\n").replace('\r', '\n');
            StringBuilder xuongDong = new StringBuilder();
            int rongChu = Math.max(1, width - getInsets().left - getInsets().right - 4);
            // Đo và vẽ cùng các dòng, tránh cache wrap khi Swing dùng lại renderer.
            String[] doan = text.split("\n", -1);
            for (int i = 0; i < doan.length; i++) {
                if (i > 0) {
                    xuongDong.append('\n');
                }
                if (doan[i].isEmpty()) {
                    continue;
                }
                AttributedString chu = new AttributedString(doan[i]);
                chu.addAttribute(TextAttribute.FONT, font);
                LineBreakMeasurer ngat = new LineBreakMeasurer(chu.getIterator(),
                        getFontMetrics(font).getFontRenderContext());
                while (ngat.getPosition() < doan[i].length()) {
                    int dau = ngat.getPosition();
                    ngat.nextLayout(rongChu);
                    if (dau > 0) {
                        xuongDong.append('\n');
                    }
                    xuongDong.append(doan[i], dau, ngat.getPosition());
                }
            }
            setText(xuongDong.toString());
        }
    }

    private static final class ThanhCuon extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = new Color(174, 187, 203);
            trackColor = NEN_XEN_KE;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return nutAn();
        }
        @Override
        protected JButton createIncreaseButton(int orientation) {
            return nutAn();
        }

        private JButton nutAn() {
            JButton nut = new JButton();
            nut.setPreferredSize(new Dimension(0, 0));
            nut.setMinimumSize(new Dimension(0, 0));
            nut.setMaximumSize(new Dimension(0, 0));
            return nut;
        }

        @Override
        protected void paintTrack(Graphics g, javax.swing.JComponent c, Rectangle bounds) {
            g.setColor(trackColor);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override
        protected void paintThumb(Graphics graphics, javax.swing.JComponent c, Rectangle bounds) {
            if (bounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(isDragging || isThumbRollover() ? CHU_PHU : thumbColor);
            g.fillRoundRect(bounds.x + 3, bounds.y + 3, bounds.width - 6, bounds.height - 6, 8, 8);
            g.dispose();
        }
    }
}
