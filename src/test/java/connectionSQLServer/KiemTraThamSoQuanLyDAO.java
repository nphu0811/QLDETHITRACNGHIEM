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
        jdbc.ketQuaGhi("MH01", "Tên cũ");
        QuanLyDAO.themMonHoc(phien, List.of(new MonHoc("MH01", "Tên mới")));
        jdbc.kiemTraLenh("{call dbo.SP_ThemMonHoc(?, ?, ?)}", null, null, jdbc.bangTai(3));
        jdbc.kiemTraDong(3, "MH01", "Tên mới", null);
        QuanLyDAO.capNhatMonHoc(phien, List.of(new MonHoc("MH01", "Tên cũ")),
                List.of(new MonHoc("MH01", "Tên mới")));
        jdbc.kiemTraLenh("{call dbo.SP_HieuChinhMonHoc(?, ?, ?, ?)}", null, null, null, jdbc.bangTai(4));
        jdbc.kiemTraDong(4, "MH01", "Tên mới", "Tên cũ");
    }

    private static void kiemTraCacBangQuanLy() throws SQLException {
        List<LopHoc> lop = List.of(new LopHoc("L01", "Lớp một"));
        jdbc.ketQuaGhi("L01", "Lớp một");
        QuanLyDAO.themLop(phien, lop);
        jdbc.kiemTraLenh("{call dbo.SP_GhiLop(?, ?, ?, ?)}", "I", null, null, jdbc.bangTai(4));
        jdbc.kiemTraDong(4, "L01", "Lớp một");
        QuanLyDAO.capNhatLop(phien, lop);
        jdbc.kiemTraLenh("{call dbo.SP_GhiLop(?, ?, ?, ?)}", "U", null, null, jdbc.bangTai(4));

        List<SinhVien> sinhVien = List.of(new SinhVien("SV01", "Họ", "Tên", null, "Địa chỉ", "L01"));
        jdbc.ketQuaGhi("SV01", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.themSinhVien(phien, sinhVien);
        jdbc.kiemTraLenh("{call dbo.SP_GhiSinhVien(?, ?, ?, ?, ?, ?, ?, ?)}", "I", null, null, null, null, null, null, jdbc.bangTai(8));
        jdbc.kiemTraDong(8, "SV01", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.capNhatSinhVien(phien, sinhVien);
        kiemTra("U".equals(jdbc.thamSo.get(1)), "Mã sửa sinh viên");

        List<GiaoVien> giaoVien = List.of(new GiaoVien("GV01", "Họ", "Tên", "0900000000", "Địa chỉ"));
        jdbc.ketQuaGhi("GV01", "Họ", "Tên", "0900000000", "Địa chỉ");
        QuanLyDAO.themGiaoVien(phien, giaoVien);
        jdbc.kiemTraLenh("{call dbo.SP_GhiGiaoVien(?, ?, ?, ?, ?, ?, ?)}", "I", null, null, null, null, null, jdbc.bangTai(7));
        jdbc.kiemTraDong(7, "GV01", "Họ", "Tên", "0900000000", "Địa chỉ");
        QuanLyDAO.capNhatGiaoVien(phien, giaoVien);
        kiemTra("U".equals(jdbc.thamSo.get(1)), "Mã sửa giáo viên");

        List<CauHoiQuanLy> cauHoi = List.of(new CauHoiQuanLy(null, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01"));
        jdbc.ketQuaGhi(17, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01");
        QuanLyDAO.themBoDe(phien, cauHoi);
        jdbc.kiemTraLenh("{call dbo.SP_GhiBoDe(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)}", "I", null, null, null, null, null, null, null, null, null, jdbc.bangTai(11));
        jdbc.kiemTraDong(11, 1, null, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", null);
        QuanLyDAO.capNhatBoDe(phien, cauHoi);
        kiemTra("U".equals(jdbc.thamSo.get(1)), "Mã sửa bộ đề");

        Date ngayThi = Date.valueOf("2030-01-01");
        List<CaThiQuanLy> caThi = List.of(new CaThiQuanLy("GV01", "L01", "MH01", "B", ngayThi, (short) 2, (short) 20, (short) 30));
        jdbc.ketQuaGhi("GV01", "L01", "MH01", "B", Date.valueOf("2030-01-01"), (short) 2, (short) 20, (short) 30);
        QuanLyDAO.themCaThi(phien, caThi);
        jdbc.kiemTraLenh("{call dbo.SP_GhiCaThiQuanLy(?, ?, ?, ?, ?, ?, ?, ?, ?)}", "I", null, null, null, null, null, null, null, jdbc.bangTai(9));
        jdbc.kiemTraDong(9, "L01", "MH01", (short) 2, "B", ngayThi, (short) 20, (short) 30, null);
        QuanLyDAO.capNhatCaThi(phien, caThi);
        kiemTra("U".equals(jdbc.thamSo.get(1)), "Mã sửa ca thi");
    }

    private static void kiemTraXoaVaPhucHoi() throws SQLException {
        jdbc.ketQuaGhi("MH01", "Tên cũ");
        QuanLyDAO.xoaMonHoc(phien, "MH01", "Tên cũ");
        jdbc.kiemTraLenh("{call dbo.SP_XoaMonHoc(?, ?)}", "MH01", "Tên cũ");
        QuanLyDAO.phucHoiMonHoc(phien);
        jdbc.kiemTraLenh("{call dbo.SP_ThemMonHoc(?, ?, ?)}", null, null, jdbc.bangTai(3));
        jdbc.ketQuaGhi("L01", "Lớp một");
        QuanLyDAO.xoaLop(phien, "L01");
        jdbc.kiemTraLenh("{call dbo.SP_GhiLop(?, ?)}", "D", "L01");
        QuanLyDAO.phucHoiLop(phien);
        jdbc.kiemTraThemLai(4, "L01");
        jdbc.ketQuaGhi("SV01", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.xoaSinhVien(phien, "SV01", "L01");
        jdbc.kiemTraLenh("{call dbo.SP_GhiSinhVien(?, ?, ?)}", "D", "SV01", "L01");
        QuanLyDAO.phucHoiSinhVien(phien, "L01");
        jdbc.kiemTraThemLai(8, "SV01");
        jdbc.ketQuaGhi("GV01", "Họ", "Tên", "0900000000", "Địa chỉ");
        QuanLyDAO.xoaGiaoVien(phien, "GV01");
        jdbc.kiemTraLenh("{call dbo.SP_GhiGiaoVien(?, ?)}", "D", "GV01");
        QuanLyDAO.phucHoiGiaoVien(phien);
        jdbc.kiemTraThemLai(7, "GV01");
        jdbc.ketQuaGhi(17, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", "GV01");
        QuanLyDAO.xoaCauHoi(phien, 17);
        jdbc.kiemTraLenh("{call dbo.SP_GhiBoDe(?, ?)}", "D", 17);
        QuanLyDAO.phucHoiBoDe(phien);
        jdbc.kiemTraDong(11, 1, 17, "MH01", "A", "Câu hỏi", "A1", "B1", "C1", "D1", "A", null);
        jdbc.ketQuaGhi("GV01", "L01", "MH01", "B", Date.valueOf("2030-01-01"), (short) 2, (short) 20, (short) 30);
        QuanLyDAO.xoaCaThi(phien, "L01", "MH01", 2);
        jdbc.kiemTraLenh("{call dbo.SP_GhiCaThiQuanLy(?, ?, ?, ?)}", "D", "L01", "MH01", 2);
        QuanLyDAO.phucHoiCaThi(phien);
        jdbc.kiemTraDong(9, "L01", "MH01", (short) 2, "B", Date.valueOf("2030-01-01"), (short) 20, (short) 30, null);
    }

    private static void kiemTraLichSuTheoPhien() throws SQLException {
        PhienGiaoVien khac = new PhienGiaoVien("kiem-tra", jdbc::moKetNoi);
        jdbc.ketQuaGhi("SV01", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.xoaSinhVien(khac, "SV01", "L01");
        jdbc.ketQuaGhi("SV02", "Họ", "Tên", null, "Địa chỉ", "L02");
        QuanLyDAO.xoaSinhVien(khac, "SV02", "L02");
        jdbc.ketQuaGhi("SV03", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.xoaSinhVien(khac, "SV03", "L01");
        jdbc.ketQuaGhi("GV01", "Họ", "Tên", "0900000000", "Địa chỉ");
        QuanLyDAO.xoaGiaoVien(khac, "GV01");
        jdbc.loiCanNem = new SQLException("Xung đột", "S0001", 51122);
        try {
            QuanLyDAO.phucHoiSinhVien(khac, "L01");
            throw new AssertionError("Phải báo xung đột");
        } catch (SQLException e) {
            kiemTra(e.getErrorCode() == 51122, "Trả đúng lỗi xung đột");
        } finally {
            jdbc.loiCanNem = null;
        }
        jdbc.ketQuaGhi("SV03", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.phucHoiSinhVien(khac, "L01");
        jdbc.kiemTraThemLai(8, "SV03");
        jdbc.ketQuaGhi("SV01", "Họ", "Tên", null, "Địa chỉ", "L01");
        QuanLyDAO.phucHoiSinhVien(khac, "L01");
        jdbc.kiemTraThemLai(8, "SV01");
        jdbc.ketQuaGhi("SV02", "Họ", "Tên", null, "Địa chỉ", "L02");
        QuanLyDAO.phucHoiSinhVien(khac, "L02");
        jdbc.kiemTraThemLai(8, "SV02");
        khac.getLichSuUndo().xoaTatCa();
        try {
            QuanLyDAO.phucHoiGiaoVien(khac);
            throw new AssertionError("Không được lấy lịch sử của phiên khác");
        } catch (SQLException e) {
            kiemTra(e.getMessage().contains("Chưa có thao tác"), "Lịch sử trống sau đăng xuất");
        }
    }

    private static void kiemTraUndoCaDot() throws SQLException {
        PhienGiaoVien gv = new PhienGiaoVien("test", jdbc::moKetNoi);
        List<LopHoc> lop = List.of(new LopHoc("L01", "Một"), new LopHoc("L03", "Ba"));
        jdbc.duLieuDoc = new Object[][]{{null, null, "L01", "Một"}, {null, null, "L03", "Ba"}};
        QuanLyDAO.themLop(gv, lop);
        jdbc.duLieuDoc = new Object[][]{{"L01", "Một", "L01", "A"}, {"L03", "Ba", "L03", "B"}};
        QuanLyDAO.capNhatLop(gv, List.of(new LopHoc("L01", "A"), new LopHoc("L03", "B")));
        jdbc.duLieuDoc = new Object[][]{{"L01", "A", "L01", "Một"}, {"L03", "B", "L03", "Ba"}};
        QuanLyDAO.phucHoiLop(gv);
        kiemTra("U".equals(jdbc.thamSo.get(1)), "Undo sửa gọi cập nhật");
        jdbc.kiemTraDong(4, "L01", "Một");

        int soLanHuy = jdbc.soLanRollback;
        jdbc.duLieuDoc = new Object[][]{{"L01", "Một", null, null}, {"L03", "Đã đổi", null, null}};
        try {
            QuanLyDAO.phucHoiLop(gv);
            throw new AssertionError("Không được xóa một dòng đã bị người khác sửa");
        } catch (SQLException e) {
            kiemTra(e.getErrorCode() == 51122 && jdbc.soLanRollback == soLanHuy + 1, "Rollback cả đợt");
        }
        jdbc.duLieuDoc[1][1] = "Ba";
        QuanLyDAO.phucHoiLop(gv);
        var dongXoa = jdbc.bangTai(4).getIterator();
        kiemTra("D".equals(jdbc.thamSo.get(1)), "Undo thêm gọi xóa");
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
            jdbc.ketQuaGhi("L01", "Lớp một");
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
        int soLanRollback;

        void ketQuaGhi(Object... dong) {
            Object[] cap = Arrays.copyOf(dong, dong.length * 2);
            System.arraycopy(dong, 0, cap, dong.length, dong.length);
            duLieuDoc = new Object[][]{cap};
        }

        void kiemTraThemLai(int viTri, Object ma) {
            kiemTra("I".equals(thamSo.get(1)), "Undo xóa phải gọi thêm");
            Object[] dong = bangTai(viTri).getIterator().next().getValue();
            kiemTra(ma.equals(dong[0]), "Thêm lại đúng mã " + ma);
        }

        final Map<Integer, Object> thamSo = new HashMap<>();
        Object[][] duLieuDoc = new Object[0][];
        SQLException loiCanNem;

        Connection moKetNoi() {
            return taoProxy(Connection.class, (proxy, method, args) -> {
                if (method.getName().equals("rollback")) soLanRollback++;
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

        void kiemTraLenh(String sp, Object... mongDoi) {
            kiemTra(sp.equals(sql), "Gọi đúng SP: " + sp);
            kiemTra(thamSo.size() == mongDoi.length, "Đủ số tham số: " + sp);
            for (int i = 0; i < mongDoi.length; i++) {
                kiemTra(java.util.Objects.equals(thamSo.get(i + 1), mongDoi[i]), "Đúng tham số " + (i + 1) + ": " + sp);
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
