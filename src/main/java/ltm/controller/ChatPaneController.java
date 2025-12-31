package ltm.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.controller.logic.DistributedFileController;
import ltm.controller.logic.PeerController;
import ltm.entities.Message;
import ltm.entities.Peer;
import ltm.entities.Type;
import ltm.utils.ChatMediaPreview;
import ltm.utils.ChatThemeManager;


import java.awt.Desktop;
import java.io.File;
import java.util.*;

@Slf4j
public class ChatPaneController {

    @Setter
    private PeerController controller;
    @Setter
    private DistributedFileController fileController;
    /* ================= UI ================= */
    @FXML
    private SplitPane mainSplit;
    @FXML
    private ScrollPane chatScroll;
    @FXML
    private VBox messageContainer;
    @FXML
    private VBox mediaPreviewBox;
    @FXML
    private TextField messageInput;
    @FXML
    private Label chatName;
    @FXML
    private Label chatStatus;
    // 👉 AVATAR
    @FXML
    private ImageView chatAvatar;
    @FXML
    private VBox infoPane;
    @FXML
    private Button chooseFileBtn;
    @FXML
    private Button sendBtn;
    @FXML private ImageView infoAvatar;
    @FXML private Label infoUsername;
    @FXML private Label infoStatus;

    @FXML private Label messageCount;
    @FXML private Label fileCount;
    @FXML
    private VBox recentFileBox;
    @FXML
    private ScrollPane infoScroll;



    /* ================= STATE ================= */
    private boolean infoVisible = false;
    private final List<File> selectedFiles = new ArrayList<>();
    private Peer currentPeer;
    @SuppressWarnings("MismatchedQueryAndUpdateOfCollection")
    private final List<Peer> peerOnlines = new ArrayList<>();



    /* ================= INIT ================= */
    @FXML
    private void initialize() {
        // Theme mặc định
        ChatThemeManager.applyTheme(6, this.chatScroll);
        // Ẩn info pane lúc đầu
        this.mainSplit.getItems().remove(this.infoScroll);
        // Bo tròn avatar bằng clip
        this.setupAvatarClip();
    }

    private void setupAvatarClip() {
        double size = 40;
        Circle clip = new Circle(size / 2, size / 2, size / 2);
        this.chatAvatar.setFitWidth(size);
        this.chatAvatar.setFitHeight(size);
        this.chatAvatar.setPreserveRatio(true);
        this.chatAvatar.setClip(clip);
    }

    /* ================= ENTRY ================= */

    private void checkAndUpdateStatus(Set<Peer> latestPeers) {
        // Lưu lại list mới nhất
        this.peerOnlines.clear();
        this.peerOnlines.addAll(latestPeers);

        String currentChatName = this.chatName.getText();
        boolean isFound = false;

        for (Peer p : latestPeers) {
            if (currentChatName != null && currentChatName.equals(p.getUser().getUsername())) {
                this.currentPeer = p;
                isFound = true;
                break;
            }
        }

        if (isFound) {
            this.setDisableUI(false);
        } else {
            this.currentPeer = null;
            this.setDisableUI(true);
        }
    }

