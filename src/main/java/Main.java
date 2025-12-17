import config.DatabaseConnector;
import config.SqliteConnector;
import entities.Message;
import entities.Peer;
import entities.User;
import lombok.Builder;
import repository.IMessageRepository;
import repository.IUserRepository;
import repository.MessageRepository;
import repository.UserRepository;
import service.IPeerService;
import service.PeerService;

import java.io.File;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Builder
public class Main {
    private static DatabaseConnector connector = new SqliteConnector();
    private static IUserRepository userRepo = new UserRepository(connector);
    private static IMessageRepository messRepo = new MessageRepository(connector);
    private static Set<Peer> peers = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) throws InterruptedException {
        userRepo.initTable();
        messRepo.initTable();
        Scanner sc = new Scanner(System.in);

        User user = User.builder().username("Vu").password("12345").build();
//        userRepo.save(user);
        Peer peer = Peer.builder().user(user).build();
        IPeerService peerService = PeerService.builder()
                .peer(peer)
                .userRepo(userRepo)
                .messageRepository(messRepo)
                .build();

        peerService.start();

        peerService.subscribeToPeerUpdates(onlinePeers -> {
            peers.clear();
            peers.addAll(onlinePeers);
        });

        Thread.sleep(3000);

        while (true) {
            boolean keepRunning = printChoice(sc, peerService);
            if (!keepRunning) break;
        }
    }

    private static boolean printChoice(Scanner sc, IPeerService peerService) {
        System.out.println("\n================ P2P MENU ================");
        System.out.println("1. Gửi tin nhắn (Chat)");
        System.out.println("2. Gửi file");
        System.out.println("3. Xem lịch sử tin nhắn");
        System.out.println("4. Xem danh sách Online (" + peers.size() + ")");
        System.out.println("0. Thoát");
        System.out.println("==========================================");
        System.out.print(">> Nhập lựa chọn: ");

        int choice;
        try {
            choice = Integer.parseInt(sc.nextLine()); // Dùng nextLine rồi parse để tránh trôi lệnh
        } catch (NumberFormatException e) {
            System.out.println("❌ Vui lòng nhập số!");
            return true;
        }

        switch (choice) {
            case 1: { // Chat
                Peer p = selectPeer(sc); // Chọn người nhận ở đây
                if (p != null) {
                    System.out.print("Nhập nội dung: ");
                    peerService.send(p, sc.nextLine());
                    System.out.println("✅ Đã gửi.");
                }
                break;
            }
            case 2: { // Gửi file
                Peer p = selectPeer(sc);
                if (p != null) {
                    System.out.print("Nhập đường dẫn file: ");
                    File file = new File(sc.nextLine());
                    if (!file.exists()) {
                        System.out.println("❌ File không tồn tại");
                    } else {
                        peerService.send(p, file);
                        System.out.println("✅ Đang gửi file...");
                    }
                }
                break;
            }
            case 3: { // Lịch sử
                Peer p = selectPeer(sc);
                if (p != null) {
                    System.out.println("--- Lịch sử với " + p.getUser().getUsername() + " ---");
                    List<Message> list = peerService.loadMessageOfUserWithUsername(p.getUser().getUsername());
                    for (Message m : list) {
                        System.out.println("[" + m.getTimestamp() + "] " + m.getSender() + ": " + m.getContent());
                    }
                }
                break;
            }
            case 4: { // Xem danh sách
                if (peers.isEmpty()) {
                    System.out.println("⚠️ Chưa có ai online.");
                } else {
                    System.out.println("--- DANH SÁCH ONLINE ---");
                    for (Peer p : peers) {
                        System.out.println("🟢 " + p.getUser().getUsername() + " - " + p.getHost() + ":" + p.getPort());
                    }
                }
                break;
            }
            case 0: {
                System.out.println("Đang tắt...");
                peerService.stop();
                return false; // Báo hiệu để thoát vòng lặp while
            }
            default: {
                System.out.println("❌ Sai lựa chọn.");
                break;
            }
        }
        return true; // Tiếp tục chạy
    }

    // Hàm phụ để chọn Peer, tránh lặp code
    private static Peer selectPeer(Scanner sc) {
        if (peers.isEmpty()) {
            System.out.println("⚠️ Không có ai online để chọn!");
            return null;
        }

        System.out.print("Nhập Username người nhận: ");
        String username = sc.nextLine();

        Peer p = getPeerByUsername(username);
        if (p == null) {
            System.out.println("❌ Không tìm thấy user: " + username);
        }
        return p;
    }

    private static Peer getPeerByUsername(String username) {
        for (Peer p : peers) {
            if (p.getUser().getUsername().equals(username)) {
                return p;
            }
        }
        return null;
    }
}
