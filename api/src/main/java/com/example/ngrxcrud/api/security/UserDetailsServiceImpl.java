package com.example.ngrxcrud.api.security;

import com.example.ngrxcrud.api.model.User;
import com.example.ngrxcrud.api.repository.RolePermissionRepository;
import com.example.ngrxcrud.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    UserRepository userRepository;

    @Autowired
    RolePermissionRepository rolePermissionRepository;

    @Override
    @Transactional
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User Not Found with email: " + email));

        java.util.List<java.lang.String> permissions = user.getRole() != null
                ? rolePermissionRepository.findPermissionNamesByRole(user.getRole())
                : java.util.List.of();

        return UserDetailsImpl.build(user, permissions);
    }
}
