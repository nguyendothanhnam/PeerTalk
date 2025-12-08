package  com.p2p.controller;

import  com.p2p.model.Message;
import  com.p2p.model.Peer;
import  com.p2p.service.MessageService;
import  com.p2p.service.PeerDiscoveryService;
import  com.p2p.service.VoiceCallService;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Controller chính cho UI
 * Quản lý:
 * - Peer list
 * - Chat area (text messages)
 * - Voice call controls
 */
public class MainController {
    @FXML private ListView<Peer> peerListView;
    @FXML private VBox chatArea;
    @FXML private ScrollPane chatScrollPane;
    @FXML private TextField messageInput;
    @FXML private Button sendButton;
    @FXML private Button callButton;
    @FXML private Button hangupButton;
    @FXML private Label callStatusLabel;
    @FXML private Label localPeerLabel;

    private PeerDiscoveryService discoveryService;
    private MessageService messageService;
    private VoiceCallService voiceCallService;
    private Peer localPeer;
    private Stage stage;

    /**
     * Khởi tạo controller với các service
     */
    public void initialize(Stage stage, Peer localPeer,
                           PeerDiscoveryService discoveryService,
                           MessageService messageService,
                           VoiceCallService voiceCallService) {
        this.stage = stage;
        this.localPeer = localPeer;
        this.discoveryService = discoveryService;
        this.messageService = messageService;
        this.voiceCallService = voiceCallService;

        setupUI();
        setupEventHandlers();
        setupServiceCallbacks();
    }

    /**
     * Thiết lập UI ban đầu
     */
    private void setupUI() {
        // Hiển thị thông tin local peer
        localPeerLabel.setText("You: " + localPeer.getName() +
                " (" + localPeer.getAddress().getHostAddress() + ")");

        // Bind peer list
        peerListView.setItems(discoveryService.getPeers());

        // Custom cell factory cho peer list
        peerListView.setCellFactory(lv -> new ListCell<Peer>() {
            @Override
            protected void updateItem(Peer peer, boolean empty) {
                super.updateItem(peer, empty);
                if (empty || peer == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    VBox box = new VBox(2);
                    Label nameLabel = new Label(peer.getName());
                    nameLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
                    Label ipLabel = new Label(peer.getAddress().getHostAddress());
                    ipLabel.setFont(Font.font("System", 11));
                    ipLabel.setTextFill(Color.GRAY);
                    box.getChildren().addAll(nameLabel, ipLabel);
                    setGraphic(box);
                }
            }
        });

        // Voice call controls
        hangupButton.setDisable(true);
        callStatusLabel.setText("Ready");

        // Auto-scroll chat area
        chatArea.heightProperty().addListener((obs, oldVal, newVal) -> {
            chatScrollPane.setVvalue(1.0);
        });
    }

