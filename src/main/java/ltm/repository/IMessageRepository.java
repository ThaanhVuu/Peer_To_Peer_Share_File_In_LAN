package ltm.repository;

import lombok.NonNull;
import ltm.entities.Message;

import java.util.List;

public interface IMessageRepository {
    List<Message> findConversation(String user1, String user2);
    Message save(@NonNull Message message);
    void initTable();

    List<String> findRecentContacts(String myUsername);

    List<Message> getAllFileSent();
    List<Message> findFileMessages(String myUsername);

}
