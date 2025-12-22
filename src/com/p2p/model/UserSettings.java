package com.p2p.model;

public class UserSettings {

    private String displayName;
    private String username;
    private String avatarPath;

    public String getAvatarPath() { return avatarPath; }
    public void setAvatarPath(String p) { avatarPath = p; }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String name) {
        this.displayName = name;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }
}
