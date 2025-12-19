package com.p2p.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.p2p.model.Message;

/**
 * Utility class để serialize/deserialize JSON
 * Sử dụng Gson library (đã tối ưu hoá cho mạng P2P)
 */
public class JsonUtil {

    private static final Gson gson = new GsonBuilder()
            .serializeNulls()              // quan trọng khi message có field target=null
            .disableHtmlEscaping()         // tránh tự động escape ký tự
            .setLenient()                  // chấp nhận JSON không chuẩn 100%
            .create();

    /** Chuyển Message object thành JSON string */
    public static String toJson(Message message) {
        try {
            return gson.toJson(message);
        } catch (Exception e) {
            System.err.println("JSON serialize error: " + e.getMessage());
            return "{}";
        }
    }

    /** Chuyển JSON string thành Message object */
    public static Message fromJson(String json) {
        try {
            return gson.fromJson(json, Message.class);
        } catch (Exception e) {
            System.err.println("JSON parse error:\n" + json);
            System.err.println("Cause: " + e.getMessage());
            return null;
        }
    }

    /** Convert object → JSON */
    public static String objectToJson(Object obj) {
        return gson.toJson(obj);
    }

    /** Convert JSON → object cụ thể */
    public static <T> T jsonToObject(String json, Class<T> clazz) {
        try {
            return gson.fromJson(json, clazz);
        } catch (Exception e) {
            System.err.println("JSON parse error: " + e.getMessage());
            return null;
        }
    }
}
