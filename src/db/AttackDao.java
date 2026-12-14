package db;

import model.AttackResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class AttackDao {

    // Returns the new session id, or -1 if the DB is offline or the insert failed.
    // targetCipher: a name from cipher_info, or null for auto-detect.
    // best and candidates may be null (an attack that found nothing is still logged).
    public int save(String targetCipher, String attackType, String ciphertext,
                    AttackResult best, boolean success, long durationMs,
                    List<AttackResult> candidates, int maxCandidates) {

        String sessionSql =
            "INSERT INTO attack_session "
          + "(target_cipher, attack_type, ciphertext, best_plain, best_key, score, success, duration_ms) "
          + "VALUES (?,?,?,?,?,?,?,?)";
        String candidateSql =
            "INSERT INTO attack_candidate (session_id, rank_no, key_tried, plaintext, score) "
          + "VALUES (?,?,?,?,?)";

        try (Connection c = DBConnection.get()) {
            c.setAutoCommit(false);                       // both inserts succeed or neither does
            try {
                int sessionId;
                try (PreparedStatement ps =
                         c.prepareStatement(sessionSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, targetCipher);        // null is allowed
                    ps.setString(2, attackType);
                    ps.setString(3, ciphertext);
                    ps.setString(4, best == null ? null : best.getPlaintext());
                    ps.setString(5, best == null ? null : cut(best.getKey(), 255));
                    setScore(ps, 6, best == null ? Double.NaN : best.getScore());
                    ps.setBoolean(7, success);
                    ps.setInt(8, (int) Math.min(durationMs, Integer.MAX_VALUE));
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("No generated id returned");
                        sessionId = keys.getInt(1);
                    }
                }

                if (candidates != null && !candidates.isEmpty()) {
                    try (PreparedStatement ps = c.prepareStatement(candidateSql)) {
                        int rank = 0;
                        for (AttackResult r : candidates) {
                            if (rank >= maxCandidates) break;
                            rank++;                        // rank_no starts at 1
                            ps.setInt(1, sessionId);
                            ps.setInt(2, rank);
                            ps.setString(3, cut(r.getKey(), 255));
                            ps.setString(4, r.getPlaintext());
                            setScore(ps, 5, r.getScore());
                            ps.addBatch();
                        }
                        ps.executeBatch();
                    }
                }
                c.commit();
                return sessionId;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("AttackDao.save failed: " + e.getMessage());
            return -1;
        }
    }

    // Candidates of one session, best first. Empty list on error.
    public List<AttackResult> loadCandidates(int sessionId) {
        List<AttackResult> list = new ArrayList<>();
        String sql = "SELECT key_tried, plaintext, score FROM attack_candidate "
                   + "WHERE session_id = ? ORDER BY rank_no";
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, sessionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AttackResult(rs.getString("key_tried"),
                                              rs.getString("plaintext"),
                                              rs.getDouble("score")));
                }
            }
        } catch (SQLException e) {
            System.err.println("AttackDao.loadCandidates failed: " + e.getMessage());
        }
        return list;
    }

    // Deletes a session; its candidates go too (ON DELETE CASCADE in the schema)
    public boolean deleteSession(int sessionId) {
        try (Connection c = DBConnection.get();
             PreparedStatement ps = c.prepareStatement("DELETE FROM attack_session WHERE id = ?")) {
            ps.setInt(1, sessionId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("AttackDao.deleteSession failed: " + e.getMessage());
            return false;
        }
    }

    // NaN or absurdly large scores (e.g. Double.MAX_VALUE for empty text) are stored as NULL
    private static void setScore(PreparedStatement ps, int index, double score) throws SQLException {
        if (Double.isNaN(score) || Math.abs(score) > 1e300) ps.setNull(index, Types.FLOAT);
        else ps.setDouble(index, score);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}