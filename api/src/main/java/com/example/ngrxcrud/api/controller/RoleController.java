package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.RoleDto;
import com.example.ngrxcrud.api.dto.RoleRequest;
import com.example.ngrxcrud.api.model.Role;
import com.example.ngrxcrud.api.repository.ApprovalLimitRepository;
import com.example.ngrxcrud.api.repository.RolePermissionRepository;
import com.example.ngrxcrud.api.repository.RoleRepository;
import com.example.ngrxcrud.api.repository.UserRepository;
import com.example.ngrxcrud.api.service.AuditService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private static final Set<String> SYSTEM_ROLES = Set.of(
            "SUPER_ADMIN", "ACCOUNTANT", "CASHIER", "AUDITOR", "MANAGER"
    );

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private ApprovalLimitRepository approvalLimitRepository;

    @Autowired
    private AuditService auditService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'MANAGER')")
    public ResponseEntity<List<RoleDto>> getAllRoles() {
        List<Role> roles = roleRepository.findAll();

        List<RoleDto> dtos = roles.stream().map(role -> {
            boolean isSystem = SYSTEM_ROLES.contains(role.getName().toUpperCase());
            long count = userRepository.countByRole(role);
            return RoleDto.builder()
                    .id(role.getId())
                    .name(role.getName())
                    .description(role.getDescription())
                    .system(isSystem)
                    .userCount(count)
                    .build();
        }).sorted((a, b) -> {
            // Sort SUPER_ADMIN first, then other system roles, then custom roles alphabetically
            if ("SUPER_ADMIN".equalsIgnoreCase(a.getName())) return -1;
            if ("SUPER_ADMIN".equalsIgnoreCase(b.getName())) return 1;
            if (a.isSystem() && !b.isSystem()) return -1;
            if (!a.isSystem() && b.isSystem()) return 1;
            return a.getName().compareToIgnoreCase(b.getName());
        }).collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'MANAGER')")
    public ResponseEntity<RoleDto> getRoleById(@PathVariable UUID id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));

        boolean isSystem = SYSTEM_ROLES.contains(role.getName().toUpperCase());
        long count = userRepository.countByRole(role);

        return ResponseEntity.ok(RoleDto.builder()
                .id(role.getId())
                .name(role.getName())
                .description(role.getDescription())
                .system(isSystem)
                .userCount(count)
                .build());
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<RoleDto> createRole(@Valid @RequestBody RoleRequest request) {
        String normalizedName = normalizeRoleName(request.getName());

        if (roleRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role with name '" + normalizedName + "' already exists");
        }

        Role role = new Role();
        role.setName(normalizedName);
        role.setDescription(request.getDescription() != null ? request.getDescription().trim() : "");

        Role saved = roleRepository.save(role);

        auditService.log("CREATE", "ROLE", "Role", saved.getId().toString(),
                "Created role: " + saved.getName(), null, saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(RoleDto.builder()
                .id(saved.getId())
                .name(saved.getName())
                .description(saved.getDescription())
                .system(SYSTEM_ROLES.contains(saved.getName().toUpperCase()))
                .userCount(0)
                .build());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<RoleDto> updateRole(@PathVariable UUID id, @Valid @RequestBody RoleRequest request) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));

        String oldSnapshot = role.toString();
        String normalizedName = normalizeRoleName(request.getName());

        // SUPER_ADMIN cannot be renamed
        if ("SUPER_ADMIN".equalsIgnoreCase(role.getName()) && !role.getName().equalsIgnoreCase(normalizedName)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The SUPER_ADMIN role cannot be renamed");
        }

        // If renaming, check name collision with other roles
        if (!role.getName().equalsIgnoreCase(normalizedName)) {
            Optional<Role> existing = roleRepository.findByNameIgnoreCase(normalizedName);
            if (existing.isPresent() && !existing.get().getId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role with name '" + normalizedName + "' already exists");
            }
            // Cannot rename other system default roles
            if (SYSTEM_ROLES.contains(role.getName().toUpperCase())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "System default role '" + role.getName() + "' name cannot be changed");
            }
            role.setName(normalizedName);
        }

        if (request.getDescription() != null) {
            role.setDescription(request.getDescription().trim());
        }

        Role updated = roleRepository.save(role);
        long count = userRepository.countByRole(updated);

        auditService.log("UPDATE", "ROLE", "Role", updated.getId().toString(),
                "Updated role: " + updated.getName(), oldSnapshot, updated);

        return ResponseEntity.ok(RoleDto.builder()
                .id(updated.getId())
                .name(updated.getName())
                .description(updated.getDescription())
                .system(SYSTEM_ROLES.contains(updated.getName().toUpperCase()))
                .userCount(count)
                .build());
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<?> deleteRole(@PathVariable UUID id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));

        // Safeguard 1: Protected SUPER_ADMIN role
        if ("SUPER_ADMIN".equalsIgnoreCase(role.getName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The SUPER_ADMIN role is a protected system role and cannot be deleted");
        }

        // Safeguard 2: System default roles
        if (SYSTEM_ROLES.contains(role.getName().toUpperCase())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "System default role '" + role.getName() + "' cannot be deleted");
        }

        // Safeguard 3: Active assigned users
        long assignedUsers = userRepository.countByRole(role);
        if (assignedUsers > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot delete role '" + role.getName() + "' because it is currently assigned to " + assignedUsers +
                    " user(s). Please reassign these users to another role before deleting.");
        }

        // Cascade cleanup: role permissions and approval limits
        rolePermissionRepository.deleteByRoleId(role.getId());
        approvalLimitRepository.deleteByRoleId(role.getId());

        // Delete role
        roleRepository.delete(role);

        auditService.log("DELETE", "ROLE", "Role", role.getId().toString(),
                "Deleted custom role: " + role.getName(), role, null);

        return ResponseEntity.ok(Map.of(
                "message", "Role '" + role.getName() + "' deleted successfully",
                "id", id.toString()
        ));
    }

    private String normalizeRoleName(String name) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role name cannot be blank");
        }
        String clean = name.trim().toUpperCase().replaceAll("\\s+", "_");
        if (clean.startsWith("ROLE_")) {
            clean = clean.substring(5);
        }
        if (clean.length() < 2 || clean.length() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role name must be between 2 and 50 characters");
        }
        return clean;
    }
}