    /**
     * Được MainController gọi khi click peer
     */
    public void setPeer(String peerName) {

        this.chatName.setText(peerName);
        int themeId = this.controller.getChatTheme(peerName);
        ChatThemeManager.applyTheme(themeId, this.chatScroll);
        Set<Peer> instantList = this.controller.getCurrentOnlinePeers();
        this.checkAndUpdateStatus(instantList);

        this.controller.subscribeToOnlinePeers(updatedList -> Platform.runLater(()
                -> this.checkAndUpdateStatus(updatedList)));

        //nhan tin nhan
        this.controller.setUiCallback(msg -> {
            // Chỉ xử lý tin nhắn đến từ người mình đang chat
            if (msg.getSender().equals(peerName)) {
                if (msg.getType() == Type.TEXT) {
                    this.receiveText(msg.getContent());
                } else {
                    // Parse nội dung file (format: path:size)
                    String content = msg.getContent();
                    //file duoc gui : absolutePath:length -> split by : de tach lay path va size
                    int lastColonIndex = content.lastIndexOf(":");
                    String path = (lastColonIndex != -1) ? content.substring(0, lastColonIndex) : content;
                    File receivedFile = new File(path);

                    if (!receivedFile.exists()) {
                        // Nếu file mất tích -> Hiện thông báo text thay vì crash
                        this.addTextBubble("🚫 File was removed: " + receivedFile.getName(),
                                msg.getReceiver().equals(peerName));
                        return;
                    }
                    ChatMediaPreview.createBubble(
                            receivedFile,   // File nhận được
                            false,          // false = Người khác gửi (nằm bên trái, màu xám)
                            this::openFile  // Truyền hàm mở file vào
                    );


                    this.receiveFile(new File(path));
                }
            }
        });
        // ----------------------------------------------
        // Clear UI
        this.messageContainer.getChildren().clear();
        this.mediaPreviewBox.getChildren().clear();
        this.selectedFiles.clear();

        // Load lịch sử tin nhắn done
        var messages = this.controller.getChatHistory(peerName);
        if (messages == null) {
            messages = new ArrayList<>();
        }
        // them bong bong tin nhan
        for (Message m : messages) {
            boolean myMessage = Objects.equals(m.getSender(), this.controller.getCurrentPeer().getUser().getUsername());
            if(m.getType() == Type.FILE){
                // 2. Lấy đường dẫn file từ nội dung tin nhắn
                // Format lưu trong DB: "C:\Users\Downloads\image.png:10.5" (path:size)
                String content = m.getContent();

                // Tách lấy đường dẫn (bỏ phần size phía sau dấu : cuối cùng)
                int lastColonIndex = content.lastIndexOf(":");
                String path = (lastColonIndex != -1) ? content.substring(0, lastColonIndex) : content;
                String size = (lastColonIndex != -1) ? content.substring(lastColonIndex + 1) : "0";
                File file = new File(path);
                if(!file.exists()){
                    this.addTextBubble("🚫 File was removed: " + file.getName(),
                            m.getReceiver().equals(peerName));
                    continue; //neu file k ton tai, bo qua
                }
                // 3. Tạo bong bóng file
                // Lưu ý: Dùng hàm 'createFileBubble' (hoặc tên hàm bạn đặt trong ChatMediaPreview)
                // Tham số thứ 2 là 'myMessage' (để biết căn trái hay phải)
                HBox bubble = ChatMediaPreview.createBubble(
                        file,
                        myMessage,
                        this::openFile // Hàm mở file
                );

                this.messageContainer.getChildren().add(bubble);
            }else {
                this.addTextBubble(m.getContent(), myMessage);
            }
        }

        // Xử lý Avatar
        int avaId = 1;
        if (!messages.isEmpty()) {
            avaId = messages.getFirst().getAvatarId();
        }
        this.loadAvatar(avaId);

        // Setup tên và trạng thái ban đầu //ten tren header messagepane
        this.chatName.setText(peerName);
        // ===== USER INFO =====
        this.infoUsername.setText(peerName);
        this.infoStatus.setText(
                this.currentPeer != null ? "Online" : "Offline"
        );

// Avatar to
        this.infoAvatar.setImage(this.chatAvatar.getImage());

// ===== CHAT STATISTICS =====
        long msgCount = messages.size();
        long files = messages.stream()
                .filter(m -> m.getType() == Type.FILE)
                .count();

        this.messageCount.setText(String.valueOf(msgCount));
        this.fileCount.setText(String.valueOf(files));

// ===== SHARED FILES =====
        this.loadRecentFiles(peerName);

    }

    private void loadAvatar(int avaId) {
        String path = "/avatar/" + avaId + ".png";
        var imageStream = this.getClass().getResourceAsStream(path);

        if (imageStream != null) {
            this.chatAvatar.setImage(new Image(imageStream));
        } else {
            // Load ảnh mặc định nếu lỗi
            var defaultStream = this.getClass().getResourceAsStream("/avatar/1.png");
            if (defaultStream != null) {
                this.chatAvatar.setImage(new Image(defaultStream));
            }
        }
    }

