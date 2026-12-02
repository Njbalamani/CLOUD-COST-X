package com.cloudcostx.identity.domain;

import com.cloudcostx.common.domain.AbstractEntity;
import jakarta.persistence.*;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
public class User extends AbstractEntity {
    @Column(name = "email", nullable = false, length = 190)
    public String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    public String passwordHash;

    @Column(name = "full_name", nullable = false, length = 190)
    public String fullName;

    @Column(name = "active", nullable = false)
    public boolean active = true;

    @Column(name = "super_admin", nullable = false)
    public boolean superAdmin;

    @Column(name = "last_login_at")
    public java.time.Instant lastLoginAt;

    @Column(name = "failed_login_attempts", nullable = false)
    public int failedLoginAttempts;

    @Column(name = "locked_until")
    public java.time.Instant lockedUntil;
}
