package db;

import model.HistoryEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class HistoryDao {

    // Returns true if saved, false if the DB is offline or the insert failed.
    public boolean save(String cipher, String operation, String key,
                        String input, String output) {
        String sql = "INSERT INTO history(cipher_name, operation, key_used, input_text, output_text) "
                   + "VALUES (?,?,?,?,?)";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cipher);
            ps.setString(2, operation);
            ps.setString(3, key);
            ps.setString(4, input);
            ps.setString(5, output);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("HistoryDao.save failed: " + e.getMessage());
            return false;
        }
    }

    // All rows, newest first. Empty list on error.
    public List<HistoryEntry> listAll() {
        String sql = "SELECT id, cipher_name, operation, key_used, input_text, output_text, created_at "
                   + "FROM history ORDER BY created_at DESC";
        return query(sql, null);
    }

    // Rows for one cipher. Pass null or "All" to get everything.
    public List<HistoryEntry> listByCipher(String cipher) {
        if (cipher == null || cipher.equals("All")) return listAll();
        String sql = "SELECT id, cipher_name, operation, key_used, input_text, output_text, created_at "
                   + "FROM history WHERE cipher_name = ? ORDER BY created_at DESC";
        return query(sql, cipher);
    }

    // Returns true if a row was deleted.
    public boolean delete(int id) {
        String sql = "DELETE FROM history WHERE id = ?";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("HistoryDao.delete failed: " + e.getMessage());
            return false;
        }
    }

    // Shared helper so listAll and listByCipher don't repeat the mapping code
    private List<HistoryEntry> query(String sql, String param) {
        List<HistoryEntry> list = new ArrayList<>();
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            if (param != null) ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("created_at");
                    list.add(new HistoryEntry(
                        rs.getInt("id"),
                        rs.getString("cipher_name"),
                        rs.getString("operation"),
                        rs.getString("key_used"),
                        rs.getString("input_text"),
                        rs.getString("output_text"),
                        ts == null ? null : ts.toLocalDateTime()));
                }
            }
        } catch (SQLException e) {
            System.err.println("HistoryDao query failed: " + e.getMessage());
        }
        return list;                      // empty if something went wrong
    }
}