package com.capilo.auth;

import com.capilo.common.DominicanPhone;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Creates the first platform administrator from CAPILO_ADMIN_PHONE, CAPILO_ADMIN_EMAIL and
 * CAPILO_ADMIN_PASSWORD when no administrator exists. There is no public admin registration.
 * The administrator logs in with the phone (spec 003, RF-08) and has no identity document.
 */
@ApplicationScoped
public class AdminBootstrap {

    static final String ADMIN_FULL_NAME = "Administrador";
    static final String ADMIN_USERNAME = "admin";

    private static final Logger LOG = Logger.getLogger(AdminBootstrap.class);

    @ConfigProperty(name = "capilo.admin.phone")
    Optional<String> adminPhone;

    @ConfigProperty(name = "capilo.admin.email")
    Optional<String> adminEmail;

    @ConfigProperty(name = "capilo.admin.password")
    Optional<String> adminPassword;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        if (AppUser.count("role", AppUser.ROLE_ADMIN) > 0) {
            return;
        }
        if (adminPhone.isEmpty() || adminEmail.isEmpty() || adminPassword.isEmpty()) {
            LOG.warn("No administrator exists. Set CAPILO_ADMIN_PHONE, CAPILO_ADMIN_EMAIL and "
                    + "CAPILO_ADMIN_PASSWORD to create one.");
            return;
        }
        String phone = DominicanPhone.normalize(adminPhone.get());
        if (phone == null) {
            LOG.warn("CAPILO_ADMIN_PHONE must be a Dominican phone of 10 digits (809, 829 or 849); "
                    + "administrator not created.");
            return;
        }
        if (AppUser.findByUsername(ADMIN_USERNAME).isPresent()) {
            LOG.warn("The username 'admin' belongs to an existing manager account; administrator not created.");
            return;
        }
        if (AppUser.findByPhone(phone).isPresent()) {
            LOG.warn("CAPILO_ADMIN_PHONE belongs to an existing manager account; administrator not created.");
            return;
        }
        AppUser admin = new AppUser();
        admin.fullName = ADMIN_FULL_NAME;
        admin.username = ADMIN_USERNAME;
        admin.phone = phone;
        admin.email = AppUser.normalizeEmail(adminEmail.get());
        admin.passwordHash = BcryptUtil.bcryptHash(adminPassword.get());
        admin.role = AppUser.ROLE_ADMIN;
        admin.phoneVerified = true;
        admin.persist();
        LOG.infof("Administrator %s created.", admin.phone);
    }
}
