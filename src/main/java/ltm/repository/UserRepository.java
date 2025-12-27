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
public class UserRepository implements IUserRepository{
    private final DatabaseConnector dataSource;

    @Override
    public void initTable() {
        String createTableUser = "CREATE TABLE IF NOT EXISTS users (" +
                "id TEXT PRIMARY KEY, " +
                "username TEXT UNIQUE NOT NULL, " +
                "password TEXT" +
                ");";
        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableUser);
            UserRepository.log.info("check/initializr users success");
        } catch (SQLException e) {
            UserRepository.log.error("Error when init users table: {}", e.getMessage());
        }
    }

    @Override
    public User findByUsername(@NonNull String username) {
        String sql = "select * from users where username = ?";
        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.toLowerCase());

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return User.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .username(rs.getString("username"))
                        .password(rs.getString("password"))
                        .build();
            }else {
//                log.warn("User not found");
                return null;
//                throw new RuntimeException("user not found");
            }
        } catch (SQLException e) {
            UserRepository.log.error("Error when find user by username: {}",e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public User save(@NonNull User user){
        String sql = "insert into users(id, username, password) values (?, ?, ?)";
        try(PreparedStatement ps = this.dataSource.getConnection().prepareStatement(sql)){
            ps.setString(1, user.getId().toString());
            ps.setString(2, user.getUsername().toLowerCase());
            ps.setString(3, user.getPassword());

            ps.executeUpdate();
            return user;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
