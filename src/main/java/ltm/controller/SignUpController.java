package ltm.controller;

import javafx.scene.control.Alert;
import ltm.App;
import ltm.config.DatabaseConnector;
import ltm.config.SqliteConnector;
import ltm.entities.User;
import io.github.palexdev.materialfx.controls.MFXPasswordField;
import io.github.palexdev.materialfx.controls.MFXTextField;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.CacheHint;
import javafx.scene.input.InputEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import lombok.NoArgsConstructor;
import ltm.repository.IUserRepository;
import ltm.repository.UserRepository;
import ltm.service.AuthService;
import ltm.utils.Helper;

import java.io.IOException;
import java.net.URL;

@SuppressWarnings("ALL")
@NoArgsConstructor
public class SignUpController {
    private final Helper helper = new Helper();
    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");

    @FXML private MFXTextField usernameField;
    @FXML private MFXPasswordField passwordField;
    @FXML private MFXPasswordField passwordField2;

    // ===== VIDEO =====
    private static final String VIDEO_PATH = "/images/pinterest-video.mp4";
    private AuthService authService;

    @FXML private StackPane bgContainer;
    @FXML private MediaView bgVideo;

    private MediaPlayer bgPlayer;

    @FXML
    private void initialize() {
        DatabaseConnector dataSource = new SqliteConnector();
        IUserRepository userRepository = new UserRepository(dataSource);
        this.authService = new AuthService(userRepository);
        startOrRestartVideo();
        installVideoLifecycle(); // tự pause/play + cleanup khi chuyển scene
    }

    // ====================== SIGN UP LOGIC (GIỮ NGUYÊN) ======================
    @FXML
    private void handleSignUpBtn(ActionEvent e) {
        String username = usernameField.getText();
        String password = passwordField.getText();

        if (username.isBlank() || username.length() < 6) {
            usernameField.pseudoClassStateChanged(INVALID, true);
            usernameField.setFloatingText("Username must be at least 6 character");
            return;
        } else {
            usernameField.pseudoClassStateChanged(INVALID, false);
            usernameField.setFloatingText("Username");
        }

        if (password.isBlank() || password.length() < 6) {
            passwordField.pseudoClassStateChanged(INVALID, true);
            passwordField.setFloatingText("Password must be at least 6 character");
            return;
        } else {
            passwordField.pseudoClassStateChanged(INVALID, false);
            passwordField.setFloatingText("Password");
        }

        if (!password.equals(passwordField2.getText())) {
            passwordField2.pseudoClassStateChanged(INVALID, true);
            passwordField2.setFloatingText("Password not matched");
            return;
        } else {
            passwordField2.pseudoClassStateChanged(INVALID, false);
            passwordField2.setFloatingText("Password");
        }

        try {
            try {
                User user = authService.signUp(username, password);
                helper.showAlert(Alert.AlertType.INFORMATION, "Sign up successful!");
            }catch (Exception ex){
                Helper.showAlert(Alert.AlertType.ERROR, ex.getMessage());
            }
            cleanupVideo();

            App.setRoot("/sign-in.fxml");
        } catch (Exception ex) {
            helper.showAlert(Alert.AlertType.ERROR, ex.getMessage());
            ex.printStackTrace();
        }
    }

    @FXML
    private void handleSignInClicked(InputEvent e) throws IOException {
        // ✅ QUAN TRỌNG: cleanup trước khi chuyển scene để không kẹt pipeline video
        cleanupVideo();
        App.setRoot("/sign-in.fxml");
    }

