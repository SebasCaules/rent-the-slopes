package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

import java.time.LocalTime;

public class UpdateAvailabilityForm {

    @NotNull
    @Min(1)
    @Max(12)
    private Integer hour;

    @NotNull
    @Min(0)
    @Max(59)
    private Integer minute;

    @NotNull
    @Pattern(regexp = "AM|PM")
    private String period;

    public Integer getHour() { return hour; }
    public void setHour(Integer hour) { this.hour = hour; }
    public Integer getMinute() { return minute; }
    public void setMinute(Integer minute) { this.minute = minute; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }

    public LocalTime toLocalTime() {
        if (hour == null || minute == null || period == null) {
            return null;
        }
        int h = hour % 12;
        if ("PM".equals(period)) {
            h += 12;
        }
        return LocalTime.of(h, minute);
    }

    public static UpdateAvailabilityForm fromLocalTime(final LocalTime time) {
        final UpdateAvailabilityForm form = new UpdateAvailabilityForm();
        if (time == null) {
            return form;
        }
        final int h24 = time.getHour();
        final int h12 = h24 % 12 == 0 ? 12 : h24 % 12;
        form.setHour(h12);
        form.setMinute(time.getMinute());
        form.setPeriod(h24 < 12 ? "AM" : "PM");
        return form;
    }
}
