package ar.edu.itba.paw.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserService userService;
    private final UserRoleService userRoleService;
    private final String bootstrapEmail;

    @Autowired
    public AdminBootstrap(final UserService userService,
                          final UserRoleService userRoleService,
                          @Value("${admin.bootstrap.email:}") final String bootstrapEmail) {
        this.userService = userService;
        this.userRoleService = userRoleService;
        this.bootstrapEmail = bootstrapEmail;
    }

    @EventListener(ContextRefreshedEvent.class)
    public void promoteIfConfigured() {
        if (bootstrapEmail == null || bootstrapEmail.trim().isEmpty()) {
            LOGGER.info("Admin bootstrap skipped (admin.bootstrap.email not configured)");
            return;
        }
        userService.findByEmail(bootstrapEmail).ifPresentOrElse(
                user -> {
                    userRoleService.promoteToAdmin(user.getId());
                    LOGGER.info("Admin bootstrap promoted userId={}", user.getId());
                },
                () -> LOGGER.warn("Admin bootstrap email not found in users table: {}", bootstrapEmail)
        );
    }
}
