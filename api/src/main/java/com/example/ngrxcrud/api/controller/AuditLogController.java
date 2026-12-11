package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.AuditLog;
import com.example.ngrxcrud.api.repository.AuditLogRepository;
import com.example.ngrxcrud.api.service.AuditService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private AuditService auditService;

    @GetMapping
    public ResponseEntity<Page<AuditLog>> getLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "timestamp") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Sort sort = "asc".equalsIgnoreCase(direction) ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (action != null && !action.isBlank() && !"ALL".equalsIgnoreCase(action)) {
                predicates.add(cb.equal(cb.upper(root.get("action")), action.toUpperCase().trim()));
            }

            if (module != null && !module.isBlank() && !"ALL".equalsIgnoreCase(module)) {
                predicates.add(cb.equal(cb.upper(root.get("module")), module.toUpperCase().trim()));
            }

            if (userId != null) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }

            if (startDate != null && !startDate.isBlank()) {
                try {
                    LocalDate start = LocalDate.parse(startDate.substring(0, 10));
                    predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), start.atStartOfDay()));
                } catch (Exception ignored) {}
            }

            if (endDate != null && !endDate.isBlank()) {
                try {
                    LocalDate end = LocalDate.parse(endDate.substring(0, 10));
                    predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), end.atTime(LocalTime.MAX)));
                } catch (Exception ignored) {}
            }

            if (search != null && !search.isBlank()) {
                String term = "%" + search.trim().toLowerCase() + "%";
                Predicate searchPredicate = cb.or(
                        cb.like(cb.lower(root.get("description")), term),
                        cb.like(cb.lower(root.get("username")), term),
                        cb.like(cb.lower(root.get("userFullName")), term),
                        cb.like(cb.lower(root.get("entityName")), term),
                        cb.like(cb.lower(root.get("entityId")), term),
                        cb.like(cb.lower(root.get("ipAddress")), term)
                );
                predicates.add(searchPredicate);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<AuditLog> logs = auditLogRepository.findAll(spec, pageable);
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();

        long totalActivities = auditLogRepository.count();
        long todayCount = auditLogRepository.countByTimestampAfter(startOfToday);
        long totalLogins = auditLogRepository.countByAction("LOGIN");
        long totalLogouts = auditLogRepository.countByAction("LOGOUT");
        long totalReversals = auditLogRepository.countByAction("REVERSE");
        long totalAdds = auditLogRepository.countByActionIn(List.of("ADD", "CREATE"));
        long totalEdits = auditLogRepository.countByActionIn(List.of("EDIT", "UPDATE"));
        long totalDeletes = auditLogRepository.countByAction("DELETE");
        long totalPrints = auditLogRepository.countByAction("PRINT");
        long totalExports = auditLogRepository.countByAction("EXPORT");

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalActivities", totalActivities);
        stats.put("todayCount", todayCount);
        stats.put("totalLogins", totalLogins);
        stats.put("totalLogouts", totalLogouts);
        stats.put("totalReversals", totalReversals);
        stats.put("totalAdds", totalAdds);
        stats.put("totalEdits", totalEdits);
        stats.put("totalDeletes", totalDeletes);
        stats.put("totalPrints", totalPrints);
        stats.put("totalExports", totalExports);

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuditLog> getLogById(@PathVariable UUID id) {
        return auditLogRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/activity")
    public ResponseEntity<Map<String, String>> logClientActivity(@RequestBody Map<String, String> request) {
        String action = request.getOrDefault("action", "PRINT");
        String module = request.getOrDefault("module", "REPORT");
        String entityName = request.get("entityName");
        String entityId = request.get("entityId");
        String description = request.get("description");
        String details = request.get("details");

        auditService.log(action, module, entityName, entityId, description, null, details);
        return ResponseEntity.ok(Map.of("status", "recorded"));
    }
}
