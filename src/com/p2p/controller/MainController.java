package com.p2p.controller;

import com.p2p.dao.FriendDAO;
import com.p2p.dao.GroupDAO;
import com.p2p.db.Database;
import com.p2p.model.*;
import com.p2p.service.*;
import javafx.fxml.FXMLLoader;
import com.p2p.dao.UserDAO;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.input.ContextMenuEvent;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;

import java.io.File;
// ===== JAVA NET =====
import java.net.URL;

// ===== JAVA NIO FILE =====
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.DirectoryStream;

public class MainController {

    // ================= FXML =================
    @FXML
    private ListView<Conversation> conversationListView;
    @FXML
    private VBox chatMessagesArea;
    @FXML
    private ScrollPane chatScrollPane;
    @FXML
    private TextArea messageInput;
    @FXML
    private Button sendButton;
    @FXML
    private Button settingsButton;
    @FXML
    private TextField searchField;

    @FXML
    private Label chatHeaderName;
    @FXML
    private Label chatHeaderStatus;
    private AudioRecorder recorder;
    private File recordedFile;

//    @FXML
//    private Button callButton;
//    @FXML
//    private Button videoCallButton;
    @FXML
    private Button infoButton;
    // ================= ICONS =================
    @FXML
    private ImageView settingsIcon;
//    @FXML
//    private ImageView callIcon;
//    @FXML
//    private ImageView videoIcon;
    @FXML
    private ImageView infoIcon;

    @FXML
    private ImageView attachIcon;
    @FXML
    private ImageView imageIcon;
    @FXML
    private ImageView emojiIcon;
    @FXML
    private ImageView sendIcon;
    @FXML
    private Button addFriendButton;
    @FXML
    private Button createGroupButton;
    @FXML
    private ImageView voiceIcon;

    // ================= STATE =================
    private Peer localPeer;
    private Conversation selectedConversation;

    private final Map<String, Conversation> conversations = new HashMap<>();
    private final Set<String> friends = new HashSet<>();

    private PeerDiscoveryService discoveryService;
    private MessageService messageService;
    private VoiceCallService voiceCallService;

    private final UserSettings userSettings = new UserSettings();
    private Message replyTarget = null;

    // ================= INIT =================

    @FXML
    private void initialize() {

        conversationListView.setCellFactory(lv -> new ConversationCell());
        conversationListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, o, n) -> openConversation(n));

        sendButton.setOnAction(e -> sendMessage());
        settingsButton.setOnAction(e -> openProfileDialog());

//        callButton.setOnAction(e -> initiateCall(false));
//        videoCallButton.setOnAction(e -> initiateCall(true));
        infoButton.setOnAction(e -> showConversationInfo());

        searchField.textProperty().addListener((o, a, b) -> filterConversations(b));
        //    attachIcon.setOnMouseClicked(e -> chooseFile());

        chatMessagesArea.heightProperty()
                .addListener((o, a, b) -> chatScrollPane.setVvalue(1.0));
