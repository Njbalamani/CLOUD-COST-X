package com.cloudcostx.notification.repository;

import com.cloudcostx.notification.domain.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    Page<Notification> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId, Pageable pageable);
    Page<Notification> findByOrganizationIdAndUserIdOrderByCreatedAtDesc(UUID organizationId, UUID userId, Pageable pageable);
    long countByOrganizationIdAndReadAtIsNull(UUID organizationId);
    long countByOrganizationIdAndUserIdAndReadAtIsNull(UUID organizationId, UUID userId);
}
