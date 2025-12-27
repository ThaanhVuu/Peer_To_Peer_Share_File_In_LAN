package ltm.controller;

import io.github.cdimascio.dotenv.Dotenv;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.TextField;
import lombok.extern.slf4j.Slf4j;
import ltm.App;
import ltm.config.DatabaseConnector;
import ltm.config.MockData;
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
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import javafx.animation.*;
import javafx.scene.CacheHint;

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
            User user = (this.authService.login(MockData.username, MockData.password));
            Peer p = Peer.builder().user(user).build();
            Helper.showAlert(Alert.AlertType.INFORMATION, "Sign in success");
            PeerController controller = SignInController.getController(p);
            DistributedFileController fileController = SignInController.getDistributedFileController(user);

            FXMLLoader loader = new FXMLLoader(this.getClass().getResource("/qc.fxml"));
            Parent root = loader.load();
            qc1 mainCtrl = loader.getController();

            if (mainCtrl != null) {
                mainCtrl.setController(controller);
                mainCtrl.setFileController(fileController);// 'controller' là biến logic bạn đang có
            }

            this.usernameField.getScene().setRoot(root);
        } catch (Exception e) {
            Helper.showAlert(Alert.AlertType.ERROR, "Something went wrong");
            SignInController.log.error("Error: {}", e.getMessage(), e);
        }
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
        IMessageRepository messageRepository = new MessageRepository(sqliteConnector);
        Consumer<Message> uiCallBack = message -> {
        };

        PeerController controller = new PeerController(p, messageRepository, uiCallBack);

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

        // clip bo góc video (đổi 56/72 tuỳ thích)
        Rectangle clip = new Rectangle();
        clip.setArcWidth(72);
        clip.setArcHeight(72);
        clip.widthProperty().bind(this.bgContainer.widthProperty());
        clip.heightProperty().bind(this.bgContainer.heightProperty());
        this.bgContainer.setClip(clip);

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
        this.mainRow.setDisable(false);

        this.formCard.setCache(true);
        this.formCard.setCacheHint(CacheHint.SPEED);
        this.bgContainer.setCache(true);
        this.bgContainer.setCacheHint(CacheHint.SPEED);

        double dx = (this.mainRow.getWidth() / 2.0) - 45;

        double dxForm = (this.mainRow.getWidth() / 2.0) + 30;
        Interpolator smooth = Interpolator.SPLINE(0.22, 1, 0.36, 1);

        TranslateTransition moveForm = new TranslateTransition(Duration.millis(700), this.formCard);
        moveForm.setByX(dxForm);
        moveForm.setInterpolator(smooth);

        TranslateTransition moveVideo = new TranslateTransition(Duration.millis(700), this.bgContainer);
        moveVideo.setByX(-dx);
        moveVideo.setInterpolator(smooth);

        ParallelTransition pt = new ParallelTransition(moveForm, moveVideo);

        pt.setOnFinished(ev -> {
            this.formCard.setCache(false);
            this.bgContainer.setCache(false);

            // đổi scene: cleanup để không kẹt pipeline
            this.cleanupVideo();

            try {
                App.setRoot("/register.fxml");
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });

        pt.play();
    }
}
