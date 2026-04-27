package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.AvailabilityRange;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

import java.time.LocalTime;

@AvailabilityRange
public class UpdateAvailabilityForm {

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
}
