package ltm.entities;

import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter @Setter
public class Message implements Serializable {
    @Builder.Default
    private UUID id = UUID.randomUUID();
    @Builder.Default
    private int avatarId = 1;
    private String sender;
    private String receiver;
    private Type type;
    private String content;
    private LocalDateTime timestamp;

    @Override
    public String toString() {
        return "Message{" +
                "id=" + this.id +
                ", sender='" + this.sender + '\'' +
                ", receiver='" + this.receiver + '\'' +
                ", type=" + this.type +
                ", content='" + this.content + '\'' +
                ", timestamp=" + this.timestamp +
                '}';
    }
}

