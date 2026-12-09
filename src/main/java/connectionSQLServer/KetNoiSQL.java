package connectionSQLServer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Mở kết nối SQL. Mỗi lần gọi tạo một kết nối và bên gọi đóng bằng try-with-resources. */
public final class KetNoiSQL {
    private KetNoiSQL() {
    }

    private static String taoDiaChiJdbc() {
        return "jdbc:sqlserver://" + System.getProperty("thitracnghiem.server", "localhost:1433")
                + ";databaseName=" + System.getProperty("thitracnghiem.database", "THITRACNGHIEM")
                + ";encrypt=true;trustServerCertificate=true;loginTimeout=5;socketTimeout=10000;cancelQueryTimeout=2;";
    }

    public static Connection moKetNoiQuanTri() throws SQLException {
        return DriverManager.getConnection(taoDiaChiJdbc(), "sa", "123");
    }

    public static Connection moKetNoiSinhVien() throws SQLException {
        return DriverManager.getConnection(taoDiaChiJdbc(), "sv", "Hson1234@");
    }

    public static Connection moKetNoiGiaoVien(String tenDangNhap, String matKhau) throws SQLException {
        return DriverManager.getConnection(taoDiaChiJdbc(), tenDangNhap, matKhau);
    }
}
