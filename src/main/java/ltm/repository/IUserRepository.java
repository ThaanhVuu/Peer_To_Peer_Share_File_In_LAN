package ltm.repository;

import ltm.entities.User;
import lombok.NonNull;

import java.util.UUID;

public interface IUserRepository {

    void initTable();

    User findByUsername(@NonNull String username);

    User findById(@NonNull UUID userId);

    User save(@NonNull User user);

    void updateAvatar(@NonNull UUID userId, int avatarId);

    void updatePassword(@NonNull UUID userId, @NonNull String passwordHash);
}
