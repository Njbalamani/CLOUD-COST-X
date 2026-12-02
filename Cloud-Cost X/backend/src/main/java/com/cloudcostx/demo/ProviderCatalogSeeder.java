package com.cloudcostx.demo;

import com.cloudcostx.cloudaccount.domain.CloudProvider;
import com.cloudcostx.cloudaccount.domain.ProviderCode;
import com.cloudcostx.cloudaccount.repository.CloudProviderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds the cloud provider catalog when the schema is managed by Hibernate instead of
 * Flyway (for example the local H2 profile). The Flyway migration V2 performs the same
 * seeding for the Postgres profile, so this runner is opt-in via {@code app.seed-providers}
 * and idempotent.
 */
@Component
@ConditionalOnProperty(name = "app.seed-providers", havingValue = "true")
public class ProviderCatalogSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ProviderCatalogSeeder.class);

    private final CloudProviderRepository providerRepository;

    public ProviderCatalogSeeder(CloudProviderRepository providerRepository) {
        this.providerRepository = providerRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        upsert(ProviderCode.AWS, "Amazon Web Services", "CUR,COST_EXPLORER,CSV");
        upsert(ProviderCode.AZURE, "Microsoft Azure", "COST_MANAGEMENT_EXPORT,CSV");
        upsert(ProviderCode.GCP, "Google Cloud Platform", "BILLING_EXPORT,CSV");
    }

    private void upsert(ProviderCode code, String displayName, String capabilities) {
        CloudProvider provider = providerRepository.findByCode(code).orElseGet(() -> {
            CloudProvider created = new CloudProvider();
            created.code = code;
            return created;
        });
        provider.displayName = displayName;
        provider.capabilities = capabilities;
        provider.active = true;
        providerRepository.save(provider);
        log.info("Cloud provider catalog ready: {}", code);
    }
}
