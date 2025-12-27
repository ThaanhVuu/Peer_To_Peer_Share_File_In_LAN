package ltm.utils;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.Setter;

public class AlertCus {
    @FXML
    public VBox alertRoot;
    @FXML
    private Label lblTitle;

    @FXML
    private Label lblMessage;

    @Setter
    private Stage stage; // Giữ tham chiếu tới cửa sổ chứa nó

    public void setAlertContent(String title, String message) {
        this.lblTitle.setText(title);
        this.lblMessage.setText(message);
    }

    @FXML
    private void closeAlert() {
        if (this.stage != null) {
            this.stage.close();
        }
    }
}
