package com.p2p.controller;

import com.p2p.db.Database;
import com.p2p.model.Message;
import com.p2p.model.Peer;
import com.p2p.service.MessageService;
import com.p2p.service.PeerDiscoveryService;
import com.p2p.service.VoiceCallService;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

public class MainController {

    @FXML private ListView<Peer> peerListView;
    @FXML private ListView<String> friendListView;
    @FXML private ListView<String> pendingListView;

    @FXML private VBox chatArea;
    @FXML private ScrollPane chatScrollPane;
    @FXML private TextField messageInput;
    @FXML private Button sendButton;
    @FXML private Button addFriendButton;
    @FXML private Button unfriendButton;
    @FXML private TextField friendNameField;
    @FXML private Label chatHeaderLabel;
    @FXML private Label localPeerLabel;

    private Peer localPeer;
    private Peer selectedPeer;

    private PeerDiscoveryService discoveryService;
    private MessageService messageService;
    private VoiceCallService voiceCallService;

    private final Set<String> friends = new HashSet<>();

    // --------------------------------------------------
    @FXML
    private void initialize() {

        // auto scroll chat
        chatArea.heightProperty().addListener(
                (o, oldV, newV) -> chatScrollPane.setVvalue(1.0)
        );

        // chọn peer để chat riêng
        peerListView.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, oldPeer, newPeer) -> {

                    if (newPeer == null) return;

                    if (!friends.contains(newPeer.getName())) {
                        show("You are not friends with this peer");
                        return;
                    }

                    selectedPeer = newPeer;
                    chatHeaderLabel.setText("Chat with: " + newPeer.getName());
                    chatArea.getChildren().clear();
                });

        // double click accept friend
        pendingListView.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                String f = pendingListView.getSelectionModel().getSelectedItem();
                if (f != null) acceptFriend(f);
            }
        });
    }

    // --------------------------------------------------
    public void setContext(Peer localPeer,
                           PeerDiscoveryService discovery,
                           MessageService messageService,
                           VoiceCallService callService) {

        this.localPeer = localPeer;
        this.discoveryService = discovery;
        this.messageService = messageService;
        this.voiceCallService = callService;

        localPeerLabel.setText("You: " + localPeer.getName());
        peerListView.setItems(discoveryService.getPeers());

        setupCallbacks();
        loadFriendsFromDB();

        addFriendButton.setOnAction(e -> sendFriendRequest());
        unfriendButton.setOnAction(e -> unfriend());
        sendButton.setOnAction(e -> sendMessage());
    }

    // --------------------------------------------------
    // CALLBACKS
    // --------------------------------------------------
    private void setupCallbacks() {

        messageService.setOnMessageReceived(msg -> {

            switch (msg.getType()) {

                case FRIEND_REQUEST -> handleFriendRequest(msg);

                case FRIEND_ACCEPT -> addFriend(msg.getFromName());

                case UNFRIEND -> handleUnfriend(msg);

                case TEXT -> {
                    if (selectedPeer != null &&
                            (msg.getFromName().equals(selectedPeer.getName())
                                    || msg.getFromName().equals(localPeer.getName()))) {

                        displayMessage(msg);
                    }
                }
            }
        });
    }

    // --------------------------------------------------
    // CHAT
    // --------------------------------------------------
    private void sendMessage() {

        if (selectedPeer == null) {
            show("Please select a peer to chat");
            return;
        }

        String text = messageInput.getText().trim();
        if (text.isEmpty()) return;

        messageService.sendPrivateText(text, selectedPeer);

        // hiển thị ngay tin của mình
        displayMessage(new Message(
                Message.Type.TEXT,
                localPeer.getId(),
                localPeer.getName(),
                text
        ));

        messageInput.clear();
    }

    private void displayMessage(Message msg) {

        boolean mine = msg.getFromName().equals(localPeer.getName());

        HBox box = new HBox();
        box.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        box.setPadding(new Insets(5));

        Label bubble = new Label(msg.getContent());
        bubble.setPadding(new Insets(8));
        bubble.setStyle(mine
                ? "-fx-background-color:#DCF8C6; -fx-background-radius:10"
                : "-fx-background-color:white; -fx-background-radius:10");

        box.getChildren().add(bubble);
        chatArea.getChildren().add(box);
    }

    // --------------------------------------------------
    // FRIEND SYSTEM
    // --------------------------------------------------
    private void sendFriendRequest() {

        Peer target = findPeerByName(friendNameField.getText().trim());
        if (target == null) {
            show("Not online");
            return;
        }

        Message req = Message.friendRequest(localPeer, target);
        messageService.sendSignalMessage(req, target);
        show("Friend request sent");
    }

    private void handleFriendRequest(Message msg) {
        String from = msg.getFromName();
        if (!pendingListView.getItems().contains(from)) {
            pendingListView.getItems().add(from);
        }
    }

    private void acceptFriend(String friendName) {

        addFriend(friendName);
        pendingListView.getItems().remove(friendName);

        Peer target = findPeerByName(friendName);
        if (target != null) {
            Message accept = Message.friendAccept(localPeer, target);
            messageService.sendSignalMessage(accept, target);
        }
    }

    private void unfriend() {

        String f = friendListView.getSelectionModel().getSelectedItem();
        if (f == null) return;

        friends.remove(f);
        friendListView.getItems().remove(f);
        removeFriendFromDB(f);

        if (selectedPeer != null && selectedPeer.getName().equals(f)) {
            selectedPeer = null;
            chatArea.getChildren().clear();
            chatHeaderLabel.setText("No chat selected");
        }

        Peer target = findPeerByName(f);
        if (target != null) {
            Message msg = Message.unfriend(localPeer, target);
            messageService.sendSignalMessage(msg, target);
        }
    }

    private void handleUnfriend(Message msg) {
        friends.remove(msg.getFromName());
        friendListView.getItems().remove(msg.getFromName());
        removeFriendFromDB(msg.getFromName());
    }

    private void addFriend(String name) {
        if (friends.add(name)) {
            friendListView.getItems().add(name);
            saveFriendToDB(name);
        }
    }

    // --------------------------------------------------
    // DB + HELPERS
    // --------------------------------------------------
    private Peer findPeerByName(String name) {
        return discoveryService.getPeers().stream()
                .filter(p -> p.getName().equals(name))
                .findFirst().orElse(null);
    }

    private void saveFriendToDB(String name) {
        try (Connection c = Database.getConnection()) {
            PreparedStatement ps =
                    c.prepareStatement(
                            "INSERT IGNORE INTO friends(owner, friend) VALUES (?,?)");
            ps.setString(1, localPeer.getName());
            ps.setString(2, name);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    private void removeFriendFromDB(String name) {
        try (Connection c = Database.getConnection()) {
            PreparedStatement ps =
                    c.prepareStatement(
                            "DELETE FROM friends WHERE owner=? AND friend=?");
            ps.setString(1, localPeer.getName());
            ps.setString(2, name);
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    private void loadFriendsFromDB() {
        try (Connection c = Database.getConnection()) {
            PreparedStatement ps =
                    c.prepareStatement(
                            "SELECT friend FROM friends WHERE owner=?");
            ps.setString(1, localPeer.getName());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) addFriend(rs.getString(1));
        } catch (Exception ignored) {}
    }

    private void show(String m) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, m);
        a.showAndWait();
    }
}
