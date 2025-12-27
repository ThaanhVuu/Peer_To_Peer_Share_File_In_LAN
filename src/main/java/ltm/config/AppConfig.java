package ltm.config;

import ltm.entities.User;
import lombok.Getter;
import lombok.Setter;
import org.mindrot.jbcrypt.BCrypt;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppConfig {
    public static int TIME_OUT = 9000;
    public static int CHUNK_FILE = 1024 * 32; //chia thanhf 32kb
    public static int TIME_BROADCAST = 1000;
    public static int PORT_TCP = 10105;
    public static int PORT_UDP = 10106;
    public static ExecutorService GET_POOL = Executors.newCachedThreadPool();
    public static int POOL_SIZE = 10;
    @Getter
    @Setter
    public static User user;

    public static String GET_MY_IP() {
        // Mẹo: Kết nối thử đến Google DNS (8.8.8.8)
        // Hệ điều hành sẽ tự chọn Card mạng nào có Internet/LAN để đi ra ngoài
        try (final DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName("8.8.8.8"), 10002);
            return socket.getLocalAddress().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1"; // Fallback
        }
    }

    public static String encode(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    public static boolean matches(String rawPassword, String hashedPassword) {
        if (hashedPassword == null || rawPassword == null) {
            return false;
        }

        return BCrypt.checkpw(rawPassword, hashedPassword);
    }
}