    // ====================== VIDEO: START / RESTART ======================
    private void startOrRestartVideo() {
        cleanupVideo(); // dọn sạch nếu còn player cũ

        URL url = getClass().getResource(VIDEO_PATH);
        if (url == null) {
            System.err.println("[SignUp] Missing video: " + VIDEO_PATH);
            return;
        }

        Media media = new Media(url.toExternalForm());
        bgPlayer = new MediaPlayer(media);
        bgPlayer.setMute(true);
        bgPlayer.setCycleCount(MediaPlayer.INDEFINITE);

        // bắt lỗi “im lặng”
        media.setOnError(() -> System.err.println("[SignUp] Media error: " + media.getError()));
        bgPlayer.setOnError(() -> {
            System.err.println("[SignUp] Player error: " + bgPlayer.getError());
            // nếu pipeline bị kẹt -> restart
            Platform.runLater(this::startOrRestartVideo);
        });

        // gắn vào view
        bgVideo.setMediaPlayer(bgPlayer);
        bgVideo.setPreserveRatio(false);
        bgVideo.setSmooth(true);
        bgVideo.setCache(true);
        bgVideo.setCacheHint(CacheHint.SPEED);

        // cover full
        bgVideo.fitWidthProperty().bind(bgContainer.widthProperty());
        bgVideo.fitHeightProperty().bind(bgContainer.heightProperty());

        // bo góc thật cho video (đổi 56/72/80 tùy thích)
        Rectangle clip = new Rectangle();
        clip.setArcWidth(72);
        clip.setArcHeight(72);
        clip.widthProperty().bind(bgContainer.widthProperty());
        clip.heightProperty().bind(bgContainer.heightProperty());
        bgContainer.setClip(clip);

        // play khi ready + có health-check để tránh “đen/đứng”
        bgPlayer.setOnReady(() -> {
            safePlay();
            postPlayHealthCheck();
        });

        // fallback: play sau khi UI attach
        Platform.runLater(() -> {
            safePlay();
            postPlayHealthCheck();
        });
    }

    private void postPlayHealthCheck() {
        PauseTransition pt = new PauseTransition(Duration.millis(250));
        pt.setOnFinished(e -> {
            if (bgPlayer == null) return;
            if (bgPlayer.getStatus() != MediaPlayer.Status.PLAYING) {
                // nếu không vào PLAYING -> restart (cực hữu ích khi chuyển nhiều lần)
                Platform.runLater(this::startOrRestartVideo);
            }
        });
        pt.play();
    }

    private void safePlay() {
        try {
            if (bgPlayer != null) bgPlayer.play();
        } catch (Exception ignored) {}
    }

    private void safePause() {
        try {
            if (bgPlayer != null) bgPlayer.pause();
        } catch (Exception ignored) {}
    }

    // ====================== VIDEO: LIFECYCLE (KHÔNG MẤT VIDEO) ======================
    private void installVideoLifecycle() {
        // Khi window ẩn/hiện -> pause/play lại (tối ưu + ổn định)
        bgContainer.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene == null) return;
            scene.windowProperty().addListener((o, oldW, w) -> {
                if (w == null) return;
                w.showingProperty().addListener((oo, was, isNow) -> {
                    if (isNow) {
                        if (bgPlayer == null) startOrRestartVideo();
                        else {
                            safePlay();
                            postPlayHealthCheck();
                        }
                    } else {
                        safePause();
                    }
                });
            });
        });

        // Khi root bị đổi (node bị remove khỏi scene graph) -> cleanup chuẩn để không kẹt pipeline
        bgContainer.parentProperty().addListener((obs, oldP, newP) -> {
            if (newP == null) cleanupVideo();
        });
    }

    // cleanup chuẩn: unbind -> detach MediaView -> stop -> dispose
    private void cleanupVideo() {
        try {
            if (bgVideo != null) {
                bgVideo.fitWidthProperty().unbind();
                bgVideo.fitHeightProperty().unbind();
                bgVideo.setMediaPlayer(null); // ✅ QUAN TRỌNG
            }
            if (bgPlayer != null) {
                bgPlayer.stop();
                bgPlayer.dispose();
            }
        } catch (Exception ignored) {
        } finally {
            bgPlayer = null;
        }
    }
}
