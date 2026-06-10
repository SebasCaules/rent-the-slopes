package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.webapp.validation.PauseOverlapTarget;
import ar.edu.itba.paw.webapp.validation.annotations.NonOverlappingPause;
import org.springframework.beans.factory.annotation.Autowired;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.time.LocalDate;

public class NonOverlappingPauseValidator
        implements ConstraintValidator<NonOverlappingPause, PauseOverlapTarget> {

    private static final String ERROR_FIELD = "pauseTo";
    private static final String MSG_OVERLAPS_RENT = "{validation.pause.overlapsRent}";
    private static final String MSG_OVERLAPS_PAUSE = "{validation.pause.overlapsPause}";

    @Autowired
    private BlockService blockService;

    @Override
    public boolean isValid(final PauseOverlapTarget form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final Long productId = form.getProductId();
        final LocalDate from = form.getPauseFrom();
        final LocalDate to = form.getPauseTo();
        // Presence (@NotNull) and ordering (@ValidDateRange) are other constraints' responsibility:
        // only run the (DB-hitting) overlap check on a well-formed forward range.
        if (productId == null || from == null || to == null || from.isAfter(to)) {
            return true;
        }

        final String messageTemplate;
        if (blockService.pauseOverlapsRent(productId, from, to)) {
            messageTemplate = MSG_OVERLAPS_RENT;
        } else if (blockService.pauseOverlapsExistingPause(productId, from, to)) {
            messageTemplate = MSG_OVERLAPS_PAUSE;
        } else {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(messageTemplate)
                .addPropertyNode(ERROR_FIELD)
                .addConstraintViolation();
        return false;
    }
}
