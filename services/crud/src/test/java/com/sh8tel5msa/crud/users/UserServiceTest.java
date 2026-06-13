package com.sh8tel5msa.crud.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserContext userContext;

    @InjectMocks
    private UserService userService;

    @Test
    void getOrCreate_WhenUserExists_ShouldReturnExisting() {
        User user = new User();
        user.setUsername("existing");
        when(userRepository.findByUsername("existing")).thenReturn(Optional.of(user));

        User result = userService.getOrCreate("existing");

        assertThat(result).isEqualTo(user);
        verify(userRepository, never()).save(any());
    }

    @Test
    void getOrCreate_WhenUserDoesNotExist_ShouldCreateNew() {
        when(userRepository.findByUsername("new")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User result = userService.getOrCreate("new");

        assertThat(result.getUsername()).isEqualTo("new");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void getCurrentUser_WhenNotFound_ShouldThrowException() {
        when(userContext.getUsername()).thenReturn("testuser");
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getCurrentUser())
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateUserInfo_ShouldUpdateAndSave() {
        User user = new User();
        user.setUsername("testuser");
        when(userContext.getUsername()).thenReturn("testuser");
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User result = userService.updateUserInfo("inst-id", "gh-user", "avatar-url");

        assertThat(result.getGithubInstallationId()).isEqualTo("inst-id");
        assertThat(result.getGithubUsername()).isEqualTo("gh-user");
        assertThat(result.getGithubAvatarUrl()).isEqualTo("avatar-url");
        verify(userRepository).save(user);
    }
}
