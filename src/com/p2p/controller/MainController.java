package com.p2p.controller;

import com.p2p.dao.FriendDAO;
import com.p2p.dao.GroupDAO;
import com.p2p.db.Database;
import com.p2p.model.*;
import com.p2p.service.*;
import javafx.fxml.FXMLLoader;
import com.p2p.dao.UserDAO;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

public class MainController {

    // ================= FXML =================
    @FXML private ListView<Conversation> conversationListView;
    @FXML private VBox chatMessagesArea;
    @FXML private ScrollPane chatScrollPane;
    @FXML private TextArea messageInput;
    @FXML private Button sendButton;
    @FXML private Button settingsButton;
    @FXML private TextField searchField;

    @FXML private Label chatHeaderName;
    @FXML private Label chatHeaderStatus;

    @FXML private Button callButton;
    @FXML private Button videoCallButton;
    @FXML private Button infoButton;
    // ================= ICONS =================
    @FXML private ImageView settingsIcon;
    @FXML private ImageView callIcon;
    @FXML private ImageView videoIcon;
    @FXML private ImageView infoIcon;

    @FXML private ImageView attachIcon;
    @FXML private ImageView imageIcon;
    @FXML private ImageView emojiIcon;
    @FXML private ImageView sendIcon;
    @FXML private Button addFriendButton;
    @FXML private Button createGroupButton;


    // ================= STATE =================
    private Peer localPeer;
    private Conversation selectedConversation;

    private final Map<String, Conversation> conversations = new HashMap<>();
    private final Set<String> friends = new HashSet<>();

    private PeerDiscoveryService discoveryService;
    private MessageService messageService;
    private VoiceCallService voiceCallService;

    private final UserSettings userSettings = new UserSettings();

    // ================= INIT =================

