package  com.p2p.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import  com.p2p.model.Message;

/**
 * Utility class để serialize/deserialize JSON
 * Sử dụng Gson library
 */
public class JsonUtil {
    private static final Gson gson = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    /**
     * Chuyển Message object thành JSON string
     */
    public static String toJson(Message message) {
        return gson.toJson(message);
    }

    /**
     * Chuyển JSON string thành Message object
     */
    public static Message fromJson(String json) {
        try {
            return gson.fromJson(json, Message.class);
        } catch (Exception e) {
            System.err.println("Error parsing JSON: " + e.getMessage());
            return null;
        }
    }

    /**
     * Chuyển bất kỳ object nào thành JSON
     */
    public static String objectToJson(Object obj) {
        return gson.toJson(obj);
    }

    /**
     * Chuyển JSON thành object của class cụ thể
     */
    public static <T> T jsonToObject(String json, Class<T> clazz) {
        try {
            return gson.fromJson(json, clazz);
        } catch (Exception e) {
            System.err.println("Error parsing JSON: " + e.getMessage());
            return null;
        }
    }
}