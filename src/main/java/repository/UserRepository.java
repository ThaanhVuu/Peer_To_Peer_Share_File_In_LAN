package repository;

import config.DatabaseConnector;
import entities.User;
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
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableUser);
            log.info("check/initializr users success");
        } catch (SQLException e) {
            log.error("Lỗi khởi tạo DB: {}", e.getMessage());
        }
    }

    @Override
    public User findByUsername(@NonNull String username) {
        String sql = "select * from users where username = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return User.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .username(rs.getString("username"))
                        .password(rs.getString("password"))
                        .build();
            }else {
//                log.warn("User not found");
                throw new RuntimeException("user not found");
            }
        } catch (SQLException e) {
            log.error("Error when find user by username: {}",e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public User save(@NonNull User user){
        String sql = "insert into users(id, username, password) values (?, ?, ?)";
        UUID id = UUID.randomUUID();
        try(PreparedStatement ps = this.dataSource.getConnection().prepareStatement(sql)){
            ps.setString(1, id.toString());
            ps.setString(2, user.getUsername());
            ps.setString(3, user.getPassword());

            ps.executeUpdate();
            user.setId(id);
            return user;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
