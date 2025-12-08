package com.p2p;

import com.p2p.controller.MainController;
import com.p2p.model.Peer;
import com.p2p.service.MessageService;
import com.p2p.service.PeerDiscoveryService;
import com.p2p.service.VoiceCallService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.net.InetAddress;
import java.util.Random;

import static  com.p2p.model.Message.Type.*;

/**
 * Main Application - P2P Chat & Voice Call
 *
 * Ứng dụng hoàn chỉnh kết hợp:
 * 1. P2P Text Chat (UDP Multicast)
 * 2. P2P Voice Call (UDP Streaming)
 * 3. Peer Discovery (UDP Broadcast)
 *
 * Không sử dụng TCP Server - toàn bộ P2P
 */
public class P2PApplication extends Application {
    private PeerDiscoveryService discoveryService;
    private MessageService messageService;
    private VoiceCallService voiceCallService;
    private Peer localPeer;

    @Override
    public void start(Stage primaryStage) {
        try {
            // Bước 1: Nhập tên người dùng
            String userName = promptUserName();
            if (userName == null || userName.trim().isEmpty()) {
                System.exit(0);
                return;
            }

            // Bước 2: Khởi tạo local peer
            localPeer = createLocalPeer(userName);

            // Bước 3: Khởi động các services
            startServices();

            // Bước 4: Tạo UI
            Scene scene = createMainUI(primaryStage);

            // Bước 5: Hiển thị window
            primaryStage.setTitle("P2P Chat & Voice - " + userName);
            primaryStage.setScene(scene);
            primaryStage.setWidth(1000);
            primaryStage.setHeight(700);
            primaryStage.show();

            // Bước 6: Xử lý đóng ứng dụng
            primaryStage.setOnCloseRequest(e -> {
                shutdown();
                Platform.exit();
                System.exit(0);
            });

            System.out.println("✅ Application started successfully!");
            System.out.println("📍 Local Peer: " + localPeer);

        } catch (Exception e) {
            e.printStackTrace();
            showError("Startup Error",
                    "Failed to start application: " + e.getMessage());
            Platform.exit();
        }
    }

    /**
     * Prompt người dùng nhập tên
     */
    private String promptUserName() {
        TextInputDialog dialog = new TextInputDialog("User" + new Random().nextInt(1000));
        dialog.setTitle("P2P Chat & Voice");
        dialog.setHeaderText("Welcome to P2P Chat & Voice Application");
        dialog.setContentText("Enter your name:");

        return dialog.showAndWait().orElse(null);
    }

    /**
     * Tạo local peer với port ngẫu nhiên
     */
    private Peer createLocalPeer(String name) throws Exception {
        InetAddress localAddress = InetAddress.getLocalHost();

        // Random port để tránh conflict khi chạy nhiều instance trên 1 máy
        int textPort = 50000 + new Random().nextInt(1000);
        int voicePort = 51000 + new Random().nextInt(1000);

        return new Peer(name, localAddress, textPort, voicePort);
    }

    /**
     * Khởi động tất cả services
     */
    private void startServices() throws Exception {
        // Discovery Service
        discoveryService = new PeerDiscoveryService(localPeer);
        discoveryService.start();

        // Message Service
        messageService = new MessageService(localPeer);
        messageService.start();

        // Voice Call Service
        voiceCallService = new VoiceCallService(localPeer, messageService);
        voiceCallService.start();
    }

    /**
     * Tạo main UI
     */
    private Scene createMainUI(Stage stage) {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #F5F5F5;");

        // LEFT: Peer List
        VBox leftPane = createPeerListPane();
        root.setLeft(leftPane);

        // CENTER: Chat Area
        VBox centerPane = createChatPane(stage);
        root.setCenter(centerPane);

        return new Scene(root);
    }

    /**
     * Tạo panel danh sách peer
     */
    private VBox createPeerListPane() {
        VBox pane = new VBox(10);
        pane.setPadding(new Insets(15));
        pane.setStyle("-fx-background-color: white;");
        pane.setPrefWidth(250);

        // Header
        Label header = new Label("📡 Online Peers");
        header.setFont(Font.font("System", FontWeight.BOLD, 16));

        // Peer info
        Label peerInfo = new Label();
        peerInfo.setWrapText(true);
        peerInfo.setFont(Font.font("System", 11));
        peerInfo.setTextFill(Color.GRAY);
        peerInfo.setText(String.format("You: %s\n%s:%d",
                localPeer.getName(),
                localPeer.getAddress().getHostAddress(),
                localPeer.getTextPort()
        ));

        Separator sep = new Separator();

        // Peer list
        ListView<Peer> peerListView = new ListView<>();
        peerListView.setItems(discoveryService.getPeers());
        peerListView.setCellFactory(lv -> new PeerListCell());
        VBox.setVgrow(peerListView, Priority.ALWAYS);

        // Call controls
        HBox callControls = createCallControls(peerListView);

        pane.getChildren().addAll(header, peerInfo, sep, peerListView, callControls);

        return pane;
    }

