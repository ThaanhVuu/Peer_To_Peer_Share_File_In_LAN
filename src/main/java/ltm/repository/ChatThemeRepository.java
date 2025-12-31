package ltm.repository;

import ltm.config.DatabaseConnector;

import java.sql.*;

public class ChatThemeRepository {

    private final DatabaseConnector dataSource;

    public ChatThemeRepository(DatabaseConnector dataSource) {
        this.dataSource = dataSource;
        this.initTable();
    }

    private void initTable() {
        String sql = """
            CREATE TABLE IF NOT EXISTS chat_theme (
                owner_username TEXT NOT NULL,
                partner_username TEXT NOT NULL,
                theme_id INTEGER NOT NULL CHECK (theme_id BETWEEN 1 AND 8),
                PRIMARY KEY (owner_username, partner_username)
            );
        """;

        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute(sql);

        } catch (SQLException e) {
            throw new RuntimeException("Init chat_theme table failed", e);
        }
    }

    /**
     * Lấy theme ID cho cuộc chat (owner -> partner)
     */
    public int getThemeId(String ownerUsername, String partnerUsername) {
        String sql = """
            SELECT theme_id FROM chat_theme
            WHERE owner_username = ? AND partner_username = ?
        """;

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, ownerUsername);
            ps.setString(2, partnerUsername);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt("theme_id");
            }

            return 1; // ⭐ default theme

        } catch (SQLException e) {
            throw new RuntimeException("Get chat theme failed", e);
        }
    }

    /**
     * Lưu / update theme ID
     */
    public void saveThemeId(String ownerUsername,
                            String partnerUsername,
                            int themeId) {

        String sql = """
            INSERT INTO chat_theme (owner_username, partner_username, theme_id)
            VALUES (?, ?, ?)
            ON CONFLICT(owner_username, partner_username)
            DO UPDATE SET theme_id = excluded.theme_id
        """;

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, ownerUsername);
            ps.setString(2, partnerUsername);
            ps.setInt(3, themeId);

            ps.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Save chat theme failed", e);
        }
    }
}
