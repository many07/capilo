package com.capilo.auth;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Creates the first platform administrator from CAPILO_ADMIN_EMAIL and CAPILO_ADMIN_PASSWORD
 * when no administrator exists (research §9). There is no public admin registration.
 */
@ApplicationScoped
public class AdminBootstrap {

    private static final Logger LOG = Logger.getLogger(AdminBootstrap.class);

    @ConfigProperty(name = "capilo.admin.email")
    Optional<String> adminEmail;

    @ConfigProperty(name = "capilo.admin.password")
    Optional<String> adminPassword;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        if (AppUser.count("role", AppUser.ROLE_ADMIN) > 0) {
            return;
        }
        if (adminEmail.isEmpty() || adminPassword.isEmpty()) {
            LOG.warn("No administrator exists. Set CAPILO_ADMIN_EMAIL and CAPILO_ADMIN_PASSWORD to create one.");
            return;
        }
        if (AppUser.findByEmail(adminEmail.get()).isPresent()) {
            LOG.warn("CAPILO_ADMIN_EMAIL belongs to an existing manager account; administrator not created.");
            return;
        }
        AppUser admin = new AppUser();
        admin.email = AppUser.normalizeEmail(adminEmail.get());
        admin.passwordHash = BcryptUtil.bcryptHash(adminPassword.get());
        admin.role = AppUser.ROLE_ADMIN;
        admin.persist();
        LOG.infof("Administrator %s created.", admin.email);
    }
}
