package ltm.service;

import ltm.entities.Message;
import ltm.entities.Peer;

import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Giao diện (Interface) định nghĩa các dịch vụ cốt lõi cho ứng dụng Mạng ngang hàng (P2P).
 * Chịu trách nhiệm quản lý kết nối, khám phá thiết bị và truyền tải dữ liệu.
 */
public interface IPeerService {

    /**
     * Khởi động dịch vụ P2P.
     * <p>
     * Phương thức này sẽ kích hoạt hai luồng xử lý chính:
     * 1. <b>UDP Discovery:</b> Để quảng bá sự hiện diện của bản thân và tìm kiếm các Peer khác trong mạng LAN.
     * 2. <b>TCP Listener:</b> Mở cổng server để sẵn sàng nhận tin nhắn hoặc file từ các Peer khác gửi tới.
     */
    void start();

    /**
     * Đăng ký một hàm lắng nghe (Callback) để nhận cập nhật danh sách Peer online theo thời gian thực.
     * <p>
     * <b>Cơ chế hoạt động:</b>
     * Thay vì tầng giao diện (UI) phải liên tục hỏi Service xem "có ai online không?",
     * phương thức này cho phép UI "đăng ký" nhận tin. Service sẽ tự động kích hoạt hàm {@code listener}
     * mỗi khi quét thấy danh sách Peer có sự thay đổi hoặc theo chu kỳ định sẵn.
     *
     * @param listener Một {@link Consumer} nhận đầu vào là {@code Set<Peer>} (danh sách các thiết bị tìm thấy).
     * Ví dụ: {@code peers -> updateUserListUI(peers)}
     */
    void subscribeToPeerUpdates(Consumer<Set<Peer>> listener);

    /**
     * Gửi một tin nhắn văn bản đến một Peer cụ thể qua giao thức TCP.
     *
     * @param target Đối tượng {@link Peer} đại diện cho người nhận.
     * @param msg    Nội dung tin nhắn văn bản.
     * @return Đối tượng {@link Message} đại diện cho tin nhắn vừa gửi (bao gồm ID, timestamp...).
     * Dùng object này để hiển thị ngay lên khung chat của người gửi mà không cần chờ server phản hồi.
     */
    @SuppressWarnings("UnusedReturnValue")
    Message send(Peer target, String msg);

    /**
     * Gửi nhiều tập tin (File) đến một Peer cụ thể cùng lúc.
     * <p>
     * Phương thức này sẽ xử lý việc đọc file, chia nhỏ gói tin (nếu cần) và truyền qua socket.
     *
     * @param targets Các đối tượng {@link Peer} đại diện cho người nhận.
     * @param files  Các đối tượng {@link File} cần gửi đi.
     * @return Đối tượng {@link Message} đại diện cho metadata của file vừa gửi (tên file, kích thước...).
     */
    @SuppressWarnings("UnusedReturnValue")
    List<Message> send(List<Peer> targets, List<File> files);

    /**
     * Dừng toàn bộ dịch vụ P2P.
     * <p>
     * Thực hiện đóng các Socket (UDP/TCP), ngắt các luồng đang chạy (Threads) và giải phóng tài nguyên
     * để tắt ứng dụng một cách an toàn (Graceful Shutdown).
     */
    void stop();

    // void getPeerById(UUID id); // Tạm thời chưa sử dụng
    Set<Peer> getCurrentOnlinePeers();
}