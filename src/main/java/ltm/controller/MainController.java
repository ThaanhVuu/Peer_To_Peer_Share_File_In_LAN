package ltm.controller;


import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.controller.logic.DistributedFileController;
import ltm.controller.logic.PeerController;

import java.util.Objects;
import java.util.function.Consumer;


@Slf4j
public class MainController {
    /* ================= SINGLETON ================= */
    private static MainController instance;

    public static MainController getInstance() {
        return MainController.instance;
    }

    private PeerController controller; //tiem tu signIn
    private DistributedFileController fileController;
    /* ================= UI ================= */
    @FXML
    private VBox leftPane;

    @FXML
    private StackPane centerPane;

    /* ================= INIT ================= */
    @FXML
    private void initialize() {
        MainController.instance = this;
    }

    public void setController(PeerController controller, DistributedFileController fileController) {
        this.controller = controller;
        this.fileController = fileController;
        // Load giao diện
        try {
            this.loadLeftPane();
            this.showHomePane();
        } catch (Exception e) {
            MainController.log.error("Lỗi khi khởi tạo giao diện con: {}", e.getMessage(), e);
        }
    }

    /* ================= LOAD LEFT ================= */
    private void loadLeftPane() {
        try {
            FXMLLoader loader = new FXMLLoader(this.getClass().getResource("/view/left.fxml"));
            Parent view = loader.load();

            LeftController leftCtrl = loader.getController();

            if (leftCtrl != null && this.controller != null) {
                leftCtrl.setController(this.controller);
            }

            this.leftPane.getChildren().setAll(view);

        } catch (Exception e) {
            MainController.log.error("Error loading LeftPane: {}", e.getMessage(), e);
        }
    }

    /* ================= ROUTER ================= */
    public void showHomePane() {
        try {
            this.loadCenter("/view/homepane.fxml", (HomePaneController h) -> {
                h.setController(this.controller);
                h.setFileController(this.fileController);
            });
        } catch (Exception e) {
            this.printErrorLog("HomePaneController", e);
        }
    }

    public void showChatPane(String peerName) {
        try {
            this.loadCenter("/view/chatpane.fxml", (ChatPaneController c) -> {
                if (this.controller != null) {
                    c.setController(this.controller);
                    c.setFileController(this.fileController);
                }
                c.setPeer(peerName);
            });
        } catch (Exception e) {
            this.printErrorLog("ChatPaneController", e);
        }
    }

    public void showProfilePane() {
        try {
            this.loadCenter("/view/profile-pane.fxml", (ProfilePaneController p) -> {
                p.setController(Objects.requireNonNull(this.controller));
            });
        } catch (Exception e) {
            this.printErrorLog("ProfilePaneController", e);
        }
    }


    /* ================= HELPER ================= */
    private void loadCenter(String fxml) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    this.getClass().getResource(fxml)
            );
            Parent view = loader.load();

            this.centerPane.getChildren().setAll(view);
        } catch (Exception e) {
            MainController.log.error("Error: {}", e.getMessage(), e);
        }
    }

    private <T> void loadCenter(String fxml, Consumer<T> func) throws Exception {
        FXMLLoader loader = new FXMLLoader(
                this.getClass().getResource(fxml)
        );
        Parent view = loader.load();
        T someClass = loader.getController();

        if (func != null && someClass != null) {
            func.accept(someClass);
        }

        this.centerPane.getChildren().setAll(view);
    }

    public void showSearchPane() {
        try {
            this.loadCenter("/view/searchpane.fxml", (SearchPaneController s) -> s.setController(this.controller));
        } catch (Exception e) {
            this.printErrorLog("SearchPaneController", e);
        }
    }

    private void printErrorLog(String log, Exception e) {
        MainController.log.error("Error when injecting controller from MainController to {}", log, e);
    }

    public void showDistributedFilePane() {
        try {
            this.loadCenter("/view/distributed.fxml", (DistributedController d) -> {
                d.setController(this.controller);
                d.setFileController(this.fileController);
            });
        } catch (Exception e) {
            this.printErrorLog("DistributedFilePaneController", e);
        }
    }

}



