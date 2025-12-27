package ltm.repository;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ltm.config.DatabaseConnector;
import ltm.entities.Message;
import ltm.entities.Type;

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
                "avatar_id TEXT," +
                "timestamp TEXT" +
                ");";

        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableMsg);
            MessageRepository.log.info("Check/initializr messages success");
        } catch (SQLException e) {
            MessageRepository.log.error("Error when init messages table: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<Message> findConversation(String user1, String user2) {
        List<Message> messages = new ArrayList<>();
        String sql = "SELECT * FROM messages WHERE (sender = ? AND receiver = ?) " +
                "OR (sender = ? AND receiver = ?) ORDER BY timestamp ASC";

        try (Connection conn = this.dataSource.getConnection();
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
            MessageRepository.log.error("Error when find conversation: {}", e.getMessage());
            throw new RuntimeException(e);
        }
        return messages;
    }

    @Override
    public Message save(@NonNull Message message) {
        String sql = "insert into messages(id, sender, receiver, type, content, timestamp) values (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = this.dataSource.getConnection().prepareStatement(sql)) {
            ps.setString(1, message.getId().toString());
            ps.setString(2, message.getSender());
            ps.setString(3, message.getReceiver());
            ps.setString(4, message.getType().name());
            ps.setString(5, message.getContent());
            ps.setString(6, LocalDateTime.now().toString());

            ps.executeUpdate();
            return message;
        } catch (SQLException e) {
            MessageRepository.log.error("Error when save message: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public List<String> findRecentContacts(String myUsername) {
        List<String> contacts = new ArrayList<>();

        // Dùng UNION để tự động loại bỏ các giá trị trùng lặp (DISTINCT)
        String sql = """
                SELECT contact_name FROM (
                    SELECT receiver AS contact_name, MAX(timestamp) as last_time\s
                    FROM messages WHERE sender = ?\s
                    GROUP BY receiver
                   \s
                    UNION
                   \s
                    SELECT sender AS contact_name, MAX(timestamp) as last_time\s
                    FROM messages WHERE receiver = ?\s
                    GROUP BY sender
                )\s
                GROUP BY contact_name\s
                ORDER BY MAX(last_time) DESC;""";

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, myUsername);
            ps.setString(2, myUsername);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                contacts.add(rs.getString(1));
            }
        } catch (SQLException e) {
            MessageRepository.log.error("Error loading contacts: {}", e.getMessage());
            throw new RuntimeException(e);
        }
        return contacts;
    }

    @Override
    public List<Message> getAllFileSent() {
        List<Message> messages = new ArrayList<>();
        String sql = "Select * from messages where TYPE = ?";
        try (PreparedStatement ps = this.dataSource.getConnection().prepareStatement(sql)){
            ps.setString(1, Type.FILE.name());
            var rs = ps.executeQuery();
            while (rs.next()){
                Message message = Message.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .avatarId(rs.getInt("avatar_id"))
                        .sender(rs.getString("sender"))
                        .receiver(rs.getString("receiver"))
                        .type(Type.valueOf(rs.getString("type")))
                        .content(rs.getString("content"))
                        .timestamp(LocalDateTime.parse(rs.getString("timestamp")))
                        .build();
                messages.add(message);
            }
            return messages;
        }catch (SQLException e){
            MessageRepository.log.error("Error loading files: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }


    @Override
    public List<Message> findFileMessages(String myUsername) {
        List<Message> files = new ArrayList<>();

        String sql = """
        SELECT * FROM messages
        WHERE type = 'FILE'
        AND (sender = ? OR receiver = ?)
        ORDER BY timestamp DESC
    """;

        try (Connection conn = this.dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, myUsername);
            ps.setString(2, myUsername);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                files.add(Message.builder()
                        .id(UUID.fromString(rs.getString("id")))
                        .sender(rs.getString("sender"))
                        .receiver(rs.getString("receiver"))
                        .type(Type.FILE)
                        .content(rs.getString("content"))
                        .timestamp(LocalDateTime.parse(rs.getString("timestamp")))
                        .build());
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }

        return files;
    }

}
