package ltm.service;

import ltm.config.AppConfig;
import ltm.entities.Message;
import ltm.entities.Peer;
import ltm.entities.Type;
import lombok.Builder;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import ltm.entities.User;

import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Service implementation for P2P networking.
 * Handles UDP Discovery (Broadcasting/Listening) and TCP Communication (Chat/File Transfer).
 */
@SuppressWarnings("BusyWait")
@Slf4j
public class PeerService implements IPeerService { // Implement Interface
    private final Peer peer;
//    private final Function<String, User> userResolver;
    private final MessageListener messageListener;

    private ServerSocket serverSocket;
    private DatagramSocket datagramSocket;

    @NonFinal
    private final ExecutorService pool = AppConfig.GET_POOL;
    @NonFinal
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    @NonFinal
    private final Map<Peer, Long> activePeers = new ConcurrentHashMap<>();
    private Consumer<Set<Peer>> peerUpdateListener;
    @NonFinal
    private final int PORT_UDP = AppConfig.PORT_UDP;

    @Builder
    public PeerService(
            Peer peer,
            MessageListener messageListener
    ) {
        this.peer = peer;
        this.messageListener = messageListener;
    }

    @Override
    public void start() {
        if (this.isRunning.get()) return;
        this.isRunning.set(true);

        this.pool.execute(() -> {
            PeerService.log.info("Service start at IP: " + this.peer.getHost());
            // --- PHẦN 1: KHỞI TẠO UDP SOCKET (Discovery) ---
            try {
                this.datagramSocket = new DatagramSocket(null);
                this.datagramSocket.setReuseAddress(true);
                this.datagramSocket.setBroadcast(true);
                this.datagramSocket.bind(new InetSocketAddress(this.PORT_UDP));

                PeerService.log.info("UDP Discovery started OK tại port: {}", this.PORT_UDP);
            } catch (IOException e) {
                PeerService.log.error("LỖI KHỞI TẠO UDP (Port {}): ", this.PORT_UDP, e);
                throw new RuntimeException("UDP Init Failed", e); // Dừng thread nếu UDP hỏng
            }

            // Khởi chạy các luồng nền (Ít khi lỗi nên để ngoài cũng được)
            this.pool.execute(this::broadCast);
            this.pool.execute(this::listening);
            this.pool.execute(this::notifyPeersPeriodically);


            // --- PHẦN 2: KHỞI TẠO TCP SERVER (Chat/File) ---
            try {
                this.serverSocket = new ServerSocket(this.peer.getPort());
                PeerService.log.info("TCP Server started OK tại port: {}", this.peer.getPort());
            } catch (IOException e) {
                PeerService.log.error("LỖI KHỞI TẠO TCP SERVER (Port {}). Cổng này đang bận!", this.peer.getPort(), e);
                throw new RuntimeException("TCP Init Failed", e);
            }


            // --- PHẦN 3: VÒNG LẶP CHẤP NHẬN KẾT NỐI (Accept Loop) ---
            while (this.isRunning.get()) {
                try {
                    // Chờ kết nối đến (Blocking)
                    Socket clientSocket = this.serverSocket.accept();

                    // Có khách -> Xử lý
                    this.pool.execute(() -> this.handleIncomingConnection(clientSocket));

                } catch (IOException e) {
                    if (this.isRunning.get()) {
                        PeerService.log.error("Lỗi khi chấp nhận kết nối khách: ", e);
                    } else {
                        PeerService.log.info("Server Socket đã đóng.");
                    }
                }
            }
        });
    }