    /* ================= SEND ================= */
    @FXML
    private void onSendMessage() {

        // ===== TEXT =====
        String text = this.messageInput.getText();
        if (text != null && !text.isBlank()) {
            this.addTextBubble(text, true);
            this.messageInput.clear();
            this.controller.sendMessage(this.currentPeer, text);
        }

        // ===== FILE =====
        for (File file : this.selectedFiles) {
            HBox bubble = ChatMediaPreview.createBubble(file, true, this::openFile);
            this.messageContainer.getChildren().add(bubble);

            // Sau khi UI render → cập nhật size (giả định gửi xong)
            Platform.runLater(() ->
                    ChatMediaPreview.updateProgress(
                            bubble,
                            ChatMediaPreview.readableSize(file.length())
                    )
            );
        }

        // Gửi file (logic cũ, KHÔNG sửa)
        this.controller.sendFiles(
                List.of(this.currentPeer), //gui 1 ng
                this.selectedFiles
        );
        String myName = this.controller.getCurrentPeer().getUser().getId().toString();
        String receiver = this.currentPeer.getUser().getId().toString();
        ChatPaneController.log.info("my id: "+myName + "\n receiverId: " + receiver);
        for(File f : this.selectedFiles){
            this.fileController.uploadFile(f, myName);
            this.fileController.uploadFile(f, receiver);
        }

        this.selectedFiles.clear();
        this.mediaPreviewBox.getChildren().clear();
        this.autoScroll();
    }




    /* ================= RECEIVE (HOOK) ================= */
    public void receiveText(String text) {
        Platform.runLater(() -> this.addTextBubble(text, false));
    }


    public void receiveFile(File file) {
        Platform.runLater(() -> {
            HBox bubble = ChatMediaPreview.createBubble(
                    file,
                    false,
                    this::openFile
            );
            this.messageContainer.getChildren().add(bubble);
            this.autoScroll();
        });
    }


    /* ================= TEXT BUBBLE ================= */
    private void addTextBubble(String text, boolean self) {
        HBox row = new HBox();
        row.setAlignment(self ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 8, 4, 8));
        row.getStyleClass().add("message-row");


        Label bubble = new Label(text);
        bubble.setWrapText(true);
        bubble.setMaxWidth(380);


        bubble.setStyle("""
                    -fx-background-color: %s;
                    -fx-text-fill: %s;
                    -fx-background-radius: 18;
                    -fx-padding: 10 14;
                """.formatted(
                self
                        ? ChatThemeManager.getSelfColor(this.chatScroll)
                        : ChatThemeManager.getOtherColor(this.chatScroll),
                self ? "white" : "black"
        ));


