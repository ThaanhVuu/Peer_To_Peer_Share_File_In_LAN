package ltm;

import atlantafx.base.theme.PrimerLight;
import io.github.palexdev.materialfx.theming.JavaFXThemes;
import io.github.palexdev.materialfx.theming.MaterialFXStylesheets;
import io.github.palexdev.materialfx.theming.UserAgentBuilder;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import ltm.config.AppConfig;
import ltm.config.MockData;
import org.kordamp.bootstrapfx.BootstrapFX;

import java.util.Objects;

@Slf4j
public class App extends Application {

    public static Scene scene;

    public static void setRoot(String fxml) {
        try{
            Parent root = FXMLLoader.load(Objects.requireNonNull(App.class.getResource(fxml)));
            App.scene.setRoot(root);
        }catch (Exception e){
            App.log.error("Lỗi khi chuyển màn hình");
            //noinspection CallToPrintStackTrace
            e.printStackTrace();
        }
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        FXMLLoader loader = new FXMLLoader(this.getClass().getResource("/sign-in.fxml"));

        App.scene = new Scene(loader.load(), 1000, 600);
        App.scene.getStylesheets().add(BootstrapFX.bootstrapFXStylesheet());
        primaryStage.setTitle("P2P");
        primaryStage.setScene(App.scene);
        primaryStage.centerOnScreen();
        primaryStage.setOnCloseRequest(event -> {
            App.log.info("App is turning off");
            Platform.exit();
            System.exit(0); // <--- QUAN TRỌNG: Lệnh này giết sạch tiến trình ngầm
        });
        primaryStage.show();
        //
    }

    public static void main(String[] args) {
        AppConfig.PORT_TCP = Integer.parseInt(args[0]);
        MockData.username = args[1];
        MockData.password = args[2];
        App.log.info(String.valueOf(AppConfig.PORT_TCP));
        Application.launch(args);
    }
}