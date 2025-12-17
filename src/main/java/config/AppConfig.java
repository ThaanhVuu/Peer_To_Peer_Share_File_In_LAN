package config;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppConfig {
    public static int TIME_OUT = 5000;
    public static int CHUNK_FILE = 1024 * 32; //chia thanhf 32kb
    public static int TIME_BROADCAST = 3000;
    public static int GET_PORT = 10105;
    public static int PORT_UDP = 10106;
    public static ExecutorService getPool = Executors.newCachedThreadPool();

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
}
