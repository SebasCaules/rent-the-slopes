package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.AvailabilityRange;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

import java.time.LocalTime;

@AvailabilityRange
public class UpdateAvailabilityForm {

    // UX defaults shown when the user hasn't set their availability yet (9 AM → 6 PM).
    private static final int DEFAULT_HOUR_FROM = 9;
    private static final int DEFAULT_MINUTE_FROM = 0;
    private static final String DEFAULT_PERIOD_FROM = "AM";
    private static final int DEFAULT_HOUR_TO = 6;
    private static final int DEFAULT_MINUTE_TO = 0;
    private static final String DEFAULT_PERIOD_TO = "PM";
    // If the resulting range is invalid (to ≤ from), shift `to` one hour past `from`, capped at this fallback.
    private static final LocalTime END_OF_DAY_FALLBACK = LocalTime.of(23, 59);

    @NotNull
    @Min(1)
    @Max(12)
    private Integer hourFrom;

    @NotNull
    @Min(0)
    @Max(59)
    private Integer minuteFrom;

    @NotNull
    @Pattern(regexp = "AM|PM")
    private String periodFrom;

    @NotNull
    @Min(1)
    @Max(12)
    private Integer hourTo;

    @NotNull
    @Min(0)
    @Max(59)
    private Integer minuteTo;

    @NotNull
    @Pattern(regexp = "AM|PM")
    private String periodTo;

    public Integer getHourFrom() { return hourFrom; }
    public void setHourFrom(Integer hourFrom) { this.hourFrom = hourFrom; }
    public Integer getMinuteFrom() { return minuteFrom; }
    public void setMinuteFrom(Integer minuteFrom) { this.minuteFrom = minuteFrom; }
    public String getPeriodFrom() { return periodFrom; }
    public void setPeriodFrom(String periodFrom) { this.periodFrom = periodFrom; }

    public Integer getHourTo() { return hourTo; }
    public void setHourTo(Integer hourTo) { this.hourTo = hourTo; }
    public Integer getMinuteTo() { return minuteTo; }
    public void setMinuteTo(Integer minuteTo) { this.minuteTo = minuteTo; }
    public String getPeriodTo() { return periodTo; }
    public void setPeriodTo(String periodTo) { this.periodTo = periodTo; }

    public LocalTime toLocalTimeFrom() {
        return toLocalTime(hourFrom, minuteFrom, periodFrom);
    }

    public LocalTime toLocalTimeTo() {
        return toLocalTime(hourTo, minuteTo, periodTo);
    }

    private static LocalTime toLocalTime(final Integer hour, final Integer minute, final String period) {
        if (hour == null || minute == null || period == null) {
            return null;
        }
        int h = hour % 12;
        if ("PM".equals(period)) {
            h += 12;
        }
        return LocalTime.of(h, minute);
    }

    public static UpdateAvailabilityForm fromLocalTimes(final LocalTime from, final LocalTime to) {
        final UpdateAvailabilityForm form = new UpdateAvailabilityForm();
        if (from != null) {
            final int h24 = from.getHour();
            final int h12 = h24 % 12 == 0 ? 12 : h24 % 12;
            form.setHourFrom(h12);
            form.setMinuteFrom(from.getMinute());
            form.setPeriodFrom(h24 < 12 ? "AM" : "PM");
        }
        if (to != null) {
            final int h24 = to.getHour();
            final int h12 = h24 % 12 == 0 ? 12 : h24 % 12;
            form.setHourTo(h12);
            form.setMinuteTo(to.getMinute());
            form.setPeriodTo(h24 < 12 ? "AM" : "PM");
        }
        return form;
    }

    /**
     * Returns true if all six fields are unset — typical when the form is rendered for the first time.
     */
    public boolean isUntouched() {
        return hourFrom == null && minuteFrom == null && periodFrom == null
                && hourTo == null && minuteTo == null && periodTo == null;
    }

    /**
     * Pre-populates this form with the user's stored availability, falling back to a 9 AM → 6 PM
     * default for any unset field. Called only from the GET handler's {@code @ModelAttribute} factory,
     * so it never silently corrects user-submitted input — on POST the request params overwrite the
     * factory values before this method could run again.
     *
     * <p>If the resolved range has {@code to ≤ from}, {@code to} is extended by one hour
     * (capped at 23:59) so the UI always shows a valid default.
     */
    public void populateDefaultsFor(final LocalTime userFrom, final LocalTime userTo) {
        final UpdateAvailabilityForm prepopulated = fromLocalTimes(userFrom, userTo);
        setHourFrom(prepopulated.getHourFrom() != null ? prepopulated.getHourFrom() : DEFAULT_HOUR_FROM);
        setMinuteFrom(prepopulated.getMinuteFrom() != null ? prepopulated.getMinuteFrom() : DEFAULT_MINUTE_FROM);
        setPeriodFrom(prepopulated.getPeriodFrom() != null ? prepopulated.getPeriodFrom() : DEFAULT_PERIOD_FROM);
        setHourTo(prepopulated.getHourTo() != null ? prepopulated.getHourTo() : DEFAULT_HOUR_TO);
        setMinuteTo(prepopulated.getMinuteTo() != null ? prepopulated.getMinuteTo() : DEFAULT_MINUTE_TO);
        setPeriodTo(prepopulated.getPeriodTo() != null ? prepopulated.getPeriodTo() : DEFAULT_PERIOD_TO);

        final LocalTime fromT = toLocalTimeFrom();
        final LocalTime toT = toLocalTimeTo();
        if (fromT != null && toT != null && !fromT.isBefore(toT)) {
            LocalTime newTo = fromT.plusHours(1);
            if (!newTo.isAfter(fromT)) {
                newTo = END_OF_DAY_FALLBACK;
            }
            final UpdateAvailabilityForm fixed = fromLocalTimes(null, newTo);
            setHourTo(fixed.getHourTo());
            setMinuteTo(fixed.getMinuteTo());
            setPeriodTo(fixed.getPeriodTo());
        }
    }
}
