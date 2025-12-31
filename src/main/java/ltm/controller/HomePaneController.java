package ltm.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.controller.logic.DistributedFileController;
import ltm.controller.logic.PeerController;
import ltm.entities.Message;
import ltm.entities.Peer;
import ltm.entities.Type;
import ltm.utils.Helper;


import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Slf4j
public class HomePaneController {


    /* ================= FXML ================= */
    @FXML
    private HBox activePeerBox;

    @FXML
    private ListView<File> fileListView;

    /* ================= DATA ================= */
    private PeerController controller;
    @Setter
    private DistributedFileController fileController;
    // Danh sách peer online
    private final Set<Peer> onlinePeers = new HashSet<>();


    /* ================= INITIALIZE ================= */
    @FXML
    private void initialize() {
    }

    public void setController(PeerController controller) {
        this.controller = controller;
        this.controller.subscribeToOnlinePeers(onlines ->
                Platform.runLater(() -> {
                    this.onlinePeers.clear();
                    this.onlinePeers.addAll(onlines);
                    this.updateActivePeers(onlines);
                })
        );
    }

    /* ================= MESSAGE HANDLING ================= */


    private void handleIncomingMessage(Message message) {
        boolean isMyMessage =
                message.getSender().equals(this.controller.getCurrentPeer().getUser().getUsername());

        // Không notify text do chính mình gửi
        if (isMyMessage && message.getType() == Type.TEXT) {
            return;
        }

        String notification;
        if (message.getType() == Type.FILE) {
            notification = isMyMessage
                    ? "File sent to: " + message.getReceiver()
                    : "File received from: " + message.getSender();
        } else {
            notification =
                    "Nem message from " + message.getSender();
        }

        Helper.showAlert(Alert.AlertType.INFORMATION,notification);
    }


    /* ================= ACTIVE PEERS ================= */


    /**
     * Hiển thị peer online:
     * - Avatar (resources/avatar/{avatarId}.png)
     * - Username dưới avatar
     */
    private void updateActivePeers(Set<Peer> peers) {
        this.activePeerBox.getChildren().clear();

        for (Peer peer : peers) {

            // ===== Avatar =====
            String avatarPath = "/avatar/" + peer.getUser().getAvatarId() + ".png";
            Image avatarImage;

            try {
                avatarImage = new Image(
                        Objects.requireNonNull(this.getClass().getResourceAsStream(avatarPath))
                );
            } catch (Exception e) {
                HomePaneController.log.warn("Không load được avatar: {}", avatarPath);
                continue;
            }

            ImageView avatarView = new ImageView(avatarImage);
            avatarView.setFitWidth(52);
            avatarView.setFitHeight(52);
            avatarView.setPreserveRatio(false);

            // CLIP TRÒN (QUAN TRỌNG)
            Circle clip = new Circle(26, 26, 26);
            avatarView.setClip(clip);

            // ===== Avatar Wrapper (VIỀN) =====
            StackPane avatarWrapper = new StackPane(avatarView);
            avatarWrapper.setPadding(new Insets(2));
            avatarWrapper.getStyleClass().add("peer-avatar-wrapper");

            // ===== Username =====
            Label usernameLabel = new Label(peer.getUser().getUsername());
            usernameLabel.getStyleClass().add("peer-name");

            // ===== Peer Box =====
            VBox peerBox = new VBox(6);
            peerBox.setAlignment(Pos.CENTER);
            peerBox.setStyle("-fx-cursor: hand;");

            peerBox.getChildren().addAll(avatarWrapper, usernameLabel);

            peerBox.setOnMouseClicked(e -> {
                MainController main = MainController.getInstance();
                if (main != null) {
                    main.showChatPane(peer.getUser().getUsername());
                }
            });

            this.activePeerBox.getChildren().add(peerBox);
        }
    }




    /* ================= FILE ACTIONS ================= */


    @FXML
    private void onAddFiles() {

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Choose files");

        Stage stage =
                (Stage) this.activePeerBox.getScene().getWindow();

        List<File> selectedFiles =
                fileChooser.showOpenMultipleDialog(stage);

        if (selectedFiles != null && !selectedFiles.isEmpty()) {
            this.fileListView.getItems().addAll(selectedFiles);
        }
    }


    @FXML
    private void onDeleteFile() {


        File selected =
                this.fileListView.getSelectionModel().getSelectedItem();


        if (selected != null) {
            this.fileListView.getItems().remove(selected);
        } else {
            Helper.showAlert(Alert.AlertType.WARNING,"Vui lòng chọn file để xóa!");
        }
    }


    /* ================= SEND FILE FLOW ================= */


    @FXML
    private void onSendAll() {
        if (this.fileListView.getItems().isEmpty()) {
            Helper.showAlert(Alert.AlertType.WARNING, "Please choose the file first!");
            return;
        }
        this.showPeerSelectionDialog();
    }


    private void showPeerSelectionDialog() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    this.getClass().getResource("/view/PeerSelectDialog.fxml")
            );


            VBox content = loader.load();

            PeerSelectDialogController dialogController =
                    loader.getController();
            dialogController.setPeers(this.onlinePeers);

            Dialog<List<Peer>> dialog = new Dialog<>();
            dialog.setTitle("Select receivers");
            dialog.getDialogPane().setPrefWidth(420);

            dialog.getDialogPane().setContent(content);

            dialog.getDialogPane().getStylesheets().addAll(
                    Objects.requireNonNull(this.getClass().getResource("/css/home.css")).toExternalForm(),
                    Objects.requireNonNull(this.getClass().getResource("/css/peer-dialog.css")).toExternalForm()
            );

            ButtonType sendButton =
                    new ButtonType("Send", ButtonBar.ButtonData.OK_DONE);

            dialog.getDialogPane()
                    .getButtonTypes()
                    .addAll(sendButton, ButtonType.CANCEL);

            dialog.setResultConverter(button -> {
                if (button == sendButton) {
                    return dialogController.getSelectedPeers();
                }
                return null;
            });

            dialog.showAndWait().ifPresent(selectedPeers -> {
                if (selectedPeers.isEmpty()) {
                    Helper.showAlert(Alert.AlertType.WARNING, "Please choose receiver!");
                    return;
                }

                this.controller.sendFiles(
                        selectedPeers,
                        this.fileListView.getItems()
                );

                String myName = this.controller.getCurrentPeer().getUser().getId().toString();
                for(Peer p : selectedPeers){
                    for(File f : this.fileListView.getItems()){
                        this.fileController.uploadFile(f, myName);
                        this.fileController.uploadFile(f, p.getUser().getId().toString());
                    }
                }

                //phan tan nhung file minh gui


                this.fileListView.getItems().clear();
            });

        } catch (Exception e) {
            HomePaneController.log.error("Failed to open peer selection dialog", e);
        }
    }
}

