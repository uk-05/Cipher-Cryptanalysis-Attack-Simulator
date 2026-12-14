package db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CipherInfoDao {

    // Each row: name, type, key space, weakness, break method, "n / 5".
    // Easiest to break first. Empty list if the database is offline.
    public List<String[]> listAll() {
        List<String[]> out = new ArrayList<>();
        String sql = "SELECT cipher_name, cipher_type, key_space, weakness, break_method, difficulty "
                   + "FROM cipher_info ORDER BY difficulty, cipher_name";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new String[] {
                    rs.getString(1), rs.getString(2), rs.getString(3),
                    rs.getString(4), rs.getString(5), rs.getInt(6) + " / 5"
                });
            }
        } catch (SQLException e) {
            System.err.println("CipherInfoDao.listAll failed: " + e.getMessage());
        }
        return out;
    }
}