// ===== VOICE HOLD TO RECORD =====
        voiceIcon.setOnMousePressed(e -> {
            startVoiceRecord();
        });

        voiceIcon.setOnMouseReleased(e -> {
            stopVoiceRecord();
        });

        // 🔥 ADD THIS
        loadIcons();
    }

    // ================= VOICE =================
    @FXML
    private void startVoiceRecord() {
        try {
            recorder = new AudioRecorder();
            recordedFile = recorder.start();
            chatHeaderStatus.setText("🎤 Recording...");
            voiceIcon.setOpacity(0.6);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    @FXML
    private void stopVoiceRecord() {
        if (recorder != null) {
            recorder.stop();
            chatHeaderStatus.setText("Active");
            voiceIcon.setOpacity(1.0);

            if (recordedFile != null) {
                sendFile(recordedFile); // reuse FILE_META
            }
        }
    }

    private void displayVoiceMessage(Message msg, boolean mine) {

        VBox bubble = new VBox(6);
        bubble.setStyle("""
        -fx-background-color: %s;
        -fx-padding:10;
        -fx-background-radius:12;
    """.formatted(mine ? "#0084ff" : "#f0f2f5"));

        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);

        // ▶ PLAY BUTTON
        Button playBtn = new Button("▶");
        playBtn.setStyle("""
        -fx-font-size:14;
        -fx-background-radius:20;
    """);

        Label duration = new Label("Voice message");
        duration.setStyle(mine
                ? "-fx-text-fill:white;"
                : "-fx-text-fill:black;"
        );

        row.getChildren().addAll(playBtn, duration);

        Label time = new Label(msg.getTimestamp());
        time.setStyle("-fx-font-size:10; -fx-text-fill:#888;");

        bubble.getChildren().addAll(row, time);

        // ===== PLAY AUDIO =====
        playBtn.setOnAction(e -> {

            File voiceFile = new File(msg.getFileName());
            if (!voiceFile.exists()) {
                showAlert("Voice", "File not found");
                return;
            }

            Media media = new Media(voiceFile.toURI().toString());
            MediaPlayer player = new MediaPlayer(media);

            player.setOnReady(() -> {
                player.play();
            });

            player.setOnEndOfMedia(() -> {
                playBtn.setText("▶");
                player.dispose();
            });
        });

        attachContextMenu(bubble, msg, mine);

        HBox wrap = new HBox(bubble);
        wrap.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        wrap.setPadding(new Insets(4));

        chatMessagesArea.getChildren().add(wrap);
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

    // ================= SEND FILE =================
    @FXML
    private void chooseFile() {

        if (selectedConversation == null || selectedConversation.isGroup()) {
            showAlert("File", "Only private chat supports file transfer");
            return;
        }

        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Documents & Files",
                        "*.txt", "*.pdf",
                        "*.doc", "*.docx",
                        "*.xls", "*.xlsx",
                        "*.zip"
                )
        );

        File file = fc.showOpenDialog(chatMessagesArea.getScene().getWindow());
        if (file == null) return;

        sendFile(file);
    }

    private void sendFile(File file) {

        String fileId = UUID.randomUUID().toString();
        int port = 54000 + new Random().nextInt(1000);

        Message meta;

        // ===== GROUP FILE =====
        if (selectedConversation.isGroup()) {

            Group g = selectedConversation.getGroup();

            meta = Message.fileMeta(
                    localPeer,
                    null,
                    fileId,
                    file.getName(),
                    file.length(),
                    port
            );

            meta.setGroupId(g.getId());
            meta.setGroupName(g.getName());

            for (String memberId : g.getMembers()) {
                if (memberId.equals(localPeer.getId())) continue;
                Peer p = findPeerById(memberId);
                if (p != null && p.getAddress() != null) {
                    messageService.sendSignalMessage(meta, p);
                }
            }

        }
        // ===== PRIVATE FILE =====
        else {

            Peer target = findPeerById(selectedConversation.getId());
            if (target == null || target.getAddress() == null) {
                showAlert("Send file failed", "User is offline");
                return;
            }

            meta = Message.fileMeta(
                    localPeer,
                    target,
                    fileId,
                    file.getName(),
                    file.length(),
                    port
            );

            messageService.sendSignalMessage(meta, target);
        }

        FileTransferService.sendFile(file, port);
        meta.setLocalFilePath(file.getAbsolutePath());

        selectedConversation.addMessage(meta);
        displayMessage(meta, true);
    }

    // ================= SEND IMAGE =================
    @FXML
    private void chooseImage() {

        if (selectedConversation == null) return;

        FileChooser fc = new FileChooser();
        fc.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(
                        "Images", "*.png", "*.jpg", "*.jpeg", "*.gif"
                )
        );

        File image = fc.showOpenDialog(chatMessagesArea.getScene().getWindow());
        if (image == null) return;

        sendImage(image);
    }

    private void sendImage(File image) {

        String fileId = UUID.randomUUID().toString();
        int port = 55000 + new Random().nextInt(1000);

        Message imgMsg;

        // ===== GROUP IMAGE =====
        if (selectedConversation.isGroup()) {

            Group g = selectedConversation.getGroup();

            imgMsg = Message.imageMeta(
                    localPeer,
                    null,
                    fileId,
                    image.getName(),
                    image.length(),
                    port
            );

            imgMsg.setGroupId(g.getId());
            imgMsg.setGroupName(g.getName());

            for (String memberId : g.getMembers()) {
                if (memberId.equals(localPeer.getId())) continue;
                Peer p = findPeerById(memberId);
                if (p != null && p.getAddress() != null) {
                    messageService.sendSignalMessage(imgMsg, p);
                }
            }

        }
        // ===== PRIVATE IMAGE =====
        else {

            Peer target = findPeerById(selectedConversation.getId());
            if (target == null || target.getAddress() == null) {
                showAlert("Send image failed", "User is offline");
                return;
            }

            imgMsg = Message.imageMeta(
                    localPeer,
                    target,
                    fileId,
                    image.getName(),
                    image.length(),
                    port
            );

            messageService.sendSignalMessage(imgMsg, target);
        }

        FileTransferService.sendFile(image, port);
        imgMsg.setFileName(image.getAbsolutePath());
        selectedConversation.addMessage(imgMsg);
        displayImageMessage(imgMsg, true);
    }

    private void displayImageMessage(Message msg, boolean mine) {

        VBox box = new VBox(4);
        box.setStyle("""
        -fx-background-color: %s;
        -fx-padding:8;
        -fx-background-radius:12;
    """.formatted(mine ? "#0084ff" : "#f0f2f5"));

        ImageView img = new ImageView();
        img.setFitWidth(160);
        img.setPreserveRatio(true);
        img.setCursor(Cursor.HAND);

        // ===== LOAD IMAGE LOCAL =====
        if (msg.getFileName() != null) {
            File f = new File(msg.getFileName());
            if (f.exists()) {
                Image image = new Image(f.toURI().toString());
                img.setImage(image);

                // 🔥 CLICK → OPEN IMAGE VIEWER
                img.setOnMouseClicked(e -> openImageViewer(image));
            }
        }

        Label time = new Label(msg.getTimestamp());
        time.setStyle("-fx-font-size:10; -fx-text-fill:#888;");

        box.getChildren().addAll(img, time);

        attachContextMenu(box, msg, mine);

        HBox wrap = new HBox(box);
        wrap.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        wrap.setPadding(new Insets(4));

        chatMessagesArea.getChildren().add(wrap);
    }

    private void openImageViewer(Image image) {

        Stage stage = new Stage();
        stage.initOwner(chatMessagesArea.getScene().getWindow());
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Image Viewer");

        // ===== IMAGE VIEW =====
        ImageView imageView = new ImageView(image);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);

        // ===== ZOOM =====
        final double[] scale = {1.0};

        imageView.setOnScroll(e -> {
            if (e.getDeltaY() > 0) {
                scale[0] *= 1.1;
            } else {
                scale[0] /= 1.1;
            }
            imageView.setScaleX(scale[0]);
            imageView.setScaleY(scale[0]);
        });

        // ===== CENTER =====
        StackPane imagePane = new StackPane(imageView);
        imagePane.setStyle("-fx-background-color: black;");
        imagePane.setPadding(new Insets(20));

        // ===== CLOSE BUTTON =====
        Button closeBtn = new Button("✕");
        closeBtn.setStyle("""
        -fx-background-color: rgba(0,0,0,0.6);
        -fx-text-fill: white;
        -fx-font-size: 16;
        -fx-background-radius: 20;
    """);
        closeBtn.setOnAction(e -> stage.close());

        StackPane.setAlignment(closeBtn, Pos.TOP_RIGHT);
        StackPane.setMargin(closeBtn, new Insets(10));

        StackPane root = new StackPane(imagePane, closeBtn);

        Scene scene = new Scene(root, 800, 600);
        stage.setScene(scene);

        stage.show();
    }

    private void attachContextMenu(Node node, Message msg, boolean mine) {

        if (msg.isRecalled()) return;

        ContextMenu menu = new ContextMenu();

        MenuItem reply = new MenuItem("Trả lời");
        reply.setOnAction(e -> {
            replyTarget = msg;
            chatHeaderStatus.setText("Replying...");
        });
        menu.getItems().add(reply);

        MenuItem forward = new MenuItem("Chuyển tiếp");
        forward.setOnAction(e -> openForwardDialog(msg));
        menu.getItems().add(forward);

        if (mine) {
            MenuItem recall = new MenuItem("Thu hồi");
            recall.setOnAction(e -> recallMessage(msg));
            menu.getItems().add(recall);
        }

        node.setOnContextMenuRequested((ContextMenuEvent e) -> {
            menu.show(node, e.getScreenX(), e.getScreenY());
        });
    }
    private void openForwardDialog(Message msg) {

        Dialog<Peer> dialog = new Dialog<>();
        dialog.setTitle("Chuyển tiếp tin nhắn");

        ButtonType sendBtn = new ButtonType("Gửi", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(sendBtn, ButtonType.CANCEL);

        ListView<Peer> list = new ListView<>();

        // 🔥 CHỈ LẤY PEER ONLINE
        List<Peer> onlinePeers = discoveryService.getPeers().stream()
                .filter(p -> p.getAddress() != null)
                .toList();

        list.getItems().addAll(onlinePeers);

        list.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Peer p, boolean empty) {
                super.updateItem(p, empty);
                setText(empty || p == null ? null : p.getName());
            }
        });

        dialog.getDialogPane().setContent(list);

        dialog.setResultConverter(bt -> {
            if (bt == sendBtn) return list.getSelectionModel().getSelectedItem();
            return null;
        });

        dialog.showAndWait().ifPresent(target -> {
            if (target != null) {
                sendForwardMessage(msg, target);
            }
        });
    }

