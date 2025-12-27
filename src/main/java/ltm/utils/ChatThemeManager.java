package ltm.utils;


import javafx.scene.Node;


import java.util.Map;


public class ChatThemeManager {


    /* ================= THEME DATA ================= */


    private static class Theme {
        final String backgroundPath;
        final String selfColor;
        final String otherColor;
        final String selfText;
        final String otherText;


        Theme(String backgroundPath,
              String selfColor,
              String otherColor,
              String selfText,
              String otherText) {
            this.backgroundPath = backgroundPath;
            this.selfColor = selfColor;
            this.otherColor = otherColor;
            this.selfText = selfText;
            this.otherText = otherText;
        }
    }


    /* ================= THEME LIST ================= */


    private static final Map<Integer, Theme> THEMES = Map.of(
            1, new Theme("themes/1.png", "#e91e63", "#f8bbd0", "white", "black"),
            2, new Theme("themes/2.png", "#4caf50", "#c8e6c9", "white", "black"),
            3, new Theme("themes/3.png", "#fbc02d", "#fff9c4", "black", "black"),
            4, new Theme("themes/4.png", "#455a64", "#cfd8dc", "white", "black"),
            5, new Theme("themes/5.png", "#1e88e5", "#bbdefb", "white", "black"),
            6, new Theme("themes/6.png", "#9c27b0", "#f3e5f5", "white", "black"),
            7, new Theme("themes/7.png", "#ad1457", "#fce4ec", "white", "black")
    );


    /* ================= APPLY THEME ================= */


    public static void applyTheme(int themeId, Node target) {


        Theme theme = THEMES.get(themeId);
        if (theme == null) return;


        // 1. Áp dụng hình nền cho ScrollPane
        target.setStyle(String.format("""
               -fx-background-image: url('%s');
               -fx-background-size: cover;
               -fx-background-repeat: no-repeat;
               -fx-background-position: center;
               """, theme.backgroundPath));


        // 2. Lưu đối tượng Theme vào UserData của ScrollPane để đọc màu ra sau này
        target.setUserData(theme);
    }


    /* ================= READ THEME ================= */


    private static Theme getTheme(Node node) {
        Object data = node.getUserData();
        return (data instanceof Theme) ? (Theme) data : null;
    }


    public static String getSelfColor(Node node) {
        Theme t = getTheme(node);
        // Giá trị mặc định nếu không tìm thấy theme
        return t != null ? t.selfColor : "#1877f2";
    }


    public static String getOtherColor(Node node) {
        Theme t = getTheme(node);
        return t != null ? t.otherColor : "#e4e6eb";
    }


    public static String getSelfTextColor(Node node) {
        Theme t = getTheme(node);
        return t != null ? t.selfText : "white";
    }


    public static String getOtherTextColor(Node node) {
        Theme t = getTheme(node);
        return t != null ? t.otherText : "black";
    }
}

