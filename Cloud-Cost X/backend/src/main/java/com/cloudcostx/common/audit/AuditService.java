package com.cloudcostx.common.audit;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AuditService {
    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void log(UUID organizationId, UUID userId, String userEmail, String action,
                    String entityType, String entityId, String details, String ipAddress) {
        AuditLog log = new AuditLog();
        log.organizationId = organizationId;
        log.userId = userId;
        log.userEmail = userEmail;
        log.action = action;
        log.entityType = entityType;
        log.entityId = entityId == null ? null : entityId.toString();
        log.details = details;
        log.ipAddress = ipAddress;
        log.createdAt = Instant.now();
        repository.save(log);
    }

    public void log(String action, String entityType, String entityId, String details) {
        var user = com.cloudcostx.security.CurrentUser.get();
        log(user.organizationId(), user.userId(), user.email(), action, entityType, entityId, details, null);
    }

    public Page<AuditLog> list(UUID organizationId, Pageable pageable, String action, String entityType,
                               LocalDate from, LocalDate to) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (organizationId != null) predicates.add(cb.equal(root.get("organizationId"), organizationId));
            if (action != null && !action.isBlank()) {
                predicates.add(cb.like(cb.upper(root.get("action")), "%" + action.toUpperCase() + "%"));
            }
            if (entityType != null && !entityType.isBlank()) {
                predicates.add(cb.like(cb.upper(root.get("entityType")), "%" + entityType.toUpperCase() + "%"));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"),
                        from.atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"),
                        to.atTime(23, 59, 59).toInstant(ZoneOffset.UTC)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return repository.findAll(spec, pageable);
    }

    public List<AuditLog> export(UUID organizationId, String action, String entityType,
                                 LocalDate from, LocalDate to) {
        return list(organizationId, Pageable.unpaged(), action, entityType, from, to).getContent();
    }
}
