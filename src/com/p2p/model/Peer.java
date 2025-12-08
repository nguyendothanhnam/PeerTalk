package com.p2p.model;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Model đại diện cho một Peer trong mạng P2P
 * Mỗi peer có:
 * - ID duy nhất
 * - Tên hiển thị
 * - Địa chỉ IP
 * - Port cho text chat và voice call
 * - Timestamp của lần "heartbeat" cuối cùng
 */
public class Peer {
    private String id;              // UUID duy nhất của peer
    private String name;            // Tên hiển thị
    private InetAddress address;    // IP address
    private int textPort;           // Port nhận tin nhắn text
    private int voicePort;          // Port nhận audio stream
    private LocalDateTime lastSeen; // Thời điểm nhận heartbeat cuối

    public Peer() {
        this.id = UUID.randomUUID().toString();
        this.lastSeen = LocalDateTime.now();
    }

    public Peer(String name, InetAddress address, int textPort, int voicePort) {
        this();
        this.name = name;
        this.address = address;
        this.textPort = textPort;
        this.voicePort = voicePort;
    }

    // Cập nhật timestamp khi nhận được heartbeat
    public void updateLastSeen() {
        this.lastSeen = LocalDateTime.now();
    }

    // Kiểm tra peer còn sống hay không (timeout 10 giây)
    public boolean isAlive() {
        return LocalDateTime.now().minusSeconds(10).isBefore(lastSeen);
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public InetAddress getAddress() {
        return address;
    }

    public void setAddress(InetAddress address) {
        this.address = address;
    }

    public int getTextPort() {
        return textPort;
    }

    public void setTextPort(int textPort) {
        this.textPort = textPort;
    }

    public int getVoicePort() {
        return voicePort;
    }

    public void setVoicePort(int voicePort) {
        this.voicePort = voicePort;
    }

    public LocalDateTime getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(LocalDateTime lastSeen) {
        this.lastSeen = lastSeen;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Peer peer = (Peer) o;
        return Objects.equals(id, peer.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name + " (" + address.getHostAddress() + ")";
    }
}