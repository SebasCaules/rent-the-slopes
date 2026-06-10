package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.ReviewAlreadyRepliedException;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.EmailTemplateLoadException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidAdminInviteTokenException;
import ar.edu.itba.paw.services.exceptions.InvalidBlockDateException;
import ar.edu.itba.paw.services.exceptions.InvalidPasswordResetTokenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.InvalidUserException;
import ar.edu.itba.paw.services.exceptions.InvalidVerificationTokenException;
import ar.edu.itba.paw.services.exceptions.MissingPickupSpotException;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;
import ar.edu.itba.paw.services.exceptions.PickupSpotInUseException;
import ar.edu.itba.paw.services.exceptions.ProviderCbuRequiredException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.RentPeriodNotEndedException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.exceptions.UnexpectedRentStateException;
import ar.edu.itba.paw.webapp.exception.ImageProcessingException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.ModelAndView;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handle404(final ResourceNotFoundException ex) {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler(RentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleRentNotFound(final RentNotFoundException ex) {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler(InvalidRentStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleInvalidRentState(final InvalidRentStateException ex) {
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(RentPeriodNotEndedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleRentPeriodNotEnded(final RentPeriodNotEndedException ex) {
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(ProviderCbuRequiredException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleProviderCbuRequired(final ProviderCbuRequiredException ex) {
        LOGGER.warn("Approve rejected because provider has no CBU: {}", ex.getMessage());
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleTypeMismatch(final MethodArgumentTypeMismatchException ex) {
        return new ModelAndView("error/404");
    }

    // A GET on a POST-only mutation endpoint (e.g. /products/{id}/status) has no page to serve,
    // so render the standard 404 view instead of the container's raw 405 page.
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleMethodNotSupported(final HttpRequestMethodNotSupportedException ex) {
        return new ModelAndView("error/404");
    }

    @ExceptionHandler({MaxUploadSizeExceededException.class, MultipartException.class})
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ModelAndView handleFileTooLarge(final Exception ex) {
        return new ModelAndView("error/413");
    }

    // H-38: the uploaded image already passed @ValidProductImages/@ValidReviewImages (size/count/MIME);
    // a failure here is an unexpected IO error reading the multipart, so it is a 500 (not user input).
    // The error/500 view is i18n — no hardcoded message reaches the user.
    @ExceptionHandler(ImageProcessingException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handleImageProcessing(final ImageProcessingException ex) {
        LOGGER.error("Failed to process uploaded image", ex);
        return new ModelAndView("error/500");
    }

    @ExceptionHandler(NoPriceForRentRangeException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleNoPriceForRentRange(final NoPriceForRentRangeException ex) {
        LOGGER.warn("Rent rejected because product has no effective price for the requested range: {}", ex.getMessage());
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(ForbiddenException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ModelAndView handle403(final ForbiddenException ex) {
        LOGGER.warn("Forbidden access: {}", ex.getMessage());
        return new ModelAndView("error/403");
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ModelAndView handleAccessDenied(final AccessDeniedException ex) {
        LOGGER.warn("Access denied by @PreAuthorize: {}", ex.getMessage());
        return new ModelAndView("error/403");
    }

    // More specific than handleConflict (Spring picks the most specific @ExceptionHandler): renders the
    // dedicated "missing pickup spot" 409 message instead of the neutral generic one.
    @ExceptionHandler(MissingPickupSpotException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleMissingPickupSpot(final MissingPickupSpotException ex) {
        LOGGER.warn("Conflict (missing pickup spot): {}", ex.getMessage());
        final ModelAndView mav = new ModelAndView("error/409");
        mav.addObject("pickupSpotConflict", true);
        return mav;
    }

    @ExceptionHandler(ConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleConflict(final ConflictException ex) {
        LOGGER.warn("Conflict: {}", ex.getMessage());
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(PickupSpotInUseException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handlePickupSpotInUse(final PickupSpotInUseException ex) {
        // Fallback for callers that don't pass through the profile flow (which translates this into a
        // flash error). The profile flow catches it before it ever reaches here.
        LOGGER.warn("Pickup spot removal rejected: {}", ex.getMessage());
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(AlreadyReviewedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleAlreadyReviewed(final AlreadyReviewedException ex) {
        LOGGER.warn("Review rejected: {}", ex.getMessage());
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(ReviewAlreadyRepliedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleReviewAlreadyReplied(final ReviewAlreadyRepliedException ex) {
        LOGGER.warn("Reply rejected: {}", ex.getMessage());
        return new ModelAndView("error/409");
    }

    @ExceptionHandler(InvalidPasswordResetTokenException.class)
    @ResponseStatus(HttpStatus.GONE)
    public ModelAndView handleInvalidPasswordResetToken(final InvalidPasswordResetTokenException ex) {
        LOGGER.warn("Reset password page accessed with invalid or expired token");
        return new ModelAndView("auth/reset-password-invalid");
    }

    @ExceptionHandler(InvalidVerificationTokenException.class)
    @ResponseStatus(HttpStatus.GONE)
    public ModelAndView handleInvalidVerificationToken(final InvalidVerificationTokenException ex) {
        LOGGER.warn("Email verification attempted with invalid or expired token");
        return new ModelAndView("auth/verify-email-invalid");
    }

    @ExceptionHandler(InvalidAdminInviteTokenException.class)
    @ResponseStatus(HttpStatus.GONE)
    public ModelAndView handleInvalidAdminInviteToken(final InvalidAdminInviteTokenException ex) {
        LOGGER.warn("Admin invite registration attempted with invalid, missing or expired token");
        return new ModelAndView("auth/admin-invite-invalid");
    }

    @ExceptionHandler(MissingRequiredFieldException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView handleMissingRequiredField(final MissingRequiredFieldException ex) {
        LOGGER.warn("Missing required field: {}", ex.getMessage());
        return new ModelAndView("error/400");
    }

    // Invalid user input reaching the service (e.g. a null/blank required field bypassing the form).
    // Dedicated 400 + WARN instead of falling through to the catch-all RuntimeException → 500.
    @ExceptionHandler(InvalidUserException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView handleInvalidUser(final InvalidUserException ex) {
        LOGGER.warn("Invalid user input: {}", ex.getMessage());
        return new ModelAndView("error/400");
    }

    @ExceptionHandler(InvalidBlockDateException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView handleInvalidBlockDate(final InvalidBlockDateException ex) {
        LOGGER.warn("Invalid block date: {}", ex.getMessage());
        return new ModelAndView("error/400");
    }

    @ExceptionHandler({EmailTemplateLoadException.class, UnexpectedRentStateException.class})
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handleInternalDomainError(final RuntimeException ex) {
        LOGGER.error("Internal domain invariant violated", ex);
        return new ModelAndView("error/500");
    }

    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleClientDisconnect(final AsyncRequestNotUsableException ex) {
        LOGGER.debug("Client closed the connection before the response finished: {}", ex.getMessage());
    }

    @ExceptionHandler(RuntimeException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handle500(final RuntimeException ex) {
        LOGGER.error("Unhandled exception", ex);
        return new ModelAndView("error/500");
    }
}