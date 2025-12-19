package com.p2p.service;

import com.p2p.model.Message;
import com.p2p.model.Peer;
import com.p2p.util.JsonUtil;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.net.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class PeerDiscoveryService {

    private static final String MULTICAST_GROUP = "230.0.0.1";
    private static final int MULTICAST_PORT = 4446;

    private final Peer localPeer;
    private final ObservableList<Peer> peers = FXCollections.observableArrayList();

    private MulticastSocket socket;
    private InetAddress group;
    private boolean running = false;

    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(3);

    public PeerDiscoveryService(Peer localPeer) {
        this.localPeer = localPeer;
    }

    /** Start discovery service */
    public void start() throws Exception {
        if (running) return;
        running = true;

        socket = new MulticastSocket(MULTICAST_PORT);
        group = InetAddress.getByName(MULTICAST_GROUP);

        socket.joinGroup(group);
        socket.setTimeToLive(1);

        System.out.println("✅ Peer Discovery started");

        startListening();
        startHeartbeat();
        startPeerCleanup();
    }

    /** Send heartbeat every 2 seconds */
    private void startHeartbeat() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                Message heartbeat = new Message(
                        Message.Type.HEARTBEAT,
                        localPeer.getId(),
                        localPeer.getName()
                );
                heartbeat.setTextPort(localPeer.getTextPort());
                heartbeat.setVoicePort(localPeer.getVoicePort());
                heartbeat.setSignalPort(localPeer.getSignalPort());

                byte[] data = JsonUtil.toJson(heartbeat).getBytes();
                DatagramPacket packet = new DatagramPacket(
                        data, data.length, group, MULTICAST_PORT
                );

                socket.send(packet);

            } catch (Exception e) {
                System.err.println("Heartbeat error: " + e.getMessage());
            }
        }, 0, 2, TimeUnit.SECONDS);
    }

    /** Listen to heartbeat */
    private void startListening() {
        Thread thread = new Thread(() -> {

            byte[] buffer = new byte[4096];

            while (running) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);

                    String json = new String(packet.getData(), 0, packet.getLength());
                    Message message = JsonUtil.fromJson(json);

                    if (message != null && message.getType() == Message.Type.HEARTBEAT) {
                        handleHeartbeat(message, packet.getAddress());
                    }

                } catch (Exception e) {
                    if (running) {
                        System.err.println("Receive error: " + e.getMessage());
                    }
                }
            }
        });

        thread.setDaemon(true);
        thread.start();
    }

    /** Handle heartbeat */
    private void handleHeartbeat(Message message, InetAddress address) {

        if (message.getFrom().equals(localPeer.getId())) return; // skip myself

        Peer existing = peers.stream()
                .filter(p -> p.getId().equals(message.getFrom()))
                .findFirst()
                .orElse(null);

        if (existing != null) {
            existing.updateLastSeen();
            return;
        }

        // TẠO Peer ĐÚNG CHUẨN
        Peer newPeer = new Peer(
                message.getFromName(), // name = username
                address,
                message.getTextPort(),
                message.getVoicePort(),
                message.getSignalPort()
        );
        newPeer.setId(message.getFrom()); // ID = UUID từ sender

        Platform.runLater(() -> {
            peers.add(newPeer);
            System.out.println("🆕 Peer discovered: " + newPeer.getName());
        });
    }

    /** Remove offline peers */
    private void startPeerCleanup() {
        scheduler.scheduleAtFixedRate(() -> {
            Platform.runLater(() -> peers.removeIf(p -> !p.isAlive()));
        }, 5, 5, TimeUnit.SECONDS);
    }

    public ObservableList<Peer> getPeers() {
        return peers;
    }

    public Peer getLocalPeer() {
        return localPeer;
    }

    public void stop() {
        running = false;

        try {
            if (socket != null) {
                socket.leaveGroup(group);
                socket.close();
            }
        } catch (Exception ignored) {}

        scheduler.shutdown();
    }
}
