package ar.edu.itba.paw.services;

import ar.edu.itba.paw.services.exceptions.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Promotes the user matching {@code admin.bootstrap.email} to ROLE_ADMIN on context refresh, so the
 * first admin can be created without an existing admin. It runs on EVERY startup, not just the first:
 * if that admin is later demoted or banned, the next restart re-promotes them. Operational rule —
 * empty {@code admin.bootstrap.email} after the first deploy and promote further admins from the
 * admin panel. See docs/setup.md "Admin bootstrap".
 */
@Component
public class AdminBootstrap {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserService userService;
    private final String bootstrapEmail;

    @Autowired
    public AdminBootstrap(final UserService userService,
                          @Value("${admin.bootstrap.email:}") final String bootstrapEmail) {
        this.userService = userService;
        this.bootstrapEmail = bootstrapEmail;
    }

    @EventListener
    public void promoteIfConfigured(final ContextRefreshedEvent event) {
        // ContextRefreshedEvent fires for both the root context and the dispatcher servlet
        // context. Only run on the root context to avoid double-firing the bootstrap.
        if (event.getApplicationContext().getParent() != null) {
            return;
        }
        if (bootstrapEmail == null || bootstrapEmail.trim().isEmpty()) {
            LOGGER.info("Admin bootstrap skipped (admin.bootstrap.email not configured)");
            return;
        }
        userService.findByEmail(bootstrapEmail).ifPresentOrElse(
                user -> {
                    try {
                        // Actor 0 = system/bootstrap (no human admin involved).
                        userService.promoteToAdmin(0L, user.getId());
                        LOGGER.info("Admin bootstrap promoted userId={}", user.getId());
                    } catch (final ConflictException ex) {
                        // The bootstrap target may be disabled (admin-banned earlier). Don't crash the
                        // context refresh — log and continue; an operator can re-enable it manually.
                        LOGGER.warn("Admin bootstrap skipped userId={} reason={}", user.getId(), ex.getMessage());
                    }
                },
                () -> LOGGER.warn("Admin bootstrap email not found in users table: {}", bootstrapEmail)
        );
    }
}
