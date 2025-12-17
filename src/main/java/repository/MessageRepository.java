package repository;

import config.DatabaseConnector;
import entities.Message;
import entities.Type;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Slf4j
public class MessageRepository implements IMessageRepository {
    private final DatabaseConnector dataSource;

    @Override
    public void initTable() {
        String createTableMsg = "CREATE TABLE IF NOT EXISTS messages (" +
                "id TEXT PRIMARY KEY, " +
                "sender TEXT NOT NULL, " +
                "receiver TEXT NOT NULL, " +
                "type TEXT, " +
                "content TEXT, " +
                "timestamp TEXT" +
                ");";

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableMsg);
            log.info("Check / initializr messages success");
        } catch (SQLException e) {
            log.error("Error when init users table: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<Message> findConversation(String user1, String user2) {
        List<Message> messages = new ArrayList<>();
        String sql = "SELECT * FROM messages WHERE (sender = ? AND receiver = ?) " +
                "OR (sender = ? AND receiver = ?) ORDER BY timestamp ASC";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, user1);
            pstmt.setString(2, user2);
            pstmt.setString(3, user2);
            pstmt.setString(4, user1);

            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                messages.add(Message.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .sender(rs.getString("sender"))
                        .receiver(rs.getString("receiver"))
                        .type(Type.valueOf(rs.getString("type"))) // Chuyển String thành Enum
                        .content(rs.getString("content"))
                        .timestamp(LocalDateTime.parse(rs.getString("timestamp"))) // Chuyển String thành DateTime
                        .build());
            }
        } catch (SQLException e) {
            log.error("Error when find conversation: {}", e.getMessage());
            throw new RuntimeException(e);
        }
        return messages;
    }

    @Override
    public Message save(@NonNull Message message) {
        String sql = "insert into messages(id, sender, receiver, type, content, timestamp) values (?, ?, ?, ?, ?, ?)";
        UUID id = UUID.randomUUID();
        try (PreparedStatement ps = dataSource.getConnection().prepareStatement(sql)) {
            ps.setString(1, id.toString());
            ps.setString(2, message.getSender());
            ps.setString(3, message.getReceiver());
            ps.setString(4, message.getType().name());
            ps.setString(5, message.getContent());
            ps.setString(6, LocalDateTime.now().toString());

            ps.executeUpdate();
            return message;
        } catch (SQLException e) {
            log.error("Error when save message: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