    @FXML
    private void initialize() {

        conversationListView.setCellFactory(lv -> new ConversationCell());
        conversationListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, o, n) -> openConversation(n));

        sendButton.setOnAction(e -> sendMessage());
        settingsButton.setOnAction(e -> openSettings());
        callButton.setOnAction(e -> initiateCall(false));
        videoCallButton.setOnAction(e -> initiateCall(true));
        infoButton.setOnAction(e -> showConversationInfo());

        searchField.textProperty().addListener((o, a, b) -> filterConversations(b));

        chatMessagesArea.heightProperty()
                .addListener((o, a, b) -> chatScrollPane.setVvalue(1.0));

        // 🔥 ADD THIS
        loadIcons();
    }
    // ================= ADD FRIEND =================
    @FXML
    private void openAddFriendDialog() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/p2p/view/add_friend.fxml")
            );

            Scene scene = new Scene(loader.load());
            Stage stage = new Stage();
            stage.setScene(scene);
            stage.setTitle("Add Friend");
            stage.initOwner(conversationListView.getScene().getWindow());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setResizable(false);

            AddFriendController controller = loader.getController();
            controller.setContext(localPeer, discoveryService, messageService, stage);

            stage.show();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    // ================= CREATE GROUP =================
    @FXML
    private void openCreateGroupDialog() {

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Create Group");

        ButtonType createBtn = new ButtonType("Create", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(createBtn, ButtonType.CANCEL);

        VBox root = new VBox(10);
        root.setPadding(new Insets(10));

        TextField groupNameField = new TextField();
        groupNameField.setPromptText("Group name");

        ListView<Peer> friendList = new ListView<>();
        friendList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        List<Peer> friendPeers = friends.stream()
                .map(this::findPeerById)
                .filter(Objects::nonNull)
                .toList();

        friendList.getItems().addAll(friendPeers);

        root.getChildren().addAll(
                new Label("Group name"),
                groupNameField,
                new Label("Select members"),
                friendList
        );

        dialog.getDialogPane().setContent(root);

        dialog.showAndWait().ifPresent(bt -> {
            if (bt == createBtn) {

                String groupName = groupNameField.getText().trim();
                if (groupName.isEmpty()) {
                    showAlert("Invalid", "Group name is required");
                    return;
                }

                List<Peer> members =
                        new ArrayList<>(friendList.getSelectionModel().getSelectedItems());

                createGroup(groupName, members);
            }
        });
    }

    private void createGroup(String name, List<Peer> members) {

        Group g = new Group(name, localPeer.getId());
        g.getMembers().add(localPeer.getId());

        for (Peer p : members) {
            g.getMembers().add(p.getId());
        }

        GroupDAO.saveGroup(g, localPeer.getId());
        for (Peer p : members) {
            GroupDAO.saveMember(g.getId(), p.getId());
        }

        Conversation c = new Conversation(g);
        conversations.put(g.getId(), c);
        conversationListView.getItems().add(c);

        for (Peer p : members) {
            Message invite = Message.groupInvite(localPeer, p, g.getId(), g.getName());
            messageService.sendSignalMessage(invite, p);
        }

        showNotification("Group Created", g.getName());
    }

    // ================= ICON LOADER =================
    private void safeSet(ImageView iv, String name) {
        if (iv != null) iv.setImage(loadIcon(name));
    }

    private void loadIcons() {
        safeSet(settingsIcon, "setting.png");
        safeSet(callIcon, "phone.png");
        safeSet(videoIcon, "video.png");
        safeSet(infoIcon, "info.png");
        safeSet(attachIcon, "attach.png");
        safeSet(imageIcon, "image.png");
        safeSet(emojiIcon, "emoji.png");
        safeSet(sendIcon, "send.png");
    }


    private Image loadIcon(String name) {
        return new Image(
                Objects.requireNonNull(
                        getClass().getResourceAsStream("/com/p2p/view/img/" + name),
                        "Icon not found: " + name
                )
        );
    }

    // ================= CONTEXT =================
    public void setContext(Peer localPeer,
                           PeerDiscoveryService discoveryService,
                           MessageService messageService,
                           VoiceCallService voiceCallService) {

        this.localPeer = localPeer;
        this.discoveryService = discoveryService;
        this.messageService = messageService;
        this.voiceCallService = voiceCallService;

        // 🔥🔥🔥 START DISCOVERY Ở ĐÂY 🔥🔥🔥
        try {
            discoveryService.start();
        } catch (Exception e) {
            e.printStackTrace();
        }

        userSettings.setDisplayName(localPeer.getName());
        userSettings.setUsername(localPeer.getId());

        friends.addAll(FriendDAO.loadFriends(localPeer.getId()));

        setupCallbacks();
        loadConversations();
    }


    private void initiateCall(boolean isVideo) {
        if (selectedConversation == null || selectedConversation.isGroup()) {
            showAlert("Cannot make call", "Please select a private contact");
            return;
        }

        Peer target = findPeerById(selectedConversation.getId());
        if (target != null) {
            String type = isVideo ? "Video" : "Voice";
            showNotification(type + " Call",
                    "Calling " + target.getName() + "...");
        }
    }
    @FXML
    private void initiateVoiceCall() {
        initiateCall(false);
    }

    @FXML
    private void initiateVideoCall() {
        initiateCall(true);
    }
    private void showNotification(String title, String message) {

        Platform.runLater(() -> {
            Stage toastStage = new Stage();
            toastStage.initOwner(chatMessagesArea.getScene().getWindow());
            toastStage.setResizable(false);
            toastStage.initStyle(javafx.stage.StageStyle.TRANSPARENT);

            VBox root = new VBox(6);
            root.setPadding(new Insets(12));
            root.setStyle("""
            -fx-background-color: rgba(32,32,32,0.95);
            -fx-background-radius: 12;
            -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 12, 0, 0, 4);
        """);

            Label titleLabel = new Label(title);
            titleLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14; -fx-font-weight: bold;");

            Label msgLabel = new Label(message);
            msgLabel.setStyle("-fx-text-fill: #dddddd; -fx-font-size: 13;");
            msgLabel.setWrapText(true);

            root.getChildren().addAll(titleLabel, msgLabel);

            Scene scene = new Scene(root);
            scene.setFill(Color.TRANSPARENT);
            toastStage.setScene(scene);

            // ===== POSITION (BOTTOM RIGHT) =====
            Stage owner = (Stage) toastStage.getOwner();
            toastStage.setX(owner.getX() + owner.getWidth() - 340);
            toastStage.setY(owner.getY() + owner.getHeight() - 140);

            toastStage.show();

            // ===== AUTO CLOSE =====
            new Timer().schedule(new TimerTask() {
                @Override
                public void run() {
                    Platform.runLater(toastStage::close);
                }
            }, 3000);
        });
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }


    // ================= CALLBACKS =================
    private void setupCallbacks() {

        messageService.setOnPrivateMessage(msg -> Platform.runLater(() -> {

            // ===== GROUP MESSAGE =====
            if (msg.getType() == Message.Type.GROUP_TEXT) {

                String gid = msg.getGroupId();
                if (gid == null) return;

                Conversation c = conversations.computeIfAbsent(gid, id -> {
                    Group g = GroupDAO.loadGroups(localPeer.getId()).get(id);
                    if (g == null) return null;
                    Conversation cc = new Conversation(g);
                    conversationListView.getItems().add(cc);
                    return cc;
                });

                if (c == null) return;

                c.addMessage(msg);

                if (c == selectedConversation) {
                    displayMessage(msg, false);
                } else {
                    c.incrementUnreadCount();
                }

                conversationListView.refresh();
                return;
            }

            // ===== PRIVATE MESSAGE =====
            Conversation conv = conversations.computeIfAbsent(
                    msg.getFrom(),
                    id -> {
                        Peer p = findPeerById(id);
                        if (p == null) return null;
                        Conversation c = new Conversation(p);
                        conversationListView.getItems().add(c);
                        return c;
                    }
            );

            if (conv == null) return;

            conv.addMessage(msg);

            if (conv == selectedConversation) {
                displayMessage(msg, false);
            } else {
                conv.incrementUnreadCount();
            }

            conversationListView.refresh();
        }));

        messageService.setOnSignalMessage(msg ->
                Platform.runLater(() -> handleSignal(msg)));
    }

    // ================= LOAD =================
    private void loadConversations() {

        conversationListView.getItems().clear();
        conversations.clear();

        // ===== FRIENDS (FROM DB) =====
        for (String fid : friends) {

            // 🔥 reuse nếu đã tồn tại
            Conversation c = conversations.computeIfAbsent(fid, id -> {
                Peer p = findPeerById(id); // online hoặc offline

                return new Conversation(p);
            });

            conversationListView.getItems().add(c);
        }

        // ===== GROUPS (FROM DB) =====
        GroupDAO.loadGroups(localPeer.getId()).forEach((groupId, g) -> {

            // 🔥 KHÔNG tạo mới nếu đã tồn tại
            Conversation c = conversations.computeIfAbsent(groupId, id -> {
                return new Conversation(g);
            });

            if (!conversationListView.getItems().contains(c)) {
                conversationListView.getItems().add(c);
            }
        });
    }

    // ================= OPEN =================
    private void openConversation(Conversation c) {
        if (c == null) return;

        selectedConversation = c;
        c.resetUnreadCount();
        conversationListView.refresh();

        chatHeaderName.setText(c.getName());
        chatHeaderStatus.setText(c.isGroup() ? "Group chat" : "Active");

        chatMessagesArea.getChildren().clear();
        c.getMessages().forEach(m ->
                displayMessage(m, m.getFrom().equals(localPeer.getId())));
    }

    // ================= SEND =================
    private void sendMessage() {
        if (selectedConversation == null) return;

        String text = messageInput.getText().trim();
        if (text.isEmpty()) return;

        if (selectedConversation.isGroup()) {
            sendGroup(text);
        } else {
            sendPrivate(text);
        }

        messageInput.clear();
    }

    private void sendPrivate(String text) {
        Peer target = findPeerById(selectedConversation.getId());
        if (target == null) return;

        Message msg = new Message(
                Message.Type.TEXT,
                localPeer.getId(),
                localPeer.getName(),
                text
        );

        messageService.sendPrivateText(text, target);
        selectedConversation.addMessage(msg);
        displayMessage(msg, true);
    }

    private void sendGroup(String text) {
        Group g = selectedConversation.getGroup();

        Message msg = Message.groupText(
                localPeer,
                g.getId(),
                g.getName(),
                text
        );

        for (String memberId : g.getMembers()) {
            if (memberId.equals(localPeer.getId())) continue;

            Peer p = findPeerById(memberId);
            if (p != null) {
                messageService.sendPrivateMessage(msg, p);
            }
        }

        selectedConversation.addMessage(msg);
        displayMessage(msg, true);
    }

    // ================= DISPLAY =================
    private void displayMessage(Message msg, boolean mine) {

        VBox bubble = new VBox(2);

        Label text = new Label(
                mine ? msg.getContent()
                        : msg.getFromName() + ": " + msg.getContent()
        );

        text.setWrapText(true);
        text.setStyle("-fx-background-color:" +
                (mine ? "#0084ff" : "#f0f2f5") +
                "; -fx-text-fill:" +
                (mine ? "white" : "black") +
                "; -fx-padding:8 12; -fx-background-radius:16;");

        Label time = new Label(msg.getTimestamp());
        time.setStyle("-fx-font-size:10; -fx-text-fill:#888;");

        bubble.getChildren().addAll(text, time);

        HBox box = new HBox(bubble);
        box.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        box.setPadding(new Insets(4));

        chatMessagesArea.getChildren().add(box);
    }


    // ================= SIGNAL =================
    private void handleSignal(Message msg) {

        switch (msg.getType()) {

            case FRIEND_REQUEST -> handleFriendRequest(msg);
            case FRIEND_ACCEPT -> handleFriendAccept(msg);
            case UNFRIEND -> handleUnfriend(msg);

            case GROUP_INVITE -> handleGroupInvite(msg);
            case GROUP_TEXT -> handleGroupText(msg);
            case GROUP_DELETE -> handleGroupDelete(msg);

            case READ_RECEIPT -> handleReadReceipt(msg);
        }
    }
    private void handleUnfriend(Message msg) {
        String id = msg.getFrom();

        friends.remove(id);
        FriendDAO.deleteFriend(localPeer.getId(), id);

        Conversation c = conversations.remove(id);
        conversationListView.getItems().remove(c);
        chatMessagesArea.getChildren().clear();
    }
    private void handleGroupDelete(Message msg) {
        String gid = msg.getGroupId();

        conversations.remove(gid);
        conversationListView.getItems()
                .removeIf(c -> c.getId().equals(gid));

        GroupDAO.deleteGroup(gid);
        chatMessagesArea.getChildren().clear();
    }
    private void handleReadReceipt(Message msg) {
        Conversation c = conversations.get(msg.getFrom());
        if (c == null) return;

        c.getMessages().stream()
                .filter(m -> m.getId().equals(msg.getReplyToMessageId()))
                .findFirst()
                .ifPresent(m -> m.setStatus(Message.Status.READ));

        conversationListView.refresh();
    }


    private void handleFriendRequest(Message msg) {
        Peer p = findPeerById(msg.getFrom());
        if (p == null) return;

        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                p.getName() + " wants to be friends");
        a.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {
                friends.add(p.getId());
                FriendDAO.saveFriend(localPeer.getId(), p.getId());

                Conversation c = new Conversation(p);
                conversations.put(p.getId(), c);
                conversationListView.getItems().add(c);

                messageService.sendSignalMessage(
                        Message.friendAccept(localPeer, p), p);
            }
        });
    }

    private void handleFriendAccept(Message msg) {
        Peer p = findPeerById(msg.getFrom());
        if (p == null) return;

        friends.add(p.getId());
        FriendDAO.saveFriend(localPeer.getId(), p.getId());

        Conversation c = new Conversation(p);
        conversations.put(p.getId(), c);
        conversationListView.getItems().add(c);
    }

    private void handleGroupInvite(Message msg) {

        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Join group " + msg.getGroupName() + "?");

        a.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {

                Group g = new Group(msg.getGroupName(), msg.getFrom());
                g.setId(msg.getGroupId());

                //GroupDAO.saveGroup(g, msg.getFrom());
                GroupDAO.saveMember(g.getId(), localPeer.getId());

                // 🔥 reload members từ DB
                g.getMembers().addAll(GroupDAO.loadMembers(g.getId()));

                Conversation c = new Conversation(g);
                conversations.put(g.getId(), c);
                conversationListView.getItems().add(c);
            }
        });
    }


    private void handleGroupText(Message msg) {

        if (msg.getGroupId() == null) return;

        Conversation c = conversations.computeIfAbsent(msg.getGroupId(), id -> {

            Group g = GroupDAO.loadGroups(localPeer.getId()).get(id);
            if (g == null) return null;

            Conversation cc = new Conversation(g);
            conversationListView.getItems().add(cc);
            return cc;
        });

        if (c == null) return;

        c.addMessage(msg);

        if (c == selectedConversation) {
            displayMessage(msg, false);
        } else {
            c.incrementUnreadCount();
        }

        conversationListView.refresh();
    }

    // ================= INFO / UNFRIEND =================
    @FXML
    private void showConversationInfo() {
        if (selectedConversation == null) return;

        Alert a = new Alert(Alert.AlertType.CONFIRMATION);
        a.setHeaderText(selectedConversation.getName());

        ButtonType close = new ButtonType("Close");
        ButtonType action = selectedConversation.isGroup()
                ? new ButtonType("Leave Group")
                : new ButtonType("Unfriend");

        a.getButtonTypes().setAll(action, close);

        a.showAndWait().ifPresent(bt -> {
            if (bt == action) {
                if (selectedConversation.isGroup()) leaveGroup();
                else unfriend();
            }
        });
    }


    private void unfriend() {
        String id = selectedConversation.getId();
        FriendDAO.deleteFriend(localPeer.getId(), id);
        FriendDAO.deleteFriend(id, localPeer.getId());

        conversations.remove(id);
        friends.remove(id);
        conversationListView.getItems().remove(selectedConversation);
        chatMessagesArea.getChildren().clear();
    }

    private void leaveGroup() {
        conversations.remove(selectedConversation.getId());
        conversationListView.getItems().remove(selectedConversation);
        chatMessagesArea.getChildren().clear();
    }

    // ================= SETTINGS =================
    @FXML
    private void openSettings() {
        Stage s = new Stage();
        s.initModality(Modality.APPLICATION_MODAL);
        s.setScene(new Scene(new Label("Settings (TODO)"), 300, 200));
        s.show();
    }


    // ================= UTIL =================
    private Peer findPeerById(String id) {

        // 1️⃣ Peer ONLINE
        for (Peer p : discoveryService.getPeers()) {
            if (p.getId().equals(id)) {
                return p;
            }
        }

        // 2️⃣ Peer OFFLINE → load từ DB
        Peer offline = new Peer();
        offline.setId(id);

        String username = UserDAO.getUsernameByPeerId(id); // 🔥 ĐÚNG
        offline.setName(username);

        return offline;
    }

    private void filterConversations(String q) {
        if (q.isBlank()) {
            conversationListView.getItems().setAll(conversations.values());
        } else {
            conversationListView.getItems().setAll(
                    conversations.values().stream()
                            .filter(c -> c.getName().toLowerCase().contains(q.toLowerCase()))
                            .toList()
            );
        }
    }

    // ================= CELL =================
    private class ConversationCell extends ListCell<Conversation> {

        @Override
        protected void updateItem(Conversation c, boolean empty) {
            super.updateItem(c, empty);

            if (empty || c == null) {
                setText(null);
                setContextMenu(null);
                return;
            }

            setText(c.getName());

            ContextMenu menu = new ContextMenu();

            if (c.isGroup()) {
                // ===== GROUP =====
                MenuItem leaveGroup = new MenuItem("🚪 Leave group");
                leaveGroup.setOnAction(e -> leaveGroupUI(c));

                MenuItem deleteGroup = new MenuItem("🗑️ Delete group");
                deleteGroup.setOnAction(e -> deleteGroupUI(c));

                menu.getItems().addAll(leaveGroup, deleteGroup);

            } else {
                // ===== PRIVATE =====
                MenuItem unfriend = new MenuItem("❌ Unfriend");
                unfriend.setOnAction(e -> unfriendUI(c));

                menu.getItems().add(unfriend);
            }

            setContextMenu(menu);
        }
    }
    private void unfriendUI(Conversation c) {

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Unfriend");
        confirm.setHeaderText("Unfriend " + c.getName() + "?");
        confirm.setContentText("You will no longer be able to chat with this person.");

        confirm.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {

                Peer target = c.getPeer();

                // Gửi signal UNFRIEND
                Message m = Message.unfriend(localPeer, target);
                messageService.sendSignalMessage(m, target);

                // Local cleanup
                friends.remove(target.getId());
                FriendDAO.deleteFriend(localPeer.getId(), target.getId());

                conversations.remove(target.getId());
                conversationListView.getItems().remove(c);
                chatMessagesArea.getChildren().clear();
            }
        });
    }
    private void leaveGroupUI(Conversation c) {

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Leave Group");
        confirm.setHeaderText("Leave group " + c.getName() + "?");
        confirm.setContentText("You will no longer receive messages from this group.");

        confirm.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {

                Group g = c.getGroup();

                // Xóa mình khỏi DB
                GroupDAO.removeMember(g.getId(), localPeer.getId());

                // Local cleanup
                conversations.remove(g.getId());
                conversationListView.getItems().remove(c);
                chatMessagesArea.getChildren().clear();
            }
        });
    }
    private void deleteGroupUI(Conversation c) {

        Group g = c.getGroup();

        // Chỉ owner mới được delete
        if (!g.getOwnerId().equals(localPeer.getId())) {
            showAlert("Permission denied", "Only group owner can delete this group.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Group");
        confirm.setHeaderText("Delete group " + g.getName() + "?");
        confirm.setContentText("All members will be removed from this group.");

        confirm.showAndWait().ifPresent(bt -> {
            if (bt == ButtonType.OK) {

                Message m = Message.groupDelete(localPeer, g.getId());

                // Gửi signal cho member online
                for (Peer p : discoveryService.getPeers()) {
                    if (g.getMembers().contains(p.getId())) {
                        messageService.sendSignalMessage(m, p);
                    }
                }

                // Xóa DB
                GroupDAO.deleteGroup(g.getId());

                // Local cleanup
                conversations.remove(g.getId());
                conversationListView.getItems().remove(c);
                chatMessagesArea.getChildren().clear();
            }
        });
    }

}
