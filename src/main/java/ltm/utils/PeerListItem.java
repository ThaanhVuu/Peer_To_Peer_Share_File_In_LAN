package ltm.utils;

public class PeerListItem {

    private final String username;
    private boolean online;
    private int avatarId;

    public PeerListItem(String username) {
        this.username = username;
        this.online = false;
        this.avatarId = 1;
    }

    public String getUsername() {
        return this.username;
    }

    public boolean isOnline() {
        return this.online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    public int getAvatarId() {
        return this.avatarId;
    }

    public void setAvatarId(int avatarId) {
        this.avatarId = avatarId;
    }
}
