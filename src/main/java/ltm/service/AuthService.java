package ltm.service;

import ltm.config.AppConfig;
import ltm.entities.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ltm.repository.IUserRepository;

@RequiredArgsConstructor
@Slf4j
public class AuthService {
    private final IUserRepository uRepo;

    public User login(String username, String password) throws Exception {
        User user = this.uRepo.findByUsername(username);
        if(user == null || !AppConfig.matches(password, user.getPassword())){
            assert user != null;
            throw new Exception("Invalid credential");
        }

        return user;
    }

    public User signUp(String username, String password) throws Exception {
        User user = this.uRepo.findByUsername(username);
        if(user != null){
            throw new Exception("User existed");
        }
        user = User.builder().username(username).password(AppConfig.encode(password)).build();
        this.uRepo.save(user);
        return user;
    }
}
