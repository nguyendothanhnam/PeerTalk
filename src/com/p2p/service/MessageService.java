package com.p2p.service;

import  com.p2p.model.Message;
import  com.p2p.model.Peer;
import  com.p2p.util.JsonUtil;
import javafx.application.Platform;

import java.net.*;
import java.util.function.Consumer;

/**
 * ═══════════════════════════════════════════════════════════════
 * SERVICE XỬ LÝ TEXT MESSAGING P2P
 * ═══════════════════════════════════════════════════════════════
 *
 * CHỨC NĂNG:
 * 1. Gửi tin nhắn văn bản broadcast đến tất cả peer
 * 2. Nhận tin nhắn từ các peer khác
 * 3. Gửi signal message cho voice call (unicast)
 *
 * CƠ CHẾ HOẠT ĐỘNG:
 * - Sử dụng UDP Multicast để broadcast tin nhắn
 * - Multicast Group: 230.0.0.1:4446 (cùng với PeerDiscoveryService)
 * - Không cần server trung tâm - hoàn toàn P2P
 *
 * FLOW TIN NHẮN:
 * 1. User gõ tin nhắn → sendTextMessage()
 * 2. Tạo Message object → convert to JSON
 * 3. Gửi UDP packet đến multicast group
 * 4. Tất cả peer trong group nhận được
 * 5. Parse JSON → callback đến UI để hiển thị
 *
 * ═══════════════════════════════════════════════════════════════
 */
public class MessageService {

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // CONSTANTS - Cấu hình mạng
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Multicast group address - dùng chung với Discovery Service
     * 230.0.0.0 - 238.255.255.255 là range cho multicast
     */
    private static final String MULTICAST_GROUP = "230.0.0.1";

    /**
     * Port cho multicast group
     * Dùng chung với discovery để tiết kiệm socket
     */
    private static final int MULTICAST_PORT = 4446;

    /**
     * Kích thước buffer cho nhận tin nhắn
     * 65KB - đủ lớn cho tin nhắn dài + JSON overhead
     */
    private static final int BUFFER_SIZE = 65536;

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // INSTANCE VARIABLES
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /** Peer hiện tại (local peer) */
    private final Peer localPeer;

    /** MulticastSocket để gửi/nhận tin nhắn broadcast */
    private MulticastSocket multicastSocket;

    /** InetAddress của multicast group */
    private InetAddress multicastGroup;

    /** Flag kiểm soát vòng lặp listener */
    private volatile boolean running = false;

    /** Thread lắng nghe tin nhắn đến */
    private Thread listenerThread;

