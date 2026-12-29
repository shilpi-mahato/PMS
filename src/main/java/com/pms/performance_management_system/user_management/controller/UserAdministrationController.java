package com.pms.performance_management_system.user_management.controller;

import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.user_management.service.UserAdministrationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserAdministrationController {

    public record CreateBody(
            @NotNull Long employeeId,
            @NotBlank @Size(max = 100) String username,
            @NotEmpty @Size(max = 10) List<@NotBlank String> roles
    ) {
    }

    public record UpdateBody(
            @NotNull Boolean enabled,
            @NotEmpty @Size(max = 10) List<@NotBlank String> roles
    ) {
    }

    private final UserAdministrationService users;

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('USER_ADMIN:VIEW')")
    public List<UserAdministrationService.RoleOption> roles() {
        return users.roles();
    }

    @GetMapping
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('USER_ADMIN:VIEW')")
    public PageResponse<UserAdministrationService.Account> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        var paging = Paging.of(page, size, org.springframework.data.domain.Sort.unsorted());
        return users.list(q, enabled, paging.getPageNumber(), paging.getPageSize());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('USER_ADMIN:CREATE')")
    public UserAdministrationService.CreatedAccount create(@Valid @RequestBody CreateBody body) {
        return users.create(body.employeeId(), body.username(), body.roles());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('USER_ADMIN:EDIT')")
    public UserAdministrationService.Account update(
            @PathVariable long id,
            @Valid @RequestBody UpdateBody body
    ) {
        return users.update(id, body.enabled(), body.roles());
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('HR_ADMIN') and hasAuthority('USER_ADMIN:EDIT')")
    public UserAdministrationService.PasswordReset resetPassword(@PathVariable long id) {
        return users.resetPassword(id);
    }
}
