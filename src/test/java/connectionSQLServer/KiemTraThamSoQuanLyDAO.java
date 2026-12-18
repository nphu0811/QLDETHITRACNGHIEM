package connectionSQLServer;

import com.microsoft.sqlserver.jdbc.SQLServerDataTable;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import models.CaThiQuanLy;
import models.CauHoiQuanLy;
import models.GiaoVien;
import models.LopHoc;
import models.MonHoc;
import models.SinhVien;
import session.PhienGiaoVien;

/** Chặn tại JDBC để kiểm tra tên SP, thứ tự tham số và TVP; không kết nối database. */
public final class KiemTraThamSoQuanLyDAO {
    private static final JdbcGia jdbc = new JdbcGia();
    private static final PhienGiaoVien phien = new PhienGiaoVien("kiem-tra", jdbc::moKetNoi);

    public static void main(String[] args) throws Exception {
        kiemTraMonHoc();
        kiemTraCacBangQuanLy();
        kiemTraXoaVaPhucHoi();
        kiemTraLichSuTheoPhien();
        kiemTraUndoCaDot();
        kiemTraAnhXaDuLieuDoc();
        kiemTraLoiSQLDuocTraVeForm();
        System.out.println("PASS QuanLyDAO: SP thêm, sửa, xóa và Undo theo đợt, tham số null, TVP, dữ liệu đọc và lỗi SQL.");
    }

    private static void kiemTraMonHoc() throws SQLException {
        List<MonHoc> cu = List.of(new MonHoc("MH01", "Toán"));
        List<MonHoc> moi = List.of(new MonHoc("MH01", "Toán A"));
        QuanLyDAO.themMonHoc(phien, cu);
        jdbc.kiemTraSP("ThemMonHoc", 1);
        jdbc.kiemTraDong(1, "MH01", "Toán");
        QuanLyDAO.hieuChinhMonHoc(phien, cu, moi);
        jdbc.kiemTraSP("HieuChinhMonHoc", 2);
        jdbc.kiemTraDong(1, "MH01", "Toán");
        jdbc.kiemTraDong(2, "MH01", "Toán A");
        QuanLyDAO.phucHoiMonHoc(phien);
        jdbc.kiemTraSP("HieuChinhMonHoc", 2);
        jdbc.kiemTraDong(1, "MH01", "Toán A");
        jdbc.kiemTraDong(2, "MH01", "Toán");
        QuanLyDAO.phucHoiMonHoc(phien);
        jdbc.kiemTraSP("XoaMonHoc", 1);
        kiemTra(!phien.getLichSuUndo().monHoc.coThePhucHoi(), "Không push khi Undo");
    }

