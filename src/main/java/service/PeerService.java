package service;

import config.AppConfig;
import entities.Message;
import entities.Peer;
import entities.Type;
import entities.User;
import lombok.Builder;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import repository.IUserRepository;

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
    private final IUserRepository userRepo;
    private final MessageListener messageListener;

    private ServerSocket serverSocket;
    private DatagramSocket datagramSocket;

    @NonFinal
    private final ExecutorService pool = AppConfig.getPool;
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
            IUserRepository userRepo,
            MessageListener messageListener
    ) {
        this.peer = peer;
        this.userRepo = userRepo;
        this.messageListener = messageListener;
    }

    @Override
    public void start() {
        if (this.isRunning.get()) return;
        this.isRunning.set(true);

        this.pool.execute(() -> {
            try {
                // UDP Socket on Port + 1
                this.datagramSocket = new DatagramSocket(this.PORT_UDP);
                this.datagramSocket.setBroadcast(true);

                PeerService.log.info("Discovery Service started: {}:{}:{}",
                        this.peer.getUser().getUsername(),
                        this.peer.getHost(),
                        this.PORT_UDP);

                // Start background threads
                this.pool.execute(this::broadCast);
                this.pool.execute(this::listening);
                this.pool.execute(this::notifyPeersPeriodically);

                // TCP Server Socket on Port
                this.serverSocket = new ServerSocket(this.peer.getPort());
                PeerService.log.info("TCP Chat/File Server started on port: {}", this.peer.getPort());

                while (this.isRunning.get()) {
                    Socket clientSocket = this.serverSocket.accept();
                    this.pool.execute(() -> this.handleIncomingConnection(clientSocket));
                }
            } catch (IOException e) {
                PeerService.log.error("Fatal error in P2P Service: {}", e.getMessage());
                throw new RuntimeException(e);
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
                String msg = String.format("DISCOVER:%s:%s:%d",
                        this.peer.getUser().getUsername(),
                        this.peer.getHost(),
                        this.peer.getPort());

                byte[] data = msg.getBytes();
                InetAddress address = InetAddress.getByName("255.255.255.255");
                DatagramPacket packet = new DatagramPacket(data, data.length, address, this.PORT_UDP);

                this.datagramSocket.send(packet);
//                log.info(msg);
                Thread.sleep(AppConfig.TIME_BROADCAST);
            } catch (IOException | InterruptedException e) {
                if (!this.isRunning.get()) {
                    // Nếu isRunning = false nghĩa là ta chủ động Stop -> Không phải lỗi
                    PeerService.log.info("UDP Broadcast stopped.");
                    break;
                }
                PeerService.log.error("Network error during broadcast (retrying): {}", e.getMessage());
                try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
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
                if (msg.startsWith("DISCOVER")) {
                    String[] part = msg.split(":");
                    if (part.length < 4) continue;

                    String remoteUser = part[1];
                    String host = part[2];
                    int port = Integer.parseInt(part[3]);
//                    log.info(remoteUser);
                    if (!remoteUser.equals(this.peer.getUser().getUsername())) {
                        User userEntity = this.userRepo.findByUsername(remoteUser);
                        if (userEntity != null) {
                            Peer foundPeer = Peer.builder()
                                    .user(userEntity)
                                    .host(host)
                                    .port(port)
                                    .build();
                            this.activePeers.put(foundPeer, System.currentTimeMillis());
                        }
                    }
                }
            } catch (IOException e) {
                if (!this.isRunning.get()) {
                    // Nếu isRunning = false nghĩa là ta chủ động Stop -> Không phải lỗi
                    PeerService.log.info("UDP Listener stopped.");
                    break;
                }
                if (PeerService.log.isErrorEnabled()) {
                    PeerService.log.error("Network error during listening (retrying): {}", e.getMessage());
                }
                try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
            }
        }
    }

    @Override
    public void subscribeToPeerUpdates(Consumer<Set<Peer>> listener) {
        this.peerUpdateListener = listener;
    }

    @Override
    public Message send(Peer target, File file) {
        Message message = Message.builder()
                .sender(this.peer.getUser().getUsername())
                .receiver(target.getUser().getUsername())
                .type(Type.FILE)
                .content(file.getAbsolutePath())
                .timestamp(LocalDateTime.now())
                .build();

        this.pool.execute(() -> {
            try (Socket socket = new Socket(target.getHost(), target.getPort());
                 OutputStream os = socket.getOutputStream();
                 DataOutputStream dos = new DataOutputStream(os);
                 FileInputStream fis = new FileInputStream(file)) {

                // Header: 2 = FILE
                os.write(2);

                dos.writeUTF(file.getName());
                dos.writeLong(file.length());
                dos.writeUTF(this.peer.getUser().getUsername());

                byte[] buffer = new byte[AppConfig.CHUNK_FILE];
                int read;
                long totalSent = 0;
                int lastPercent = 0;
                while ((read = fis.read(buffer)) != -1) {
                    dos.write(buffer, 0, read);
                    totalSent+=read;
                    lastPercent = calculateAndPrintProgress(totalSent, file.length(), lastPercent);
                }

                ObjectOutputStream oos = new ObjectOutputStream(os);
                oos.writeObject(message);
                oos.flush();
                oos.close();

                messageListener.onFileSent(message);
            } catch (IOException e) {
                PeerService.log.error("Error sending file to {}: {}", target.getHost(), e.getMessage());
                throw new RuntimeException(e);
            }
        });
        return message;
    }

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

                messageListener.onMessageSent(message);
            } catch (IOException e) {
                PeerService.log.error("Error sending message to {}: {}", target.getHost(), e.getMessage());
                throw new RuntimeException(e);
            }
        });
        return message;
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
            PeerService.log.error("Connection error: {}", e.getMessage());
            try { if (!socket.isClosed()) socket.close(); } catch (IOException ignored) {}
        }
    }

    private void handleIncomingFile(Socket socket) {
        try (Socket s = socket;
             InputStream is = s.getInputStream();
             DataInputStream dis = new DataInputStream(is)) {

            String fileName = dis.readUTF();
            long fileSize = dis.readLong();
            String sender = dis.readUTF();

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
            PeerService.log.info("File received successfully: {} from {}", fileName, sender);

            ObjectInputStream ois = new ObjectInputStream(is);
            Message message = (Message) ois.readObject();
            ois.close();

            messageListener.onFileReceived(message);
        } catch (IOException | ClassNotFoundException e) {
            PeerService.log.error("Error receiving file: {}", e.getMessage());
        }
    }

    private void handleIncomingMessage(Socket socket) {
        try (Socket s = socket;
             // ObjectInputStream phai duoc khoi tao sau khi gui header
             ObjectInputStream ois = new ObjectInputStream(s.getInputStream())) {

            Message message = (Message) ois.readObject();
            PeerService.log.info("Received message from {}: {}", message.getSender(), message.getContent());
            this.messageListener.onMessageReceived(message);
        } catch (IOException | ClassNotFoundException e) {
            PeerService.log.error("Error receiving message: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    @Override
    public void stop() {
        if (!this.isRunning.get()) return; // Nếu chưa chạy thì thôi

        PeerService.log.info("Stopping P2P Service...");
        this.isRunning.set(false); // 1. Gạt cầu dao xuống

        // 2. Đóng Socket TCP để ngắt luồng accept()
        try {
            if (this.serverSocket != null && !this.serverSocket.isClosed()) {
                this.serverSocket.close();
            }
        } catch (IOException e) {
            PeerService.log.error("Error closing TCP socket: {}", e.getMessage());
        }

        // 3. Đóng Socket UDP để ngắt luồng receive()
        try {
            if (this.datagramSocket != null && !this.datagramSocket.isClosed()) {
                this.datagramSocket.close();
            }
        } catch (Exception e) { // DatagramSocket close() ít khi throw IO, nhưng cứ catch cho chắc
            PeerService.log.error("Error closing UDP socket: {}", e.getMessage());
        }

        // 4. Xóa danh sách peer online để reset trạng thái
        this.activePeers.clear();
        PeerService.log.info("P2P Service stopped successfully.");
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
     * @param currentSent Tổng số byte đã gửi tính đến hiện tại
     * @param totalSize Tổng kích thước file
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

    public List<Message> send(Peer target, List<File> files) {
        List<Message> messages = new ArrayList<>();
        for (File file : files) {
            // Gọi lại hàm send đơn lẻ đã có
            Message msg = this.send(target, file);
            messages.add(msg);

            // (Tùy chọn) Thêm độ trễ nhỏ để tránh spam socket quá nhanh nếu máy yếu
            try { Thread.sleep(100); } catch (InterruptedException ignored) {}
        }
        return messages;
    }
}
