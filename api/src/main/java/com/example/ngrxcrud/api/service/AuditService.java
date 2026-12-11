package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.AuditLog;
import com.example.ngrxcrud.api.model.User;
import com.example.ngrxcrud.api.repository.AuditLogRepository;
import com.example.ngrxcrud.api.repository.UserRepository;
import com.example.ngrxcrud.api.security.UserDetailsImpl;
import com.example.ngrxcrud.api.util.SecurityUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final String AUDITED_ATTR = "SACCO_AUDITED_FLAG";

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private ObjectMapper objectMapper;

    private static final ObjectMapper AUDIT_MAPPER = createAuditMapper();

    private static ObjectMapper createAuditMapper() {
        ObjectMapper mapper = new ObjectMapper();
        try {
            mapper.findAndRegisterModules();
        } catch (Throwable ignored) {}
        mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS);
        mapper.disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        return mapper;
    }

    /**
     * Safely serializes an object into formatted JSON string.
     */
    public String toJson(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String s) return s;
        try {
            if (objectMapper != null) {
                return objectMapper.writeValueAsString(obj);
            }
        } catch (Exception e) {
            log.debug("Primary objectMapper serialization failed: {}", e.getMessage());
        }
        try {
            return AUDIT_MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("Failed to serialize object to JSON: {}", e.getMessage());
        }
        return obj.toString();
    }

    /**
     * Backward-compatible logging method for existing callers.
     */
    public void logAction(UUID userId, String action, String entityName, String entityId, String oldValues,
            String newValues, String ipAddress) {
        String desc = null;
        if ("CREATE".equalsIgnoreCase(action) || "ADD".equalsIgnoreCase(action)) {
            desc = "Added new " + entityName;
        } else if ("UPDATE".equalsIgnoreCase(action) || "EDIT".equalsIgnoreCase(action)) {
            desc = "Updated " + entityName;
        } else if ("DELETE".equalsIgnoreCase(action)) {
            desc = "Deleted " + entityName;
        }
        logFull(userId, null, null, action, entityName, entityName, entityId, desc, oldValues, newValues, "SUCCESS", ipAddress);
    }

    /**
     * Semantic logging with module and human description. User, IP and status are automatically resolved.
     */
    public void log(String action, String module, String entityName, String entityId, String description) {
        log(action, module, entityName, entityId, description, null, null);
    }

    /**
     * Semantic logging with old and new values as strings or objects.
     */
    public void log(String action, String module, String entityName, String entityId, String description,
            Object oldValues, Object newValues) {
        logWithStatus(action, module, entityName, entityId, description, toJson(oldValues), toJson(newValues), "SUCCESS");
    }

    /**
     * Semantic logging with explicit outcome status (e.g., SUCCESS or FAILED).
     */
    public void logWithStatus(String action, String module, String entityName, String entityId, String description,
            String oldValues, String newValues, String status) {
        UUID currentUserId = SecurityUtil.currentUserId();
        String currentUsername = SecurityUtil.currentUserEmail();
        String userFullName = null;

        if (currentUserId != null && userRepository != null) {
            try {
                userFullName = userRepository.findById(currentUserId).map(User::getFullName).orElse(null);
            } catch (Exception ignored) {}
        }

        String ip = resolveClientIp();
        logFull(currentUserId, currentUsername, userFullName, action, module, entityName, entityId, description,
                oldValues, newValues, status, ip);
    }

    /**
     * Full logging method with explicit user and IP parameters (useful for auth, login failures, etc.).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logFull(UUID userId, String username, String userFullName, String action, String module,
            String entityName, String entityId, String description, String oldValues, String newValues,
            String status, String ipAddress) {
        try {
            if (username == null) {
                username = SecurityUtil.currentUserEmail();
            }
            if (userFullName == null && userId != null && userRepository != null) {
                try {
                    userFullName = userRepository.findById(userId).map(User::getFullName).orElse(null);
                } catch (Exception ignored) {}
            }
            if (ipAddress == null || ipAddress.isBlank()) {
                ipAddress = resolveClientIp();
            }
            if (description == null || description.isBlank()) {
                description = formatDefaultDescription(action, module, entityName, entityId);
            }

            AuditLog auditLog = AuditLog.builder()
                    .userId(userId)
                    .username(username)
                    .userFullName(userFullName)
                    .action(action != null ? action.toUpperCase() : "UNKNOWN")
                    .module(module != null ? module.toUpperCase() : "GENERAL")
                    .entityName(entityName)
                    .entityId(entityId)
                    .description(description)
                    .oldValues(oldValues)
                    .newValues(newValues)
                    .ipAddress(ipAddress)
                    .status(status != null ? status : "SUCCESS")
                    .timestamp(LocalDateTime.now())
                    .build();

            auditLogRepository.save(auditLog);
            markAuditedInCurrentRequest();
        } catch (Exception e) {
            log.error("Failed to persist audit log: action={}, module={}, error={}", action, module, e.getMessage());
        }
    }

    /**
     * Mark that an audit log has already been generated in the current HTTP request thread.
     */
    public void markAuditedInCurrentRequest() {
        try {
            RequestAttributes attribs = RequestContextHolder.getRequestAttributes();
            if (attribs != null) {
                attribs.setAttribute(AUDITED_ATTR, Boolean.TRUE, RequestAttributes.SCOPE_REQUEST);
            }
        } catch (Exception ignored) {}
    }

    /**
     * Check if an audit log was already generated in this HTTP request.
     */
    public boolean isAuditedInCurrentRequest() {
        try {
            RequestAttributes attribs = RequestContextHolder.getRequestAttributes();
            if (attribs != null) {
                Object val = attribs.getAttribute(AUDITED_ATTR, RequestAttributes.SCOPE_REQUEST);
                return Boolean.TRUE.equals(val);
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Resolves the real client IP address even when behind reverse proxies or load balancers.
     */
    public String resolveClientIp() {
        try {
            RequestAttributes attribs = RequestContextHolder.getRequestAttributes();
            if (attribs instanceof ServletRequestAttributes servletAttribs) {
                HttpServletRequest request = servletAttribs.getRequest();
                String xForwarded = request.getHeader("X-Forwarded-For");
                if (xForwarded != null && !xForwarded.isBlank()) {
                    return xForwarded.split(",")[0].trim();
                }
                String xRealIp = request.getHeader("X-Real-IP");
                if (xRealIp != null && !xRealIp.isBlank()) {
                    return xRealIp.trim();
                }
                return request.getRemoteAddr();
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    private String formatDefaultDescription(String action, String module, String entityName, String entityId) {
        StringBuilder sb = new StringBuilder();
        sb.append(action != null ? action : "Performed action");
        if (entityName != null && !entityName.isBlank()) {
            sb.append(" on ").append(entityName);
        }
        if (entityId != null && !entityId.isBlank()) {
            sb.append(" (ID: ").append(entityId).append(")");
        }
        return sb.toString();
    }
}