    /**
     * Thiết lập event handlers cho UI components
     */
    private void setupEventHandlers() {
        // Send message khi nhấn button hoặc Enter
        sendButton.setOnAction(e -> sendMessage());
        messageInput.setOnAction(e -> sendMessage());

        // Call button
        callButton.setOnAction(e -> initiateCall());

        // Hangup button
        hangupButton.setOnAction(e -> endCall());

        // Enable/disable call button theo selection
        peerListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldVal, newVal) -> {
                    callButton.setDisable(newVal == null || voiceCallService.isInCall());
                });
    }

    /**
     * Thiết lập callbacks từ services
     */
    private void setupServiceCallbacks() {
        // Callback khi nhận tin nhắn text
        messageService.setOnMessageReceived(this::displayMessage);

        // Callback khi có signal voice call
        voiceCallService.setOnSignalReceived(this::handleVoiceSignal);

        // Callback khi trạng thái call thay đổi
        voiceCallService.setOnCallStateChanged(this::handleCallStateChanged);
    }

    /**
     * Gửi tin nhắn text
     */
    private void sendMessage() {
        String content = messageInput.getText().trim();
        if (content.isEmpty()) return;

        messageService.sendTextMessage(content);
        messageInput.clear();
    }

    /**
     * Hiển thị tin nhắn trong chat area
     */
    private void displayMessage(Message message) {
        // Tạo message bubble
        VBox messageBubble = createMessageBubble(message);
        chatArea.getChildren().add(messageBubble);
    }

    /**
     * Tạo message bubble
     */
    private VBox createMessageBubble(Message message) {
        VBox bubble = new VBox(5);
        bubble.setPadding(new Insets(8, 12, 8, 12));
        bubble.setMaxWidth(400);

        // Kiểm tra nếu là tin nhắn của mình
        boolean isMyMessage = message.getFrom().equals(localPeer.getId());

        // Header: tên + thời gian
        HBox header = new HBox(10);
        Label nameLabel = new Label(message.getFromName());
        nameLabel.setFont(Font.font("System", FontWeight.BOLD, 12));

        Label timeLabel = new Label(formatTime(message.getTimestamp()));
        timeLabel.setFont(Font.font("System", 10));
        timeLabel.setTextFill(Color.GRAY);

        header.getChildren().addAll(nameLabel, timeLabel);

        // Content
        Label contentLabel = new Label(message.getContent());
        contentLabel.setWrapText(true);
        contentLabel.setFont(Font.font("System", 13));

        bubble.getChildren().addAll(header, contentLabel);

        // Style theo người gửi
        if (isMyMessage) {
            bubble.setStyle("-fx-background-color: #DCF8C6; -fx-background-radius: 10;");
            bubble.setAlignment(Pos.CENTER_RIGHT);
            VBox.setMargin(bubble, new Insets(5, 10, 5, 100));
        } else {
            bubble.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 10; " +
                    "-fx-border-color: #E0E0E0; -fx-border-radius: 10;");
            bubble.setAlignment(Pos.CENTER_LEFT);
            VBox.setMargin(bubble, new Insets(5, 100, 5, 10));
        }

        return bubble;
    }

    /**
     * Format timestamp
     */
    private String formatTime(String isoTime) {
        try {
            LocalDateTime time = LocalDateTime.parse(isoTime);
            return time.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Bắt đầu cuộc gọi
     */
    private void initiateCall() {
        Peer selectedPeer = peerListView.getSelectionModel().getSelectedItem();
        if (selectedPeer == null) {
            showAlert("No Peer Selected", "Please select a peer to call.");
            return;
        }

        voiceCallService.startCall(selectedPeer);
        callStatusLabel.setText("Calling " + selectedPeer.getName() + "...");
        callButton.setDisable(true);
    }

    /**
     * Kết thúc cuộc gọi
     */
    private void endCall() {
        voiceCallService.endCall();
        callStatusLabel.setText("Ready");
        hangupButton.setDisable(true);
        callButton.setDisable(false);
    }

    /**
     * Xử lý voice signal (CALL_REQUEST, ACCEPT, REJECT, END)
     */
    private void handleVoiceSignal(Message signal) {
        switch (signal.getType()) {
            case CALL_REQUEST:
                handleIncomingCall(signal);
                break;

            case CALL_ACCEPT:
                // Peer chấp nhận cuộc gọi của mình
                Peer acceptedPeer = findPeerById(signal.getFrom());
                if (acceptedPeer != null) {
                    voiceCallService.handleCallAccepted(acceptedPeer);
                }
                break;

            case CALL_REJECT:
                showAlert("Call Rejected",
                        signal.getFromName() + " rejected your call.");
                callStatusLabel.setText("Ready");
                callButton.setDisable(false);
                break;

            case CALL_END:
                showAlert("Call Ended",
                        signal.getFromName() + " ended the call.");
                endCall();
                break;
        }
    }

    /**
     * Xử lý cuộc gọi đến
     */
    private void handleIncomingCall(Message callRequest) {
        Peer caller = findPeerById(callRequest.getFrom());
        if (caller == null) return;

        // Hiển thị dialog
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Incoming Call");
        alert.setHeaderText(caller.getName() + " is calling...");
        alert.setContentText("Do you want to answer?");

        ButtonType answerButton = new ButtonType("Answer");
        ButtonType rejectButton = new ButtonType("Reject", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(answerButton, rejectButton);

        Optional<ButtonType> result = alert.showAndWait();

        if (result.isPresent() && result.get() == answerButton) {
            voiceCallService.acceptCall(callRequest, caller);
        } else {
            voiceCallService.rejectCall(callRequest, caller);
        }
    }

    /**
     * Xử lý thay đổi trạng thái cuộc gọi
     */
    private void handleCallStateChanged(Peer peer, Message.Type type) {
        switch (type) {
            case CALL_REQUEST:
                callStatusLabel.setText("Calling " + peer.getName() + "...");
                break;

            case CALL_ACCEPT:
                callStatusLabel.setText("Connected with " + peer.getName());
                callButton.setDisable(true);
                hangupButton.setDisable(false);
                break;

            case CALL_END:
                callStatusLabel.setText("Ready");
                callButton.setDisable(false);
                hangupButton.setDisable(true);
                break;
        }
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
     * Hiển thị alert dialog
     */
    private void showAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}