package controller;

import entities.Message;
import entities.Peer;
import lombok.Builder;
import repository.IMessageRepository;
import repository.IUserRepository;
import service.MessageListener;
import service.PeerService;

import java.util.List;
import java.util.function.Consumer;

@Builder
public class PeerController
{
    private final PeerService peerService;
    private final IMessageRepository messageRepo;
    private final String myUsername;
    private final Consumer<Message> uiCallback;

    public PeerController(Peer peer, IUserRepository userRepo, IMessageRepository messageRepo, String myUsername, Consumer<Message> uiCallback) {
        this.messageRepo = messageRepo;
        this.myUsername = myUsername;
        this.uiCallback = uiCallback;

        MessageListener messageListener = new MessageListener() {
            @Override
            public void onMessageReceived(Message message) {
                messageRepo.save(message); // LƯU VÀO DB
                uiCallback.accept(message); // Báo cho UI hiện lên
            }

            @Override
            public void onMessageSent(Message message) {
                messageRepo.save(message);
                uiCallback.accept(message);
            }

            @Override
            public void onFileSent(Message message) {
                messageRepo.save(message);
            }

            @Override
            public void onFileReceived(Message message) {
                messageRepo.save(message);
            }
        };

        this.peerService = PeerService.builder()
                .peer(peer)
                .userRepo(userRepo)
                .messageListener(messageListener) // Inject Listener vào Service
                .build();
    }

    public List<Message> loadChatHistory(String partnerUsername) {
        System.out.println("Dang tai lich su chat voi: " + partnerUsername);
        return messageRepo.findConversation(myUsername, partnerUsername);
    }

    public void sendMessage(Peer target, String content){
        peerService.send(target, content);

    }


}
