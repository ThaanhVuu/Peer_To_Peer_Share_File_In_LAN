package ltm.controller;

import io.github.cdimascio.dotenv.Dotenv;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.TextField;
import lombok.extern.slf4j.Slf4j;
import ltm.App;
import ltm.config.DatabaseConnector;
import ltm.config.PostgreConnector;
import ltm.config.SqliteConnector;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import javafx.util.Duration;
import javafx.animation.*;

import javafx.fxml.FXML;
import ltm.controller.logic.DistributedFileController;
import ltm.controller.logic.PeerController;
import ltm.entities.Message;
import ltm.entities.Peer;
import ltm.entities.User;
import ltm.repository.*;
import ltm.service.AuthService;
import ltm.service.DistributedFileService;
import ltm.service.IDistributedFileService;
import ltm.utils.Helper;
import ltm.utils.AlertCus;
import javafx.stage.Stage;
import javafx.animation.FadeTransition;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;


@Slf4j
@SuppressWarnings("CallToPrintStackTrace")
public class SignInController {
    private AuthService authService;

    @FXML
    private TextField usernameField;

    @FXML
    private TextField passwordField;

    @FXML
    private void initialize() {
        DatabaseConnector dataSource = new SqliteConnector();
        IUserRepository userRp = new UserRepository(dataSource);
        this.authService = new AuthService(userRp);
        this.startOrRestartVideo();   // luôn tạo player
        this.installLifecycleHooks(); // tự cleanup khi rời scene + auto play khi quay lại
    }

    @FXML
    private void handleSignInButton() {
        String username = this.usernameField.getText();
        String password = this.passwordField.getText();

        try {
            if(username.isEmpty() && password.isEmpty()){
                Helper.showAlert(Alert.AlertType.WARNING, "Please enter the credential");
                return;
            }
            User user = (this.authService.login(username, password));
            Peer p = Peer.builder().user(user).build();

            // Chuẩn bị controllers NGAY trong khi hiện alert (background thread)
            // Để khi ấn OK có thể chuyển trang ngay lập tức
            this.prepareControllersAndShowAlert(p, user);

        } catch (Exception e) {
            Helper.showAlert(Alert.AlertType.ERROR, e.getMessage());
            SignInController.log.error("Error: {}", e.getMessage(), e);
        }
    }

    private void prepareControllersAndShowAlert(Peer p, User user) {
        // Chuẩn bị controllers trong background thread NGAY LẬP TỨC
        javafx.concurrent.Task<Void> prepareTask = new javafx.concurrent.Task<Void>() {
            private PeerController controller;
            private DistributedFileController fileController;

            @Override
            protected Void call() throws Exception {
                // Chuẩn bị controllers (có thể tốn thời gian) - chạy trong background
                this.controller = SignInController.getController(p);
                this.fileController = SignInController.getDistributedFileController(user);
                return null;
            }

            @Override
            protected void succeeded() {
                // Load FXML trên JavaFX thread sau khi controllers đã sẵn sàng
                Platform.runLater(() -> {
                    try {
                        FXMLLoader loader = new FXMLLoader(SignInController.class.getResource("/qc.fxml"));
                        Parent qcRoot = loader.load();
                        qc1 mainCtrl = loader.getController();

                        if (mainCtrl != null) {
                            mainCtrl.setController(this.controller);
                            mainCtrl.setFileController(this.fileController);
                        }

                        // Lưu qcRoot và controller để dùng khi alert đóng
                        SignInController.this.preparedQCRoot = qcRoot;
                        SignInController.this.preparedQCController = mainCtrl;
                    } catch (Exception ex) {
                        SignInController.log.error("Error loading QC page: {}", ex.getMessage(), ex);
                    }
                });
            }

            @Override
            protected void failed() {
                Platform.runLater(() -> {
                    SignInController.log.error("Error preparing controllers: {}", this.getException().getMessage(), this.getException());
                });
            }
        };

        // Chạy task trong background thread NGAY
        new Thread(prepareTask).start();

        // Hiện alert ngay lập tức (không đợi controllers)
        this.showSuccessAlert();
    }

    // Lưu qcRoot và controller đã chuẩn bị sẵn
    private volatile Parent preparedQCRoot;
    private volatile qc1 preparedQCController;

