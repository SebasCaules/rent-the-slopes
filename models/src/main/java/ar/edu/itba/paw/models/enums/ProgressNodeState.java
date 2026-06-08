package ar.edu.itba.paw.models.enums;

/**
 * State of a single node in the rent progress stepper (the "manage rent" timeline). It is a
 * domain-level description of where a step sits relative to the rent's lifecycle — NOT a CSS
 * class. The service computes the state per node from the {@link RentStatus}; the view (manage.jsp)
 * is solely responsible for mapping each state to a presentation class. This keeps presentation
 * tokens out of the service layer.
 *
 * <ul>
 *   <li>{@code DONE} — the step has already been completed.</li>
 *   <li>{@code ACTIVE} — the step is the one currently in progress / awaiting an action.</li>
 *   <li>{@code FUTURE} — the step has not been reached yet.</li>
 *   <li>{@code ERROR} — the rent failed / was rejected / cancelled / expired at this step.</li>
 * </ul>
 */
public enum ProgressNodeState {
    DONE,
    ACTIVE,
    FUTURE,
    ERROR
}
