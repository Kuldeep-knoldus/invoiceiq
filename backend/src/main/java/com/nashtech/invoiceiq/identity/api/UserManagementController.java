package com.nashtech.invoiceiq.identity.api;

import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.identity.application.UserManagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UserManagementController {

    private final UserManagementService userManagementService;

    @GetMapping
    public List<UserManagementService.OrganizationUserView> listUsers() {
        return userManagementService.listOrganizationUsers();
    }

    @PostMapping
    public ResponseEntity<UserManagementService.OrganizationUserView> createUser(
            @Valid @RequestBody CreateOrgUserRequest request
    ) {
        UserManagementService.OrganizationUserView created = userManagementService.addUserToOrganization(
                request.email(),
                request.displayName(),
                request.password(),
                request.role()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{userId}/role")
    public UserManagementService.OrganizationUserView updateRole(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserRoleRequest request
    ) {
        return userManagementService.updateUserRole(userId, request.role());
    }

    public record CreateOrgUserRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 255) String displayName,
            @NotBlank @Size(min = 6, max = 128) String password,
            @NotNull Role role
    ) {
    }

    public record UpdateUserRoleRequest(
            @NotNull Role role
    ) {
    }
}
