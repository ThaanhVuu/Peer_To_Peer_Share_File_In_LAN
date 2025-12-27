package ltm.utils;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;

@Slf4j
public class Helper {

    // Giữ lại tham số AlertType để set Tiêu đề tự động (tùy chọn)
    public static void showAlert(Alert.AlertType type, String message) {
        try {
            FXMLLoader loader = new FXMLLoader(Helper.class.getResource("/Alert.fxml")); // SỬA ĐƯỜNG DẪN NÀY
            Parent root = loader.load();

            // Lấy controller để truyền dữ liệu
            AlertCus controller = loader.getController();

            // Tạo Stage mới (cửa sổ mới)
            Stage stage = new Stage();
            controller.setStage(stage); // Truyền stage vào controller để nút OK đóng được nó

            // Cấu hình cửa sổ
            stage.initModality(Modality.APPLICATION_MODAL); // Chặn tương tác các cửa sổ khác (QUAN TRỌNG)
            stage.initStyle(StageStyle.TRANSPARENT); // Bỏ thanh tiêu đề mặc định, làm nền trong suốt

            // Set nội dung
            String title = switch (type) {
                case ERROR -> "Error";
                case WARNING -> "Warning";
                case CONFIRMATION -> "Confirm";
                default -> "Notification";
            };
            controller.setAlertContent(title, message);

            // Tạo Scene với nền trong suốt (để bo góc đẹp)
            Scene scene = new Scene(root);
            scene.setFill(Color.TRANSPARENT);

            stage.setScene(scene);
            stage.showAndWait(); // Hiển thị và chờ người dùng bấm OK

        } catch (IOException e) {
            Helper.log.error("Error AlertCus: " + e);
            // Fallback nếu lỗi FXML thì hiện Alert thường
        }
    }
}