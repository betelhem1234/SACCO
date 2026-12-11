package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    Boolean existsByEmail(String email);

    Boolean existsByUsername(String username);

    @Query("select distinct u from User u join u.role r join RolePermission rp on rp.role = r "
            + "join rp.permission p where p.name = :permissionName and u.status = :status")
    List<User> findUsersWithPermission(@Param("permissionName") String permissionName,
                                       @Param("status") com.example.ngrxcrud.api.model.UserStatus status);

    long countByRole(com.example.ngrxcrud.api.model.Role role);

    long countByRoleId(UUID roleId);
}
