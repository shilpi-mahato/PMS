
package com.pms.performance_management_system.common.security;

import com.pms.performance_management_system.user_management.entity.AccountType;
import com.pms.performance_management_system.user_management.entity.AppUser;
import com.pms.performance_management_system.user_management.repository.AppUserRepository;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppUserDetailsServiceTest {

    @Mock
    private AppUserRepository users;

    @InjectMocks
    private AppUserDetailsService service;

    @Test
    void shouldEnableActiveEmployee() {
        AppUser user = mock(AppUser.class);

        when(users.findByUsername("test.employee"))
                .thenReturn(Optional.of(user));
        when(user.getUsername()).thenReturn("test.employee");
        when(user.getPasswordHash()).thenReturn("encoded-password");
        when(user.getAccountType()).thenReturn(AccountType.HUMAN);
        when(user.isEnabled()).thenReturn(true);
        when(user.getEmployeeId()).thenReturn(100L);
        when(users.countActiveEmployee(100L)).thenReturn(1L);
        when(users.findAuthorities(100L))
                .thenReturn(List.of("EMPLOYEE", "CYCLES:VIEW"));

        UserDetails result =
                service.loadUserByUsername("test.employee");

        assertTrue(result.isEnabled());
        assertTrue(result.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("EMPLOYEE")));
        assertTrue(result.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("CYCLES:VIEW")));

        verify(users).countActiveEmployee(100L);
        verify(users).findAuthorities(100L);
    }

    @Test
    void shouldDisableInactiveEmployee() {
        AppUser user = mock(AppUser.class);

        when(users.findByUsername("test.employee"))
                .thenReturn(Optional.of(user));
        when(user.getUsername()).thenReturn("test.employee");
        when(user.getPasswordHash()).thenReturn("encoded-password");
        when(user.getAccountType()).thenReturn(AccountType.HUMAN);
        when(user.isEnabled()).thenReturn(true);
        when(user.getEmployeeId()).thenReturn(100L);
        when(users.countActiveEmployee(100L)).thenReturn(0L);

        UserDetails result =
                service.loadUserByUsername("test.employee");

        assertFalse(result.isEnabled());
        assertTrue(result.getAuthorities().isEmpty());

        verify(users).countActiveEmployee(100L);
        verify(users, never()).findAuthorities(100L);
    }

    @Test
    void shouldDisableAccountWhenLoginAccountIsDisabled() {
        AppUser user = mock(AppUser.class);

        when(users.findByUsername("test.employee"))
                .thenReturn(Optional.of(user));
        when(user.getUsername()).thenReturn("test.employee");
        when(user.getPasswordHash()).thenReturn("encoded-password");
        when(user.getAccountType()).thenReturn(AccountType.HUMAN);
        when(user.isEnabled()).thenReturn(false);

        UserDetails result =
                service.loadUserByUsername("test.employee");

        assertFalse(result.isEnabled());
        assertTrue(result.getAuthorities().isEmpty());

        verify(users, never()).countActiveEmployee(any());
        verify(users, never()).findAuthorities(any());
    }

    @Test
    void shouldDisableAccountWithoutEmployeeAssociation() {
        AppUser user = mock(AppUser.class);

        when(users.findByUsername("test.employee"))
                .thenReturn(Optional.of(user));
        when(user.getUsername()).thenReturn("test.employee");
        when(user.getPasswordHash()).thenReturn("encoded-password");
        when(user.getAccountType()).thenReturn(AccountType.HUMAN);
        when(user.isEnabled()).thenReturn(true);
        when(user.getEmployeeId()).thenReturn(null);

        UserDetails result =
                service.loadUserByUsername("test.employee");

        assertFalse(result.isEnabled());
        assertTrue(result.getAuthorities().isEmpty());

        verify(users, never()).countActiveEmployee(any());
        verify(users, never()).findAuthorities(any());
    }

    @Test
    void shouldDisableSystemAccountWithoutLoadingEmployeePermissions() {
        AppUser user = mock(AppUser.class);

        when(users.findByUsername("SYSTEM_JOB"))
                .thenReturn(Optional.of(user));
        when(user.getUsername()).thenReturn("SYSTEM_JOB");
        when(user.getPasswordHash()).thenReturn("{disabled}");
        when(user.getAccountType()).thenReturn(AccountType.SYSTEM);

        UserDetails result =
                service.loadUserByUsername("SYSTEM_JOB");

        assertFalse(result.isEnabled());
        assertTrue(result.getAuthorities().isEmpty());

        verify(users, never()).countActiveEmployee(any());
        verify(users, never()).findAuthorities(any());
    }

    @Test
    void shouldThrowExceptionWhenUsernameDoesNotExist() {
        when(users.findByUsername("unknown"))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername("unknown")
        );

        verify(users).findByUsername("unknown");
        verifyNoMoreInteractions(users);
    }
}