        row.getChildren().add(bubble);
        this.messageContainer.getChildren().add(row);
        this.autoScroll();
    }


    /* ================= FILE PREVIEW ================= */
    @FXML
    private void chooseFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select files");


        List<File> files = chooser.showOpenMultipleDialog(
                this.messageInput.getScene().getWindow()
        );


        if (files == null) return;


        for (File file : files) {
            this.selectedFiles.add(file);
            this.mediaPreviewBox.getChildren().add(this.createPreviewItem(file));
        }
    }


    private HBox createPreviewItem(File file) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(8));
        row.setStyle("""
                    -fx-background-color: #f1f3f5;
                    -fx-background-radius: 12;
                """);


        Label name = new Label(file.getName());
        name.setWrapText(true);
        name.setMaxWidth(260);


        Label size = new Label(this.readableSize(file.length()));
        size.setStyle("-fx-text-fill: #666;");


        VBox info = new VBox(2, name, size);


        Label remove = new Label("✕");
        remove.setStyle("-fx-text-fill: #ff4d4f; -fx-cursor: hand;");
        remove.setOnMouseClicked(e -> {
            this.selectedFiles.remove(file);
            this.mediaPreviewBox.getChildren().remove(row);
        });


        row.getChildren().addAll(info, remove);
        return row;
    }


    /* ================= KEY ================= */
    @FXML
    private void handleKeyPressed(KeyEvent e) {
        if (e.getCode() == KeyCode.ENTER) {
            this.onSendMessage();
            e.consume();
        }
    }


    /* ================= INFO PANE ================= */
    @FXML
    private void toggleInfoPane() {
        if (this.infoVisible) {
            this.mainSplit.getItems().remove(this.infoScroll);
        } else {
            this.mainSplit.getItems().add(this.infoScroll);
            this.mainSplit.setDividerPositions(0.75);
        }
        this.infoVisible = !this.infoVisible;
    }


    /* ================= THEME ================= */
    @FXML
    private void selectTheme1() {
        this.applyTheme(1);
    }

    @FXML
    private void selectTheme2() {
        this.applyTheme(2);
    }

    @FXML
    private void selectTheme3() {
        this.applyTheme(3);
    }

    @FXML
    private void selectTheme4() {
        this.applyTheme(4);
    }

    @FXML
    private void selectTheme5() {
        this.applyTheme(5);
    }

    @FXML
    private void selectTheme6() {
        this.applyTheme(6);
    }

    @FXML
    private void selectTheme7() {
        this.applyTheme(7);
    }


    private void applyTheme(int id) {
        if (this.controller != null && this.chatName.getText() != null) {
            this.controller.updateChatTheme(this.chatName.getText(), id);
        }
        ChatThemeManager.applyTheme(id, this.chatScroll);


        for (Node node : this.messageContainer.getChildren()) {
            if (node instanceof HBox row
                    && !row.getChildren().isEmpty()
                    && row.getChildren().getFirst() instanceof Label bubble) {


                boolean self = row.getAlignment() == Pos.CENTER_RIGHT;


                bubble.setStyle("""
                            -fx-background-color: %s;
                            -fx-text-fill: %s;
                            -fx-background-radius: 18;
                            -fx-padding: 10 14;
                        """.formatted(
                        self
                                ? ChatThemeManager.getSelfColor(this.chatScroll)
                                : ChatThemeManager.getOtherColor(this.chatScroll),
                        self ? "white" : "black"
                ));
            }
        }
    }


    /* ================= UTIL ================= */
    private void autoScroll() {
        Platform.runLater(() -> {
            this.chatScroll.layout();
            this.chatScroll.setVvalue(1.0);
        });
    }


    private void openFile(File file) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file);
            }
        } catch (Exception e) {
            ChatPaneController.log.error("Error when open file(chat): {}", String.valueOf(e));
        }
    }


    private String readableSize(long size) {
        if (size < 1024) return size + " B";
        if (size < 1024 * 1024) return size / 1024 + " KB";
        return size / (1024 * 1024) + " MB";
    }

    private void setDisableUI(boolean bool){
            if(bool){
                this.messageInput.setDisable(true);
                this.chatStatus.setText("Offline");
                this.chooseFileBtn.setDisable(true);
                this.sendBtn.setDisable(true);
            }else {
                this.messageInput.setDisable(false);
                this.chatStatus.setText("Online");
                this.chooseFileBtn.setDisable(false);
                this.sendBtn.setDisable(false);
            }
    }
    private void loadRecentFiles(String peerName) {

        if (this.recentFileBox == null) return;

        this.recentFileBox.getChildren().clear();

        List<Message> recentFiles = this.controller.getFileHistory().stream()
                .filter(m ->
                        m.getType() == Type.FILE &&
                                (m.getSender().equals(peerName)
                                        || m.getReceiver().equals(peerName))
                )
                .sorted(Comparator.comparing(Message::getTimestamp).reversed())
                .limit(5)
                .toList();

        if (recentFiles.isEmpty()) {
            Label empty = new Label("No shared files");
            empty.setStyle("-fx-text-fill: #999;");
            this.recentFileBox.getChildren().add(empty);
            return;
        }

        for (Message m : recentFiles) {
            this.recentFileBox.getChildren().add(
                    this.createMiniFileRow(m)
            );
        }
    }
    private HBox createMiniFileRow(Message m) {

        int lastColon = m.getContent().lastIndexOf(":");
        String path = lastColon != -1
                ? m.getContent().substring(0, lastColon)
                : m.getContent();

        File file = new File(path);

        Label icon = new Label("📄");

        Label name = new Label(file.getName());
        name.setMaxWidth(180);
        name.setStyle("-fx-text-fill: #1976d2;");

        HBox row = new HBox(8, icon, name);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("""
        -fx-padding: 6;
        -fx-background-radius: 6;
        -fx-cursor: hand;
    """);

        if (!file.exists()) {
            name.setStyle("-fx-text-fill: #999; -fx-strikethrough: true;");
        }

        row.setOnMouseClicked(e -> {
            if (file.exists()) {
                try {
                    Desktop.getDesktop().open(file);
                } catch (Exception ignored) {}
            }
        });

        return row;
    }

    @FXML
    private void openSearchPane() {
        MainController.getInstance().showSearchPane();
    }


}

