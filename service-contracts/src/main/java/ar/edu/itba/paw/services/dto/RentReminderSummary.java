package ar.edu.itba.paw.services.dto;

/**
 * Summary of the scheduled rent reminder job: how many non-final rents were auto-expired
 * and how many 24h reminders were sent. Returned by {@code RentService.sendUpcomingRentReminders}
 * so tests can assert behavior via the return value instead of relying on Mockito.verify.
 */
public final class RentReminderSummary {

    private final int autoExpired;
    private final int remindersSent;

    public RentReminderSummary(final int autoExpired, final int remindersSent) {
        this.autoExpired = autoExpired;
        this.remindersSent = remindersSent;
    }

    public int getAutoExpired() {
        return autoExpired;
    }

    public int getRemindersSent() {
        return remindersSent;
    }
}