    private void showSuccessAlert() {
        try {
            FXMLLoader loader = new FXMLLoader(this.getClass().getResource("/Alert.fxml"));
            Parent alertRoot = loader.load();
            AlertCus alertController = loader.getController();

            Stage alertStage = new Stage();
            alertController.setStage(alertStage);
            alertController.setAlertContent("Notification", "Sign in success");

            alertStage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            alertStage.initStyle(javafx.stage.StageStyle.TRANSPARENT);

            javafx.scene.Scene alertScene = new javafx.scene.Scene(alertRoot);
            alertScene.setFill(javafx.scene.paint.Color.TRANSPARENT);
            alertStage.setScene(alertScene);

            // Lắng nghe sự kiện đóng alert
            alertStage.setOnHidden(e -> {
                // Khi alert đóng, chuyển trang ngay nếu đã chuẩn bị xong
                if (this.preparedQCRoot != null && this.preparedQCController != null) {
                    this.transitionToQC(this.preparedQCRoot, this.preparedQCController);
                } else {
                    // Nếu chưa chuẩn bị xong, đợi một chút rồi thử lại
                    this.waitAndTransition();
                }
            });

            // Hiện alert ngay lập tức (không blocking)
            alertStage.show();
        } catch (Exception e) {
            SignInController.log.error("Error showing alert: {}", e.getMessage(), e);
        }
    }

    private void waitAndTransition() {
        // Đợi tối đa 2 giây để controllers được chuẩn bị
        javafx.concurrent.Task<Void> waitTask = new javafx.concurrent.Task<Void>() {
            @Override
            protected Void call() throws Exception {
                int attempts = 0;
                while (SignInController.this.preparedQCRoot == null && attempts < 400) {
                    Thread.sleep(50); // Đợi 50ms mỗi lần
                    attempts++;
                }
                return null;
            }

            @Override
            protected void succeeded() {
                Platform.runLater(() -> {
                    if (SignInController.this.preparedQCRoot != null && SignInController.this.preparedQCController != null) {
                        SignInController.this.transitionToQC(SignInController.this.preparedQCRoot, SignInController.this.preparedQCController);
                    } else {
                        Helper.showAlert(Alert.AlertType.ERROR, "Something went wrong");
                    }
                });
            }
        };
        new Thread(waitTask).start();
    }


    private void transitionToQC(Parent qcRoot, qc1 qcController) {
        if (this.mainRow == null) {
            // Fallback nếu không có mainRow
            this.usernameField.getScene().setRoot(qcRoot);
            // Đảm bảo video qc chạy
            if (qcController != null) {
                qcController.ensureVideoPlays();
            }
            return;
        }

        // Tắt video để tránh lag
        if (this.bgPlayer != null) {
            this.bgPlayer.pause();
        }

        // Fade out trang đăng nhập - giảm thời gian xuống 200ms để nhanh hơn
        FadeTransition fadeOut = new FadeTransition(Duration.millis(200), this.mainRow);
        fadeOut.setFromValue(1.0);
        fadeOut.setToValue(0.0);
        fadeOut.setInterpolator(Interpolator.EASE_OUT);

        fadeOut.setOnFinished(e -> {
            // Set opacity trước khi set root để tránh flash
            qcRoot.setOpacity(0.0);

            // Chuyển root
            this.usernameField.getScene().setRoot(qcRoot);

            // Đảm bảo video qc chạy sau khi set root
            if (qcController != null) {
                qcController.ensureVideoPlays();
            }

            // Fade in trang qc - giảm thời gian xuống 200ms để nhanh hơn
            Platform.runLater(() -> {
                FadeTransition fadeIn = new FadeTransition(Duration.millis(200), qcRoot);
                fadeIn.setFromValue(0.0);
                fadeIn.setToValue(1.0);
                fadeIn.setInterpolator(Interpolator.EASE_IN);
                fadeIn.play();
            });

            // Cleanup video
            this.cleanupVideo();
            this.resetTransforms();
        });

        fadeOut.play();
    }

    private static DistributedFileController getDistributedFileController(User user) {
        List<DatabaseConnector> list = SignInController.initListDataSource();
        DatabaseConnector mainDataSource = list.getFirst();
        FileRepository fileRepository = new FileRepository();
        IDistributedFileService service = new DistributedFileService(mainDataSource, list, fileRepository);

        return new DistributedFileController(service, user);
    }

