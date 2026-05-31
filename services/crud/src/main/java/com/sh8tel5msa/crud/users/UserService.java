package com.sh8tel5msa.crud.users;

import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserContext userContext;

    public User getOrCreate(String username) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            var u = new User();
            u.setUsername(username);
            return userRepository.save(u);
        });
    }

    public User getCurrentUser() {
        return userRepository
            .findByUsername(userContext.getUsername())
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    User.class,
                    userContext.getUsername()
                )
            );
    }

    public User updateUserInfo(
        String installationId,
        String githubUser,
        String githubAvatarUrl
    ) {
        var user = userRepository
            .findByUsername(userContext.getUsername())
            .orElseThrow(() ->
                new ResourceNotFoundException(
                    User.class,
                    userContext.getUsername()
                )
            );

        user.setGithubInstallationId(installationId);
        user.setGithubUsername(githubUser);
        user.setGithubAvatarUrl(githubAvatarUrl);

        return userRepository.save(user);
    }
}
