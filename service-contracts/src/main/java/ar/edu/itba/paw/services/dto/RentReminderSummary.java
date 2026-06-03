package ar.edu.itba.paw.services.dto;

/**
 * Summary of the scheduled rent reminder job: how many non-final rents were auto-expired,
 * how many 24h pickup reminders were sent, how many 24h return reminders were sent, and how many
 * overdue returns were marked RETURN_LATE. Returned by {@code RentService.sendUpcomingRentReminders}
 * so tests can assert behavior via the return value instead of relying on Mockito.verify.
 */
public final class RentReminderSummary {

    private final int autoExpired;
    private final int remindersSent;
    private final int returnRemindersSent;
    private final int returnLate;

    public RentReminderSummary(final int autoExpired, final int remindersSent,
                               final int returnRemindersSent, final int returnLate) {
        this.autoExpired = autoExpired;
        this.remindersSent = remindersSent;
        this.returnRemindersSent = returnRemindersSent;
        this.returnLate = returnLate;
    }

    public int getAutoExpired() {
        return autoExpired;
    }

    public int getRemindersSent() {
        return remindersSent;
    }

    public int getReturnRemindersSent() {
        return returnRemindersSent;
    }

    public int getReturnLate() {
        return returnLate;
    }
}
