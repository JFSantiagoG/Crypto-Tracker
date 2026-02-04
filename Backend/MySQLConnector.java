import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class MySQLConnector {
    private static final String URL = "jdbc:mysql://34.173.254.187:3306/cryptotracker_db";
    private static final String USER = "root";
    private static final String PASSWORD = "012345";

    public static Connection getConnection() {
        try {
            // Línea añadida para asegurar que el driver de MySQL esté cargado.
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (SQLException | ClassNotFoundException e) { // Capturamos también ClassNotFoundException
            System.err.println("Error al conectar a MySQL: " + e.getMessage());
            return null;
        }
    }
}