    /**
     * UDP Broadcast loop: Announces presence to the network every 3 seconds.
     */
    private void broadCast() {
        while (this.isRunning.get()) {
            try {
                // Format: DISCOVER:USERNAME:HOST:TCP_PORT
                // gui tin nhan -> listening phan giai tin nhan -> set Peer tu tin nhan (port = 10105)
                // -> them vao danh sach onlines
                //gui tin nhan qua UDP voi port this.UPD_PORT
                //Peer phai mang peerPort (10105) vi gui file+message qua port nay
                //Peer tu set Host(ip self) va port(10105) roi nhe
                String msg = String.format("DISCOVER:%s:%d:%d:%s",
                        this.peer.getUser().getUsername(),
                        this.peer.getPort(),
                        this.peer.getUser().getAvatarId(),
                        this.peer.getUser().getId().toString());

                byte[] data = msg.getBytes();
                InetAddress address = InetAddress.getByName("255.255.255.255");
                //gui goi bang UDP, tren cong this.PORT_UDP = 10106
                DatagramPacket packet = new DatagramPacket(data, data.length, address, this.PORT_UDP);
//                PeerService.log.warn("Broadcast: " + msg);
                this.datagramSocket.send(packet);

                Thread.sleep(AppConfig.TIME_BROADCAST);
            } catch (IOException | InterruptedException e) {
                if (!this.isRunning.get()) {
                    // Nếu isRunning = false nghĩa là ta chủ động Stop -> Không phải lỗi
                    PeerService.log.info("UDP Broadcast stopped.");
                    break;
                }
                PeerService.log.error("Network error during broadcast (retrying): ", e);
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    /**
     * UDP Listening loop: Listens for presence announcements from other peers.
     */
    private void listening() {
        byte[] buffer = new byte[1024];
        while (this.isRunning.get()) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                this.datagramSocket.receive(packet);

                String msg = new String(packet.getData(), 0, packet.getLength());
                //phan giai tin nhan nhan tu broad cast
                try{
                    if (msg.startsWith("DISCOVER")) {
                        String[] part = msg.split(":");
                        if (part.length < 4) continue;
                        //part[0] la discover
                        String clientUsername = part[1]; //username
                        int clientPort = Integer.parseInt(part[2]); //port
                        int idAva = Integer.parseInt(part[3]); //ava id in user
                        UUID userId = UUID.fromString(part[4]);
                        String clientHost = packet.getAddress().getHostAddress(); //host ng gui packet
                        //chheck xem phai ban than minh k, neu phai bo qua
//                        if (this.peer.getHost().equals(clientHost) || clientPort == 0) {
//                            continue;
//                        }

                        if(this.peer.getUser().getUsername().equals(clientUsername) || clientPort == 0){
                            continue;
                        }
//
                        //Can user de hien thi username

                        Peer foundedPeer = Peer.builder()
                                .user(User.builder().id(userId).username(clientUsername).avatarId(idAva).build())
                                .host(clientHost)
                                .port(clientPort)
                                .build();

                        this.activePeers.put(foundedPeer, System.currentTimeMillis());
//                        PeerService.log.warn(msg);
                    }
                }catch (Exception e){
                    PeerService.log.error("Skip invalid package: {}", msg, e);
                }
            } catch (IOException e) {
                if (!this.isRunning.get()) {
                    // Nếu isRunning = false nghĩa là ta chủ động Stop -> Không phải lỗi
                    PeerService.log.info("UDP Listener stopped.");
                    break;
                }
                if (PeerService.log.isErrorEnabled()) {
                    PeerService.log.error("Network error during listening (retrying): ", e);
                }
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    @Override
    public void subscribeToPeerUpdates(Consumer<Set<Peer>> listener) {

        this.peerUpdateListener = listener;
        listener.accept(this.getPeersOnline());
    }

    public Message send(Peer target, File file) {
        Message message = Message.builder()
                .sender(this.peer.getUser().getUsername())
                .receiver(target.getUser().getUsername())
                .type(Type.FILE)
                .content(file.getAbsolutePath()+":"+(double)file.length()/(1024*1024))
                .timestamp(LocalDateTime.now())
                .build();

        this.pool.execute(() -> {
//            PeerService.log.warn("Thread gửi file bắt đầu chạy. Đang kết nối tới {}:{}", target.getHost(), target.getPort());
            try (Socket socket = new Socket(target.getHost(), target.getPort());
                 OutputStream os = new BufferedOutputStream(socket.getOutputStream(), AppConfig.CHUNK_FILE);
                 DataOutputStream dos = new DataOutputStream(os);
                 FileInputStream fis = new FileInputStream(file)) {

                // Header: 2 = FILE
                os.write(2);

                dos.writeUTF(file.getName());
                dos.writeLong(file.length());
//                dos.writeUTF(this.peer.getUser().getUsername());

                byte[] buffer = new byte[AppConfig.CHUNK_FILE];
                int read;
                long totalSent = 0;
                int lastPercent = 0;
                while ((read = fis.read(buffer)) != -1) {
                    dos.write(buffer, 0, read);
                    totalSent += read;
                    lastPercent = this.calculateAndPrintProgress(totalSent, file.length(), lastPercent);
                }

                ObjectOutputStream oos = new ObjectOutputStream(os);
                oos.writeObject(message);
                oos.flush();
                oos.close();
//                PeerService.log.info("file sended: {}", file.getAbsoluteFile());
                this.messageListener.onFileSent(message);
            } catch (Exception e) {
                PeerService.log.error("Error sending file to {}: {}", target.getHost(), e.getMessage());
                throw new RuntimeException(e);
            }
        });
        return message;
    }

    @Override
    public Message send(Peer target, String msg) {
        Message message = Message.builder()
                .sender(this.peer.getUser().getUsername())
                .receiver(target.getUser().getUsername())
                .type(Type.TEXT)
                .content(msg)
                .timestamp(LocalDateTime.now())
                .build();

        this.pool.execute(() -> {
            try (Socket socket = new Socket(target.getHost(), target.getPort());
                 OutputStream os = socket.getOutputStream()) {

                // Header: 1 = MESSAGE (Write BEFORE creating ObjectOutputStream)
                os.write(1);
                os.flush();

                ObjectOutputStream oos = new ObjectOutputStream(os);
                oos.writeObject(message);
                oos.flush();
                oos.close();

                this.messageListener.onMessageSent(message);
            } catch (Exception e) {
                PeerService.log.error("Error when sending multicast to {}: ", target.getUser().getUsername(), e);
                throw new RuntimeException(e);
            }
        });
        return message;
    }

    @Override
    public List<Message> send(List<Peer> targets, List<File> files) {
        List<Message> messages = new ArrayList<>();

        if (targets == null || targets.isEmpty()) {
            PeerService.log.warn("Danh sách người nhận rỗng!");
            return messages;
        }

//        PeerService.log.info("Bắt đầu gửi {} file tới {} người dùng...", files.size(), targets.size());

        for (Peer target : targets) {
            // Chạy bất đồng bộ cho từng User để không ai phải chờ ai, send da chay bat dong bo
                try {
                    // Gọi lại hàm gửi nhiều file cho 1 người (đã có sẵn)
                    for (File f : files) {
                        Message message = this.send(target, f);
                        messages.add(message);
                    }

//                    PeerService.log.info("-> Đã đẩy tác vụ gửi tới: {}", target.getUser().getUsername());
                } catch (Exception e) {
                    PeerService.log.error("Lỗi khi gửi multicast tới {}: {}", target.getUser().getUsername(), e.getMessage());
                    throw new RuntimeException(e);
                }
        }
        return messages;
    }

    /**
     * Handles incoming TCP connections.
     * Reads the first byte to determine if it's a Message (1) or File (2).
     */
    private void handleIncomingConnection(Socket socket) {
        try {
            InputStream is = socket.getInputStream();
            int type = is.read(); // Read Header Byte

            if (type == 1) { // MESSAGE
                this.handleIncomingMessage(socket);
            } else if (type == 2) { // FILE
                this.handleIncomingFile(socket);
            } else {
                // Invalid Header -> Close connection immediately
                socket.close();
                PeerService.log.warn("Closed invalid connection from: {}", socket.getInetAddress());
            }
        } catch (IOException e) {
            PeerService.log.error("Connection error: ", e);
            try {
                if (!socket.isClosed()) socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void handleIncomingFile(Socket socket) {
        try (Socket s = socket;
             InputStream is = s.getInputStream();
             DataInputStream dis = new DataInputStream(is)) {

            String fileName = dis.readUTF();
            long fileSize = dis.readLong();
//            String sender = dis.readUTF();

            File dir = new File("received_files");
            if (!dir.exists()) //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            File destFile = new File(dir, System.currentTimeMillis() + "_" + fileName);

            try (FileOutputStream fos = new FileOutputStream(destFile)) {
                byte[] buffer = new byte[AppConfig.CHUNK_FILE];
                int read;
                long remaining = fileSize;
                while (remaining > 0) {
                    int toRead = (int) Math.min(buffer.length, remaining);
                    read = dis.read(buffer, 0, toRead);
                    if (read == -1) break;
                    fos.write(buffer, 0, read);
                    remaining -= read;
                }
            }
//            PeerService.log.info("File received successfully: {} from {}", fileName, sender);

            ObjectInputStream ois = new ObjectInputStream(is);
            Message message = (Message) ois.readObject();
            message.setContent(destFile.getAbsolutePath()+":"+(double)destFile.length()/(1024*1024));
            ois.close();

            this.messageListener.onFileReceived(message);
        } catch (IOException | ClassNotFoundException e) {
            PeerService.log.error("Error receiving file: ", e);
        }
    }

    private void handleIncomingMessage(Socket socket) {
        try (Socket s = socket;
             // ObjectInputStream phai duoc khoi tao sau khi gui header
             ObjectInputStream ois = new ObjectInputStream(s.getInputStream())) {

            Message message = (Message) ois.readObject();
//            PeerService.log.info("Received message from {}: {}", message.getSender(), message.getContent());
            this.messageListener.onMessageReceived(message);
        } catch (IOException | ClassNotFoundException e) {
            PeerService.log.error("Error receiving message: ", e);
            throw new RuntimeException(e);
        }
    }

    @Override
    public void stop() {
        if (!this.isRunning.get()) return; // Nếu chưa chạy thì thôi

        PeerService.log.info("Stopping P2P Service...");
        this.isRunning.set(false); // 1. Gạt cầu dao xuống
        System.exit(0);
    }

    private Set<Peer> getPeersOnline() {
        long now = System.currentTimeMillis();
        this.activePeers.entrySet().removeIf(entry ->
                (now - entry.getValue()) > AppConfig.TIME_OUT
        );
        return new HashSet<>(this.activePeers.keySet());
    }

    private void notifyPeersPeriodically() {
        while (this.isRunning.get()) {
            try {
                // Ngủ 3 giây
                Thread.sleep(3000);

                // Lấy danh sách online
                Set<Peer> onlinePeers = this.getPeersOnline();

                // Nếu Main đã đăng ký lắng nghe, thì gọi hàm của Main
                if (this.peerUpdateListener != null) {
                    this.peerUpdateListener.accept(onlinePeers);
                }

            } catch (InterruptedException e) {
                break;
            }
        }
    }

    /**
     * Tính toán phần trăm và in ra log nếu vượt qua ngưỡng (ví dụ mỗi 10%)
     *
     * @param currentSent       Tổng số byte đã gửi tính đến hiện tại
     * @param totalSize         Tổng kích thước file
     * @param lastLoggedPercent Mốc phần trăm đã log lần trước
     * @return Mốc phần trăm mới (để cập nhật vòng lặp)
     */
    private int calculateAndPrintProgress(long currentSent, long totalSize, int lastLoggedPercent) {
        // Công thức tính phần trăm: (đã gửi * 100) / tổng
        int percent = (int) ((currentSent * 100) / totalSize);

        // Logic: Chỉ in nếu phần trăm hiện tại lớn hơn mốc cũ 10 đơn vị
        if (percent >= lastLoggedPercent + 10) {
            System.out.printf(">>> [Tiến độ] %d%% (%d / %d bytes)\n", percent, currentSent, totalSize);
            return percent; // Trả về mốc mới để cập nhật
        }

        return lastLoggedPercent; // Nếu chưa đủ 10% thì giữ nguyên mốc cũ
    }

    @Override
    public Set<Peer> getCurrentOnlinePeers() {
        return new HashSet<>(this.activePeers.keySet());
    }



}