    /**
     * Tạo controls cho voice call
     */
    private HBox createCallControls(ListView<Peer> peerListView) {
        HBox controls = new HBox(5);
        controls.setAlignment(Pos.CENTER);

        Button callButton = new Button("📞 Call");
        callButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white;");
        callButton.setPrefWidth(100);

        Button hangupButton = new Button("📴 Hangup");
        hangupButton.setStyle("-fx-background-color: #F44336; -fx-text-fill: white;");
        hangupButton.setPrefWidth(100);
        hangupButton.setDisable(true);

        Label statusLabel = new Label("Ready");
        statusLabel.setFont(Font.font("System", 11));
        statusLabel.setTextFill(Color.GRAY);

        // Event handlers
        callButton.setOnAction(e -> {
            Peer selected = peerListView.getSelectionModel().getSelectedItem();
            if (selected != null) {
                voiceCallService.startCall(selected);
                statusLabel.setText("Calling...");
            } else {
                showError("No Selection", "Please select a peer to call.");
            }
        });

        hangupButton.setOnAction(e -> {
            voiceCallService.endCall();
            statusLabel.setText("Ready");
            hangupButton.setDisable(true);
            callButton.setDisable(false);
        });

        // Callbacks
        voiceCallService.setOnCallStateChanged((peer, type) -> {
            Platform.runLater(() -> {
                switch (type) {
                    case CALL_REQUEST:
                        statusLabel.setText("Calling " + peer.getName() + "...");
                        break;
                    case CALL_ACCEPT:
                        statusLabel.setText("🔊 Connected");
                        callButton.setDisable(true);
                        hangupButton.setDisable(false);
                        break;
                    case CALL_END:
                        statusLabel.setText("Ready");
                        callButton.setDisable(false);
                        hangupButton.setDisable(true);
                        break;
                }
            });
        });

        voiceCallService.setOnSignalReceived(signal -> {
            Platform.runLater(() -> {
                handleVoiceSignal(signal, peerListView, statusLabel,
                        callButton, hangupButton);
            });
        });

        VBox callBox = new VBox(5, controls, statusLabel);
        callBox.setAlignment(Pos.CENTER);
        controls.getChildren().addAll(callButton, hangupButton);

        return controls;
    }

    /**
     * Xử lý voice signal
     */
    private void handleVoiceSignal(com.p2p.model.Message signal,
                                   ListView<Peer> peerListView,
                                   Label statusLabel,
                                   Button callButton,
                                   Button hangupButton) {
        switch (signal.getType()) {
            case CALL_REQUEST:
                Peer caller = findPeerById(signal.getFrom());
                if (caller != null) {
                    handleIncomingCall(signal, caller);
                }
                break;

            case CALL_ACCEPT:
                Peer acceptedPeer = findPeerById(signal.getFrom());
                if (acceptedPeer != null) {
                    voiceCallService.handleCallAccepted(acceptedPeer);
                }
                break;

            case CALL_REJECT:
                showInfo("Call Rejected", signal.getFromName() + " rejected your call.");
                statusLabel.setText("Ready");
                callButton.setDisable(false);
                break;

            case CALL_END:
                showInfo("Call Ended", signal.getFromName() + " ended the call.");
                voiceCallService.endCall();
                break;
        }
    }

    /**
     * Xử lý cuộc gọi đến
     */
    private void handleIncomingCall(com.p2p.model.Message callRequest, Peer caller) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("📞 Incoming Call");
        alert.setHeaderText(caller.getName() + " is calling...");
        alert.setContentText("Do you want to answer?");

        ButtonType answerBtn = new ButtonType("Answer", ButtonBar.ButtonData.OK_DONE);
        ButtonType rejectBtn = new ButtonType("Reject", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(answerBtn, rejectBtn);

        alert.showAndWait().ifPresent(response -> {
            if (response == answerBtn) {
                voiceCallService.acceptCall(callRequest, caller);
            } else {
                voiceCallService.rejectCall(callRequest, caller);
            }
        });
    }

