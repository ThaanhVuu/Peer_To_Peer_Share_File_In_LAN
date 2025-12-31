package ltm.controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import lombok.Builder;
import ltm.controller.logic.PeerController;
import ltm.entities.Message;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class SearchPaneController {

    /* ================= FORMAT ================= */
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm dd/MM");

    /* ================= FXML ================= */
    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<String> filterCombo;
    @FXML
    private ListView<FileItem> fileListView;

    /* ================= DATA ================= */
    private PeerController controller;

    private final ObservableList<FileItem> masterData =
            FXCollections.observableArrayList();

    /* ================= INIT ================= */
    @FXML
    private void initialize() {
        this.setupFilter();
        this.setupListView();
        this.setupSearchAndFilter();
    }

    public void setController(PeerController controller) {
        this.controller = controller;
        this.loadDataFromDB();
    }

    /* ================= LOAD DATA ================= */

    private void loadDataFromDB() {

        List<FileItem> data = this.controller.getFileHistory()
                .stream()
                .map(this::toFileItem)
                .collect(Collectors.toList());

        this.masterData.setAll(data);
        this.fileListView.setItems(FXCollections.observableArrayList(this.masterData));
    }

    private FileItem toFileItem(Message m) {

        // content format: absolutePath:size
        int lastColon = m.getContent().lastIndexOf(":");
        String path = lastColon != -1
                ? m.getContent().substring(0, lastColon)
                : m.getContent();

        String rawSize = lastColon != -1
                ? m.getContent().substring(lastColon + 1)
                : "0";

        boolean sent =
                this.controller.getCurrentPeer()
                        .getUser()
                        .getUsername()
                        .equals(m.getSender());

        File file = new File(path);

        return FileItem.builder()
                .fileName(file.getName())
                .fullPath(path)
                .sent(sent)
                .partner(sent ? m.getReceiver() : m.getSender())
                .size(String.format("%.2f MB", Double.parseDouble(rawSize)))
                .time(m.getTimestamp())
                .exists(file.exists())
                .build();
    }

    /* ================= FILTER ================= */

    private void setupFilter() {
        this.filterCombo.getItems().addAll(
                "All files",
                "Sent files",
                "Received files"
        );
        this.filterCombo.getSelectionModel().selectFirst();
    }

    private void setupSearchAndFilter() {

        this.searchField.textProperty().addListener((obs, o, n) -> this.applyFilter());
        this.filterCombo.valueProperty().addListener((obs, o, n) -> this.applyFilter());
    }

    private void applyFilter() {

        String keyword =
                this.searchField.getText().toLowerCase(Locale.ROOT);

        String filter =
                this.filterCombo.getValue();

        List<FileItem> filtered = this.masterData.stream()
                .filter(item ->
                        item.fileName.toLowerCase().contains(keyword)
                )
                .filter(item -> {
                    if ("Sent files".equals(filter)) return item.sent;
                    if ("Received files".equals(filter)) return !item.sent;
                    return true;
                })
                .collect(Collectors.toList());

        this.fileListView.setItems(
                FXCollections.observableArrayList(filtered)
        );
    }

    /* ================= LIST VIEW ================= */

    private void setupListView() {

        Image sentIcon = new Image(
                Objects.requireNonNull(
                        this.getClass().getResource("/themes/15.png")
                ).toExternalForm()
        );

        Image receivedIcon = new Image(
                Objects.requireNonNull(
                        this.getClass().getResource("/themes/14.png")
                ).toExternalForm()
        );

        this.fileListView.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(FileItem item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    this.setGraphic(null);
                    return;
                }

                // ===== ICON =====
                ImageView icon = new ImageView(
                        item.sent ? sentIcon : receivedIcon
                );
                icon.setFitWidth(20);
                icon.setFitHeight(20);

                VBox iconBox = new VBox(icon);
                iconBox.setAlignment(Pos.CENTER);
                iconBox.setPrefWidth(40);

                // ===== FILE NAME =====
                Text fileName = new Text(item.fileName);
                fileName.setWrappingWidth(360);
                fileName.getStyleClass().add("file-name");

                if (!item.exists) {
                    fileName.setStyle("-fx-fill: #999; -fx-strikethrough: true;");
                }

                Label with = new Label("with " + item.partner);
                with.getStyleClass().add("file-meta");

                VBox center = new VBox(fileName, with);
                center.setSpacing(4);
                HBox.setHgrow(center, Priority.ALWAYS);

                // ===== SIZE + TIME =====
                Label size = new Label(item.size);
                size.getStyleClass().add("file-meta");

                Label time = new Label(
                        item.time.format(SearchPaneController.TIME_FMT)
                );
                time.getStyleClass().add("file-meta");

                VBox right = new VBox(size, time);
                right.setAlignment(Pos.CENTER_RIGHT);
                right.setSpacing(4);
                right.setPrefWidth(120);

                HBox row = new HBox(iconBox, center, right);
                row.setSpacing(12);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("file-row");

                this.setGraphic(row);
            }
        });

        // Double click open file
        this.fileListView.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                FileItem item =
                        this.fileListView.getSelectionModel().getSelectedItem();
                if (item != null && item.exists) {
                    try {
                        java.awt.Desktop.getDesktop()
                                .open(new File(item.fullPath));
                    } catch (Exception ignored) {}
                }
            }
        });
    }

    /* ================= MODEL ================= */

    static class FileItem {
        String fileName;
        String fullPath;
        boolean sent;
        boolean exists;
        String partner;
        String size;
        LocalDateTime time;

        @Builder
        FileItem(String fileName,
                 String fullPath,
                 boolean sent,
                 boolean exists,
                 String partner,
                 String size,
                 LocalDateTime time) {
            this.fileName = fileName;
            this.fullPath = fullPath;
            this.sent = sent;
            this.exists = exists;
            this.partner = partner;
            this.size = size;
            this.time = time;
        }
    }
}
