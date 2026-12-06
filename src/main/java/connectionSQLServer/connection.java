/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package connectionSQLServer;
import java.sql.Connection;
import java.sql.DriverManager;

public class connection {
    private static String jdbcUrl() {
        return "jdbc:sqlserver://" + System.getProperty("thitracnghiem.server", "localhost:1433")
                + ";databaseName=" + System.getProperty("thitracnghiem.database", "THITRACNGHIEM")
                + ";encrypt=true;trustServerCertificate=true;loginTimeout=5;socketTimeout=10000;cancelQueryTimeout=2;";
    }

    public static Connection getConnection() {
        try {
            String url = jdbcUrl();

            String user = "sa";
            String password = "123";

            Connection conn = DriverManager.getConnection(url, user, password);

            if (conn != null) {
            return conn;
            } else {
            System.out.println("Ket noi that bai!");
            return null;
        }

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    public static Connection getConnectionSV() {
    try {
        String url = jdbcUrl();

        String user = "sv";
        String password = "Hson1234@";

        Connection conn = DriverManager.getConnection(url, user, password);

        if (conn != null) {
            return conn;
            } else {
            System.out.println("Ket noi SV that bai!");
            return null;
        }
        

    } catch (Exception e) {
        e.printStackTrace();
        return null;
    }
    
}
    public static Connection getConnectionGV(String user, String password) throws java.sql.SQLException {
        String url = jdbcUrl();

        return DriverManager.getConnection(url, user, password);
    }
    public static void main(String[] args) {
        getConnection();
        getConnectionSV();
 
    }
}