    /**
     * Tìm peer theo ID
     */
    private Peer findPeerById(String peerId) {
        return discoveryService.getPeers().stream()
                .filter(p -> p.getId().equals(peerId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Tạo chat panel
     */
    private VBox createChatPane(Stage stage) {
        VBox pane = new VBox();

        // Header
        HBox header = new HBox();
        header.setPadding(new Insets(15));
        header.setStyle("-fx-background-color: #2196F3;");

        Label title = new Label("💬 Chat Room");
        title.setFont(Font.font("System", FontWeight.BOLD, 18));
        title.setTextFill(Color.WHITE);
        header.getChildren().add(title);

        // Chat area
        VBox chatArea = new VBox(10);
        chatArea.setPadding(new Insets(15));
        chatArea.setStyle("-fx-background-color: #E8F5E9;");

        ScrollPane scrollPane = new ScrollPane(chatArea);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: #E8F5E9;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        // Auto scroll
        chatArea.heightProperty().addListener((obs, old, val) -> {
            scrollPane.setVvalue(1.0);
        });

        // Input area
        HBox inputArea = new HBox(10);
        inputArea.setPadding(new Insets(15));
        inputArea.setStyle("-fx-background-color: white;");

        TextField input = new TextField();
        input.setPromptText("Type a message...");
        input.setFont(Font.font("System", 13));
        HBox.setHgrow(input, Priority.ALWAYS);

        Button sendBtn = new Button("Send");
        sendBtn.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white;");
        sendBtn.setPrefWidth(80);

        inputArea.getChildren().addAll(input, sendBtn);

        // Event handlers
        Runnable sendMessage = () -> {
            String text = input.getText().trim();
            if (!text.isEmpty()) {
                messageService.sendTextMessage(text);
                input.clear();
            }
        };

        sendBtn.setOnAction(e -> sendMessage.run());
        input.setOnAction(e -> sendMessage.run());

        // Message callback
        messageService.setOnMessageReceived(message -> {
            Platform.runLater(() -> {
                VBox bubble = createMessageBubble(message);
                chatArea.getChildren().add(bubble);
            });
        });

        pane.getChildren().addAll(header, scrollPane, inputArea);

        return pane;
    }

    /**
     * Tạo message bubble
     */
    private VBox createMessageBubble(com.p2p.model.Message message) {
        VBox bubble = new VBox(5);
        bubble.setPadding(new Insets(10, 15, 10, 15));
        bubble.setMaxWidth(500);

        boolean isMyMessage = message.getFrom().equals(localPeer.getId());

        // Header
        Label header = new Label(message.getFromName() + " • " +
                formatTime(message.getTimestamp()));
        header.setFont(Font.font("System", FontWeight.BOLD, 11));
        header.setTextFill(isMyMessage ? Color.web("#1B5E20") : Color.web("#0D47A1"));

        // Content
        Label content = new Label(message.getContent());
        content.setWrapText(true);
        content.setFont(Font.font("System", 14));

        bubble.getChildren().addAll(header, content);

        // Style
        if (isMyMessage) {
            bubble.setStyle("-fx-background-color: #C8E6C9; -fx-background-radius: 15; " +
                    "-fx-border-radius: 15;");
            VBox.setMargin(bubble, new Insets(5, 10, 5, 150));
        } else {
            bubble.setStyle("-fx-background-color: white; -fx-background-radius: 15; " +
                    "-fx-border-color: #E0E0E0; -fx-border-radius: 15;");
            VBox.setMargin(bubble, new Insets(5, 150, 5, 10));
        }

        return bubble;
    }

    /**
     * Format timestamp
     */
    private String formatTime(String isoTime) {
        try {
            java.time.LocalDateTime time = java.time.LocalDateTime.parse(isoTime);
            return time.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Custom cell cho peer list
     */
    private static class PeerListCell extends ListCell<Peer> {
        @Override
        protected void updateItem(Peer peer, boolean empty) {
            super.updateItem(peer, empty);

            if (empty || peer == null) {
                setText(null);
                setGraphic(null);
            } else {
                VBox box = new VBox(3);

                Label name = new Label(peer.getName());
                name.setFont(Font.font("System", FontWeight.BOLD, 13));

                Label ip = new Label(peer.getAddress().getHostAddress());
                ip.setFont(Font.font("System", 10));
                ip.setTextFill(Color.GRAY);

                box.getChildren().addAll(name, ip);
                setGraphic(box);
            }
        }
    }

    /**
     * Hiển thị lỗi
     */
    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Hiển thị thông tin
     */
    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Shutdown tất cả services
     */
    private void shutdown() {
        System.out.println("🛑 Shutting down...");

        if (voiceCallService != null) {
            voiceCallService.stop();
        }

        if (messageService != null) {
            messageService.stop();
        }

        if (discoveryService != null) {
            discoveryService.stop();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}