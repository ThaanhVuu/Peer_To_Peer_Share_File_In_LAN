package ltm.repository;

import ltm.config.DatabaseConnector;
import ltm.entities.User;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.sql.*;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
public class UserRepository implements IUserRepository {

    private final DatabaseConnector dataSource;

    /**
     * Khởi tạo bảng users
     * LƯU Ý:
     * - CREATE TABLE IF NOT EXISTS sẽ KHÔNG thêm cột mới nếu bảng đã tồn tại
     * - Vì vậy avatar_id PHẢI được thêm bằng ALTER TABLE trước đó
     */
    @Override
    public void initTable() {
        String createTableUser = """
            CREATE TABLE IF NOT EXISTS users (
                id TEXT PRIMARY KEY,
                username TEXT UNIQUE NOT NULL,
                password TEXT,
                avatar_id INTEGER DEFAULT 1
            );
        """;

        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute(createTableUser);
            UserRepository.log.info("Check/initialize users table success");

        } catch (SQLException e) {
            UserRepository.log.error("Error when init users table: {}", e.getMessage());
        }
    }

    /**
     * Tìm user theo username (login)
     * BẮT BUỘC map avatar_id
     */
    @Override
    public User findByUsername(@NonNull String username) {
        String sql = "SELECT * FROM users WHERE username = ?";

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, username.toLowerCase());
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                return User.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .username(rs.getString("username"))
                        .password(rs.getString("password"))
                        .avatarId(rs.getInt("avatar_id")) // ⭐ QUAN TRỌNG
                        .build();
            }

            return null;

        } catch (SQLException e) {
            UserRepository.log.error("Error when find user by username: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    /**
     * Lưu user mới (đăng ký)
     * Avatar được lưu luôn
     */
    @Override
    public User save(@NonNull User user) {
        String sql = "INSERT INTO users(id, username, password, avatar_id) VALUES (?, ?, ?, ?)";

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, user.getId().toString());
            ps.setString(2, user.getUsername().toLowerCase());
            ps.setString(3, user.getPassword());
            ps.setInt(4, user.getAvatarId());

            ps.executeUpdate();
            return user;

        } catch (SQLException e) {
            UserRepository.log.error("Error when save user: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    /**
     * Update avatar khi user đổi avatar trong ProfilePane
     */
    public void updateAvatar(@NonNull UUID userId, int avatarId) {
        String sql = "UPDATE users SET avatar_id = ? WHERE id = ?";

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, avatarId);
            ps.setString(2, userId.toString());
            ps.executeUpdate();

            UserRepository.log.info("Updated avatar for user {} to avatar_id={}", userId, avatarId);

        } catch (SQLException e) {
            UserRepository.log.error("Error when update avatar: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    public User findById(UUID userId) {
        String sql = "SELECT * FROM users WHERE id = ?";

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, userId.toString());
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                return User.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .username(rs.getString("username"))
                        .password(rs.getString("password"))
                        .avatarId(rs.getInt("avatar_id"))
                        .build();
            }
            return null;

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
    public void updatePassword(UUID userId, String passwordHash) {
        String sql = "UPDATE users SET password = ? WHERE id = ?";

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, passwordHash);
            ps.setString(2, userId.toString());
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }


}
