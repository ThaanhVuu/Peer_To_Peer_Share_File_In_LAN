package ltm.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import lombok.extern.slf4j.Slf4j;
import ltm.controller.logic.PeerController;
import ltm.entities.User;

import java.util.Objects;

@Slf4j
public class ProfilePaneController {

    @FXML private BorderPane root;
    @FXML private ImageView currentAvatar;
    @FXML private GridPane avatarGrid;
    @FXML private PasswordField oldPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label passwordMessage;

    private PeerController controller;
    private StackPane selectedAvatarWrapper;

    public void setController(PeerController controller) {
        this.controller = controller;
        this.initProfile();
    }

    private void initProfile() {
        User user = this.controller.getCurrentPeer().getUser();
        ProfilePaneController.log.info(String.valueOf(user));
        this.currentAvatar.setImage(this.loadAvatar(user.getAvatarId()));
        this.currentAvatar.setClip(new Circle(48, 48, 48));

        this.buildAvatarGrid(user.getAvatarId());
    }

    private void buildAvatarGrid(int currentAvatarId) {
        this.avatarGrid.getChildren().clear();

        int col = 0, row = 0;

        for (int id = 1; id <= 10; id++) {
            ImageView img = new ImageView(this.loadAvatar(id));
            img.setFitWidth(36);
            img.setFitHeight(36);
            img.setPreserveRatio(true);

            StackPane wrapper = new StackPane(img);
            wrapper.getStyleClass().add("avatar-item");

            Circle dot = new Circle(5, Color.web("#22c55e"));
            dot.setVisible(false);
            StackPane.setAlignment(dot, Pos.BOTTOM_RIGHT);
            wrapper.getChildren().add(dot);

            if (id == currentAvatarId) {
                wrapper.getStyleClass().add("selected");
                dot.setVisible(true);
                this.selectedAvatarWrapper = wrapper;
            }

            int avatarId = id;
            wrapper.setOnMouseClicked(e -> this.onAvatarSelected(avatarId, wrapper));

            this.avatarGrid.add(wrapper, col++, row);
            if (col == 5) { col = 0; row++; }
        }
    }

    private void onAvatarSelected(int id, StackPane wrapper) {
        if (this.selectedAvatarWrapper != null) {
            this.selectedAvatarWrapper.getStyleClass().remove("selected");
            this.selectedAvatarWrapper.getChildren().stream()
                    .filter(n -> n instanceof Circle)
                    .forEach(n -> n.setVisible(false));
        }

        wrapper.getStyleClass().add("selected");
        wrapper.getChildren().stream()
                .filter(n -> n instanceof Circle)
                .forEach(n -> n.setVisible(true));

        this.selectedAvatarWrapper = wrapper;
        this.controller.updateAvatar(id);
        this.currentAvatar.setImage(this.loadAvatar(id));
    }

    @FXML
    private void onChangePasswordClicked() {
        if (!this.newPasswordField.getText().equals(this.confirmPasswordField.getText())) {
            this.showPasswordMessage("Passwords do not match", false);
            return;
        }

        boolean ok = this.controller.changePassword(
                this.oldPasswordField.getText(),
                this.newPasswordField.getText()
        );

        this.showPasswordMessage(
                ok ? "Password updated successfully" : "Current password is incorrect",
                ok
        );
    }

    private void showPasswordMessage(String text, boolean success) {
        this.passwordMessage.setText(text);
        this.passwordMessage.setStyle(
                success
                        ? "-fx-text-fill: #16a34a;"
                        : "-fx-text-fill: #dc2626;"
        );
    }

    @FXML
    private void onLogoutClicked() {
        this.controller.stopService();
    }

    @FXML
    private void onCloseClicked() {
        MainController.getInstance().showHomePane();
    }

    private Image loadAvatar(int id) {
        return new Image(Objects.requireNonNull(
                this.getClass().getResourceAsStream("/avatar/" + id + ".png")
        ));
    }
}
