    package baocao;

import Helper.GiaoDienBang;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.TableCellRenderer;
import static Helper.GiaoDienBang.CHU_PHU;

/** Nhãn đúng/sai dành riêng cho màn hình xem lại bài đã nộp. */
final class BangChiTietBaiThi {
    private static final Color CHU_DUNG = new Color(22, 101, 67);
    private static final Color NEN_DUNG = new Color(229, 245, 235);
    private static final Color CHU_SAI = new Color(169, 38, 53);
    private static final Color NEN_SAI = new Color(253, 234, 236);

    BangChiTietBaiThi(JTable bang, JScrollPane khung) {
        GiaoDienBang.apDungDinhDang(bang, khung,
                new int[]{56, 80, 320, 132, 132, 132, 132, 108, 128},
                new int[]{0, 1, 7, 8}, 2, 3, 4, 5, 6);
        bang.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        bang.getColumnModel().getColumn(7).setCellRenderer(new ODapAn());
        bang.getColumnModel().getColumn(8).setCellRenderer(new ODapAn());
    }

    private static final class ODapAn extends JPanel implements TableCellRenderer {
        private final NhanDapAn nhan = new NhanDapAn();

        ODapAn() {
            super(new GridBagLayout());
            setOpaque(true);
            add(nhan);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {
            setBackground(GiaoDienBang.nenDong(table, selected, row));
            String dapAn = Objects.toString(value, "");
            int dongModel = table.convertRowIndexToModel(row);
            String dapAnDung = Objects.toString(table.getModel().getValueAt(dongModel, 8), "");
            boolean cotDung = table.convertColumnIndexToModel(column) == 8;
            boolean hopLe = dapAn.matches("[A-D]");
            boolean dung = hopLe && dapAn.equals(dapAnDung);
            nhan.setFont(table.getFont().deriveFont(Font.BOLD, 13f));
            nhan.setText(cotDung ? dapAn : (hopLe ? dapAn + (dung ? " · Đúng" : " · Sai") : "Chưa chọn"));
            nhan.setForeground(cotDung || dung ? CHU_DUNG : (hopLe ? CHU_SAI : CHU_PHU));
            nhan.setBackground(cotDung || dung ? NEN_DUNG : (hopLe ? NEN_SAI : new Color(237, 241, 246)));
            String moTa = cotDung ? "Đáp án đúng: " + dapAn :
                    (hopLe ? "Đã chọn " + dapAn + (dung ? ", trả lời đúng" : ", đáp án đúng: " + dapAnDung) : "Chưa trả lời câu này");
            setToolTipText(moTa);
            nhan.getAccessibleContext().setAccessibleName(moTa);
            return this;
        }
    }

    private static final class NhanDapAn extends JLabel {
        NhanDapAn() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getBackground());
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

}
