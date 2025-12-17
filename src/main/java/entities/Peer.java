package entities;

import config.AppConfig;
import lombok.*;

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Data
public class Peer {
    private User user;
    @Builder.Default
    private String host = AppConfig.GET_MY_IP(); // IP Address
    @Builder.Default
    private int port = AppConfig.GET_PORT;
}
