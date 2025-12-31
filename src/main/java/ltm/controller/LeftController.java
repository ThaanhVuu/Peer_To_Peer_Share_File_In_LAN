package ltm.controller;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;
import ltm.controller.logic.PeerController;
import ltm.entities.Peer;
import ltm.entities.User;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class LeftController {

    private ObservableList<String> allPeers = FXCollections.observableArrayList();
    /* ================= USER INFO ================= */
    @FXML private ImageView avatarView;
    @FXML private Label usernameLabel;

    /* ================= SEARCH ================= */
    @FXML private TextField searchField;

    /* ================= PEER LIST ================= */
    @FXML private ListView<String> peerList;

    /* ================= CONTROLLER ================= */
    private PeerController controller;
    private Timeline refreshTimeline;

//    private final List<String> allPeers = new ArrayList<>();

    /* ================= INIT ================= */
    @FXML
    private void initialize() {
        this.clipCircleAvatar(this.avatarView, 17);
        this.setupPeerListCellFactory();
        this.setupSearchListener();
    }

    /* ================= CONTROLLER INJECT ================= */
    public void setController(PeerController controller) {
        this.controller = controller;

        this.initCurrentUser();
        this.reloadPeerList();
        this.registerPeerListCallback();
        this.startAutoRefresh();
    }

    /* ================= CURRENT USER ================= */
    private void initCurrentUser() {
        User user = this.controller.getCurrentPeer().getUser();
        if (user == null) return;

        this.usernameLabel.setText(user.getUsername());
        this.avatarView.setImage(this.loadAvatar(user.getAvatarId()));
    }

    /* ================= PEER LIST ================= */
    private void reloadPeerList() {
        this.updateCurrentUserAvatar();
        this.allPeers.setAll(this.controller.getRecentContacts());
        this.applySearchFilter();
        this.peerList.refresh();
    }

    private void registerPeerListCallback() {
        this.controller.setPeerListCallback(() ->
                Platform.runLater(() -> {
                    this.updateCurrentUserAvatar(); // ⭐ QUAN TRỌNG
                    this.reloadPeerList();
                })
        );
    }

    private void startAutoRefresh() {
        this.refreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(1), e -> this.peerList.refresh())
        );
        this.refreshTimeline.setCycleCount(Timeline.INDEFINITE);
        this.refreshTimeline.play();
    }

    /* ================= SEARCH ================= */
    private void setupSearchListener() {
        this.searchField.textProperty().addListener((obs, oldVal, newVal) ->
                this.applySearchFilter()
        );
    }

    private void applySearchFilter() {
        String keyword = this.searchField.getText();
        if (keyword == null || keyword.isBlank()) {
            this.peerList.getItems().setAll(this.allPeers);
            return;
        }

        String lower = keyword.toLowerCase();
        this.peerList.getItems().setAll(
                this.allPeers.stream()
                        .filter(name -> name.toLowerCase().contains(lower))
                        .toList()
        );
    }

    /* ================= CELL FACTORY ================= */
    private void setupPeerListCellFactory() {
        this.peerList.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(String username, boolean empty) {
                super.updateItem(username, empty);

                if (empty || username == null || LeftController.this.controller == null) {
                    this.setGraphic(null);
                    return;
                }

                boolean isOnline = LeftController.this.isPeerOnline(username);
                int avatarId = LeftController.this.getPeerAvatar(username);

                this.setGraphic(LeftController.this.createPeerCell(username, avatarId, isOnline));
            }
        });
    }

    private boolean isPeerOnline(String username) {
        return this.controller.getCurrentOnlinePeers().stream()
                .anyMatch(p -> p.getUser() != null &&
                        username.equals(p.getUser().getUsername()));
    }

    private int getPeerAvatar(String username) {
        return this.controller.getCurrentOnlinePeers().stream()
                .filter(p -> p.getUser() != null &&
                        username.equals(p.getUser().getUsername()))
                .map(p -> p.getUser().getAvatarId())
                .findFirst()
                .orElse(1);
    }

    /* ================= UI BUILD ================= */
    private HBox createPeerCell(String username, int avatarId, boolean isOnline) {

        // ===== AVATAR IMAGE =====
        ImageView avatar = new ImageView(this.loadAvatar(avatarId));
        avatar.setFitWidth(44);
        avatar.setFitHeight(44);
        avatar.setPreserveRatio(false);

        // CLIP TRÒN (BẮT BUỘC)
        avatar.setClip(new Circle(22, 22, 22));

        // ===== AVATAR WRAPPER (VIỀN) =====
        StackPane avatarWrapper = new StackPane(avatar);
        avatarWrapper.setPadding(new Insets(2));
        avatarWrapper.getStyleClass().add("peer-avatar-wrapper");

        // ===== ONLINE STATUS DOT =====
        Circle statusDot = new Circle(6);
        statusDot.setStroke(Color.WHITE);
        statusDot.setStrokeWidth(2);
        statusDot.setFill(
                isOnline ? Color.web("#39D24A") : Color.web("#9F9F9F")
        );

        // ===== COMBINE AVATAR + STATUS =====
        StackPane avatarPane = new StackPane(avatarWrapper, statusDot);
        StackPane.setAlignment(statusDot, Pos.BOTTOM_RIGHT);

        // ===== USERNAME =====
        Label nameLabel = new Label(username);
        nameLabel.getStyleClass().add("peer-name");

        // ===== ROOT CELL =====
        HBox box = new HBox(12, avatarPane, nameLabel);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getStyleClass().add("peer-cell");

        return box;
    }


    /* ================= UTILS ================= */
    private Image loadAvatar(int avatarId) {
        try {
            return new Image(
                    Objects.requireNonNull(this.getClass().getResourceAsStream("/avatar/" + avatarId + ".png"))
            );
        } catch (Exception e) {
            return new Image(
                    Objects.requireNonNull(this.getClass().getResourceAsStream("/avatar/1.png"))
            );
        }
    }

    private void clipCircleAvatar(ImageView imageView, double radius) {
        imageView.setClip(new Circle(radius, radius, radius));
    }

    /* ================= ACTIONS ================= */
    @FXML
    private void onUserClicked() {
        MainController.getInstance().showProfilePane();
    }

    @FXML
    private void onHomeClicked() {
        MainController.getInstance().showHomePane();
    }

    @FXML
    private void onPeerClicked() {
        String selected = this.peerList.getSelectionModel().getSelectedItem();
        if (selected != null) {
            MainController.getInstance().showChatPane(selected);
        }
    }

    @FXML
    private void onDistributedFileClicked() {
        MainController.getInstance().showDistributedFilePane();
    }

    @FXML
    private void onFileManagementClicked() {
        MainController.getInstance().showSearchPane();
    }

    private void updateCurrentUserAvatar() {
        if (this.controller == null) return;

        User user = this.controller.getCurrentPeer().getUser();
        if (user == null) return;

        this.avatarView.setImage(this.loadAvatar(user.getAvatarId()));
    }

}
