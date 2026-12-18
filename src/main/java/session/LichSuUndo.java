package session;

import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Mỗi lần ghi thành công trả về một bước có chữ ký SQL, kể cả khi ghi nhiều dòng. */
public final class LichSuUndo {
    public enum Bang { MON_HOC, LOP, SINH_VIEN, GIAO_VIEN, BO_DE, CA_THI }

    public record PhamVi(Bang bang, String maLop) {
        public PhamVi(Bang bang) {
            this(bang, "");
        }

        public PhamVi {
            maLop = bang == Bang.SINH_VIEN ? maLop.strip().toUpperCase(Locale.ROOT) : "";
        }
    }

    @FunctionalInterface
    public interface LenhPhucHoi {
        void thucHien(String buoc) throws SQLException;
    }

    private final Map<PhamVi, Deque<String>> lichSu = new HashMap<>();

    public synchronized void ghiNhan(PhamVi phamVi, String buoc) {
        lichSu.computeIfAbsent(phamVi, k -> new ArrayDeque<>()).push(buoc);
    }

    public synchronized boolean coThePhucHoi(PhamVi phamVi) {
        return lichSu.containsKey(phamVi);
    }

    public synchronized void phucHoi(PhamVi phamVi, LenhPhucHoi lenh) throws SQLException {
        Deque<String> stack = lichSu.get(phamVi);
        if (stack == null) {
            throw new SQLException("Chưa có thao tác nào để phục hồi ở bảng này.");
        }
        lenh.thucHien(stack.peek());
        stack.pop();
        if (stack.isEmpty()) {
            lichSu.remove(phamVi);
        }
    }

    public synchronized void xoaTatCa() {
        lichSu.clear();
    }
}
