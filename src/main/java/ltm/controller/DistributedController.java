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
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import ltm.controller.logic.DistributedFileController;
import ltm.controller.logic.PeerController;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import javafx.event.ActionEvent;
import ltm.entities.FileMetadata;
import ltm.utils.Helper;


@Slf4j
public class DistributedController {

    /* ================= FORMAT ================= */

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm dd/MM");

    /* ================= FXML ================= */

    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterCombo;
    @FXML private ListView<FileItem> fileListView;

    /* ================= DATA ================= */

    private final ObservableList<FileItem> masterData =
            FXCollections.observableArrayList();

    @Setter
    private PeerController controller;

    private DistributedFileController fileController;


    /* ================= INIT ================= */
    @FXML
    private void initialize() {
        this.setupFilter();
        this.setupListView();
        this.setupSearchAndFilter();

        this.fileListView.getSelectionModel()
                .setSelectionMode(SelectionMode.SINGLE);
    }

    public void setFileController(DistributedFileController fileController) {
        this.fileController = fileController;
        this.loadData();
    }

    /* ================= FILTER ================= */

    private void setupFilter() {
        this.filterCombo.getItems().addAll(
                "All",
                "Owned",
                "Shared"
        );
        this.filterCombo.getSelectionModel().selectFirst();
    }

    /* ================= MOCK DATA ================= */
    private void loadData(){
        String myId = this.controller.getCurrentPeer().getUser().getId().toString();
        List<FileMetadata> fileMetadatas = this.fileController.getFilesDistributed(myId);

        List<FileItem> fileItems = fileMetadatas.stream()
                .map(meta -> FileItem.builder()
                        .id(UUID.fromString(meta.getId()))
                        .fileName(meta.getFilename())
                        .owner("unknown")
                        .size(String.format("%.2f", (double) meta.getTotalSize() / (1024 * 1024)) + " mb")
                        .time(LocalDateTime.now())
                        .ownedByMe(meta.getId().equals(this.controller.getCurrentPeer().getUser().getId().toString()))
                        .build())
                .toList();

        this.masterData.setAll(fileItems);
        this.fileListView.setItems(FXCollections.observableArrayList(this.masterData));
    }

    /* ================= LIST VIEW ================= */

    private void setupListView() {

        Image ownerIcon = new Image(
                Objects.requireNonNull(
                        this.getClass().getResource("/themes/15.png")
                ).toExternalForm()
        );

        Image remoteIcon = new Image(
                Objects.requireNonNull(
                        this.getClass().getResource("/themes/14.png")
                ).toExternalForm()
        );

        this.fileListView.setCellFactory(list -> new ListCell<>() {

            @Override
            protected void updateItem(FileItem item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    this.setText(null);
                    this.setGraphic(null);
                    return;
                }

                /* ===== ICON ===== */
                ImageView icon = new ImageView(
                        item.ownedByMe ? ownerIcon : remoteIcon
                );
                icon.setFitWidth(20);
                icon.setFitHeight(20);

                VBox iconBox = new VBox(icon);
                iconBox.setAlignment(Pos.CENTER);
                iconBox.setPrefWidth(42);

                /* ===== FILE NAME ===== */
                Text fileName = new Text(item.fileName);
                fileName.getStyleClass().add("file-name");
                fileName.setWrappingWidth(360);

                Label owner = new Label("owner: " + item.owner);
                owner.getStyleClass().add("file-meta");

                VBox centerBox = new VBox(fileName, owner);
                centerBox.setSpacing(4);
                HBox.setHgrow(centerBox, Priority.ALWAYS);

                /* ===== SIZE + TIME ===== */
                Label size = new Label(item.size);
                size.getStyleClass().add("file-meta");

                Label time = new Label(item.time.format(DistributedController.TIME_FMT));
                time.getStyleClass().add("file-meta");

                VBox rightBox = new VBox(size, time);
                rightBox.setAlignment(Pos.CENTER_RIGHT);
                rightBox.setSpacing(4);
                rightBox.setPrefWidth(120);

                /* ===== ROW ===== */
                HBox row = new HBox(
                        iconBox,
                        centerBox,
                        rightBox
                );
                row.setAlignment(Pos.CENTER_LEFT);
                row.setSpacing(12);
                row.getStyleClass().add("distributed-file-row");

                this.setText(null);           // 🔴 CỰC KỲ QUAN TRỌNG
                this.setGraphic(row);
            }
        });
    }

    /* ================= SEARCH & FILTER ================= */

    private void setupSearchAndFilter() {
        this.searchField.textProperty().addListener((obs, o, n) -> this.applyFilter());
        this.filterCombo.valueProperty().addListener((obs, o, n) -> this.applyFilter());
    }

    private void applyFilter() {

        String keyword =
                this.searchField.getText().toLowerCase(Locale.ROOT);

        String filter =
                this.filterCombo.getValue();

        List<FileItem> filtered =
                this.masterData.stream()
                        .filter(item ->
                                item.fileName.toLowerCase().contains(keyword)
                        )
                        .filter(item -> {
                            if ("Owned".equals(filter)) return item.ownedByMe;
                            if ("Shared".equals(filter)) return !item.ownedByMe;
                            return true;
                        })
                        .collect(Collectors.toList());

        this.fileListView.setItems(
                FXCollections.observableArrayList(filtered)
        );
    }

    /* ================= MODEL ================= */

    static class FileItem {
        UUID id;
        String fileName;
        String owner;
        String size;
        LocalDateTime time;
        boolean ownedByMe;

        @Builder
        FileItem(UUID id,
                String fileName,
                 String owner,
                 String size,
                 LocalDateTime time,
                 boolean ownedByMe) {
            this.id = id;
            this.fileName = fileName;
            this.owner = owner;
            this.size = size;
            this.time = time;
            this.ownedByMe = ownedByMe;
        }
    }
    @FXML
    private void onDownloadClicked(ActionEvent event) {
        FileItem selectedItem = this.fileListView.getSelectionModel().getSelectedItem();
        if(selectedItem == null){
            Helper.showAlert(Alert.AlertType.WARNING, "Please select a file first to download!");
        }

        assert selectedItem != null;
        String fieldId = selectedItem.id.toString();
        DistributedController.log.info("File id : " + fieldId);
        String fileName = selectedItem.fileName;
        DistributedController.log.info("File name : " + fileName);
        File downloadedFile = this.fileController.dowloadFile(fieldId, "distribution_files");
        DistributedController.log.info("path of downloadedFile: " + downloadedFile.getAbsoluteFile());
    }

    @FXML
    private void onDeleteClicked(ActionEvent event) {
        FileItem selectedItem = this.fileListView.getSelectionModel().getSelectedItem();

        if (selectedItem == null) {
            Helper.showAlert(Alert.AlertType.WARNING, "Please select a file to delete.");
            return;
        }

        UUID fileId = selectedItem.id;

        // Xác nhận xóa (Optional)
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, "Delete " + selectedItem.fileName + "?", ButtonType.YES, ButtonType.NO);
        alert.showAndWait();

        if (alert.getResult() == ButtonType.YES) {
            System.out.println("Deleting ID: " + fileId);
            // Gọi logic delete
             this.fileController.deleteFile(fileId.toString(), this.controller.getCurrentPeer().getUser().getId().toString());

            this.masterData.remove(selectedItem);
            this.applyFilter();

            Helper.showAlert(Alert.AlertType.INFORMATION, "Delete file successfully");
        }
    }
}
