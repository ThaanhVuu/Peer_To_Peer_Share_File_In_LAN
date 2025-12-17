package repository;

import entities.User;
import lombok.NonNull;

public interface IUserRepository {
    User findByUsername(@NonNull String username);

    void initTable();
    User save(User u);
}