    private static PeerController getController(Peer p) {
        DatabaseConnector sqliteConnector = new SqliteConnector();


        IMessageRepository messageRepository =
                new MessageRepository(sqliteConnector);

        UserRepository userRepository =
                new UserRepository(sqliteConnector);

        AuthService authService = new AuthService(userRepository);
        ChatThemeRepository chatThemeRepository =
                new ChatThemeRepository(sqliteConnector);
        Consumer<Message> uiCallBack = message -> {};

        PeerController controller = new PeerController(
                p,
                messageRepository,
                uiCallBack,
                userRepository,
                authService,// ⭐ THAM SỐ THỨ 4
                chatThemeRepository
        );

        controller.startService();
        return controller;
    }



    private static List<DatabaseConnector> initListDataSource() {
        List<DatabaseConnector> list = new ArrayList<>();
        Dotenv dotenv = Dotenv.configure()
                .ignoreIfMissing()
                .load();

        String dbUser = dotenv.get("DB_USER");
        String dbPass = dotenv.get("DB_PASSWORD");
        String urlMain = dotenv.get("DB_URL_MAIN");
        String urlLearning = dotenv.get("DB_URL_LEARNING");

        if (dbUser == null || dbPass == null || urlMain == null) {
            throw new RuntimeException("Missing database configuration in .env file");
        }

        DatabaseConnector mainDataSource = new PostgreConnector(urlMain, dbUser, dbPass);
        DatabaseConnector dataSource1 = new PostgreConnector(urlLearning, dbUser, dbPass);

        list.add(mainDataSource);
        list.add(dataSource1);
        return list;
    }

    // ===== ADD: UI refs for animation + video =====
    // ===== ADD: UI refs for animation + video =====
    @FXML
    private HBox mainRow;
    @FXML
    private StackPane formCard;

    @FXML
    private StackPane bgContainer;
    @FXML
    private MediaView bgVideo;

    private static final String VIDEO_PATH = "/images/pinterest-video.mp4";
    private MediaPlayer bgPlayer;

    private void startOrRestartVideo() {
        this.cleanupVideo(); // dọn sạch nếu còn dư

        URL url = this.getClass().getResource(SignInController.VIDEO_PATH);
        if (url == null) {
            System.err.println("[SignIn] Missing video: " + SignInController.VIDEO_PATH);
            return;
        }

        Media media = new Media(url.toExternalForm());
        this.bgPlayer = new MediaPlayer(media);
        this.bgPlayer.setMute(true);
        this.bgPlayer.setCycleCount(MediaPlayer.INDEFINITE);

        // bắt lỗi codec/pipeline
        media.setOnError(() -> System.err.println("[SignIn] Media error: " + media.getError()));
        this.bgPlayer.setOnError(() -> {
            System.err.println("[SignIn] Player error: " + this.bgPlayer.getError());
            // nếu lỗi thì thử restart (nhiều khi giúp hết đen)
            Platform.runLater(this::startOrRestartVideo);
        });

        this.bgVideo.setMediaPlayer(this.bgPlayer);
        this.bgVideo.setPreserveRatio(false);

        // cover full
        this.bgVideo.fitWidthProperty().bind(this.bgContainer.widthProperty());
        this.bgVideo.fitHeightProperty().bind(this.bgContainer.heightProperty());



        // play chắc chắn
        this.bgPlayer.setOnReady(() -> {
            this.bgPlayer.play();
            this.postPlayHealthCheck(); // nếu vẫn không chạy thì restart
        });

        Platform.runLater(() -> {
            if (this.bgPlayer != null) {
                this.bgPlayer.play();
                this.postPlayHealthCheck();
            }
        });
    }

    private void postPlayHealthCheck() {
        PauseTransition pt = new PauseTransition(Duration.millis(250));
        pt.setOnFinished(e -> {
            if (this.bgPlayer == null) return;
            // nếu vẫn không PLAYING (hay bị đen/stuck) -> restart
            if (this.bgPlayer.getStatus() != MediaPlayer.Status.PLAYING) {
                Platform.runLater(this::startOrRestartVideo);
            }
        });
        pt.play();
    }

    private void installLifecycleHooks() {
        // Khi node bị remove khỏi scene graph (do đổi root) -> cleanup chuẩn
        this.bgContainer.parentProperty().addListener((obs, oldP, newP) -> {
            if (newP == null) this.cleanupVideo();
        });

        // Khi window hide/show -> pause/play lại
        this.bgContainer.sceneProperty().addListener((obs, oldScene, scene) -> {
            if (scene == null) return;
            scene.windowProperty().addListener((o, oldW, w) -> {
                if (w == null) return;
                w.showingProperty().addListener((oo, was, isNow) -> {
                    if (isNow) {
                        if (this.bgPlayer == null) this.startOrRestartVideo();
                        else {
                            this.bgPlayer.play();
                            this.postPlayHealthCheck();
                        }
                    } else {
                        if (this.bgPlayer != null) this.bgPlayer.pause();
                    }
                });
            });
        });
    }

