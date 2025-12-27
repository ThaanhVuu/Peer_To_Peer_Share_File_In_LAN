package ltm.controller.logic;

import lombok.Data;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.entities.Message;
import ltm.entities.Peer;
import lombok.Builder;
import ltm.repository.IMessageRepository;
import ltm.service.MessageListener;
import ltm.service.PeerService;

import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@Data
@Slf4j
public class PeerController {
    private final PeerService peerService;
    private final IMessageRepository messageRepo;
    private final Peer currentPeer;
    @Setter
    private Consumer<Message> uiCallback;

    @Setter
    private Runnable peerListCallback;


    @Builder
    public PeerController(
            Peer currentPeer,
            IMessageRepository messageRepo,
            Consumer<Message> uiCallback
    ) {
        this.messageRepo = messageRepo;
        messageRepo.initTable();
        this.currentPeer = currentPeer;
        this.uiCallback = uiCallback != null ? uiCallback : msg -> {};

        // Trong PeerController.java

        MessageListener messageListener = new MessageListener() {
            @Override
            public void onMessageReceived(Message message) {
                // 1. Cố gắng lưu vào DB
                try {
                    messageRepo.save(message);
                } catch (Exception e) {
                    // Nếu lỗi (ví dụ trùng ID) thì log nhẹ, NHƯNG KHÔNG ĐƯỢC DỪNG LẠI
                    // log.warn("Lỗi lưu tin nhắn đến: {}", e.getMessage());
                }

                // 2. [QUAN TRỌNG] Cập nhật UI DÙ CÓ LỖI HAY KHÔNG
                // Phải đặt ở ngoài try-catch để đảm bảo code luôn chạy tới đây
                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }

                PeerController.this.notifyPeerListChanged();
            }

            @Override
            public void onMessageSent(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception e) {
                    // log.warn("Lỗi lưu tin nhắn gửi: {}", e.getMessage());
                }

                // Đặt ngoài try-catch
                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }
                PeerController.this.notifyPeerListChanged();
            }

            @Override
            public void onFileSent(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception ignored) {}

                // Đặt ngoài try-catch
                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }
            }

            @Override
            public void onFileReceived(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception ignored) {}

                // Đặt ngoài try-catch
                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }
            }
        };

        this.peerService = PeerService.builder()
                .peer(currentPeer)
                .messageListener(messageListener) // Inject Listener vào Service
                .build();
    }

    public void startService() {
        this.peerService.start();
    }

    public void stopService() {
        this.peerService.stop();
    }

    /**
     * loadMessage cũ trong PeerService
     */
    public List<Message> getChatHistory(String partnerUsername) {
        return this.messageRepo.findConversation(this.currentPeer.getUser().getUsername(), partnerUsername);
    }

    public Message sendMessage(Peer target, String content) {
        // Chỉ gọi Service để gửi, việc lưu DB sẽ do Listener lo
        return this.peerService.send(target, content);
    }

    public List<Message> sendFiles(List<Peer> targets, List<File> files) {
        return this.peerService.send(targets, files);
    }

    // Đăng ký nhận danh sách người đang online
    public void subscribeToOnlinePeers(Consumer<Set<Peer>> callback) {
        this.peerService.subscribeToPeerUpdates(callback);
        callback.accept(this.peerService.getCurrentOnlinePeers());
    }

    public List<String> getRecentContacts() {
        return this.messageRepo.findRecentContacts(this.currentPeer.getUser().getUsername());
    }

    public Set<Peer> getCurrentOnlinePeers() {
        return this.peerService.getCurrentOnlinePeers();
    }

    private void notifyPeerListChanged() {
        if (this.peerListCallback != null) {
            this.peerListCallback.run();
        }
    }

    public List<Message> getFilesSent(){
        return this.messageRepo.getAllFileSent();
    }

    public List<Message> getFileHistory() {
        return this.messageRepo.findFileMessages(
                this.currentPeer.getUser().getUsername()
        );
    }

}