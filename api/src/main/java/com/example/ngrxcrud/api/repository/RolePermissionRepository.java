package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.Role;
import com.example.ngrxcrud.api.model.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RolePermissionRepository extends JpaRepository<RolePermission, UUID> {
    List<RolePermission> findByRole(Role role);

    List<RolePermission> findByRoleId(UUID roleId);

    void deleteByRoleId(UUID roleId);

    @Query("select p.name from Permission p join RolePermission rp on rp.permission = p where rp.role = :role")
    List<String> findPermissionNamesByRole(Role role);
}