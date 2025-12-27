package ltm.entities;

import ltm.config.AppConfig;
import lombok.*;

import java.util.Objects;

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Setter @Getter
public class Peer {
    private User user;
    @Builder.Default
    private String host = AppConfig.GET_MY_IP(); // IP Address
    @Builder.Default
    private int port = AppConfig.PORT_TCP;

    @Builder
    public Peer(User user) {
        this.user = user;
    }

    @Override
    public boolean equals(Object o) {
        if(this == o) return true;
        if(o == null || this.getClass() != o.getClass()) return false;
        Peer p = (Peer) o;
        String username = (this.user != null) ? this.user.getUsername() : null;
        String otherUsername = (p.user != null) ? p.user.getUsername() : null;
        return Objects.equals(username, otherUsername);
    }

    @Override
    public int hashCode() {
        String myUsername = (this.user != null) ? this.user.getUsername() : null;
        return Objects.hash(this.host, myUsername);
    }

    @Override
    public String toString() {
        String uName = (this.user != null) ? this.user.getUsername() : "null";
        // In ra dấu nháy đơn '' để phát hiện nếu có dấu cách thừa, ví dụ 'thanhvu '
        return String.format("Peer{user='%s', host='%s', port=%d, hashCode=%d}",
                uName, this.host, this.port, this.hashCode());
    }
}
