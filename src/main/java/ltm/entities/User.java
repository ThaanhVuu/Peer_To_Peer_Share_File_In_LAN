package ltm.entities;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@AllArgsConstructor @NoArgsConstructor @Builder @Data
public class User {
    @Builder.Default
    private UUID id = UUID.randomUUID();
    private String username;
    private String password;
    @Builder.Default
    private int avatarId = 1;
}
