package com.p2p.service;

import com.p2p.model.Message;
import com.p2p.model.Peer;
import com.p2p.util.JsonUtil;
import javafx.application.Platform;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.function.Consumer;

/**
 * MessageService
 * - Chat 1-1 bằng UDP unicast
 * - Signal riêng (call / friend)
 */
public class MessageService {

    private static final int BUFFER_SIZE = 65536;

    private final Peer localPeer;

    private DatagramSocket textSocket;     // chat 1-1
    private DatagramSocket signalSocket;   // signal

    private volatile boolean running = false;

    private Thread textListener;
    private Thread signalListener;

    private Consumer<Message> onMessageReceived;

    public MessageService(Peer localPeer) {
        this.localPeer = localPeer;
    }

    // --------------------------------------------------
    // START
    // --------------------------------------------------
    public void start() throws Exception {

        // 🔑 MỖI SOCKET 1 PORT RIÊNG
        textSocket = new DatagramSocket(localPeer.getTextPort());
        signalSocket = new DatagramSocket(localPeer.getSignalPort());

        running = true;

        startTextListener();
        startSignalListener();

        System.out.println("📡 MessageService started");
        System.out.println("   📝 TextPort   = " + localPeer.getTextPort());
        System.out.println("   🔔 SignalPort = " + localPeer.getSignalPort());
    }

    public void stop() {
        running = false;
        if (textSocket != null) textSocket.close();
        if (signalSocket != null) signalSocket.close();
    }

    // --------------------------------------------------
    // TEXT LISTENER (CHAT)
    // --------------------------------------------------
    private void startTextListener() {
        textListener = new Thread(() -> {
            byte[] buffer = new byte[BUFFER_SIZE];

            while (running) {
                try {
                    DatagramPacket packet =
                            new DatagramPacket(buffer, buffer.length);
                    textSocket.receive(packet);

                    Message msg = JsonUtil.fromJson(
                            new String(packet.getData(), 0, packet.getLength())
                    );

                    if (msg != null && onMessageReceived != null) {
                        Platform.runLater(() ->
                                onMessageReceived.accept(msg));
                    }

                } catch (Exception e) {
                    if (running) e.printStackTrace();
                }
            }
        });

        textListener.setDaemon(true);
        textListener.start();
    }

    // --------------------------------------------------
    // SIGNAL LISTENER
    // --------------------------------------------------
    private void startSignalListener() {
        signalListener = new Thread(() -> {
            byte[] buffer = new byte[BUFFER_SIZE];

            while (running) {
                try {
                    DatagramPacket packet =
                            new DatagramPacket(buffer, buffer.length);
                    signalSocket.receive(packet);

                    Message msg = JsonUtil.fromJson(
                            new String(packet.getData(), 0, packet.getLength())
                    );

                    if (msg != null && onMessageReceived != null) {
                        System.out.println("📩 SIGNAL: "
                                + msg.getType()
                                + " from " + msg.getFromName());

                        Platform.runLater(() ->
                                onMessageReceived.accept(msg));
                    }

                } catch (Exception e) {
                    if (running) e.printStackTrace();
                }
            }
        });

        signalListener.setDaemon(true);
        signalListener.start();
    }

    // --------------------------------------------------
    // SEND TEXT (PRIVATE)
    // --------------------------------------------------
    public void sendPrivateText(String text, Peer target) {

        if (target == null) return;

        try {
            Message msg = new Message(
                    Message.Type.TEXT,
                    localPeer.getId(),
                    localPeer.getName(),
                    text
            );
            msg.setTarget(target.getId());

            byte[] data = JsonUtil.toJson(msg).getBytes();

            DatagramPacket packet = new DatagramPacket(
                    data,
                    data.length,
                    target.getAddress(),
                    target.getTextPort()
            );

            textSocket.send(packet);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --------------------------------------------------
    // SEND SIGNAL
    // --------------------------------------------------
    public void sendSignalMessage(Message msg, Peer target) {

        if (target == null || target.getSignalPort() <= 0) {
            System.err.println("❌ Invalid signal target");
            return;
        }

        try {
            byte[] data = JsonUtil.toJson(msg).getBytes();

            DatagramPacket packet = new DatagramPacket(
                    data,
                    data.length,
                    target.getAddress(),
                    target.getSignalPort()
            );

            signalSocket.send(packet);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --------------------------------------------------
    public void setOnMessageReceived(Consumer<Message> callback) {
        this.onMessageReceived = callback;
    }
}
