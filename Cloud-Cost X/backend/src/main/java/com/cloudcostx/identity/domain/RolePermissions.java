package com.cloudcostx.identity.domain;

import java.util.EnumSet;
import java.util.Set;

public final class RolePermissions {
    private static final Set<Permission> ALL = EnumSet.allOf(Permission.class);

    private static final Set<Permission> ORG_ADMIN = EnumSet.of(
            Permission.ORG_READ, Permission.ORG_WRITE, Permission.USER_READ, Permission.USER_WRITE,
            Permission.ACCOUNT_READ, Permission.ACCOUNT_WRITE, Permission.RESOURCE_READ, Permission.RESOURCE_WRITE,
            Permission.COST_READ, Permission.COST_WRITE, Permission.BUDGET_READ, Permission.BUDGET_WRITE,
            Permission.BUDGET_APPROVE, Permission.ANOMALY_READ, Permission.ANOMALY_WRITE,
            Permission.FORECAST_READ, Permission.FORECAST_WRITE, Permission.RECOMMENDATION_READ,
            Permission.RECOMMENDATION_APPROVE, Permission.REPORT_READ, Permission.REPORT_WRITE,
            Permission.NOTIFICATION_READ, Permission.AUDIT_READ, Permission.SETTINGS_WRITE,
            Permission.ALLOCATION_READ, Permission.ALLOCATION_WRITE, Permission.CHARGEBACK_READ,
            Permission.CHARGEBACK_WRITE, Permission.EXPORT_READ, Permission.EXPORT_WRITE,
            Permission.SAVED_VIEW_READ, Permission.SAVED_VIEW_WRITE, Permission.REPORT_SCHEDULE_READ,
            Permission.REPORT_SCHEDULE_WRITE);

    private static final Set<Permission> FINOPS_MANAGER = EnumSet.of(
            Permission.ORG_READ, Permission.USER_READ, Permission.ACCOUNT_READ, Permission.ACCOUNT_WRITE,
            Permission.RESOURCE_READ, Permission.RESOURCE_WRITE, Permission.COST_READ, Permission.COST_WRITE,
            Permission.BUDGET_READ, Permission.BUDGET_WRITE, Permission.BUDGET_APPROVE,
            Permission.ANOMALY_READ, Permission.ANOMALY_WRITE, Permission.FORECAST_READ, Permission.FORECAST_WRITE,
            Permission.RECOMMENDATION_READ, Permission.RECOMMENDATION_APPROVE,
            Permission.REPORT_READ, Permission.REPORT_WRITE, Permission.NOTIFICATION_READ,
            Permission.ALLOCATION_READ, Permission.ALLOCATION_WRITE, Permission.CHARGEBACK_READ,
            Permission.CHARGEBACK_WRITE, Permission.EXPORT_READ, Permission.EXPORT_WRITE,
            Permission.SAVED_VIEW_READ, Permission.SAVED_VIEW_WRITE, Permission.REPORT_SCHEDULE_READ,
            Permission.REPORT_SCHEDULE_WRITE);

    private static final Set<Permission> CLOUD_ARCHITECT = EnumSet.of(
            Permission.ORG_READ, Permission.USER_READ, Permission.ACCOUNT_READ, Permission.ACCOUNT_WRITE,
            Permission.RESOURCE_READ, Permission.RESOURCE_WRITE, Permission.COST_READ,
            Permission.ANOMALY_READ, Permission.FORECAST_READ, Permission.RECOMMENDATION_READ,
            Permission.REPORT_READ, Permission.NOTIFICATION_READ,
            Permission.ALLOCATION_READ, Permission.ALLOCATION_WRITE, Permission.CHARGEBACK_READ,
            Permission.EXPORT_READ, Permission.SAVED_VIEW_READ, Permission.SAVED_VIEW_WRITE);

