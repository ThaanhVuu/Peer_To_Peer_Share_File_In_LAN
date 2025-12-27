package ltm.service;

import ltm.entities.Message;

public interface MessageListener {
    // Sự kiện khi nhận được tin nhắn từ người khác
    void onMessageReceived(Message message);

    // Sự kiện khi gửi tin nhắn thành công (để lưu vào DB của chính mình)
    void onMessageSent(Message message);

    // (Tùy chọn) Sự kiện khi gửi/nhận file thành công
    void onFileSent(Message message);
    void onFileReceived(Message message);
}