    private static void kiemTraCacBangQuanLy() throws SQLException {
        List<SinhVien> sv = List.of(new SinhVien("SV01", "Họ", "Tên", null, "Địa chỉ", "L01"));
        QuanLyDAO.themSinhVien(phien, sv);
        jdbc.kiemTraSP("ThemSinhVien", 1);
        jdbc.kiemTraDong(1, "SV01", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.hieuChinhSinhVien(phien, sv, sv);
        jdbc.kiemTraSP("HieuChinhSinhVien", 2);

        List<GiaoVien> gv = List.of(new GiaoVien("GV01", "Họ", "Tên", "0900000000", "Địa chỉ"));
        QuanLyDAO.themGiaoVien(phien, gv);
        jdbc.kiemTraSP("ThemGiaoVien", 1);
        jdbc.kiemTraDong(1, "GV01", "Họ", "Tên", "0900000000", "Địa chỉ");
        QuanLyDAO.hieuChinhGiaoVien(phien, gv, gv);
        jdbc.kiemTraSP("HieuChinhGiaoVien", 2);

        Date ngay = Date.valueOf("2030-01-01");
        List<CaThiQuanLy> ca = List.of(new CaThiQuanLy("GV01", "L01", "MH01", "B", ngay,
                (short) 2, (short) 20, (short) 30));
        QuanLyDAO.themCaThi(phien, ca);
        jdbc.kiemTraSP("ThemCaThi", 1);
        jdbc.kiemTraDong(1, "L01", "MH01", (short) 2, "B", ngay, (short) 20, (short) 30, "GV01");
        QuanLyDAO.hieuChinhCaThi(phien, ca, ca);
        jdbc.kiemTraSP("HieuChinhCaThi", 2);
        QuanLyDAO.xoaCaThi(phien, ca);
        jdbc.kiemTraSP("XoaCaThi", 1);
        QuanLyDAO.phucHoiCaThi(phien);
        jdbc.kiemTraSP("ThemCaThi", 1);
    }

    private static void kiemTraXoaVaPhucHoi() throws SQLException {
        CauHoiQuanLy cau = new CauHoiQuanLy(null, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01");
        jdbc.duLieuDoc = new Object[][]{{17}};
        QuanLyDAO.themBoDe(phien, List.of(cau));
        jdbc.kiemTraSP("ThemBoDe", 1);
        jdbc.kiemTraDong(1, 1, null, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01");
        var daGhi = List.of(cau.voiMaCauHoi(17));
        QuanLyDAO.hieuChinhBoDe(phien, daGhi, daGhi);
        jdbc.kiemTraSP("HieuChinhBoDe", 2);
        QuanLyDAO.xoaBoDe(phien, daGhi);
        jdbc.kiemTraSP("XoaBoDe", 1);
        QuanLyDAO.phucHoiBoDe(phien);
        jdbc.kiemTraSP("ThemBoDe", 1);
        jdbc.kiemTraDong(1, 1, 17, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01");
        QuanLyDAO.phucHoiBoDe(phien);
        QuanLyDAO.phucHoiBoDe(phien);
        jdbc.kiemTraSP("XoaBoDe", 1);
        jdbc.kiemTraDong(1, 1, 17, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01");
    }

    private static void kiemTraLichSuTheoPhien() throws SQLException {
        PhienGiaoVien khac = new PhienGiaoVien("kiem-tra", jdbc::moKetNoi);
        QuanLyDAO.xoaSinhVien(khac, List.of(new SinhVien("SV01", "Họ", "An", null, null, "L01")));
        QuanLyDAO.xoaSinhVien(khac, List.of(new SinhVien("SV02", "Họ", "Bình", null, null, "L02")));
        QuanLyDAO.xoaSinhVien(khac, List.of(new SinhVien("SV03", "Họ", "Chi", null, null, "L01")));
        jdbc.kiemTraSP("XoaSinhVien", 1);
        QuanLyDAO.xoaGiaoVien(khac, List.of(new GiaoVien("GV01", "Họ", "Tên", null, null)));
        jdbc.kiemTraSP("XoaGiaoVien", 1);
        QuanLyDAO.phucHoiSinhVien(khac, "L01");
        jdbc.kiemTraSP("ThemSinhVien", 1);
        jdbc.kiemTraDong(1, "SV03", "Họ", "Chi", null, null, "L01");
        QuanLyDAO.phucHoiSinhVien(khac, "L01");
        jdbc.kiemTraDong(1, "SV01", "Họ", "An", null, null, "L01");
        QuanLyDAO.phucHoiSinhVien(khac, "L02");
        jdbc.kiemTraDong(1, "SV02", "Họ", "Bình", null, null, "L02");
        khac.getLichSuUndo().xoaTatCa();
        kiemTra(!khac.getLichSuUndo().giaoVien.coThePhucHoi(), "Xóa lịch sử khi đăng xuất");
        kiemTra(phien.getLichSuUndo().giaoVien.coThePhucHoi(), "Giữ lịch sử phiên khác");
    }

    private static void kiemTraUndoCaDot() throws SQLException {
        PhienGiaoVien gv = new PhienGiaoVien("test", jdbc::moKetNoi);
        List<LopHoc> lop = List.of(new LopHoc("L01", "Một"), new LopHoc("L03", "Ba"));
        QuanLyDAO.themLop(gv, lop);
        jdbc.kiemTraSP("ThemLop", 1);
        QuanLyDAO.hieuChinhLop(gv, lop, List.of(new LopHoc("L01", "A"), new LopHoc("L03", "B")));
        jdbc.kiemTraSP("HieuChinhLop", 2);
        QuanLyDAO.phucHoiLop(gv);
        jdbc.kiemTraDong(1, "L01", "A");
        jdbc.kiemTraDong(2, "L01", "Một");
        jdbc.loiCanNem = new SQLException("Xung đột", "S0001", 51122);
        try {
            QuanLyDAO.phucHoiLop(gv);
            throw new AssertionError("Phải báo xung đột");
        } catch (SQLException e) {
            kiemTra(e.getErrorCode() == 51122, "Giữ lỗi SQL");
        } finally {
            jdbc.loiCanNem = null;
        }
        QuanLyDAO.phucHoiLop(gv);
        jdbc.kiemTraSP("XoaLop", 1);
        var dongXoa = jdbc.bangTai(1).getIterator();
        kiemTra("L01".equals(dongXoa.next().getValue()[0]), "Xóa dòng đầu");
        kiemTra("L03".equals(dongXoa.next().getValue()[0]) && !dongXoa.hasNext(), "Xóa đúng hai dòng");
        kiemTra(!gv.getLichSuUndo().lop.coThePhucHoi(), "Không tạo lịch sử khi Undo");
    }

    private static void kiemTraAnhXaDuLieuDoc() throws SQLException {
        jdbc.duLieuDoc = new Object[][]{{"L01", "Lớp một"}};
        kiemTra(QuanLyDAO.layLop(phien).get(0).tenLop().equals("Lớp một"), "Đọc lớp theo tên trường");
        jdbc.duLieuDoc = new Object[][]{{"SV01", "Họ", "Tên", null, null, "L01"}};
        kiemTra(QuanLyDAO.laySinhVien(phien, "L01").get(0).ngaySinh() == null, "Giữ ngày sinh null");
        jdbc.duLieuDoc = new Object[][]{{"GV01", "L01", "MH01", "A", Date.valueOf("2030-01-01"), (short) 2, (short) 10, (short) 30}};
        kiemTra(QuanLyDAO.layCaThi(phien).get(0).lanThi() == 2, "Đọc lần thi đúng cột SQL");
        jdbc.duLieuDoc = new Object[][]{{"SV01", "Họ", "Tên", null, null, null}};
        kiemTra(QuanLyDAO.layBangDiemMonHoc(phien, "L01", "MH01", 1).get(0).diem() == null, "Giữ điểm chưa thi là null");
    }

    private static void kiemTraLoiSQLDuocTraVeForm() throws SQLException {
        jdbc.loiCanNem = new SQLException("Lỗi giả", "S0001", 51101);
        try {
            QuanLyDAO.themLop(phien, List.of(new LopHoc("L01", "Lớp")));
            throw new AssertionError("DAO phải trả lỗi SQL về form");
        } catch (SQLException loi) {
            kiemTra(loi.getErrorCode() == 51101, "Giữ mã lỗi SP để form hiển thị");
        } finally {
            jdbc.loiCanNem = null;
        }
    }

    private static void kiemTra(boolean dung, String thongBao) {
        if (!dung) {
            throw new AssertionError(thongBao);
        }
    }

    private static final class JdbcGia {
        String sql;
        final Map<Integer, Object> thamSo = new HashMap<>();
        Object[][] duLieuDoc = new Object[0][];
        SQLException loiCanNem;

        Connection moKetNoi() {
            return taoProxy(Connection.class, (proxy, method, args) -> {
                if (method.getName().equals("prepareCall")) {
                    sql = (String) args[0];
                    thamSo.clear();
                    return taoLenh();
                }
                return giaTriMacDinh(method.getReturnType());
            });
        }

        CallableStatement taoLenh() {
            return taoProxy(CallableStatement.class, (proxy, method, args) -> {
                String ten = method.getName();
                if (List.of("setNString", "setString", "setObject", "setBytes", "setInt", "setLong").contains(ten)) {
                    thamSo.put((Integer) args[0], args[1]);
                } else if (ten.equals("setNull")) {
                    thamSo.put((Integer) args[0], null);
                } else if (ten.equals("executeQuery")) {
                    if (loiCanNem != null) throw loiCanNem;
                    return taoKetQua();
                } else if (ten.equals("execute") && loiCanNem != null) {
                    throw loiCanNem;
                }
                return giaTriMacDinh(method.getReturnType());
            });
        }

        ResultSet taoKetQua() {
            int[] dong = {-1};
            return taoProxy(ResultSet.class, (proxy, method, args) -> switch (method.getName()) {
                case "next" -> ++dong[0] < duLieuDoc.length;
                case "getObject" -> duLieuDoc[dong[0]][(Integer) args[0] - 1];
                case "getMetaData" -> taoProxy(ResultSetMetaData.class, (p, m, a) ->
                        m.getName().equals("getColumnCount") ? duLieuDoc[0].length : giaTriMacDinh(m.getReturnType()));
                default -> giaTriMacDinh(method.getReturnType());
            });
        }

        SQLServerDataTable bangTai(int viTri) {
            return (SQLServerDataTable) thamSo.get(viTri);
        }

        void kiemTraSP(String ten, int soBang) {
            String dauHoi = soBang == 2 ? "?, ?" : "?";
            kiemTra(sql.equals("{call dbo.SP_" + ten + "(" + dauHoi + ")}"), "Đúng SP " + ten);
            kiemTra(thamSo.size() == soBang, "Đủ số tham số " + ten);
            for (int i = 1; i <= soBang; i++) {
                kiemTra(thamSo.get(i) instanceof SQLServerDataTable, "Tham số dạng bảng");
            }
        }

        void kiemTraDong(int viTri, Object... mongDoi) {
            Object[] thucTe = bangTai(viTri).getIterator().next().getValue();
            kiemTra(thucTe.length == mongDoi.length, "Đủ số cột TVP");
            for (int cot = 0; cot < mongDoi.length; cot++) {
                Object giaTriMongDoi = mongDoi[cot];
                Object giaTriThucTe = thucTe[cot];
                // JDBC chuẩn hóa SMALLINT thành Number và DATE thành chuỗi ISO trong TVP.
                if (giaTriMongDoi instanceof Number so && giaTriThucTe instanceof Number soSQL) {
                    kiemTra(so.longValue() == soSQL.longValue(), "Giá trị cột số TVP " + cot);
                } else if (giaTriMongDoi instanceof Date ngay && giaTriThucTe instanceof String) {
                    kiemTra(ngay.toString().equals(giaTriThucTe), "Giá trị cột ngày TVP " + cot);
                } else {
                    kiemTra(java.util.Objects.equals(giaTriThucTe, giaTriMongDoi),
                            "Thứ tự cột TVP " + cot + ": " + Arrays.toString(thucTe));
                }
            }
        }
    }

    private static <T> T taoProxy(Class<T> kieu, InvocationHandler xuLy) {
        return kieu.cast(Proxy.newProxyInstance(kieu.getClassLoader(), new Class<?>[]{kieu}, xuLy));
    }

    private static Object giaTriMacDinh(Class<?> kieu) {
        if (kieu == boolean.class) {
            return false;
        }
        if (kieu == int.class) {
            return 0;
        }
        if (kieu == long.class) {
            return 0L;
        }
        return null;
    }
}
