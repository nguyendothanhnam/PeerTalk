package  com.p2p.service;

import  com.p2p.model.Message;
import  com.p2p.model.Peer;
import  com.p2p.util.JsonUtil;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.net.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Service chịu trách nhiệm phát hiện các peer trong mạng LAN
 * Sử dụng UDP Multicast để broadcast và nhận thông tin peer
 *
 * Cơ chế hoạt động:
 * 1. Gửi HEARTBEAT broadcast mỗi 2 giây
 * 2. Lắng nghe HEARTBEAT từ các peer khác
 * 3. Thêm peer mới vào danh sách
 * 4. Loại bỏ peer không còn hoạt động (timeout > 10s)
 */
public class PeerDiscoveryService {
    // Multicast group address và port
    private static final String MULTICAST_GROUP = "230.0.0.1";
    private static final int MULTICAST_PORT = 4446;

    private final Peer localPeer;
    private final ObservableList<Peer> peers;
    private MulticastSocket socket;
    private InetAddress group;
    private boolean running = false;

    // Executor để chạy các task định kỳ
    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(3);

    public PeerDiscoveryService(Peer localPeer) {
        this.localPeer = localPeer;
        this.peers = FXCollections.observableArrayList();
    }

    /**
     * Khởi động service discovery
     */
    public void start() throws Exception {
        if (running) return;

        running = true;

        // Tạo multicast socket
        socket = new MulticastSocket(MULTICAST_PORT);
        group = InetAddress.getByName(MULTICAST_GROUP);

        // Join multicast group
        socket.joinGroup(group);
        socket.setTimeToLive(1); // Chỉ trong LAN

        System.out.println("✅ Peer Discovery started on " +
                MULTICAST_GROUP + ":" + MULTICAST_PORT);

        // Bắt đầu lắng nghe heartbeat
        startListening();

        // Bắt đầu gửi heartbeat
        startHeartbeat();

        // Bắt đầu kiểm tra peer timeout
        startPeerCleanup();
    }

    /**
     * Gửi HEARTBEAT broadcast mỗi 2 giây
     */
    private void startHeartbeat() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                sendHeartbeat();
            } catch (Exception e) {
                System.err.println("Error sending heartbeat: " + e.getMessage());
            }
        }, 0, 2, TimeUnit.SECONDS);
    }

    /**
     * Gửi một gói HEARTBEAT chứa thông tin peer
     */
    private void sendHeartbeat() throws Exception {
        Message heartbeat = new Message(
                Message.Type.HEARTBEAT,
                localPeer.getId(),
                localPeer.getName()
        );
        heartbeat.setTextPort(localPeer.getTextPort());
        heartbeat.setVoicePort(localPeer.getVoicePort());

        String json = JsonUtil.toJson(heartbeat);
        byte[] buffer = json.getBytes();

        DatagramPacket packet = new DatagramPacket(
                buffer, buffer.length, group, MULTICAST_PORT
        );

        socket.send(packet);
    }

    /**
     * Lắng nghe HEARTBEAT từ các peer khác
     */
    private void startListening() {
        Thread listenerThread = new Thread(() -> {
            byte[] buffer = new byte[4096];

            while (running) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);

                    String json = new String(
                            packet.getData(), 0, packet.getLength()
                    );
                    Message message = JsonUtil.fromJson(json);

                    if (message != null &&
                            message.getType() == Message.Type.HEARTBEAT) {
                        handleHeartbeat(message, packet.getAddress());
                    }

                } catch (Exception e) {
                    if (running) {
                        System.err.println("Error receiving heartbeat: " +
                                e.getMessage());
                    }
                }
            }
        });
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    /**
     * Xử lý HEARTBEAT nhận được
     * Thêm peer mới hoặc cập nhật lastSeen
     */
    private void handleHeartbeat(Message message, InetAddress address) {
        // Bỏ qua heartbeat từ chính mình
        if (message.getFrom().equals(localPeer.getId())) {
            return;
        }

        // Tìm peer trong danh sách
        Peer existingPeer = peers.stream()
                .filter(p -> p.getId().equals(message.getFrom()))
                .findFirst()
                .orElse(null);

        if (existingPeer != null) {
            // Cập nhật lastSeen
            existingPeer.updateLastSeen();
        } else {
            // Thêm peer mới
            Peer newPeer = new Peer(
                    message.getFromName(),
                    address,
                    message.getTextPort(),
                    message.getVoicePort()
            );
            newPeer.setId(message.getFrom());

            Platform.runLater(() -> {
                peers.add(newPeer);
                System.out.println("🆕 New peer discovered: " + newPeer);
            });
        }
    }

    /**
     * Kiểm tra và loại bỏ peer đã timeout (> 10s không nhận heartbeat)
     */
    private void startPeerCleanup() {
        scheduler.scheduleAtFixedRate(() -> {
            Platform.runLater(() -> {
                peers.removeIf(peer -> {
                    if (!peer.isAlive()) {
                        System.out.println("❌ Peer timeout: " + peer);
                        return true;
                    }
                    return false;
                });
            });
        }, 5, 5, TimeUnit.SECONDS);
    }

    /**
     * Dừng service
     */
    public void stop() {
        running = false;

        try {
            if (socket != null && group != null) {
                socket.leaveGroup(group);
                socket.close();
            }
        } catch (Exception e) {
            System.err.println("Error stopping discovery: " + e.getMessage());
        }

        scheduler.shutdown();
        System.out.println("🛑 Peer Discovery stopped");
    }

    public ObservableList<Peer> getPeers() {
        return peers;
    }

    public Peer getLocalPeer() {
        return localPeer;
    }
}