    // cleanup chuẩn: unbind -> detach -> stop -> dispose
    private void cleanupVideo() {
        try {
            if (this.bgVideo != null) {
                this.bgVideo.fitWidthProperty().unbind();
                this.bgVideo.fitHeightProperty().unbind();
                this.bgVideo.setMediaPlayer(null); // QUAN TRỌNG
            }
            if (this.bgPlayer != null) {
                this.bgPlayer.stop();
                this.bgPlayer.dispose();
            }
        } catch (Exception ignored) {
        } finally {
            this.bgPlayer = null;
        }
    }

    // ===== ADD: animated navigation =====
    @FXML
    public void handleSignUpClickedAnimated() {
        if (this.mainRow == null || this.formCard == null || this.bgContainer == null) {
            App.setRoot("/register.fxml");
            return;
        }

        // Tạm dừng video và tắt smooth để tránh chập chờn
        if (this.bgPlayer != null) {
            this.bgPlayer.pause();
        }
        if (this.bgVideo != null) {
            this.bgVideo.setSmooth(false); // Tắt smooth rendering để tránh chập chờn
        }

        // Tắt cache và effects để tối ưu tối đa
        this.mainRow.setCache(false);
        this.formCard.setCache(false);
        this.bgContainer.setCache(false);
        this.mainRow.setEffect(null);
        this.formCard.setEffect(null);
        this.bgContainer.setEffect(null);

        // Easing curve cực mượt - tối ưu cho 60fps
        Interpolator silkySmooth = Interpolator.SPLINE(0.23, 1, 0.32, 1);

        // Form slide mượt mà
        TranslateTransition formSlide = new TranslateTransition(Duration.millis(550), this.formCard);
        formSlide.setByX(460);
        formSlide.setInterpolator(silkySmooth);

        // Video slide mượt mà - không quá nhanh để tránh chập chờn
        TranslateTransition videoSlide = new TranslateTransition(Duration.millis(500), this.bgContainer);
        videoSlide.setByX(-460);
        videoSlide.setInterpolator(silkySmooth);

        // Video fade mượt - không quá mạnh
        FadeTransition videoFade = new FadeTransition(Duration.millis(500), this.bgContainer);
        videoFade.setFromValue(1.0);
        videoFade.setToValue(0.5); // Không fade quá mạnh để tránh flicker
        videoFade.setInterpolator(silkySmooth);

        // Scene fade nhẹ nhàng
        FadeTransition sceneFade = new FadeTransition(Duration.millis(550), this.mainRow);
        sceneFade.setFromValue(1.0);
        sceneFade.setToValue(0.6); // Fade nhẹ hơn
        sceneFade.setInterpolator(silkySmooth);

        ParallelTransition pt = new ParallelTransition(formSlide, videoSlide, videoFade, sceneFade);

        pt.setOnFinished(ev -> {
            // Bật lại smooth cho video trước khi cleanup
            if (this.bgVideo != null) {
                this.bgVideo.setSmooth(true);
            }

            this.cleanupVideo();
            this.resetTransforms();
            App.setRoot("/register.fxml");
        });

        pt.play();
    }
    private void ensureLayoutReady() {
        if (this.mainRow != null) {
            // Force layout calculation
            this.mainRow.applyCss();
            this.mainRow.layout();

            // Ensure all children are properly sized
            this.mainRow.getChildren().forEach(node -> {
                if (node instanceof Parent) {
                    node.applyCss();
                    ((Parent) node).layout();
                }
            });
        }
    }

    private void resetTransforms() {
        if (this.mainRow != null) {
            this.mainRow.setOpacity(1.0);
            this.mainRow.setTranslateX(0);
            this.mainRow.setTranslateY(0);
            this.mainRow.setScaleX(1.0);
            this.mainRow.setScaleY(1.0);
        }
        if (this.formCard != null) {
            this.formCard.setTranslateX(0);
            this.formCard.setTranslateY(0);
            this.formCard.setScaleX(1.0);
            this.formCard.setScaleY(1.0);
        }
        if (this.bgContainer != null) {
            this.bgContainer.setTranslateX(0);
            this.bgContainer.setTranslateY(0);
            this.bgContainer.setScaleX(1.0);
            this.bgContainer.setScaleY(1.0);
        }
    }
}