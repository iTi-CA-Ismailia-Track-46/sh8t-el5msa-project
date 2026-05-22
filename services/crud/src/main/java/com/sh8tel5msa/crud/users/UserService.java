package com.sh8tel5msa.crud.users;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    public User getOrCreate(String username) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            var u = new User();
            u.setUsername(username);
            return userRepository.save(u);
        });
    }
}
