package entities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Data
public class Message implements Serializable {
    @Builder.Default
    private UUID id = UUID.randomUUID();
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

