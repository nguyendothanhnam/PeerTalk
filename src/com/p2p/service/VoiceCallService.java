package  com.p2p.service;

import  com.p2p.model.Message;
import  com.p2p.model.Peer;
import  com.p2p.util.JsonUtil;
import javafx.application.Platform;

import javax.sound.sampled.*;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Service xử lý Voice Call P2P (VoIP)
 *
 * Cơ chế hoạt động:
 * 1. Signaling: Sử dụng UDP để gửi/nhận call request/accept/reject/end
 * 2. Audio streaming: Capture từ mic → gửi UDP → nhận UDP → playback
 * 3. Codec: PCM 16-bit, 16kHz mono (phù hợp với giọng nói)
 *
 * Flow cuộc gọi:
 * A gọi B: CALL_REQUEST → B nhận → popup
 * B accept: CALL_ACCEPT → A nhận → bắt đầu stream audio
 * Trong call: A ↔ B stream audio qua UDP
 * Kết thúc: CALL_END
 */
public class VoiceCallService {
    // Audio format: 16kHz, 16-bit, mono (tối ưu cho voice)
    private static final float SAMPLE_RATE = 16000.0f;
    private static final int SAMPLE_SIZE_BITS = 16;
    private static final int CHANNELS = 1; // Mono
    private static final boolean SIGNED = true;
    private static final boolean BIG_ENDIAN = false;

    // Buffer size cho audio streaming
    private static final int BUFFER_SIZE = 1024;

    private final Peer localPeer;
    private final MessageService messageService;

    // Call state
    private boolean inCall = false;
    private Peer currentCallPeer = null;

    // Audio components
    private TargetDataLine microphone;      // Mic input
    private SourceDataLine speaker;         // Speaker output
    private DatagramSocket audioSocket;     // Socket cho audio streaming

    // Threads
    private Thread sendThread;
    private Thread receiveThread;
    private Thread signalListenerThread;

    // Callbacks cho UI
    private BiConsumer<Peer, Message.Type> onCallStateChanged;
    private Consumer<Message> onSignalReceived;

    public VoiceCallService(Peer localPeer, MessageService messageService) {
        this.localPeer = localPeer;
        this.messageService = messageService;
    }

    /**
     * Khởi động service - lắng nghe signal
     */
    public void start() throws Exception {
        System.out.println("✅ Voice Call Service started");
        startSignalListener();
    }