//    private void sendForwardMessage(Message original, Peer target) {
//
//        if (target.getAddress() == null) {
//            showAlert("Không thể gửi", "Người nhận đang offline");
//            return;
//        }
//
//        Message fwd = new Message(
//                Message.Type.FORWARD,
//                localPeer.getId(),
//                localPeer.getName(),
//                original.getContent()
//        );
//
//        fwd.setForwardFrom(original.getFromName());
//
//        messageService.sendPrivateMessage(fwd, target);
//
//        // ===== LOCAL UI =====
//        Conversation c = conversations.computeIfAbsent(
//                target.getId(),
//                id -> new Conversation(target)
//        );
//
//        c.addMessage(fwd);
//        openConversation(c);
//    }
private void sendForwardMessage(Message original, Peer target) {

    if (target.getAddress() == null) {
        showAlert("Không thể gửi", "Người nhận đang offline");
        return;
    }

    Message fwd = new Message(
            Message.Type.FORWARD,
            localPeer.getId(),
            localPeer.getName(),
            original.getContent()
    );
    fwd.setForwardFrom(original.getFromName());
    fwd.setTarget(target.getId());

    // ===== SEND NETWORK =====
    messageService.sendPrivateMessage(fwd, target);

    // ===== LẤY CONVERSATION ĐÚNG =====
    Conversation targetConv = conversations.computeIfAbsent(
            target.getId(),
            id -> {
                Conversation nc = new Conversation(target);
                conversationListView.getItems().add(nc);
                return nc;
            }
    );

    targetConv.addMessage(fwd);

    // 🔥 CHỈ HIỂN THỊ NẾU ĐANG MỞ CHAT ĐÓ
    if (selectedConversation == targetConv) {
        displayMessage(fwd, true);
    }

    conversationListView.refresh();
}

    private void forwardMessage(Message original, Conversation target) {

        Message m = new Message(
                Message.Type.FORWARD,
                localPeer.getId(),
                localPeer.getName(),
                original.getContent()
        );

        m.setForwardFrom(original.getFromName());
        m.setOriginalContent(original.getContent());

        if (target.isGroup()) {
            sendGroup(m.getOriginalContent());
        } else {
            Peer p = findPeerById(target.getId());
            messageService.sendPrivateMessage(m, p);
        }

        target.addMessage(m);
        if (target == selectedConversation) {
            displayMessage(m, true);
        }
    }

    // ================= EMOJI =================
    @FXML
    private void openEmojiPicker() {

        ContextMenu menu = new ContextMenu();

        // ===== GRID CHỨA EMOJI =====
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(8));

        // ===== SCROLL =====
        ScrollPane scroll = new ScrollPane(grid);
        scroll.setPrefWidth(240);
        scroll.setPrefHeight(200);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        int col = 0;
        int row = 0;

        try {
            // ===== LOAD TẤT CẢ FILE TRONG FOLDER EMOJI =====
            URL dirURL = getClass().getResource("/com/p2p/view/emoji");

            if (dirURL == null) {
                System.err.println("❌ Emoji folder not found");
                return;
            }

            Path emojiPath;

            // 👉 chạy trong IDE
            if (dirURL.getProtocol().equals("file")) {
                emojiPath = Paths.get(dirURL.toURI());
            }
            // 👉 chạy khi build JAR
            else {
                FileSystem fs = FileSystems.newFileSystem(dirURL.toURI(), Map.of());
                emojiPath = fs.getPath("/com/p2p/view/emoji");
            }

            try (DirectoryStream<Path> stream =
                         Files.newDirectoryStream(emojiPath, "*.png")) {

                for (Path p : stream) {

                    String fileName = p.getFileName().toString();

                    InputStream is = getClass()
                            .getResourceAsStream("/com/p2p/view/emoji/" + fileName);

                    if (is == null) continue;

                    ImageView iv = new ImageView(new Image(is));
                    iv.setFitWidth(32);
                    iv.setFitHeight(32);
                    iv.setPreserveRatio(true);
                    iv.setCursor(Cursor.HAND);

                    iv.setOnMouseClicked(e -> {
                        sendEmoji(fileName); // 🔥 GỬI EMOJI
                        menu.hide();
                    });

                    grid.add(iv, col, row);
                    col++;

                    if (col == 6) { // 6 emoji / hàng
                        col = 0;
                        row++;
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        CustomMenuItem item = new CustomMenuItem(scroll, false);
        menu.getItems().add(item);

        menu.show(emojiIcon, Side.TOP, 0, 0);
    }

    private void sendEmoji(String emojiFile) {

        if (selectedConversation == null) return;

        String content = ":" + emojiFile + ":";

        if (selectedConversation.isGroup()) {
            sendGroup(content);
        } else {
            sendPrivate(content);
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

    private void showGroupMembers(Group g) {

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Group members");

        ButtonType close = new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(close);

        VBox root = new VBox(10);
        root.setPadding(new Insets(10));

        Label title = new Label("Members of " + g.getName());
        title.setFont(Font.font(16));
        root.getChildren().add(title);

        ListView<Peer> list = new ListView<>();

        List<Peer> members = g.getMembers().stream()
                .map(this::findPeerById)
                .filter(Objects::nonNull)
                .toList();

        list.getItems().addAll(members);

        list.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Peer p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) {
                    setText(null);
                } else {
                    setText(p.getName()
                            + (p.getId().equals(g.getOwnerId()) ? " (Owner)" : ""));
                }
            }
        });

        root.getChildren().add(list);

        dialog.getDialogPane().setContent(root);
        dialog.showAndWait();
    }

    // ================= ICON LOADER =================
    private void safeSet(ImageView iv, String name) {
        if (iv != null) iv.setImage(loadIcon(name));
    }

    private void loadIcons() {
        safeSet(settingsIcon, "setting.png");
//        safeSet(callIcon, "phone.png");
//        safeSet(videoIcon, "video.png");
        safeSet(infoIcon, "info.png");
        safeSet(attachIcon, "attach.png");
        safeSet(imageIcon, "image.png");
        safeSet(emojiIcon, "emoji.png");
        safeSet(sendIcon, "send.png");
        safeSet(voiceIcon, "mic.png");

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

        // ===== SET STATUS ĐÚNG =====
        if (c.isGroup()) {
            chatHeaderStatus.setText("Group chat");
        } else {
            boolean online = isPeerOnline(c.getId());
            chatHeaderStatus.setText(online ? "Active" : "Offline");
        }

        chatMessagesArea.getChildren().clear();
        c.getMessages().forEach(m ->
                displayMessage(m, m.getFrom().equals(localPeer.getId())));
    }

    private boolean isPeerOnline(String peerId) {
        return discoveryService.getPeers().stream()
                .anyMatch(p -> p.getId().equals(peerId));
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

        if (replyTarget != null) {
            msg.setReplyToMessageId(replyTarget.getId());
            replyTarget = null;
            chatHeaderStatus.setText("Active");
        }

        messageService.sendPrivateMessage(msg, target);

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

        if (msg.getType() == Message.Type.FILE_META &&
                msg.getFileName() != null &&
                msg.getFileName().endsWith(".wav")) {

            displayVoiceMessage(msg, mine);
            return;
        }

        // ================= RECALL =================
        if (msg.isRecalled()) {
            Label recalled = new Label("🚫 Tin nhắn đã được thu hồi");
            recalled.setStyle("-fx-font-style: italic; -fx-text-fill:#888;");

            HBox recalledWrap = new HBox(recalled);
            recalledWrap.setAlignment(Pos.CENTER);
            recalledWrap.setPadding(new Insets(6));

            chatMessagesArea.getChildren().add(recalledWrap);
            return;
        }

        // ================= IMAGE =================
        if (msg.getType() == Message.Type.IMAGE) {
            displayImageMessage(msg, mine);
            return;
        }

        // ================= FILE =================
        if (msg.getType() == Message.Type.FILE_META) {
            displayFileMessage(msg, mine);
            return;
        }

        // ================= FORWARD =================
        if (msg.getType() == Message.Type.FORWARD) {

            VBox fwdBubble = new VBox(4);

            Label fwdLabel = new Label("↪ Chuyển tiếp từ " + msg.getForwardFrom());
            fwdLabel.setStyle("-fx-font-size:11; -fx-text-fill:#999;");

            Label contentLabel = new Label(msg.getContent());
            contentLabel.setWrapText(true);
            contentLabel.setStyle("""
            -fx-background-color:#f0f2f5;
            -fx-padding:8 12;
            -fx-background-radius:16;
        """);

            Label time = new Label(msg.getTimestamp());
            time.setStyle("-fx-font-size:10; -fx-text-fill:#888;");

            fwdBubble.getChildren().addAll(fwdLabel, contentLabel, time);

            attachContextMenu(fwdBubble, msg, mine);

            HBox wrap = new HBox(fwdBubble);
            wrap.setAlignment(Pos.CENTER_LEFT);
            wrap.setPadding(new Insets(4));

            chatMessagesArea.getChildren().add(wrap);
            return;
        }

        String content = safe(msg.getContent());

        // ================= EMOJI =================
        if (content.startsWith(":") && content.endsWith(":")) {

            String file = content.substring(1, content.length() - 1);
            InputStream is =
                    getClass().getResourceAsStream("/com/p2p/view/emoji/" + file);

            if (is != null) {
                VBox emojiBubble = new VBox(2);

                ImageView emoji = new ImageView(new Image(is));
                emoji.setFitWidth(32);
                emoji.setFitHeight(32);

                Label time = new Label(msg.getTimestamp());
                time.setStyle("-fx-font-size:10; -fx-text-fill:#888;");

                emojiBubble.getChildren().addAll(emoji, time);

                attachContextMenu(emojiBubble, msg, mine);

                HBox emojiWrap = new HBox(emojiBubble);
                emojiWrap.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
                emojiWrap.setPadding(new Insets(4));

                chatMessagesArea.getChildren().add(emojiWrap);
                return;
            }
        }

        // ================= TEXT =================
        VBox textBubble = new VBox(2);

        Label textLabel = new Label(mine ? content : msg.getFromName() + ": " + content);
        textLabel.setWrapText(true);
        textLabel.setStyle("""
        -fx-background-color: %s;
        -fx-text-fill: %s;
        -fx-padding:8 12;
        -fx-background-radius:16;
    """.formatted(
                mine ? "#0084ff" : "#f0f2f5",
                mine ? "white" : "black"
        ));

        Label time = new Label(msg.getTimestamp());
        time.setStyle("-fx-font-size:10; -fx-text-fill:#888;");

        textBubble.getChildren().addAll(textLabel, time);

        if (mine) {
            Label status = new Label(
                    msg.getStatus() == Message.Status.READ ? "✓✓ Read" : "✓ Sent"
            );
            status.setStyle("-fx-font-size:10; -fx-text-fill:#aaa;");
            textBubble.getChildren().add(status);
        }

        attachContextMenu(textBubble, msg, mine);

        HBox textWrap = new HBox(textBubble);
        textWrap.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        textWrap.setPadding(new Insets(4));

        chatMessagesArea.getChildren().add(textWrap);
    }


    private String safe(String s) {
        return s == null ? "" : s;
    }

    private void recallMessage(Message msg) {

        Message recall = new Message(
                Message.Type.RECALL,
                localPeer.getId(),
                localPeer.getName()
        );

        recall.setReplyToMessageId(msg.getId());
        recall.setGroupId(msg.getGroupId());
        if (msg.getGroupId() == null) {
            String peerId =
                    msg.getFrom().equals(localPeer.getId())
                            ? msg.getTarget()
                            : msg.getFrom();
            recall.setTarget(peerId);
        }

        // ===== SEND =====
        if (msg.getGroupId() != null) {
            for (String memberId : selectedConversation.getGroup().getMembers()) {
                if (memberId.equals(localPeer.getId())) continue;
                Peer p = findPeerById(memberId);
                if (p != null && p.getAddress() != null) {
                    messageService.sendSignalMessage(recall, p);
                }
            }
        } else {
            Peer target = findPeerById(selectedConversation.getId());
            if (target != null && target.getAddress() != null) {
                messageService.sendSignalMessage(recall, target);
            }
        }

        // ===== LOCAL =====
        msg.setRecalled(true);
        refreshChat();
    }

    // ================= PROFILE =================
    private void openProfileDialog() {

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("My Profile");

        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        VBox root = new VBox(10);
        root.setPadding(new Insets(10));

        TextField nameField = new TextField(userSettings.getDisplayName());

        ImageView avatar = new ImageView();
        avatar.setFitWidth(100);
        avatar.setFitHeight(100);

        if (userSettings.getAvatarPath() != null) {
            avatar.setImage(
                    new Image(new File(userSettings.getAvatarPath()).toURI().toString())
            );
        }

        Button changeAvatar = new Button("Change avatar");
        changeAvatar.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            File f = fc.showOpenDialog(null);
            if (f != null) {
                avatar.setImage(new Image(f.toURI().toString()));
                userSettings.setAvatarPath(f.getAbsolutePath());
            }
        });

        root.getChildren().addAll(
                new Label("Display name"),
                nameField,
                avatar,
                changeAvatar
        );

        dialog.getDialogPane().setContent(root);

        dialog.showAndWait().ifPresent(bt -> {
            if (bt == save) {
                userSettings.setDisplayName(nameField.getText());
                localPeer.setName(nameField.getText());
                UserDAO.updateUsername(localPeer.getId(), nameField.getText());
                conversationListView.refresh();
            }
        });
    }

    // ================= SIGNAL =================
    private void handleSignal(Message msg) {

        switch (msg.getType()) {

            case IMAGE -> handleFileMeta(msg);

            case FILE_META -> handleFileMeta(msg);

            case RECALL -> handleRecall(msg);

            case FRIEND_REQUEST -> handleFriendRequest(msg);
            case FRIEND_ACCEPT -> handleFriendAccept(msg);
            case UNFRIEND -> handleUnfriend(msg);

            case GROUP_INVITE -> handleGroupInvite(msg);
            case GROUP_TEXT -> handleGroupText(msg);
            case GROUP_DELETE -> handleGroupDelete(msg);

            case READ_RECEIPT -> handleReadReceipt(msg);
            case GROUP_ADD_MEMBER -> handleGroupAddMember(msg);

        }
    }

    private void handleGroupAddMember(Message msg) {

        Group g = GroupDAO.loadGroups(localPeer.getId())
                .get(msg.getGroupId());
        if (g == null) return;

        String newMemberId = msg.getContent();
        if (!g.getMembers().contains(newMemberId)) {
            g.getMembers().add(newMemberId);
            GroupDAO.saveMember(g.getId(), newMemberId);
        }

        conversations.computeIfAbsent(
                g.getId(),
                id -> {
                    Conversation c = new Conversation(g);
                    conversationListView.getItems().add(c);
                    return c;
                }
        );

        showNotification("Group",
                "Nhóm " + g.getName() + " có thành viên mới");
    }

    private void handleRecall(Message recall) {

        Conversation c;

        if (recall.getGroupId() != null) {
            c = conversations.get(recall.getGroupId());
        } else {
            // 🔥 PRIVATE CHAT → lấy theo peer còn lại
            String peerId = recall.getFrom().equals(localPeer.getId())
                    ? recall.getTarget()
                    : recall.getFrom();

            c = conversations.get(peerId);
        }

        if (c == null) return;

        c.getMessages().stream()
                .filter(m -> m.getId().equals(recall.getReplyToMessageId()))
                .findFirst()
                .ifPresent(m -> m.setRecalled(true));

        refreshChat();
    }

    private void handleFileMeta(Message msg) {

        Conversation c;

        // ===== XÁC ĐỊNH CONVERSATION =====
        if (msg.getGroupId() != null) {
            c = conversations.computeIfAbsent(
                    msg.getGroupId(),
                    id -> new Conversation(
                            GroupDAO.loadGroups(localPeer.getId()).get(id)
                    )
            );
        } else {
            c = conversations.computeIfAbsent(
                    msg.getFrom(),
                    id -> new Conversation(findPeerById(id))
            );
        }

        // ===== 1️⃣ HIỂN THỊ NGAY (PLACEHOLDER) =====
        c.addMessage(msg);

        boolean mine = msg.getFrom().equals(localPeer.getId());
        displayMessage(msg, mine);   // 🔥 hiện ngay, chưa cần file

        conversationListView.refresh();

        // ===== 2️⃣ NHẬN FILE Ở THREAD RIÊNG =====
        new Thread(() -> {

            try {
                Peer sender = findPeerById(msg.getFrom());
                if (sender == null || sender.getAddress() == null) return;

                // ===== IMAGE =====
                if (msg.getType() == Message.Type.IMAGE) {

                    File dir = new File("received_images");
                    dir.mkdirs();

                    File saveTo = new File(
                            dir,
                            msg.getId() + "_" + new File(msg.getFileName()).getName()
                    );

                    FileTransferService.receiveFile(
                            saveTo,
                            sender.getAddress().getHostAddress(),
                            msg.getFilePort(),
                            msg.getFileSize()
                    );

                    Platform.runLater(() -> {
                        msg.setFileName(saveTo.getAbsolutePath());
                        refreshChat();   // 🔥 cập nhật ảnh thật
                    });
                }

                // ===== VOICE (.wav) =====
                else if (msg.getType() == Message.Type.FILE_META
                        && msg.getFileName() != null
                        && msg.getFileName().endsWith(".wav")) {

                    File dir = new File("received_voice");
                    dir.mkdirs();

                    File saveTo = new File(
                            dir,
                            msg.getId() + "_" + new File(msg.getFileName()).getName()
                    );

                    FileTransferService.receiveFile(
                            saveTo,
                            sender.getAddress().getHostAddress(),
                            msg.getFilePort(),
                            msg.getFileSize()
                    );

                    Platform.runLater(() -> {
                        msg.setFileName(saveTo.getAbsolutePath());
                        refreshChat();
                    });
                }

                // ===== FILE KHÁC =====
                else if (msg.getType() == Message.Type.FILE_META) {

                    File dir = new File("received_files");
                    dir.mkdirs();

                    File saveTo = new File(
                            dir,
                            msg.getId() + "_" + new File(msg.getFileName()).getName()
                    );

                    FileTransferService.receiveFile(
                            saveTo,
                            sender.getAddress().getHostAddress(),
                            msg.getFilePort(),
                            msg.getFileSize()
                    );

                    Platform.runLater(() -> {
                        msg.setFileName(saveTo.getAbsolutePath());
                        refreshChat();
                    });
                }

            } catch (Exception e) {
                e.printStackTrace();
            }

        }).start();
    }

    private void displayFileMessage(Message msg, boolean mine) {

        boolean recalled = msg.isRecalled();

        VBox box = new VBox(4);
        box.setStyle(
                "-fx-background-color:" +
                        (mine ? "#0084ff" : "#f0f2f5") +
                        "; -fx-padding:10; -fx-background-radius:12;"
        );

        // ===== FILE NAME =====
        String fileName = recalled
                ? "File đã bị thu hồi"
                : "📄 " + new File(msg.getFileName()).getName();

        Label name = new Label(fileName);
        name.setStyle(mine
                ? "-fx-text-fill:white; -fx-font-weight:bold;"
                : "-fx-text-fill:black; -fx-font-weight:bold;"
        );

        // ===== CLICK TO DOWNLOAD =====
        if (!recalled) {
            name.setOnMouseClicked(e -> {

                FileChooser fc = new FileChooser();
                fc.setInitialFileName(msg.getFileName());

                File saveTo = fc.showSaveDialog(chatMessagesArea.getScene().getWindow());
                if (saveTo == null) return;

                Peer sender = findPeerById(msg.getFrom());
                if (sender == null || sender.getAddress() == null) {
                    showAlert("Download failed", "Sender is offline");
                    return;
                }

                FileTransferService.receiveFile(
                        saveTo,
                        sender.getAddress().getHostAddress(),
                        msg.getFilePort(),
                        msg.getFileSize()
                );
            });
        }

        // ===== FILE SIZE =====
        Label size = new Label(
                recalled ? "" : (msg.getFileSize() / 1024) + " KB"
        );
        size.setStyle(mine ? "-fx-text-fill:white;" : "-fx-text-fill:black;");

        // ===== TIME (THÊM PHẦN NÀY) =====
        Label time = new Label(msg.getTimestamp());
        time.setStyle(
                mine
                        ? "-fx-font-size:10; -fx-text-fill:#e0e0e0;"
                        : "-fx-font-size:10; -fx-text-fill:#888;"
        );

        box.getChildren().addAll(name, size, time);

        HBox wrap = new HBox(box);
        wrap.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        wrap.setPadding(new Insets(4));

        // ===== CONTEXT MENU (RECALL) =====
        if (mine && !recalled) {
            ContextMenu menu = new ContextMenu();
            MenuItem recall = new MenuItem("Thu hồi file");
            recall.setOnAction(e -> recallMessage(msg));
            menu.getItems().add(recall);

            box.setOnContextMenuRequested(e ->
                    menu.show(box, e.getScreenX(), e.getScreenY())
            );
        }

        if (msg.getFileName().endsWith(".wav")) {

            if (msg.isRecalled()) {
                name.setText("🎤 Voice message đã bị thu hồi");
                name.setDisable(true);
            } else {
                name.setText("🎤 Voice message (Click to play)");
            }

            File voiceFile = new File(msg.getFileName());

            name.setOnMouseClicked(e -> {
                if (!voiceFile.exists()) return;

                MediaPlayer mp = new MediaPlayer(
                        new Media(voiceFile.toURI().toString())
                );
                mp.play();
            });
        }

        chatMessagesArea.getChildren().add(wrap);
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
        refreshChat();
    }

    private void refreshChat() {
        if (selectedConversation == null) return;

        chatMessagesArea.getChildren().clear();

        for (Message m : selectedConversation.getMessages()) {
            boolean mine = m.getFrom().equals(localPeer.getId());

            switch (m.getType()) {
                case FILE_META -> displayFileMessage(m, mine);
                case IMAGE -> displayImageMessage(m, mine);
                default -> displayMessage(m, mine);
            }
        }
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

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Conversation Info");

        ButtonType closeBtn =
                new ButtonType("Close", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().add(closeBtn);

        VBox root = new VBox(14);
        root.setPadding(new Insets(16));
        root.setPrefWidth(320);

        // ===== TITLE =====
        Label title = new Label(selectedConversation.getName());
        title.setFont(Font.font(18));
        title.setStyle("-fx-font-weight: bold;");

        Label type = new Label(
                selectedConversation.isGroup() ? "Group chat" : "Private chat"
        );
        type.setTextFill(Color.GRAY);

        root.getChildren().addAll(title, type, new Separator());

        // ===== GROUP OPTIONS =====
        if (selectedConversation.isGroup()) {

            Button membersBtn = createActionButton("👥 View members");
            membersBtn.setOnAction(e -> {
                dialog.close();
                showGroupMembers(selectedConversation.getGroup());
            });

            Button addMemberBtn = createActionButton("➕ Add member");
            addMemberBtn.setOnAction(e -> {
                dialog.close();
                openAddMemberDialog(selectedConversation.getGroup());
            });

            Button leaveBtn = createDangerButton("🚪 Leave group");
            leaveBtn.setOnAction(e -> {
                dialog.close();
                leaveGroup();
            });

            root.getChildren().addAll(
                    membersBtn,
                    addMemberBtn,
                    leaveBtn
            );
        }
        // ===== PRIVATE OPTIONS =====
        else {

            Button unfriendBtn = createDangerButton("❌ Unfriend");
            unfriendBtn.setOnAction(e -> {
                dialog.close();
                unfriend();
            });

            root.getChildren().add(unfriendBtn);
        }

        dialog.getDialogPane().setContent(root);
        dialog.showAndWait();
    }
    private Button createActionButton(String text) {
        Button btn = new Button(text);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setStyle("""
        -fx-background-color: #f2f3f5;
        -fx-padding: 10 14;
        -fx-font-size: 13;
        -fx-background-radius: 8;
    """);
        return btn;
    }
    private Button createDangerButton(String text) {
        Button btn = new Button(text);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setStyle("""
        -fx-background-color: #ffecec;
        -fx-text-fill: #c0392b;
        -fx-padding: 10 14;
        -fx-font-size: 13;
        -fx-background-radius: 8;
    """);
        return btn;
    }

    private void openAddMemberDialog(Group g) {

        List<Peer> candidates = friends.stream()
                .map(this::findPeerById)
                .filter(p -> !g.getMembers().contains(p.getId()))
                .toList();

        ChoiceDialog<Peer> dialog =
                new ChoiceDialog<>(null, candidates);

        dialog.setTitle("Add member");
        dialog.setHeaderText("Add member to " + g.getName());

        dialog.showAndWait().ifPresent(p -> {

            g.getMembers().add(p.getId());
            GroupDAO.saveMember(g.getId(), p.getId());

            Message m = Message.groupAddMember(
                    localPeer, g.getId(), g.getName(), p.getId()
            );

            for (String memberId : g.getMembers()) {
                if (memberId.equals(localPeer.getId())) continue;
                Peer peer = findPeerById(memberId);
                if (peer != null && peer.getAddress() != null) {
                    messageService.sendSignalMessage(m, peer);
                }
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
                setGraphic(null);
                setContextMenu(null);
                return;
            }

            /* ========== AVATAR ========== */
            Circle avatarCircle = new Circle(22);
            avatarCircle.setFill(Color.web("#6f6fdc"));

            String firstChar = c.getName().substring(0, 1).toUpperCase();
            Label avatarText = new Label(firstChar);
            avatarText.setStyle("""
            -fx-text-fill: white;
            -fx-font-size: 16;
            -fx-font-weight: bold;
        """);

            StackPane avatar = new StackPane(avatarCircle, avatarText);
            avatar.setMinSize(44, 44);

            /* ========== ONLINE DOT (CHỈ KHI ONLINE & PRIVATE) ========== */
            boolean online = !c.isGroup() && isPeerOnline(c.getId());
            Circle onlineDot = new Circle(5, Color.web("#31a24c"));
            StackPane.setAlignment(onlineDot, Pos.BOTTOM_RIGHT);
            StackPane.setMargin(onlineDot, new Insets(0, 3, 3, 0));

            StackPane avatarWrap = new StackPane(avatar);
            if (online) {
                avatarWrap.getChildren().add(onlineDot);
            }

            /* ========== NAME + LAST MESSAGE ========== */
            Label name = new Label(c.getName());

            String lastMsgText = c.getMessages().isEmpty()
                    ? ""
                    : c.getMessages()
                    .get(c.getMessages().size() - 1)
                    .getContent();

            Label lastMsg = new Label(lastMsgText);
            lastMsg.setMaxWidth(220);
            lastMsg.setEllipsisString("...");
            lastMsg.setWrapText(false);

            /* ===== STYLE THEO SELECT ===== */
            if (isSelected()) {
                name.setStyle("""
                -fx-font-size: 14;
                -fx-font-weight: bold;
                -fx-text-fill: black;
            """);

                lastMsg.setStyle("""
                -fx-text-fill: #050505;
                -fx-font-size: 12;
            """);
            } else {
                name.setStyle("""
                -fx-font-size: 14;
                -fx-font-weight: bold;
                -fx-text-fill: #050505;
            """);

                lastMsg.setStyle("""
                -fx-text-fill: #65676b;
                -fx-font-size: 12;
            """);
            }

            VBox textBox = new VBox(4, name, lastMsg);

            /* ========== ROOT LAYOUT ========== */
            HBox root = new HBox(12, avatarWrap, textBox);
            root.setAlignment(Pos.CENTER_LEFT);
            root.setPadding(new Insets(10, 14, 10, 14));

            /* ========== BACKGROUND SELECT / HOVER ========== */
            if (isSelected()) {
                root.setStyle("-fx-background-color:#e7f3ff;");
            } else {
                root.setStyle("-fx-background-color: transparent;");
            }

            root.setOnMouseEntered(e -> {
                if (!isSelected()) {
                    root.setStyle("-fx-background-color:#f2f3f5;");
                }
            });

            root.setOnMouseExited(e -> {
                if (!isSelected()) {
                    root.setStyle("-fx-background-color: transparent;");
                }
            });

            setGraphic(root);

            /* ========== CONTEXT MENU ========== */
            ContextMenu menu = new ContextMenu();

            if (c.isGroup()) {
                MenuItem leaveGroup = new MenuItem("Leave group");
                leaveGroup.setOnAction(e -> leaveGroupUI(c));

                MenuItem deleteGroup = new MenuItem("Delete group");
                deleteGroup.setOnAction(e -> deleteGroupUI(c));

                menu.getItems().addAll(leaveGroup, deleteGroup);
            } else {
                MenuItem unfriend = new MenuItem("Unfriend");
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
