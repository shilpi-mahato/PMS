
package com.pms.performance_management_system.common.security;

import com.pms.performance_management_system.user_management.entity.AccountType;
import com.pms.performance_management_system.user_management.entity.AppUser;
import com.pms.performance_management_system.user_management.repository.AppUserRepository;

import java.util.List;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository users;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {

        AppUser user = users.findByUsername(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found"));

        // SYSTEM accounts must never authenticate interactively.
        if (user.getAccountType() == AccountType.SYSTEM) {
            return disabledUser(user);
        }

        // Do not perform unnecessary database queries for disabled accounts.
        if (!user.isEnabled()) {
            return disabledUser(user);
        }

        // HUMAN accounts must have an employee association.
        if (user.getEmployeeId() == null) {
            return disabledUser(user);
        }

        // Verify that the associated employee is active.
        boolean activeEmployee =
                users.countActiveEmployee(user.getEmployeeId()) > 0;

        if (!activeEmployee) {
            return disabledUser(user);
        }

        // Load permissions only for enabled accounts with active employees.
        List<String> authorities =
                users.findAuthorities(user.getEmployeeId());

        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(authorities.toArray(String[]::new))
                .build();
    }

    private UserDetails disabledUser(AppUser user) {
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(List.of())
                .disabled(true)
                .build();
    }
}
