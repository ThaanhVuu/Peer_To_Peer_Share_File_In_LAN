package ltm.controller.logic;

import lombok.Data;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.entities.Message;
import ltm.entities.Peer;
import lombok.Builder;
import ltm.repository.ChatThemeRepository;
import ltm.repository.IMessageRepository;
import ltm.repository.UserRepository;
import ltm.service.AuthService;
import ltm.service.MessageListener;
import ltm.service.PeerService;

import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Data
@Slf4j
public class PeerController {

    /* ================= CORE ================= */
    private final PeerService peerService;
    private final IMessageRepository messageRepo;
    private UserRepository userRepository; // ⭐ THÊM
    private final Peer currentPeer;
    private final AuthService authService;

//    private UserRepository userRepository;


    /* ================= CALLBACK ================= */
    @Setter
    private Consumer<Message> uiCallback;

    @Setter
    private Runnable peerListCallback;

    private final ChatThemeRepository chatThemeRepo;

    /* ================= CONSTRUCTOR ================= */
    @Builder
    public PeerController(
            Peer currentPeer,
            IMessageRepository messageRepo,
            Consumer<Message> uiCallback,
            UserRepository userRepository, AuthService authService, ChatThemeRepository chatThemeRepo // ⭐ THÊM
    ) {
        this.messageRepo = messageRepo;
        this.authService = authService;
        this.chatThemeRepo = chatThemeRepo;
        this.messageRepo.initTable();

        this.currentPeer = currentPeer;
        this.userRepository = userRepository;
        this.uiCallback = uiCallback != null ? uiCallback : msg -> {};

        /* ================= MESSAGE LISTENER ================= */
        MessageListener messageListener = new MessageListener() {

            @Override
            public void onMessageReceived(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception ignored) {
                }

                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }

                PeerController.this.notifyPeerListChanged();
            }

            @Override
            public void onMessageSent(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception ignored) {
                }

                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }

                PeerController.this.notifyPeerListChanged();
            }

            @Override
            public void onFileSent(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception ignored) {
                }

                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }
            }

            @Override
            public void onFileReceived(Message message) {
                try {
                    messageRepo.save(message);
                } catch (Exception ignored) {
                }

                if (PeerController.this.uiCallback != null) {
                    PeerController.this.uiCallback.accept(message);
                }
            }
        };

        /* ================= PEER SERVICE ================= */
        this.peerService = PeerService.builder()
                .peer(currentPeer)
                .messageListener(messageListener)
                .build();
    }

    /* ================= SERVICE CONTROL ================= */

    public void startService() {
        this.peerService.start();
    }

    public void stopService() {
        this.peerService.stop();
    }

    /* ================= AVATAR UPDATE (⭐ MỚI) ================= */

    /**
     * Được gọi từ ProfilePane khi user đổi avatar
     */
    public void updateAvatar(int avatarId) {

        // 1. Update memory
        this.currentPeer
                .getUser()
                .setAvatarId(avatarId);

        // 2. Update DB
        if (this.userRepository != null) {
            this.userRepository.updateAvatar(
                    this.currentPeer.getUser().getId(),
                    avatarId
            );
        }
        if (this.peerListCallback != null) {
            this.peerListCallback.run();
        }

        // 3. KHÔNG cần broadcast
        // PeerService sẽ tự refresh peer list
    }


    public void setUserRepository(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /* ================= CHAT ================= */

    public List<Message> getChatHistory(String partnerUsername) {
        return this.messageRepo.findConversation(
                this.currentPeer.getUser().getUsername(),
                partnerUsername
        );
    }

    public Message sendMessage(Peer target, String content) {
        return this.peerService.send(target, content);
    }

    public List<Message> sendFiles(List<Peer> targets, List<File> files) {
        return this.peerService.send(targets, files);
    }

    /* ================= ONLINE PEERS ================= */

    public void subscribeToOnlinePeers(Consumer<Set<Peer>> callback) {
        this.peerService.subscribeToPeerUpdates(callback);
        callback.accept(this.peerService.getCurrentOnlinePeers());
    }

    public Set<Peer> getCurrentOnlinePeers() {
        return this.peerService.getCurrentOnlinePeers();
    }

    /* ================= RECENT / FILE ================= */

    public List<String> getRecentContacts() {
        return this.messageRepo.findRecentContacts(
                this.currentPeer.getUser().getUsername()
        );
    }

    public List<Message> getFilesSent() {
        return this.messageRepo.getAllFileSent();
    }

    public List<Message> getFileHistory() {
        return this.messageRepo.findFileMessages(
                this.currentPeer.getUser().getUsername()
        );
    }

    /* ================= INTERNAL ================= */

    private void notifyPeerListChanged() {
        if (this.peerListCallback != null) {
            this.peerListCallback.run();
        }
    }
    public boolean changePassword(String oldPassword, String newPassword) {
        return this.authService.changePassword(
                this.currentPeer.getUser().getId(),
                oldPassword,
                newPassword
        );
    }

    public int getChatTheme(String partnerUsername) {
        String owner = this.currentPeer.getUser().getUsername();
        return this.chatThemeRepo.getThemeId(owner, partnerUsername);
    }

    public void updateChatTheme(String partnerUsername, int themeId) {
        String owner = this.currentPeer.getUser().getUsername();
        this.chatThemeRepo.saveThemeId(owner, partnerUsername, themeId);
    }

}
