package ltm.controller;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import ltm.entities.Peer;

import java.util.Collection;
import java.util.List;

public class PeerSelectDialogController {

    @FXML
    private ListView<Peer> peerListView;

    @FXML
    private void initialize() {

        this.peerListView.getSelectionModel()
                .setSelectionMode(SelectionMode.MULTIPLE);

        this.peerListView.setCellFactory(listView -> new ListCell<>() {

            private final CheckBox checkBox = new CheckBox();

            @Override
            protected void updateItem(Peer peer, boolean empty) {
                super.updateItem(peer, empty);

                if (empty || peer == null) {
                    this.setGraphic(null);
                } else {
                    this.checkBox.setText(peer.getUser().getUsername());

                    // tránh listener chồng
                    this.checkBox.selectedProperty().unbind();
                    this.checkBox.setSelected(this.isSelected());

                    // checkbox → selection
                    this.checkBox.selectedProperty().addListener((obs, oldV, newV) -> {
                        if (newV) {
                            this.getListView()
                                    .getSelectionModel()
                                    .select(this.getIndex());
                        } else {
                            this.getListView()
                                    .getSelectionModel()
                                    .clearSelection(this.getIndex());
                        }
                    });

                    // selection → checkbox
                    this.selectedProperty().addListener((obs, was, isNow) ->
                            this.checkBox.setSelected(isNow)
                    );

                    this.setGraphic(this.checkBox);
                }
            }
        });
    }

    /* ================= API ================= */

    public void setPeers(Collection<Peer> peers) {
        this.peerListView.getItems().setAll(peers);
    }

    public List<Peer> getSelectedPeers() {
        return this.peerListView.getSelectionModel().getSelectedItems();
    }

    /* ================= BUTTON ACTIONS ================= */

    @FXML
    private void onSelectAll() {
        this.peerListView.getSelectionModel().selectAll();
    }

    @FXML
    private void onClearAll() {
        this.peerListView.getSelectionModel().clearSelection();
    }
}
