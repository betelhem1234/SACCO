package com.example.ngrxcrud.api.config;

import com.example.ngrxcrud.api.model.Setting;
import com.example.ngrxcrud.api.repository.SettingRepository;
import com.example.ngrxcrud.api.service.AuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Universal safety net: automatically intercepts every state-modifying REST controller
 * endpoint (POST, PUT, PATCH, DELETE) across the application, guaranteeing that all
 * operations on lookups (Regions, Subcities, Saving Types, Loan Types, Accounts, etc.)
 * and master records are logged with full detail snapshots (added data on ADD, prior vs new
 * on EDIT, reversed data on REVERSE, deleted data on DELETE).
 */
@Aspect
@Component
public class AuditLogAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditLogAspect.class);

    @Autowired
    private AuditService auditService;

    @Autowired(required = false)
    private ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired(required = false)
    private SettingRepository settingRepository;

    @Around("execution(* com.example.ngrxcrud.api.controller..*(..)) && " +
            "(@annotation(org.springframework.web.bind.annotation.PostMapping) || " +
            " @annotation(org.springframework.web.bind.annotation.PutMapping) || " +
            " @annotation(org.springframework.web.bind.annotation.PatchMapping) || " +
            " @annotation(org.springframework.web.bind.annotation.DeleteMapping)) && " +
            "!execution(* com.example.ngrxcrud.api.controller.AuditLogController.*(..))")
    public Object auditControllerAction(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String controllerName = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = method.getName();
        String uri = getRequestUri();

        String action = determineAction(method, methodName);
        String module = determineModule(controllerName);
        String entityName = determineEntityName(controllerName);
        Class<?> entityClass = resolveEntityClass(controllerName, uri, methodName);
        UUID entityUuid = extractUuid(joinPoint.getArgs());

        // 1. Snapshot BEFORE state for EDIT, DELETE, REVERSE, or Settings
        String oldValuesJson = null;
        Map<String, String> priorSettings = null;

        if ("SettingController".equals(controllerName) && settingRepository != null) {
            try {
                priorSettings = settingRepository.findAll().stream()
                        .collect(Collectors.toMap(Setting::getKey, Setting::getValue, (a, b) -> a));
            } catch (Exception ignored) {}
        } else if (entityClass != null && entityUuid != null && !"ADD".equals(action)) {
            try {
                Object existing = entityManager.find(entityClass, entityUuid);
                if (existing != null) {
                    oldValuesJson = serialize(existing);
                }
            } catch (Exception ignored) {}
        }

        // 2. Execute target controller method
        Object result;
        try {
            result = joinPoint.proceed();
        } catch (Throwable ex) {
            if (!auditService.isAuditedInCurrentRequest()) {
                String errorMsg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                auditService.logWithStatus(action, module, entityName, entityUuid != null ? entityUuid.toString() : null,
                        "Failed " + action + " on " + entityName + ": " + errorMsg, oldValuesJson, null, "FAILED");
            }
            throw ex;
        }

        // 3. If the request was already semantically logged, skip fallback aspect logging
        if (auditService.isAuditedInCurrentRequest()) {
            return result;
        }

        // 4. Record fallback audit log with rich snapshots
        try {
            String entityId = entityUuid != null ? entityUuid.toString() : extractEntityId(joinPoint.getArgs(), result);
            String newValuesJson = null;

            if ("SettingController".equals(controllerName) && priorSettings != null && settingRepository != null) {
                Map<String, String> currentSettings = settingRepository.findAll().stream()
                        .collect(Collectors.toMap(Setting::getKey, Setting::getValue, (a, b) -> a));
                Map<String, String> changedOld = new LinkedHashMap<>();
                Map<String, String> changedNew = new LinkedHashMap<>();
                for (Map.Entry<String, String> entry : currentSettings.entrySet()) {
                    String priorVal = priorSettings.get(entry.getKey());
                    if (!Objects.equals(priorVal, entry.getValue())) {
                        changedOld.put(entry.getKey(), priorVal);
                        changedNew.put(entry.getKey(), entry.getValue());
                    }
                }
                oldValuesJson = serialize(changedOld);
                newValuesJson = serialize(changedNew);
            } else if ("DELETE".equals(action)) {
                newValuesJson = null;
            } else {
                Object payload = (result instanceof ResponseEntity<?> re) ? re.getBody() : result;
                if (payload != null) {
                    newValuesJson = serialize(payload);
                } else {
                    newValuesJson = summarizePayload(joinPoint.getArgs());
                }
            }

            String desc = formatDescription(action, entityName, entityId, methodName);
            auditService.log(action, module, entityName, entityId, desc, oldValuesJson, newValuesJson);
        } catch (Exception e) {
            log.error("Failed in AuditLogAspect for {}.{}: {}", controllerName, methodName, e.getMessage());
        }

        return result;
    }

    private String determineAction(Method method, String methodName) {
        String lower = methodName.toLowerCase();
        if (lower.contains("reverse")) return "REVERSE";
        if (lower.contains("approve")) return "APPROVE";
        if (lower.contains("reject")) return "REJECT";
        if (lower.contains("disburse")) return "DISBURSE";
        if (lower.contains("login")) return "LOGIN";
        if (lower.contains("logout")) return "LOGOUT";

        if (method.isAnnotationPresent(PostMapping.class)) return "ADD";
        if (method.isAnnotationPresent(PutMapping.class) || method.isAnnotationPresent(PatchMapping.class)) return "EDIT";
        if (method.isAnnotationPresent(DeleteMapping.class)) return "DELETE";

        return "EXECUTE";
    }

    private String determineModule(String controllerName) {
        String base = controllerName.replace("Controller", "").toUpperCase();
        return switch (base) {
            case "REGION", "SUBCITY", "BRANCH", "EDUCATION", "ACCOUNTCLASSIFICATION", "SAVINGTYPE", "LOANTYPE" ->
                    "LOOKUP_" + base;
            case "AUTH" -> "AUTH";
            case "USER" -> "USER_MANAGEMENT";
            case "MEMBER", "MEMBERGROUP" -> "MEMBER";
            case "LOAN" -> "LOAN";
            case "SAVING" -> "SAVING";
            case "SHARE", "SHARETRANSFER" -> "SHARE";
            case "WITHDRAWAL" -> "WITHDRAWAL";
            case "TRANSFER" -> "TRANSFER";
            case "SETTING" -> "SETTING";
            case "ASSETSEXPENSE" -> "ASSETS_EXPENSE";
            case "DIVIDEND" -> "DIVIDEND";
            case "FINANCE" -> "FINANCE";
            case "ACCOUNT" -> "ACCOUNT";
            default -> base;
        };
    }

    private String determineEntityName(String controllerName) {
        String base = controllerName.replace("Controller", "");
        return switch (base) {
            case "SavingType" -> "Saving Type";
            case "LoanType" -> "Loan Type";
            case "AccountClassification" -> "Account Classification";
            case "MemberGroup" -> "Member Group";
            case "ShareTransfer" -> "Share Transfer";
            case "AssetsExpense" -> "Asset / Expense";
            default -> base;
        };
    }

    private Class<?> resolveEntityClass(String controllerName, String uri, String methodName) {
        String lowerUri = uri != null ? uri.toLowerCase() : "";
        String lowerMethod = methodName != null ? methodName.toLowerCase() : "";
        return switch (controllerName) {
            case "MemberController" -> com.example.ngrxcrud.api.model.Member.class;
            case "SavingController" -> com.example.ngrxcrud.api.model.Saving.class;
            case "SavingTypeController" -> com.example.ngrxcrud.api.model.SavingType.class;
            case "LoanTypeController" -> com.example.ngrxcrud.api.model.LoanType.class;
            case "LoanController" -> {
                if (lowerUri.contains("requests") || lowerMethod.contains("request")) {
                    yield com.example.ngrxcrud.api.model.LoanRequest.class;
                }
                yield com.example.ngrxcrud.api.model.Loan.class;
            }
            case "RegionController" -> com.example.ngrxcrud.api.model.Region.class;
            case "SubcityController" -> com.example.ngrxcrud.api.model.Subcity.class;
            case "BranchController" -> com.example.ngrxcrud.api.model.Branch.class;
            case "EducationController" -> com.example.ngrxcrud.api.model.Education.class;
            case "AccountController" -> com.example.ngrxcrud.api.model.Account.class;
            case "AccountClassificationController" -> com.example.ngrxcrud.api.model.AccountClassification.class;
            case "UserController" -> com.example.ngrxcrud.api.model.User.class;
            case "WithdrawalController" -> com.example.ngrxcrud.api.model.Withdrawal.class;
            case "TransferController" -> com.example.ngrxcrud.api.model.Transfer.class;
            case "ShareController" -> {
                if (lowerUri.contains("subscriptions") || lowerMethod.contains("subscription")) {
                    yield com.example.ngrxcrud.api.model.ShareSubscription.class;
                }
                yield com.example.ngrxcrud.api.model.SharePurchase.class;
            }
            case "ShareTransferController" -> com.example.ngrxcrud.api.model.ShareTransfer.class;
            case "AssetsExpenseController" -> {
                if (lowerUri.contains("expenses") || lowerMethod.contains("expense")) {
                    yield com.example.ngrxcrud.api.model.ExpenseRequest.class;
                }
                yield com.example.ngrxcrud.api.model.FixedAsset.class;
            }
            case "DividendController" -> com.example.ngrxcrud.api.model.Dividend.class;
            default -> null;
        };
    }

    private UUID extractUuid(Object[] args) {
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof UUID u) return u;
                if (arg instanceof String s && s.length() >= 32) {
                    try {
                        return UUID.fromString(s);
                    } catch (Exception ignored) {}
                }
                if (arg != null && !(arg instanceof HttpServletRequest)) {
                    try {
                        Method m = arg.getClass().getMethod("getId");
                        Object idObj = m.invoke(arg);
                        if (idObj instanceof UUID u) return u;
                        if (idObj instanceof String s && s.length() >= 32) {
                            return UUID.fromString(s);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        String uri = getRequestUri();
        if (uri != null && !uri.isBlank()) {
            String[] segments = uri.split("/");
            for (String segment : segments) {
                if (segment.length() >= 32) {
                    try {
                        return UUID.fromString(segment);
                    } catch (Exception ignored) {}
                }
            }
        }
        return null;
    }

    private String extractEntityId(Object[] args, Object result) {
        UUID u = extractUuid(args);
        if (u != null) return u.toString();
        if (result != null) {
            try {
                Object target = (result instanceof ResponseEntity<?> re) ? re.getBody() : result;
                if (target != null) {
                    Method getId = target.getClass().getMethod("getId");
                    Object id = getId.invoke(target);
                    if (id != null) return id.toString();
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private String serialize(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String s) return s;
        if (auditService != null) {
            return auditService.toJson(obj);
        }
        try {
            if (objectMapper != null) {
                return objectMapper.writeValueAsString(obj);
            }
        } catch (Exception ignored) {}
        return obj.toString();
    }

    private String summarizePayload(Object[] args) {
        if (args == null || args.length == 0) return null;
        for (Object arg : args) {
            if (arg == null || arg instanceof HttpServletRequest || arg instanceof UUID) continue;
            return serialize(arg);
        }
        return null;
    }

    private String getRequestUri() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                return attrs.getRequest().getRequestURI();
            }
        } catch (Exception ignored) {}
        return "";
    }

    private String formatDescription(String action, String entityName, String entityId, String methodName) {
        StringBuilder sb = new StringBuilder();
        if ("ADD".equals(action)) {
            sb.append("Added new ").append(entityName);
        } else if ("EDIT".equals(action)) {
            sb.append("Updated ").append(entityName);
        } else if ("DELETE".equals(action)) {
            sb.append("Deleted ").append(entityName);
        } else if ("REVERSE".equals(action)) {
            sb.append("Reversed ").append(entityName);
        } else {
            sb.append(action).append(" on ").append(entityName);
        }
        if (entityId != null && !entityId.isBlank()) {
            sb.append(" (ID: ").append(entityId).append(")");
        }
        return sb.toString();
    }
}
