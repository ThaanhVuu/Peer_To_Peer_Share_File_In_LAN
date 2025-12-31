package ltm.controller;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.util.Duration;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.controller.logic.DistributedFileController;
import ltm.controller.logic.PeerController;

import java.net.URL;

@Slf4j
public class qc1 {

    @FXML private StackPane root;
    @FXML private MediaView introView;

    @Setter
    private PeerController controller;
    @Setter
    private DistributedFileController fileController;
    private MediaPlayer player;
    private boolean mediaReady = false;
    private boolean windowShowing = false;
    private boolean started = false;   // tránh play nhiều lần

    @FXML
    private void initialize() {

        URL url = this.getClass().getResource("/images/intro.mp4");
//        qc1.log.info("[QC] video url = {}", url);

        if (url == null) {
            qc1.log.error("[QC] Không tìm thấy video: /images/intro.mp4");
            this.goNext(); // không có video thì vào luôn đăng kí
            return;
        }

        Media media = new Media(url.toExternalForm());
        this.player = new MediaPlayer(media);

        this.introView.setMediaPlayer(this.player);
        this.introView.setPreserveRatio(false);
        this.introView.fitWidthProperty().bind(this.root.widthProperty());
        this.introView.fitHeightProperty().bind(this.root.heightProperty());

        this.player.setMute(true);
        this.player.setCycleCount(1);

        // lỗi -> mới skip
        media.setOnError(() -> {
            qc1.log.error("[QC] Media error: {}", String.valueOf(media.getError()));
            this.skipToNext();
        });
        this.player.setOnError(() -> {
            qc1.log.error("[QC] Player error: {}", String.valueOf(this.player.getError()));
            this.skipToNext();
        });

        // ✅ chỉ next khi kết thúc video
        this.player.setOnEndOfMedia(() -> {
//            qc1.log.info("[QC] end -> register");
            this.cleanup();
            this.goNext();
        });

        // ✅ chỉ play khi READY
        this.player.setOnReady(() -> {
            this.mediaReady = true;
//            qc1.log.info("[QC] READY");
            this.tryPlay();
        });

        // ✅ bắt window showing
        this.root.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene == null) return;

            scene.windowProperty().addListener((o, oldW, w) -> {
                if (w == null) return;

                this.windowShowing = w.isShowing();
                if (this.windowShowing) this.tryPlay();

                w.showingProperty().addListener((oo, was, isNow) -> {
                    this.windowShowing = isNow;
                    if (isNow) {
//                        qc1.log.info("[QC] window showing");
                        this.tryPlay();
                    }
                });
            });
        });

        Platform.runLater(this::tryPlay);
    }

    private void tryPlay() {
        if (this.player == null) return;

        if (!this.windowShowing && this.root.getScene() != null && this.root.getScene().getWindow() != null) {
            this.windowShowing = this.root.getScene().getWindow().isShowing();
        }

        if (!this.mediaReady || !this.windowShowing || this.started) return;

        this.started = true;
        try {
            this.player.seek(Duration.ZERO);
            this.player.play();
//            qc1.log.info("[QC] PLAY -> status = {}", this.player.getStatus());
        } catch (Exception ex) {
            qc1.log.error("Error when try playing intro", ex);
            this.skipToNext();
        }
    }

    // Method public để trigger play video từ bên ngoài (sau khi scene được set)
    public void ensureVideoPlays() {
        Platform.runLater(() -> {
            // Đợi một chút để đảm bảo scene đã được attach đầy đủ
            PauseTransition delay = new PauseTransition(Duration.millis(150));
            delay.setOnFinished(e -> {
                // Cập nhật windowShowing
                if (this.root.getScene() != null && this.root.getScene().getWindow() != null) {
                    this.windowShowing = this.root.getScene().getWindow().isShowing();
                }
                // Thử play lại
                this.started = false; // Reset để có thể play lại
                this.tryPlay();
            });
            delay.play();
        });
    }

    private void skipToNext() {
        this.cleanup();
        this.goNext();
    }

    private void goNext() {
        try {
            FXMLLoader loader = new FXMLLoader(this.getClass().getResource("/MainLayout.fxml"));
            Parent parent = loader.load();
            MainController mainController = loader.getController();
            if (mainController != null) {
                mainController.setController(this.controller, this.fileController);
            }
            this.root.getScene().setRoot(parent);
        } catch (Exception e) {
            qc1.log.error("Error when navigate to MainLayout: ", e);
        }
    }


    private void cleanup() {
        try {
            if (this.introView != null) {
                this.introView.fitWidthProperty().unbind();
                this.introView.fitHeightProperty().unbind();
                this.introView.setMediaPlayer(null);
            }
            if (this.player != null) {
                this.player.stop();
                this.player.dispose();
                this.player = null;
            }
        } catch (Exception ignored) {}
    }
}
