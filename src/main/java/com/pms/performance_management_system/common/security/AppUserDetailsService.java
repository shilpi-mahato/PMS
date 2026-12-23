package com.pms.performance_management_system.common.security;

import com.pms.performance_management_system.user_management.entity.AppUser;
import com.pms.performance_management_system.user_management.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Loads a user with their roles (HR_ADMIN) and permissions (CYCLES:LAUNCH). */
@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository users;

    @Override
    public UserDetails loadUserByUsername(String username) {
        AppUser user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(users.findAuthorities(user.getEmployeeId()).toArray(String[]::new))
                .disabled(!user.isEnabled() || users.countActiveEmployee(user.getEmployeeId()) == 0)
                .build();
    }
}
