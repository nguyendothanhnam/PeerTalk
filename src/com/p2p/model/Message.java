package com.p2p.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Model đại diện cho một tin nhắn trong hệ thống P2P
 * Có nhiều loại message:
 * - HEARTBEAT: Thông báo peer còn sống
 * - TEXT: Tin nhắn văn bản
 * - CALL_REQUEST: Yêu cầu gọi voice
 * - CALL_ACCEPT: Chấp nhận cuộc gọi
 * - CALL_REJECT: Từ chối cuộc gọi
 * - CALL_END: Kết thúc cuộc gọi
 */
public class Message {
    public enum Type {
        HEARTBEAT,      // Gói tin heartbeat để duy trì kết nối
        TEXT,           // Tin nhắn văn bản
        CALL_REQUEST,   // Yêu cầu gọi voice
        CALL_ACCEPT,    // Chấp nhận cuộc gọi
        CALL_REJECT,    // Từ chối cuộc gọi
        CALL_END,        // Kết thúc cuộc gọi

        FRIEND_REQUEST,
        FRIEND_ACCEPT,
        UNFRIEND,
        FRIEND_REJECT
    }

    private Type type;
    private String from;        // Peer ID người gửi
    private String fromName;    // Tên người gửi
    private String target;      // Peer ID người nhận (với call)
    private String content;     // Nội dung tin nhắn
    private String timestamp;   // Thời gian gửi
    private int textPort;       // Port text của sender
    private int voicePort;      // Port voice của sender
    private int signalPort;

    public Message() {
        this.timestamp = LocalDateTime.now().format(
                DateTimeFormatter.ISO_LOCAL_DATE_TIME
        );
    }

    public Message(Type type, String from, String fromName) {
        this();
        this.type = type;
        this.from = from;
        this.fromName = fromName;
    }

    public Message(Type type, String from, String fromName, String content) {
        this(type, from, fromName);
        this.content = content;
    }

    public int getSignalPort() {
        return signalPort;
    }

    public void setSignalPort(int signalPort) {
        this.signalPort = signalPort;
    }


    // ============================
    // FACTORY METHODS FRIEND
    // ============================

    public static Message friendRequest(Peer from, Peer target) {
        Message m = new Message(Type.FRIEND_REQUEST, from.getId(), from.getName());
        m.setTarget(target.getId());
        m.setSignalPort(from.getSignalPort());
        return m;
    }


    public static Message friendAccept(Peer from, Peer target) {
        Message m = new Message(Type.FRIEND_ACCEPT, from.getId(), from.getName());
        m.setTarget(target.getId());
        return m;
    }

    public static Message unfriend(Peer from, Peer target) {
        Message msg = new Message(
                Type.UNFRIEND,
                from.getId(),
                from.getName(),
                from.getName() + " unfriended you"
        );
        msg.setTarget(target.getId());
        return msg;
    }

    public boolean isPrivate() {
        return target != null;
    }
    // Getters and Setters
    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }

    public String getTarget() {
        return target;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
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

    @Override
    public String toString() {
        return String.format("[%s] %s: %s",
                type, fromName != null ? fromName : from, content);
    }
}