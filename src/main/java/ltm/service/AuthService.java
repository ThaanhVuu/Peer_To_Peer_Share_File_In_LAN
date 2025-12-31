package ltm.service;

import ltm.config.AppConfig;
import ltm.entities.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ltm.repository.IUserRepository;

import java.util.UUID;

@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final IUserRepository uRepo;

    public User login(String username, String password) throws Exception {
        User user = this.uRepo.findByUsername(username);
        if (user == null || !AppConfig.matches(password, user.getPassword())) {
            throw new Exception("Invalid credential");
        }
        return user;
    }

    public User signUp(String username, String password) throws Exception {
        User user = this.uRepo.findByUsername(username);
        if (user != null) {
            throw new Exception("User existed");
        }

        user = User.builder()
                .username(username)
                .password(AppConfig.encode(password)) // ✅ hash ở đây
                .build();

        this.uRepo.save(user);
        return user;
    }

    /**
     * ĐỔI MẬT KHẨU – ĐÚNG CHUẨN VỚI PROJECT HIỆN TẠI
     */
    public boolean changePassword(UUID userId,
                                  String oldPassword,
                                  String newPassword) {

        // 1. Load user
        User user = this.uRepo.findById(userId);
        if (user == null) return false;

        // 2. Check mật khẩu cũ (DÙNG AppConfig)
        if (!AppConfig.matches(oldPassword, user.getPassword())) {
            return false;
        }

        // 3. Hash mật khẩu mới (DÙNG AppConfig)
        String newHash = AppConfig.encode(newPassword);

        // 4. Update DB
        this.uRepo.updatePassword(userId, newHash);

        return true;
    }
}