    /**
     * Lắng nghe signal messages (CALL_REQUEST, ACCEPT, REJECT, END)
     * Chạy trên port riêng của local peer
     */
    private void startSignalListener() {
        signalListenerThread = new Thread(() -> {
            try (DatagramSocket socket = new DatagramSocket(localPeer.getTextPort())) {
                byte[] buffer = new byte[4096];

                while (!Thread.interrupted()) {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);

                    String json = new String(packet.getData(), 0, packet.getLength());
                    Message message = JsonUtil.fromJson(json);

                    if (message != null) {
                        handleSignal(message);
                    }
                }
            } catch (Exception e) {
                System.err.println("Signal listener error: " + e.getMessage());
            }
        });
        signalListenerThread.setDaemon(true);
        signalListenerThread.start();
    }

    /**
     * Xử lý signal nhận được
     */
    private void handleSignal(Message message) {
        // Chỉ xử lý signal dành cho mình
        if (message.getTarget() == null ||
                !message.getTarget().equals(localPeer.getId())) {
            return;
        }

        System.out.println("📞 Signal received: " + message.getType() +
                " from " + message.getFromName());

        // Notify UI
        if (onSignalReceived != null) {
            Platform.runLater(() -> onSignalReceived.accept(message));
        }
    }

    /**
     * Bắt đầu cuộc gọi đến peer
     */
    public void startCall(Peer peer) {
        if (inCall) {
            System.out.println("⚠️ Already in a call");
            return;
        }

        currentCallPeer = peer;

        // Gửi CALL_REQUEST
        Message request = new Message(
                Message.Type.CALL_REQUEST,
                localPeer.getId(),
                localPeer.getName()
        );
        request.setTarget(peer.getId());

        messageService.sendSignalMessage(request, peer);

        System.out.println("☎️ Calling " + peer.getName() + "...");

        if (onCallStateChanged != null) {
            Platform.runLater(() ->
                    onCallStateChanged.accept(peer, Message.Type.CALL_REQUEST));
        }
    }

    /**
     * Chấp nhận cuộc gọi đến
     */
    public void acceptCall(Message callRequest, Peer caller) {
        try {
            currentCallPeer = caller;
            inCall = true;

            // Gửi CALL_ACCEPT
            Message accept = new Message(
                    Message.Type.CALL_ACCEPT,
                    localPeer.getId(),
                    localPeer.getName()
            );
            accept.setTarget(caller.getId());

            messageService.sendSignalMessage(accept, caller);

            // Bắt đầu audio streaming
            startAudioStream();

            System.out.println("✅ Call accepted with " + caller.getName());

            if (onCallStateChanged != null) {
                Platform.runLater(() ->
                        onCallStateChanged.accept(caller, Message.Type.CALL_ACCEPT));
            }

        } catch (Exception e) {
            System.err.println("❌ Error accepting call: " + e.getMessage());
            endCall();
        }
    }

    /**
     * Từ chối cuộc gọi
     */
    public void rejectCall(Message callRequest, Peer caller) {
        Message reject = new Message(
                Message.Type.CALL_REJECT,
                localPeer.getId(),
                localPeer.getName()
        );
        reject.setTarget(caller.getId());

        messageService.sendSignalMessage(reject, caller);

        System.out.println("❌ Call rejected from " + caller.getName());

        currentCallPeer = null;
    }

    /**
     * Kết thúc cuộc gọi
     */
    public void endCall() {
        if (!inCall) return;

        inCall = false;

        // Gửi CALL_END nếu có peer
        if (currentCallPeer != null) {
            Message end = new Message(
                    Message.Type.CALL_END,
                    localPeer.getId(),
                    localPeer.getName()
            );
            end.setTarget(currentCallPeer.getId());

            messageService.sendSignalMessage(end, currentCallPeer);

            System.out.println("📴 Call ended with " + currentCallPeer.getName());
        }

        // Dừng audio stream
        stopAudioStream();

        if (onCallStateChanged != null && currentCallPeer != null) {
            Peer peer = currentCallPeer;
            Platform.runLater(() ->
                    onCallStateChanged.accept(peer, Message.Type.CALL_END));
        }

        currentCallPeer = null;
    }

    /**
     * Bắt đầu audio streaming (capture + send + receive + playback)
     */
    private void startAudioStream() throws Exception {
        AudioFormat format = new AudioFormat(
                SAMPLE_RATE, SAMPLE_SIZE_BITS, CHANNELS, SIGNED, BIG_ENDIAN
        );

        // Khởi tạo microphone
        DataLine.Info micInfo = new DataLine.Info(TargetDataLine.class, format);
        microphone = (TargetDataLine) AudioSystem.getLine(micInfo);
        microphone.open(format, BUFFER_SIZE);
        microphone.start();

        // Khởi tạo speaker
        DataLine.Info speakerInfo = new DataLine.Info(SourceDataLine.class, format);
        speaker = (SourceDataLine) AudioSystem.getLine(speakerInfo);
        speaker.open(format, BUFFER_SIZE);
        speaker.start();

        // Khởi tạo audio socket
        audioSocket = new DatagramSocket(localPeer.getVoicePort());

        // Thread gửi audio
        sendThread = new Thread(() -> {
            byte[] buffer = new byte[BUFFER_SIZE];

            while (inCall && microphone != null) {
                try {
                    // Đọc từ mic
                    int bytesRead = microphone.read(buffer, 0, buffer.length);

                    if (bytesRead > 0 && currentCallPeer != null) {
                        // Gửi UDP đến peer
                        DatagramPacket packet = new DatagramPacket(
                                buffer, bytesRead,
                                currentCallPeer.getAddress(),
                                currentCallPeer.getVoicePort()
                        );
                        audioSocket.send(packet);
                    }
                } catch (Exception e) {
                    if (inCall) {
                        System.err.println("Error sending audio: " + e.getMessage());
                    }
                }
            }
        });
        sendThread.setDaemon(true);
        sendThread.start();

        // Thread nhận audio
        receiveThread = new Thread(() -> {
            byte[] buffer = new byte[BUFFER_SIZE];

            while (inCall && speaker != null) {
                try {
                    // Nhận UDP packet
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    audioSocket.receive(packet);

                    // Phát qua speaker
                    speaker.write(packet.getData(), 0, packet.getLength());

                } catch (Exception e) {
                    if (inCall) {
                        System.err.println("Error receiving audio: " + e.getMessage());
                    }
                }
            }
        });
        receiveThread.setDaemon(true);
        receiveThread.start();

        System.out.println("🎙️ Audio streaming started");
    }

    /**
     * Dừng audio streaming
     */
    private void stopAudioStream() {
        // Dừng microphone
        if (microphone != null) {
            microphone.stop();
            microphone.close();
            microphone = null;
        }

        // Dừng speaker
        if (speaker != null) {
            speaker.drain();
            speaker.stop();
            speaker.close();
            speaker = null;
        }

        // Đóng audio socket
        if (audioSocket != null) {
            audioSocket.close();
            audioSocket = null;
        }

        // Dừng threads
        if (sendThread != null) {
            sendThread.interrupt();
        }
        if (receiveThread != null) {
            receiveThread.interrupt();
        }

        System.out.println("🔇 Audio streaming stopped");
    }

    /**
     * Xử lý khi nhận được CALL_ACCEPT từ peer đã gọi
     */
    public void handleCallAccepted(Peer peer) {
        try {
            currentCallPeer = peer;
            inCall = true;
            startAudioStream();

            System.out.println("✅ Call connected with " + peer.getName());

        } catch (Exception e) {
            System.err.println("❌ Error starting call: " + e.getMessage());
            endCall();
        }
    }

    // Getters and Setters
    public boolean isInCall() {
        return inCall;
    }

    public Peer getCurrentCallPeer() {
        return currentCallPeer;
    }

    public void setOnCallStateChanged(BiConsumer<Peer, Message.Type> callback) {
        this.onCallStateChanged = callback;
    }

    public void setOnSignalReceived(Consumer<Message> callback) {
        this.onSignalReceived = callback;
    }

    /**
     * Dừng service
     */
    public void stop() {
        endCall();

        if (signalListenerThread != null) {
            signalListenerThread.interrupt();
        }

        System.out.println("🛑 Voice Call Service stopped");
    }
}
