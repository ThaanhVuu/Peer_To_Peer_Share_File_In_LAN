package ltm.controller;

import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import ltm.App;
import ltm.config.DatabaseConnector;
import ltm.config.SqliteConnector;
import ltm.entities.User;
import io.github.palexdev.materialfx.controls.MFXPasswordField;
import io.github.palexdev.materialfx.controls.MFXTextField;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.CacheHint;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.layout.HBox;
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

import java.net.URL;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

@SuppressWarnings("ALL")
@NoArgsConstructor
public class SignUpController {
    private final Helper helper = new Helper();
    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField passwordField2;
    @FXML private HBox mainRow;
    @FXML private StackPane formCard;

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

        // Đảm bảo transforms được reset khi scene được load
        Platform.runLater(() -> {
            this.resetTransforms();
            // Khởi tạo video ngay lập tức để hiện nhanh hơn
            startOrRestartVideo();
            installVideoLifecycle();
        });
    }

    // ====================== SIGN UP LOGIC (GIỮ NGUYÊN) ======================
    @FXML
    private void handleSignUpBtn(ActionEvent e) {
        String username = usernameField.getText();
        String password = passwordField.getText();

        if (username.isBlank() || username.length() < 6) {
            Helper.showAlert(Alert.AlertType.WARNING, "Username must be at least 6 character");
            return;
        }

        if (password.isBlank() || password.length() < 6) {
            Helper.showAlert(Alert.AlertType.WARNING, "Password must be at least 6 character");
            return;
        }

        if (!password.equals(passwordField2.getText())) {
            Helper.showAlert(Alert.AlertType.WARNING, "Password not matched");
            return;
        }

        try {
            try {
                User user = authService.signUp(username, password);
                Helper.showAlert(Alert.AlertType.INFORMATION, "Sign up successful!");

                // Thêm hiệu ứng chuyển về trang đăng nhập
                handleSignInClickedAnimated();
                return;
            }catch (Exception ex){
                Helper.showAlert(Alert.AlertType.ERROR, ex.getMessage());
            }
        } catch (Exception ex) {
            Helper.showAlert(Alert.AlertType.ERROR, ex.getMessage());
            ex.printStackTrace();
        }
    }

    @FXML
    private void handleSignInClickedAnimated() {
        if (mainRow == null || formCard == null || bgContainer == null) {
            cleanupVideo();
            App.setRoot("/sign-in.fxml");
            return;
        }

        // Tạm dừng video và tắt smooth để tránh chập chờn
        if (bgPlayer != null) {
            bgPlayer.pause();
        }
        if (bgVideo != null) {
            bgVideo.setSmooth(false); // Tắt smooth rendering để tránh chập chờn
        }

        // Tắt cache và effects để tối ưu tối đa
        mainRow.setCache(false);
        formCard.setCache(false);
        bgContainer.setCache(false);
        mainRow.setEffect(null);
        formCard.setEffect(null);
        bgContainer.setEffect(null);

        // Easing curve cực mượt - tối ưu cho 60fps
        Interpolator silkySmooth = Interpolator.SPLINE(0.23, 1, 0.32, 1);

        // Form slide mượt mà - giống hiệu ứng từ Sign-In sang Register
        TranslateTransition formSlide = new TranslateTransition(Duration.millis(550), formCard);
        formSlide.setByX(-460);
        formSlide.setInterpolator(silkySmooth);

        // Video slide mượt mà - không quá nhanh để tránh chập chờn
        TranslateTransition videoSlide = new TranslateTransition(Duration.millis(500), bgContainer);
        videoSlide.setByX(460);
        videoSlide.setInterpolator(silkySmooth);

        // Video fade mượt - không quá mạnh
        FadeTransition videoFade = new FadeTransition(Duration.millis(500), bgContainer);
        videoFade.setFromValue(1.0);
        videoFade.setToValue(0.5); // Không fade quá mạnh để tránh flicker
        videoFade.setInterpolator(silkySmooth);

        // Scene fade nhẹ nhàng
        FadeTransition sceneFade = new FadeTransition(Duration.millis(550), mainRow);
        sceneFade.setFromValue(1.0);
        sceneFade.setToValue(0.6); // Fade nhẹ hơn
        sceneFade.setInterpolator(silkySmooth);

        ParallelTransition pt = new ParallelTransition(formSlide, videoSlide, videoFade, sceneFade);

        pt.setOnFinished(ev -> {
            // Bật lại smooth cho video trước khi cleanup
            if (bgVideo != null) {
                bgVideo.setSmooth(true);
            }

            cleanupVideo();
            resetTransforms();
            App.setRoot("/sign-in.fxml");
        });

        pt.play();
    }

    // ====================== VIDEO: START / RESTART ======================
    private void startOrRestartVideo() {
        this.cleanupVideo(); // dọn sạch nếu còn player cũ

        URL url = getClass().getResource(VIDEO_PATH);
        if (url == null) {
            System.err.println("[SignUp] Missing video: " + VIDEO_PATH);
            return;
        }

        Media media = new Media(url.toExternalForm());
        bgPlayer = new MediaPlayer(media);
        bgPlayer.setMute(true);
        bgPlayer.setCycleCount(MediaPlayer.INDEFINITE);

        // bắt lỗi "im lặng"
        media.setOnError(() -> System.err.println("[SignUp] Media error: " + media.getError()));
        bgPlayer.setOnError(() -> {
            System.err.println("[SignUp] Player error: " + bgPlayer.getError());
            // nếu pipeline bị kẹt -> restart
            Platform.runLater(this::startOrRestartVideo);
        });

        // gắn vào view
        bgVideo.setMediaPlayer(bgPlayer);
        bgVideo.setPreserveRatio(false);
        bgVideo.setSmooth(true); // Bật smooth khi khởi tạo

        // cover full
        bgVideo.fitWidthProperty().bind(bgContainer.widthProperty());
        bgVideo.fitHeightProperty().bind(bgContainer.heightProperty());

        // bo góc thật cho video (đổi 56/72/80 tùy thích)
//        Rectangle clip = new Rectangle();
//        clip.setArcWidth(72);
//        clip.setArcHeight(72);
//        clip.widthProperty().bind(bgContainer.widthProperty());
//        clip.heightProperty().bind(bgContainer.heightProperty());
//        bgContainer.setClip(clip);

        // play ngay lập tức để hiện nhanh hơn
        bgPlayer.setOnReady(() -> {
            safePlay();
        });

        // play ngay không cần health check để nhanh hơn
        Platform.runLater(() -> {
            safePlay();
        });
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

    // ====================== NAVIGATION UTILS ======================
    private void ensureLayoutReady() {
        if (mainRow != null) {
            // Force layout calculation
            mainRow.applyCss();
            mainRow.layout();

            // Ensure all children are properly sized
            mainRow.getChildren().forEach(node -> {
                if (node instanceof Parent) {
                    node.applyCss();
                    ((Parent) node).layout();
                }
            });
        }
    }

    private void resetTransforms() {
        if (mainRow != null) {
            mainRow.setOpacity(1.0);
            mainRow.setTranslateX(0);
            mainRow.setTranslateY(0);
            mainRow.setScaleX(1.0);
            mainRow.setScaleY(1.0);
        }
        if (formCard != null) {
            formCard.setTranslateX(0);
            formCard.setTranslateY(0);
            formCard.setScaleX(1.0);
            formCard.setScaleY(1.0);
        }
        if (bgContainer != null) {
            bgContainer.setTranslateX(0);
            bgContainer.setTranslateY(0);
            bgContainer.setScaleX(1.0);
            bgContainer.setScaleY(1.0);
        }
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
                        }
                    } else {
                        safePause();
                    }
                });
            });
        });

        // Khi root bị đổi (node bị remove khỏi scene graph) -> cleanup chuẩn để không kẹt pipeline
        bgContainer.parentProperty().addListener((obs, oldP, newP) -> {
            if (newP == null) this.cleanupVideo();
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