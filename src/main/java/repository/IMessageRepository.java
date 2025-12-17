package repository;

import entities.Message;
import lombok.NonNull;

import java.util.List;

public interface IMessageRepository {
    List<Message> findConversation(String user1, String user2);
    Message save(@NonNull Message message);
    void initTable();
}
