
package com.pms.performance_management_system.authentication;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    public record ChangePasswordBody(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 12, max = 200) String newPassword
    ) {
    }

    private final AuthService authService;

    /**
     * Authenticates a user and returns an access token.
     *
     * @param request validated login credentials
     * @return authentication response containing the access token
     */
    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request
    ) {
        return authService.login(request);
    }

    /**
     * Returns details of the currently authenticated user.
     *
     * @param authentication current security authentication
     * @return current user details
     */
    @GetMapping("/me")
    public CurrentUserResponse me(
            Authentication authentication
    ) {
        return authService.currentUser(authentication);
    }

    @PostMapping("/logout")
    public void logout(Authentication authentication) {
        authService.logout(authentication);
    }

    @PostMapping("/change-password")
    public void changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordBody request
    ) {
        authService.changePassword(authentication, request.currentPassword(), request.newPassword());
    }
}
