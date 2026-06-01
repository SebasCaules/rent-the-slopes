package ar.edu.itba.paw.models.enums;

/**
 * Distinguishes who initiated a user deactivation. NULL on active users.
 * <ul>
 *   <li>{@link #SELF} — the user deactivated their own account (self-service soft delete).
 *       Recoverable via {@code UserService.selfReactivate}.</li>
 *   <li>{@link #ADMIN} — the user was deactivated by an administrator (ban). Not recoverable
 *       by the user; only an admin can reactivate.</li>
 * </ul>
 */
public enum DeactivationSource implements HasMessageCode {
    SELF,
    ADMIN;

    @Override
    public String getMessageCode() {
        return "enum.deactivation-source." + name().toLowerCase();
    }
}
