package com.p2p;

import com.p2p.controller.MainController;
import com.p2p.model.Peer;
import com.p2p.service.MessageService;
import com.p2p.service.PeerDiscoveryService;
import com.p2p.service.VoiceCallService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.InetAddress;
import java.util.Random;

public class P2PApplication extends Application {

    private static Stage mainStage;
    private static String username;

    private static Peer localPeer;
    private static PeerDiscoveryService discoveryService;
    private static MessageService messageService;
    private static VoiceCallService voiceCallService;

    // =============================
    // SET USERNAME TỪ LOGIN
    // =============================
    public static void setUsername(String name) {
        username = name;
    }

    // =============================
    // LOGIN STAGE
    // =============================
    @Override
    public void start(Stage stage) throws Exception {
        mainStage = stage;

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/p2p/view/login.fxml")
        );

        Scene loginScene = new Scene(loader.load());

        stage.setTitle("PeerTalk - Login");
        stage.setScene(loginScene);
        stage.setResizable(false);
        stage.show();
    }

    // =============================
    // MAIN APP
    // =============================
    public static void startMainApp() {
        Platform.runLater(() -> {
            try {
                // 1. Tạo peer
                localPeer = createLocalPeer(username);

                // 2. Khởi động service P2P
                startServices();

                // 3. Load MainView
                FXMLLoader loader = new FXMLLoader(
                        P2PApplication.class.getResource("/com/p2p/view/MainView.fxml")
                );

                Scene mainScene = new Scene(loader.load());

                // 4. Inject context cho controller
                MainController controller = loader.getController();
                controller.setContext(
                        localPeer,
                        discoveryService,
                        messageService,
                        voiceCallService
                );

                // 5. Show stage
                mainStage.setScene(mainScene);
                mainStage.setTitle("PeerTalk - " + username);
                mainStage.setResizable(true);
                mainStage.show();

                // 6. Shutdown hook
                mainStage.setOnCloseRequest(e -> {
                    shutdown();
                    Platform.exit();
                    System.exit(0);
                });

            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    // =============================
    // CREATE LOCAL PEER
    // =============================
    private static Peer createLocalPeer(String username) throws Exception {
        InetAddress ip = InetAddress.getLocalHost();

        int textPort   = 50000 + new Random().nextInt(1000);
        int voicePort  = 51000 + new Random().nextInt(1000);
        int signalPort = 52000 + new Random().nextInt(1000);

        return new Peer(username, ip, textPort, voicePort, signalPort);
    }

    // =============================
    // START SERVICES
    // =============================
    private static void startServices() throws Exception {

        discoveryService = new PeerDiscoveryService(localPeer);
        discoveryService.start();

        messageService = new MessageService(localPeer);
        messageService.start();

        voiceCallService = new VoiceCallService(localPeer);
        voiceCallService.start();
    }

    // =============================
    // SHUTDOWN
    // =============================
    private static void shutdown() {
        try {
            if (voiceCallService != null) voiceCallService.stop();
            if (messageService != null) messageService.stop();
            if (discoveryService != null) discoveryService.stop();
            System.out.println("🛑 PeerTalk shutdown complete");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