    private static final Set<Permission> FINANCE_ANALYST = EnumSet.of(
            Permission.ORG_READ, Permission.ACCOUNT_READ, Permission.RESOURCE_READ, Permission.COST_READ,
            Permission.COST_WRITE, Permission.BUDGET_READ, Permission.BUDGET_WRITE,
            Permission.ANOMALY_READ, Permission.FORECAST_READ, Permission.FORECAST_WRITE,
            Permission.REPORT_READ, Permission.REPORT_WRITE, Permission.NOTIFICATION_READ,
            Permission.ALLOCATION_READ, Permission.ALLOCATION_WRITE, Permission.CHARGEBACK_READ,
            Permission.CHARGEBACK_WRITE, Permission.EXPORT_READ, Permission.EXPORT_WRITE,
            Permission.SAVED_VIEW_READ, Permission.SAVED_VIEW_WRITE, Permission.REPORT_SCHEDULE_READ,
            Permission.REPORT_SCHEDULE_WRITE);

    private static final Set<Permission> DEVOPS_ENGINEER = EnumSet.of(
            Permission.ORG_READ, Permission.ACCOUNT_READ, Permission.RESOURCE_READ, Permission.RESOURCE_WRITE,
            Permission.COST_READ, Permission.ANOMALY_READ, Permission.RECOMMENDATION_READ,
            Permission.NOTIFICATION_READ, Permission.ALLOCATION_READ, Permission.EXPORT_READ,
            Permission.SAVED_VIEW_READ, Permission.SAVED_VIEW_WRITE);

    private static final Set<Permission> DEPARTMENT_MANAGER = EnumSet.of(
            Permission.ORG_READ, Permission.USER_READ, Permission.RESOURCE_READ, Permission.COST_READ,
            Permission.BUDGET_READ, Permission.BUDGET_WRITE, Permission.ANOMALY_READ,
            Permission.FORECAST_READ, Permission.REPORT_READ, Permission.NOTIFICATION_READ,
            Permission.ALLOCATION_READ, Permission.CHARGEBACK_READ, Permission.EXPORT_READ,
            Permission.SAVED_VIEW_READ, Permission.SAVED_VIEW_WRITE, Permission.REPORT_SCHEDULE_READ);

    private static final Set<Permission> AUDITOR = EnumSet.of(
            Permission.ORG_READ, Permission.USER_READ, Permission.ACCOUNT_READ, Permission.RESOURCE_READ,
            Permission.COST_READ, Permission.BUDGET_READ, Permission.ANOMALY_READ, Permission.FORECAST_READ,
            Permission.RECOMMENDATION_READ, Permission.REPORT_READ, Permission.AUDIT_READ,
            Permission.ALLOCATION_READ, Permission.CHARGEBACK_READ, Permission.EXPORT_READ,
            Permission.SAVED_VIEW_READ, Permission.REPORT_SCHEDULE_READ);

    private static final Set<Permission> VIEWER = EnumSet.of(
            Permission.ORG_READ, Permission.ACCOUNT_READ, Permission.RESOURCE_READ, Permission.COST_READ,
            Permission.BUDGET_READ, Permission.ANOMALY_READ, Permission.FORECAST_READ,
            Permission.RECOMMENDATION_READ, Permission.REPORT_READ, Permission.NOTIFICATION_READ,
            Permission.ALLOCATION_READ, Permission.CHARGEBACK_READ, Permission.EXPORT_READ,
            Permission.SAVED_VIEW_READ);

    private RolePermissions() {}

    public static Set<Permission> forRole(PlatformRole role) {
        if (role == null) return Set.of();
        return switch (role) {
            case SUPER_ADMIN -> ALL;
            case ORG_ADMIN -> ORG_ADMIN;
            case FINOPS_MANAGER -> FINOPS_MANAGER;
            case CLOUD_ARCHITECT -> CLOUD_ARCHITECT;
            case FINANCE_ANALYST -> FINANCE_ANALYST;
            case DEVOPS_ENGINEER -> DEVOPS_ENGINEER;
            case DEPARTMENT_MANAGER -> DEPARTMENT_MANAGER;
            case AUDITOR -> AUDITOR;
            case VIEWER -> VIEWER;
        };
    }
}
