package com.example.smallbank.users;

import com.example.smallbank.users.internal.UserEntity;
import com.example.smallbank.users.internal.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public UserInfo create(String name) {
        UserEntity user = new UserEntity(name);
        UserEntity saved = userRepository.save(user);
        return new UserInfo(saved.getId(), saved.getName());
    }

    @Transactional(readOnly = true)
    public Optional<UserInfo> getUser(Long id) {
        return userRepository.findById(id)
                .map(user -> new UserInfo(user.getId(), user.getName()));
    }
}

