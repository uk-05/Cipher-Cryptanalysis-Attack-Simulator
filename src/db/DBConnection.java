package db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String URL ="jdbc:sqlserver://localhost:59428;databaseName=CipherLab;"
    		+ "encrypt=true;trustServerCertificate=true";

    private static final String USER = "sa";
    private static final String PASS = "usman";   

    public static Connection get() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }
}
