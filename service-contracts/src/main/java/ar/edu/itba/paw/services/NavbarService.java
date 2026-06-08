package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.dto.NavbarCounters;

public interface NavbarService {

    /**
     * Computes the navbar notification flags for the given logged-in user. Aggregates the pending-action
     * signals across rents and moderation reports, plus the admin moderation queues when the user is an
     * admin, so the web layer stays a passthrough. Returns {@link NavbarCounters#EMPTY} for a {@code null}
     * user (anonymous request).
     */
    NavbarCounters getNavbarCounters(User loggedUser);
}
