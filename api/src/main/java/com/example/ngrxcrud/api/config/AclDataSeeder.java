package com.example.ngrxcrud.api.config;

import com.example.ngrxcrud.api.model.Permission;
import com.example.ngrxcrud.api.model.Role;
import com.example.ngrxcrud.api.model.RolePermission;
import com.example.ngrxcrud.api.model.RoleType;
import com.example.ngrxcrud.api.repository.PermissionRepository;
import com.example.ngrxcrud.api.repository.RolePermissionRepository;
import com.example.ngrxcrud.api.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Seeds the permission catalog and the default role -> permission (ACL)
 * mappings. Idempotent: once a role already has mappings, they are left
 * untouched so operator edits made through the ACL admin screen survive
 * restarts.
 */
@Configuration
public class AclDataSeeder {

    private static final Map<String, List<String>> CATALOG = new LinkedHashMap<>();

    static {
        add("SAVING", "READ", "CREATE", "UPDATE", "DELETE", "APPROVE", "REJECT");
        add("WITHDRAWAL", "READ", "CREATE", "UPDATE", "DELETE", "APPROVE", "REJECT", "DISBURSE");
        add("TRANSFER", "READ", "CREATE", "UPDATE", "DELETE", "APPROVE", "REJECT", "EXECUTE");
        add("LOAN", "READ", "CREATE", "UPDATE", "DELETE", "DOC_VERIFY", "AUDIT_REVIEW", "APPROVE", "REJECT", "DISBURSE");
        add("SHARE", "READ", "CREATE", "UPDATE", "DELETE", "APPROVE", "REJECT");
        add("DIVIDEND", "READ", "CREATE", "UPDATE", "DELETE", "APPROVE", "REJECT");
        add("MEMBER", "READ", "CREATE", "UPDATE", "DELETE");
        add("USER", "READ", "CREATE", "UPDATE", "DELETE");
        add("SETTING", "READ", "UPDATE");
        add("BRANCH", "READ", "CREATE", "UPDATE", "DELETE");
        add("REGION", "READ", "CREATE", "UPDATE", "DELETE");
        add("SAVING_TYPE", "READ", "CREATE", "UPDATE", "DELETE");
        add("ACCOUNT", "READ", "CREATE", "UPDATE", "DELETE");
        add("NOTIFICATION", "READ", "UPDATE");
    }

    private static void add(String domain, String... actions) {
        CATALOG.put(domain, List.of(actions));
    }

    public static List<String> permissionCatalog() {
        return CATALOG.entrySet().stream()
                .flatMap(e -> e.getValue().stream().map(a -> e.getKey() + "_" + a))
                .toList();
    }

    @Bean
    @Order(1)
    CommandLineRunner seedAcl(PermissionRepository permissionRepository,
                              RoleRepository roleRepository,
                              RolePermissionRepository rolePermissionRepository) {
        return args -> {
            Map<String, Permission> all = new LinkedHashMap<>();
            for (String name : permissionCatalog()) {
                Permission permission = permissionRepository.findByName(name)
                        .orElseGet(() -> permissionRepository.save(new Permission(null, name, name)));
                all.put(name, permission);
            }

            for (RoleType roleType : RoleType.values()) {
                Role role = roleRepository.findByName(roleType.name())
                        .orElseGet(() -> roleRepository.save(new Role(null, roleType.name(), roleType.name())));
                if (!rolePermissionRepository.findByRole(role).isEmpty()) {
                    continue; // operator may have customized this role's ACL
                }
                for (String name : defaultPermissions(roleType)) {
                    Permission permission = all.get(name);
                    if (permission != null) {
                        rolePermissionRepository.save(new RolePermission(null, role, permission));
                    }
                }
            }
        };
    }

    private static Set<String> defaultPermissions(RoleType roleType) {
        List<String> all = permissionCatalog();
        List<String> perms = switch (roleType) {
            case SUPER_ADMIN -> all;
            case MANAGER -> all.stream()
                    .filter(p -> !p.equals("USER_CREATE") && !p.equals("USER_UPDATE") && !p.equals("USER_DELETE"))
                    .toList();
            case ACCOUNTANT -> {
                List<String> list = new ArrayList<>(all.stream().filter(p -> p.endsWith("_READ")).toList());
                list.addAll(List.of(
                        "SAVING_CREATE", "WITHDRAWAL_CREATE", "TRANSFER_CREATE", "SHARE_CREATE", "MEMBER_CREATE",
                        "SAVING_APPROVE", "SAVING_REJECT",
                        "WITHDRAWAL_APPROVE", "WITHDRAWAL_REJECT", "WITHDRAWAL_DISBURSE",
                        "TRANSFER_APPROVE", "TRANSFER_REJECT", "TRANSFER_EXECUTE",
                        "LOAN_DOC_VERIFY", "LOAN_AUDIT_REVIEW", "LOAN_APPROVE", "LOAN_REJECT", "LOAN_DISBURSE",
                        "SHARE_APPROVE", "SHARE_REJECT", "DIVIDEND_APPROVE", "DIVIDEND_REJECT",
                        "NOTIFICATION_UPDATE"));
                yield list;
            }
            case CASHIER -> {
                List<String> list = new ArrayList<>(all.stream()
                        .filter(p -> p.startsWith("SAVING_")
                                || p.startsWith("WITHDRAWAL_")
                                || p.startsWith("TRANSFER_")
                                || p.startsWith("SHARE_")
                                || p.startsWith("MEMBER_")
                                || p.startsWith("LOAN_READ")
                                || p.startsWith("BRANCH_")
                                || p.startsWith("REGION_")
                                || p.startsWith("SAVING_TYPE_")
                                || p.startsWith("ACCOUNT_"))
                        .filter(p -> p.endsWith("_READ") || p.endsWith("_CREATE"))
                        .toList());
                list.add("WITHDRAWAL_DISBURSE");
                list.add("NOTIFICATION_READ");
                list.add("NOTIFICATION_UPDATE");
                yield list;
            }
            case AUDITOR -> {
                List<String> list = new ArrayList<>(all.stream().filter(p -> p.endsWith("_READ")).toList());
                list.add("LOAN_AUDIT_REVIEW");
                list.add("NOTIFICATION_READ");
                yield list;
            }
        };
        return Set.copyOf(perms);
    }
}