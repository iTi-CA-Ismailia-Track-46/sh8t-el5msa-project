package com.sh8tel5msa.crud.users;

import org.springframework.stereotype.Service;

@Service
public class UserService {

    private UserRepository userRepository;

    public User getOrCreate(String username) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            var u = new User();
            u.setUsername(username);
            return userRepository.save(u);
        });
    }
}
