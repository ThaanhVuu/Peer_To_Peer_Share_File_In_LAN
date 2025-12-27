package ltm.repository;

import ltm.entities.User;
import lombok.NonNull;

public interface IUserRepository {
    User findByUsername(@NonNull String username);

    void initTable();
    User save(User u);
}
