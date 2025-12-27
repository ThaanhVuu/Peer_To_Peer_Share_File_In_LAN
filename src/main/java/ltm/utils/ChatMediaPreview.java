package ltm.utils;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;

import java.io.File;
import java.util.function.Consumer;

public class ChatMediaPreview {

    /* ================= MEDIA TYPE ================= */
    private enum MediaType {
        IMAGE,
        VIDEO,
        FILE;

        static MediaType fromFile(File file) {
            String name = file.getName().toLowerCase();

            if (name.endsWith(".png") || name.endsWith(".jpg")
                    || name.endsWith(".jpeg") || name.endsWith(".gif")) {
                return MediaType.IMAGE;
            }

            if (name.endsWith(".mp4") || name.endsWith(".avi")
                    || name.endsWith(".mov")) {
                return MediaType.VIDEO;
            }

            return MediaType.FILE;
        }
    }

    /* ================= PUBLIC ================= */
    public static HBox createBubble(
            File file,
            boolean self,
            Consumer<File> openFileAction
    ) {
        return switch (MediaType.fromFile(file)) {
            case IMAGE -> ChatMediaPreview.createImageBubble(file, self, openFileAction);
            case VIDEO -> ChatMediaPreview.createVideoBubble(file, self, openFileAction);
            case FILE -> ChatMediaPreview.createFileBubble(file, self, openFileAction);
        };
    }

    /* ================= IMAGE ================= */
    private static HBox createImageBubble(File file, boolean self, Consumer<File> openFile) {
        HBox row = ChatMediaPreview.baseRow(self);

        VBox box = new VBox();
        box.getStyleClass().addAll("image-bubble", self ? "image-self" : "image-other");
        box.setPadding(new Insets(6));

        ImageView imageView = new ImageView(file.toURI().toString());
        imageView.setFitWidth(260);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        imageView.setOnMouseClicked(e -> openFile.accept(file));

        box.getChildren().add(imageView);
        row.getChildren().add(box);
        return row;
    }

    /* ================= VIDEO ================= */
    private static HBox createVideoBubble(File file, boolean self, Consumer<File> openFile) {
        HBox row = ChatMediaPreview.baseRow(self);

        VBox box = new VBox();
        box.getStyleClass().addAll("video-bubble", self ? "video-self" : "video-other");
        box.setPadding(new Insets(6));

        MediaPlayer player = new MediaPlayer(new Media(file.toURI().toString()));
        MediaView view = new MediaView(player);
        view.setFitWidth(280);
        view.setPreserveRatio(true);

        view.setOnMouseClicked(e -> {
            if (player.getStatus() == MediaPlayer.Status.PLAYING) player.pause();
            else player.play();
        });

        view.setOnMousePressed(e -> {
            if (e.getClickCount() == 2) openFile.accept(file);
        });

        box.getChildren().add(view);
        row.getChildren().add(box);
        return row;
    }

    /* ================= FILE ================= */
    private static HBox createFileBubble(File file, boolean self, Consumer<File> openFile) {
        HBox row = ChatMediaPreview.baseRow(self);

        VBox box = new VBox(6);
        box.getStyleClass().addAll("file-bubble-box", self ? "file-self" : "file-other");
        box.setPadding(new Insets(10));

        Label name = new Label("📎 " + file.getName());
        name.getStyleClass().add("file-name");
        name.setWrapText(true);
        name.setMaxWidth(240);

        // 👉 Progress / Size (ban đầu là Sending...)
        Label progress = new Label(String.format("%.3f", (double) file.length() / (1024 * 1024)) + "MB\n");
        progress.getStyleClass().add("file-progress");

        Label open = new Label("Open");
        open.getStyleClass().add("file-open");
        open.setOnMouseClicked(e -> openFile.accept(file));

        HBox bottom = new HBox(12, progress, open);
        bottom.setAlignment(Pos.CENTER_LEFT);

        box.getChildren().addAll(name, bottom);
        row.getChildren().add(box);
        return row;
    }

    /* ================= UPDATE ================= */
    public static void updateProgress(HBox bubble, String text) {
        bubble.lookupAll(".file-progress").forEach(node -> {
            if (node instanceof Label label) {
                label.setText(text);
            }
        });
    }

    /* ================= BASE ================= */
    private static HBox baseRow(boolean self) {
        HBox row = new HBox();
        row.getStyleClass().addAll("message-row", self ? "self" : "other");
        row.setAlignment(self ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        return row;
    }

    public static String readableSize(long size) {
        if (size < 1024) return size + " B";
        if (size < 1024 * 1024) return size / 1024 + " KB";
        return size / (1024 * 1024) + " MB";
    }
}
