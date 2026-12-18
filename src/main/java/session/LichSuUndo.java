package session;

import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import models.CaThiQuanLy;
import models.CauHoiQuanLy;
import models.GiaoVien;
import models.LopHoc;
import models.MonHoc;
import models.SinhVien;

/** Mỗi phiên đăng nhập giữ lịch sử đã ghi riêng cho từng bảng. */
public final class LichSuUndo {
    public enum Loai { THEM, HIEU_CHINH, XOA }

    /** Một lần ghi tạo một bước. Khi thêm, danh sách trước rỗng. Khi xóa, danh sách sau rỗng. */
    public record ThaoTacUndo<T>(Loai loai, List<T> truoc, List<T> sau) {
        public ThaoTacUndo {
            truoc = List.copyOf(truoc);
            sau = List.copyOf(sau);
        }

        public List<T> dongCanGhi() {
            return loai == Loai.XOA ? truoc : sau;
        }

        public ThaoTacUndo<T> daoNguoc() {
            Loai nguoc = switch (loai) {
                case THEM -> Loai.XOA;
                case HIEU_CHINH -> Loai.HIEU_CHINH;
                case XOA -> Loai.THEM;
            };
            return new ThaoTacUndo<>(nguoc, sau, truoc);
        }
    }

    @FunctionalInterface
    public interface LenhGhi<T> {
        void thucHien(ThaoTacUndo<T> thaoTac) throws SQLException;
    }

    public static final class NganXep<T> {
        private final Deque<ThaoTacUndo<T>> stack = new ArrayDeque<>();

        public synchronized boolean coThePhucHoi() {
            return !stack.isEmpty();
        }

        public synchronized void ghiNhan(ThaoTacUndo<T> buoc) {
            stack.push(buoc);
        }

        public synchronized void phucHoi(LenhGhi<T> lenh) throws SQLException {
            if (stack.isEmpty()) {
                throw new SQLException("Chưa có thao tác nào để phục hồi ở bảng này.");
            }
            // SQL báo lỗi thì giữ bước trên đỉnh để người dùng thử lại.
            lenh.thucHien(stack.peek().daoNguoc());
            stack.pop();
        }

        private synchronized void xoaTatCa() {
            stack.clear();
        }
    }

    public final NganXep<MonHoc> monHoc = new NganXep<>();
    public final NganXep<LopHoc> lop = new NganXep<>();
    public final NganXep<GiaoVien> giaoVien = new NganXep<>();
    public final NganXep<CauHoiQuanLy> boDe = new NganXep<>();
    public final NganXep<CaThiQuanLy> caThi = new NganXep<>();
    private final Map<String, NganXep<SinhVien>> theoLop = new HashMap<>();

    public synchronized NganXep<SinhVien> sinhVien(String maLop) {
        String khoa = maLop.strip().toUpperCase(Locale.ROOT);
        return theoLop.computeIfAbsent(khoa, k -> new NganXep<>());
    }

    public synchronized void xoaTatCa() {
        monHoc.xoaTatCa();
        lop.xoaTatCa();
        giaoVien.xoaTatCa();
        boDe.xoaTatCa();
        caThi.xoaTatCa();
        theoLop.clear();
    }
}
