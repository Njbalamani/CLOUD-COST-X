package com.cloudcostx.budget.service;

import com.cloudcostx.organization.repository.OrganizationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BudgetAlertScheduler {
    private final BudgetService budgetService;
    private final OrganizationRepository organizationRepository;

    public BudgetAlertScheduler(BudgetService budgetService, OrganizationRepository organizationRepository) {
        this.budgetService = budgetService;
        this.organizationRepository = organizationRepository;
    }

    @Scheduled(cron = "0 0 6 * * *")
    public void evaluateBudgets() {
        organizationRepository.findAll().forEach(org -> {
            try {
                budgetService.checkAlertsForOrganization(org.id);
            } catch (Exception ignored) {
                // A single tenant failure must not stop evaluation for other organizations.
            }
        });
    }
}