    /**
     * Callback function được gọi khi có tin nhắn mới
     * UI đăng ký callback này để cập nhật giao diện
     */
    private Consumer<Message> onMessageReceived;

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // CONSTRUCTOR
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Khởi tạo MessageService
     *
     * @param localPeer Peer hiện tại
     */
    public MessageService(Peer localPeer) {
        this.localPeer = localPeer;
        System.out.println("📨 MessageService initialized for peer: " +
                localPeer.getName());
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // PUBLIC METHODS - START/STOP SERVICE
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Khởi động Message Service
     *
     * CÁC BƯỚC:
     * 1. Tạo MulticastSocket trên port 4446
     * 2. Join multicast group 230.0.0.1
     * 3. Bật thread lắng nghe tin nhắn đến
     *
     * @throws Exception nếu không thể khởi động service
     */
    public void start() throws Exception {
        if (running) {
            System.out.println("⚠️ MessageService already running");
            return;
        }

        System.out.println("🚀 Starting MessageService...");

        // Bước 1: Tạo MulticastSocket
        multicastSocket = new MulticastSocket(MULTICAST_PORT);

        // Bước 2: Parse multicast group address
        multicastGroup = InetAddress.getByName(MULTICAST_GROUP);

        // Bước 3: Join multicast group
        // Chỉ peer join group mới nhận được message
        multicastSocket.joinGroup(multicastGroup);

        // Bước 4: Set TTL (Time To Live)
        // TTL = 1 nghĩa là chỉ trong LAN, không route ra ngoài
        multicastSocket.setTimeToLive(1);

        running = true;

        System.out.println("✅ MessageService started");
        System.out.println("   Multicast Group: " + MULTICAST_GROUP);
        System.out.println("   Port: " + MULTICAST_PORT);

        // Bước 5: Bắt đầu lắng nghe tin nhắn
        startMessageListener();
    }

    /**
     * Dừng Message Service
     *
     * CÁC BƯỚC:
     * 1. Set flag running = false
     * 2. Leave multicast group
     * 3. Đóng socket
     * 4. Interrupt listener thread
     */
    public void stop() {
        if (!running) {
            return;
        }

        System.out.println("🛑 Stopping MessageService...");

        running = false;

        try {
            // Leave multicast group
            if (multicastSocket != null && multicastGroup != null) {
                multicastSocket.leaveGroup(multicastGroup);
            }

            // Đóng socket
            if (multicastSocket != null) {
                multicastSocket.close();
            }

            // Interrupt listener thread
            if (listenerThread != null) {
                listenerThread.interrupt();
            }

            System.out.println("✅ MessageService stopped");

        } catch (Exception e) {
            System.err.println("❌ Error stopping MessageService: " +
                    e.getMessage());
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // PRIVATE METHODS - MESSAGE LISTENING
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Bắt đầu thread lắng nghe tin nhắn đến
     *
     * THREAD NÀY:
     * - Chạy vòng lặp vô hạn (cho đến khi running = false)
     * - Receive UDP packet từ multicast socket
     * - Parse JSON → Message object
     * - Xử lý message
     */
    private void startMessageListener() {
        listenerThread = new Thread(() -> {
            System.out.println("👂 Message listener thread started");

            byte[] buffer = new byte[BUFFER_SIZE];

            while (running) {
                try {
                    // Tạo DatagramPacket để nhận data
                    DatagramPacket packet = new DatagramPacket(
                            buffer,
                            buffer.length
                    );

                    // BLOCKING CALL - đợi cho đến khi nhận được packet
                    multicastSocket.receive(packet);

                    // Chuyển bytes → string (JSON)
                    String json = new String(
                            packet.getData(),
                            0,
                            packet.getLength()
                    );

                    // Parse JSON → Message object
                    Message message = JsonUtil.fromJson(json);

                    // Xử lý message nếu parse thành công
                    if (message != null) {
                        handleReceivedMessage(message);
                    } else {
                        System.err.println("⚠️ Failed to parse message: " + json);
                    }

                } catch (SocketException e) {
                    // Socket đã đóng - normal khi stop service
                    if (running) {
                        System.err.println("❌ Socket error: " + e.getMessage());
                    }
                } catch (Exception e) {
                    if (running) {
                        System.err.println("❌ Error receiving message: " +
                                e.getMessage());
                        e.printStackTrace();
                    }
                }
            }

            System.out.println("👂 Message listener thread stopped");

        }, "MessageListener-Thread");

        // Đặt làm daemon thread - tự động dừng khi app thoát
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    /**
     * Xử lý message nhận được
     *
     * LOGIC:
     * 1. Bỏ qua HEARTBEAT (đã xử lý ở PeerDiscoveryService)
     * 2. Bỏ qua message từ chính mình
     * 3. Xử lý TEXT message → callback đến UI
     * 4. Xử lý CALL signal (REQUEST/ACCEPT/REJECT/END)
     *
     * @param message Message đã parse từ JSON
     */
    private void handleReceivedMessage(Message message) {
        // Bỏ qua HEARTBEAT - đã xử lý ở Discovery Service
        if (message.getType() == Message.Type.HEARTBEAT) {
            return;
        }

        // Bỏ qua message từ chính mình
        if (message.getFrom() != null &&
                message.getFrom().equals(localPeer.getId())) {
            return;
        }

        // Log message nhận được
        System.out.println("📬 Received " + message.getType() +
                " from " + message.getFromName());

        // Xử lý theo loại message
        switch (message.getType()) {
            case TEXT:
                handleTextMessage(message);
                break;

            case CALL_REQUEST:
            case CALL_ACCEPT:
            case CALL_REJECT:
            case CALL_END:
                // Call signal được xử lý ở VoiceCallService
                // Nhưng vẫn notify qua callback nếu có
                notifyMessageReceived(message);
                break;

            default:
                System.out.println("⚠️ Unknown message type: " +
                        message.getType());
                break;
        }
    }

    /**
     * Xử lý TEXT message
     *
     * @param message Tin nhắn văn bản
     */
    private void handleTextMessage(Message message) {
        System.out.println("💬 Text message: " + message.getContent());

        // Notify UI để hiển thị tin nhắn
        notifyMessageReceived(message);
    }

    /**
     * Notify callback (UI) khi có message mới
     * Platform.runLater để update UI thread an toàn
     *
     * @param message Message cần notify
     */
    private void notifyMessageReceived(Message message) {
        if (onMessageReceived != null) {
            // Chuyển sang JavaFX Application Thread để update UI
            Platform.runLater(() -> {
                onMessageReceived.accept(message);
            });
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // PUBLIC METHODS - SEND MESSAGES
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Gửi tin nhắn văn bản broadcast đến tất cả peer
     *
     * FLOW:
     * 1. Tạo Message object (type = TEXT)
     * 2. Convert Message → JSON string
     * 3. Convert JSON string → bytes
     * 4. Tạo DatagramPacket với destination = multicast group
     * 5. Send qua multicastSocket
     * 6. Tất cả peer trong group sẽ nhận được
     *
     * @param content Nội dung tin nhắn
     */
    public void sendTextMessage(String content) {
        if (!running) {
            System.err.println("❌ MessageService is not running");
            return;
        }

        if (content == null || content.trim().isEmpty()) {
            System.err.println("⚠️ Cannot send empty message");
            return;
        }

        try {
            // Bước 1: Tạo Message object
            Message message = new Message(
                    Message.Type.TEXT,
                    localPeer.getId(),
                    localPeer.getName(),
                    content
            );

            // Bước 2: Serialize to JSON
            String json = JsonUtil.toJson(message);

            // Bước 3: Convert to bytes
            byte[] buffer = json.getBytes("UTF-8");

            // Bước 4: Tạo DatagramPacket
            DatagramPacket packet = new DatagramPacket(
                    buffer,                 // Data
                    buffer.length,          // Length
                    multicastGroup,         // Destination IP
                    MULTICAST_PORT          // Destination Port
            );

            // Bước 5: Send packet
            multicastSocket.send(packet);

            System.out.println("📤 Sent text message: \"" + content + "\"");

            // Bước 6: Thêm tin nhắn của mình vào UI
            // (vì mình không nhận lại message của mình từ multicast)
            notifyMessageReceived(message);

        } catch (Exception e) {
            System.err.println("❌ Error sending text message: " +
                    e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Gửi signal message (cho voice call) - UNICAST
     *
     * KHÁC BIỆT VỚI sendTextMessage():
     * - sendTextMessage() → broadcast qua multicast
     * - sendSignalMessage() → gửi trực tiếp đến 1 peer (unicast)
     *
     * FLOW:
     * 1. Tạo Message object (type = CALL_REQUEST/ACCEPT/...)
     * 2. Convert → JSON → bytes
     * 3. Tạo DatagramPacket với destination = IP:port của target peer
     * 4. Tạo DatagramSocket mới (không dùng multicast socket)
     * 5. Send packet
     * 6. Close socket
     *
     * @param message Signal message (CALL_REQUEST, ACCEPT, REJECT, END)
     * @param targetPeer Peer nhận signal
     */
    public void sendSignalMessage(Message message, Peer targetPeer) {
        if (message == null || targetPeer == null) {
            System.err.println("❌ Invalid signal message or target peer");
            return;
        }

        DatagramSocket unicastSocket = null;

        try {
            // Bước 1: Serialize message to JSON
            String json = JsonUtil.toJson(message);
            byte[] buffer = json.getBytes("UTF-8");

            // Bước 2: Tạo DatagramPacket với destination = target peer
            DatagramPacket packet = new DatagramPacket(
                    buffer,
                    buffer.length,
                    targetPeer.getAddress(),    // IP của target peer
                    targetPeer.getTextPort()    // Port của target peer
            );

            // Bước 3: Tạo socket mới cho unicast
            // (không dùng multicast socket vì đây là unicast)
            unicastSocket = new DatagramSocket();

            // Bước 4: Send packet
            unicastSocket.send(packet);

            System.out.println("📡 Sent signal " + message.getType() +
                    " to " + targetPeer.getName() +
                    " (" + targetPeer.getAddress().getHostAddress() + ":" +
                    targetPeer.getTextPort() + ")");

        } catch (Exception e) {
            System.err.println("❌ Error sending signal message: " +
                    e.getMessage());
            e.printStackTrace();
        } finally {
            // Bước 5: Đóng socket
            if (unicastSocket != null && !unicastSocket.isClosed()) {
                unicastSocket.close();
            }
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // CALLBACK SETTER
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Đăng ký callback để nhận thông báo khi có message mới
     *
     * UI sẽ đăng ký callback này để cập nhật giao diện
     *
     * VÍ DỤ USAGE:
     * <pre>
     * messageService.setOnMessageReceived(message -> {
     *     if (message.getType() == Message.Type.TEXT) {
     *         chatArea.addMessage(message);
     *     }
     * });
     * </pre>
     *
     * @param callback Consumer function nhận Message
     */
    public void setOnMessageReceived(Consumer<Message> callback) {
        this.onMessageReceived = callback;
        System.out.println("✅ Message callback registered");
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // GETTERS
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Kiểm tra service có đang chạy không
     *
     * @return true nếu đang chạy
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * Lấy local peer
     *
     * @return Local peer
     */
    public Peer getLocalPeer() {
        return localPeer;
    }
}