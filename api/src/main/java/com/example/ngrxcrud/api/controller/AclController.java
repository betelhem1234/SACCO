package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Permission;
import com.example.ngrxcrud.api.model.Role;
import com.example.ngrxcrud.api.model.RolePermission;
import com.example.ngrxcrud.api.repository.PermissionRepository;
import com.example.ngrxcrud.api.repository.RolePermissionRepository;
import com.example.ngrxcrud.api.repository.RoleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ACL administration. SUPER_ADMIN lists the permission catalog and manages the
 * role -> permission (RBAC) mappings that the rest of the API enforces with
 * @PreAuthorize("hasAuthority(...)").
 */
@RestController
@RequestMapping("/api/acl")
public class AclController {

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    /** The full permission catalog (every {@code <DOMAIN>_<ACTION>} the system knows). */
    @GetMapping("/permissions")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<Permission> permissions() {
        return permissionRepository.findAll();
    }

    @GetMapping("/roles")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<Role> roles() {
        return roleRepository.findAll();
    }

    /** The permission ids granted to a role. */
    @GetMapping("/roles/{roleId}/permissions")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<UUID> rolePermissionIds(@PathVariable UUID roleId) {
        return rolePermissionRepository.findByRoleId(roleId).stream()
                .map(rp -> rp.getPermission().getId())
                .toList();
    }

    /** The permission names granted to a role. */
    @GetMapping("/roles/{roleId}/permissions/names")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<String> rolePermissionNames(@PathVariable UUID roleId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Role not found"));
        return rolePermissionRepository.findPermissionNamesByRole(role);
    }

    /** Replaces the full permission set of a role. Body: { "permissionIds": ["<uuid>", ...] } */
    @PutMapping("/roles/{roleId}/permissions")
    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<?> setRolePermissions(@PathVariable UUID roleId,
                                                @RequestBody Map<String, List<UUID>> body) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Role not found"));
        List<UUID> ids = body.get("permissionIds");
        if (ids == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "permissionIds is required"));
        }
        rolePermissionRepository.deleteByRoleId(roleId);
        for (UUID permissionId : ids) {
            Permission permission = permissionRepository.findById(permissionId).orElse(null);
            if (permission != null) {
                rolePermissionRepository.save(new RolePermission(UUID.randomUUID(), role, permission));
            }
        }
        return ResponseEntity.ok(Map.of("message", "Role permissions updated"));
    }
}