package ltm.controller;

import javafx.fxml.FXML;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import ltm.controller.logic.PeerController;
import ltm.entities.User;

public class ProfilePaneController {

    @FXML
    private BorderPane root;

    @FXML
    private ImageView currentAvatar;

    @FXML
    private GridPane avatarGrid;

    private PeerController controller;

    /* ================= INJECT ================= */

    public void setController(PeerController controller) {
        this.controller = controller;
        this.initProfile();
    }

    /* ================= INIT ================= */

    private void initProfile() {
        User user = this.controller.getCurrentPeer().getUser();

        this.currentAvatar.setImage(this.loadAvatar(user.getAvatarId()));
        this.buildAvatarGrid();
    }

    private void buildAvatarGrid() {
        int col = 0, row = 0;

        for (int i = 1; i <= 10; i++) {
            ImageView avatar = new ImageView(this.loadAvatar(i));
            avatar.setFitWidth(48);
            avatar.setFitHeight(48);
            avatar.setPreserveRatio(true);

            int avatarId = i;
            avatar.setOnMouseClicked(e -> this.onAvatarSelected(avatarId));

            this.avatarGrid.add(avatar, col++, row);

            if (col == 5) {
                col = 0;
                row++;
            }
        }
    }

    /* ================= ACTIONS ================= */

    private void onAvatarSelected(int avatarId) {
//        this.controller.updateAvatar(avatarId);
//        this.currentAvatar.setImage(this.loadAvatar(avatarId));
    }

    @FXML
    private void onLogoutClicked() {
//        this.controller.logout();
    }

    @FXML
    private void onCloseClicked() {
        this.root.getScene().setRoot(new BorderPane());
    }

    /* ================= UTILS ================= */

    private Image loadAvatar(int id) {
        return new Image(
                this.getClass().getResourceAsStream("/avatar/" + id + ".png")
        );
    }
}
