<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <spring:message code="product.rentDates"          var="prodRentDates"/>
    <spring:message code="product.rentDates.placeholder" var="prodRentDatesPlaceholder"/>
    <spring:message code="product.total"              var="prodTotal"/>
    <spring:message code="product.perDay"             var="prodPerDay"/>
    <spring:message code="product.totalDays"          var="prodTotalDays"/>
    <spring:message code="product.requestBooking"     var="prodRequestBooking"/>
    <spring:message code="product.availabilityNote"   var="prodAvailabilityNote"/>
    <spring:message code="product.description"        var="prodDescription"/>
    <spring:message code="confirm.close"              var="confirmClose"/>
    <spring:message code="product.sent.success.title" var="prodSentSuccessTitle"/>
    <spring:message code="product.sent.success.desc"  var="prodSentSuccessDesc"/>
    <spring:message code="product.sent.error.title"   var="prodSentErrorTitle"/>
    <spring:message code="product.sent.error.desc"    var="prodSentErrorDesc"/>
    <spring:message code="product.sent.understood"    var="prodSentUnderstood"/>
    <spring:message code="product.selfProvider.disabled"    var="prodSelfProviderDisabled"/>
    <spring:message code="product.selfProvider.modal.title" var="prodSelfProviderModalTitle"/>
    <spring:message code="product.selfProvider.modal.desc"  var="prodSelfProviderModalDesc"/>
    <spring:message code="product.selfProvider.modal.cta"   var="prodSelfProviderModalCta"/>
    <spring:message code="reviews.section.title"          var="reviewsSectionTitle"/>
    <spring:message code="reviews.empty.title"             var="reviewsEmptyTitle"/>
    <spring:message code="reviews.empty.desc"              var="reviewsEmptyDesc"/>
    <spring:message code="reviews.count.single"            var="reviewsCountSingle"/>
    <spring:message code="reviews.count.many"              var="reviewsCountMany" arguments="${reviews.totalCount}"/>
    <spring:message code="reviews.form.title"              var="reviewsFormTitle"/>
    <spring:message code="reviews.form.rating.label"       var="reviewsFormRatingLabel"/>
    <spring:message code="reviews.form.comment.placeholder" var="reviewsFormCommentPlaceholder"/>
    <spring:message code="reviews.form.submit"             var="reviewsFormSubmit"/>
    <spring:message code="reviews.form.sent.title"         var="reviewsFormSentTitle"/>
    <spring:message code="reviews.form.sent.desc"          var="reviewsFormSentDesc"/>
    <spring:message code="reviews.form.error.title"        var="reviewsFormErrorTitle"/>
    <spring:message code="reviews.form.error.desc"         var="reviewsFormErrorDesc"/>
    <c:url var="reviewsCssUrl" value="/css/reviews.css" />
    <link rel="stylesheet" href="${reviewsCssUrl}" />
    <title><c:out value="${publication.title}" /> — Rent The Slopes</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary ">

    <div class="container">
    <c:if test="${publishSuccess}">
        <span class="d-none rts-flash" data-type="success"><spring:message code="publish.flash.success"/></span>
    </c:if>
    <c:if test="${favoriteAdded}">
        <span class="d-none rts-flash" data-type="success"><spring:message code="favorite.flash.added"/></span>
    </c:if>
    <c:if test="${favoriteRemoved}">
        <span class="d-none rts-flash" data-type="info"><spring:message code="favorite.flash.removed"/></span>
    </c:if>
    <c:if test="${not empty reviewSent}">
        <span class="d-none rts-flash" data-type="success"><c:out value="${reviewsFormSentTitle}"/></span>
    </c:if>
    <c:if test="${reviewError eq true}">
        <span class="d-none rts-flash" data-type="danger"><c:out value="${reviewsFormErrorTitle}"/></span>
    </c:if>

    <c:set var="isOwner" value="${loggedUser != null and loggedUser.id == publication.providerId}" />

    <div class="row g-4">

        <spring:message code="enum.condition.${publication.condition.slug}" var="i18nCondition" text="${publication.condition.displayName}"/>
        <spring:message code="enum.category.${publication.category.slug}"   var="i18nCategory"  text="${publication.category.displayName}"/>
        <spring:message code="enum.gender.${publication.gender.slug}"       var="i18nGender"    text="${publication.gender.displayName}"/>

        <div class="col-12 col-md-6">
            <div class="product-detail__image-wrap">
                <paw:image-carousel images="${publication.images}" />
                <paw:product-badge text="${i18nCondition}" cssClass="product-badge--condition-${publication.condition.slug} product-detail__condition" />
            </div>
        </div>

        <div class="col-12 col-md-6">

            <div class="d-flex justify-content-between align-items-start gap-3 mb-2">
                <paw:h1 text="${publication.title}" cssClass="publish-hero__title"/>
                <c:if test="${not empty loggedUser and not isOwner}">
                    <c:url var="favActionUrl" value="/favorites/${publication.id}/${isFavorite ? 'remove' : 'add'}"/>
                    <spring:message code="${isFavorite ? 'favorite.remove' : 'favorite.add'}" var="favBtnLabel"/>
                    <c:set var="favClasses" value="btn-fav-custom" />
                    <c:if test="${isFavorite}"><c:set var="favClasses" value="${favClasses} btn-fav-active" /></c:if>
                    <c:if test="${favoriteAdded}"><c:set var="favClasses" value="${favClasses} btn-fav--celebrate" /></c:if>
                    <form method="post" action="${favActionUrl}" class="btn-fav-form">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                        <button type="submit"
                                class="${favClasses}"
                                title="${favBtnLabel}"
                                aria-label="${favBtnLabel}">
                            <span class="btn-fav-glow" aria-hidden="true"></span>
                            <span class="btn-fav-burst" aria-hidden="true">
                                <i class="bi bi-heart-fill btn-fav-particle"></i>
                                <i class="bi bi-heart-fill btn-fav-particle"></i>
                                <i class="bi bi-heart-fill btn-fav-particle"></i>
                                <i class="bi bi-heart-fill btn-fav-particle"></i>
                                <i class="bi bi-heart-fill btn-fav-particle"></i>
                                <i class="bi bi-heart-fill btn-fav-particle"></i>
                                <span class="btn-fav-spark"></span>
                                <span class="btn-fav-spark"></span>
                                <span class="btn-fav-spark"></span>
                                <span class="btn-fav-spark"></span>
                            </span>
                            <i class="bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'} btn-fav-icon" aria-hidden="true"></i>
                        </button>
                    </form>
                </c:if>
            </div>

            <div class="d-flex justify-content-between align-items-center gap-3 mb-3">
                <div class="product-detail__location">
                    <i class="bi bi-geo-alt-fill"></i>
                    <span><c:out value="${publication.location.displayName}" /></span>
                </div>
                <paw:price amount="${publication.currentPrice.amount}"
                    currencySymbol="${publication.currentPrice.currency.symbol}"
                    cssClass="price--detail" />
            </div>

            <%--
                Call to action: calendario, total estimado y botón de reserva.
                Va envuelto en una tarjeta sutil para que se lea como la acción
                principal de la página y separarlo de la información secundaria.
            --%>
            <div class="reserve-card rounded-3 shadow-sm p-3 mb-4">
                <c:choose>
                    <c:when test="${isOwner}">
                        <paw:button text="${prodRequestBooking}"
                            variant="secondary"
                            size="lg"
                            cssClass="w-100 mb-2"
                            disabled="true" />

                        <paw:p text="${prodSelfProviderDisabled}"
                            variant="meta"
                            cssClass="text-center mb-0" />
                    </c:when>
                    <c:otherwise>
                        <paw:calendar
                            id="rentDateRange"
                            label="${prodRentDates}"
                            startName="startDate"
                            endName="endDate"
                            placeholder="${prodRentDatesPlaceholder}"
                            blockedRanges="${blockedDatesJson}"
                            cssClass="mb-3" />

                        <paw:product-attribute-total
                            label="${prodTotal}"
                            pricePerDay="${not empty publication.currentPrice.amount ? publication.currentPrice.amount : '0'}"
                            totalDays="0"
                            totalPrice="0"
                            perDayLabel="${prodPerDay}"
                            totalDaysLabel="${prodTotalDays}"
                            iconClass="${publication.currentPrice.currency.name() == 'EUR' ? 'bi-currency-euro' : 'bi-currency-dollar'}"
                            currencySymbol="${publication.currentPrice.currency.symbol}"
                            cssClass="d-none mb-3" />

                        <paw:button text="${prodRequestBooking}"
                            variant="primary"
                            size="lg"
                            cssClass="w-100 mb-2"
                            onclick="openModal()" />

                        <paw:p text="${prodAvailabilityNote}"
                            variant="meta"
                            cssClass="text-center mb-0" />
                    </c:otherwise>
                </c:choose>
            </div>

            <hr class="product-detail__divider" />

            <div class="mb-4">
                <paw:h4 text="${prodDescription}" cssClass="mb-2" />
                <paw:p text="${publication.description}" />
            </div>

            <paw:product-attributes-grid
                brand="${publication.brand}"
                size="${publication.size.displayName}"
                category="${i18nCategory}"
                gender="${i18nGender}"
                cssClass="mb-0" />

        </div>
    </div>
    </div>
</section>

<%-- ================================================================
     REVIEWS
     ================================================================ --%>
<section class="section-secondary section-secondary--compact">
    <div class="container">

        <hr class="my-4" />

        <div class="d-flex align-items-center gap-3 mb-4 flex-wrap">
            <paw:h2 text="${reviewsSectionTitle}" cssClass="mb-0" />
            <c:if test="${averageRating != null}">
                <div class="review-summary">
                    <span class="review-summary__stars" aria-hidden="true">
                        <c:forEach var="i" begin="1" end="5">
                            <i class="bi ${i le averageRating ? 'bi-star-fill' : 'bi-star'} review-summary__star"></i>
                        </c:forEach>
                    </span>
                    <span class="review-summary__score"><c:out value="${averageRating}"/></span>
                    <span class="review-summary__count">
                        (<c:choose>
                            <c:when test="${reviews.totalCount == 1}"><c:out value="${reviewsCountSingle}"/></c:when>
                            <c:otherwise><c:out value="${reviewsCountMany}"/></c:otherwise>
                        </c:choose>)
                    </span>
                </div>
            </c:if>
        </div>

        <c:choose>
            <c:when test="${reviews.totalCount == 0}">
                <div class="d-flex flex-column align-items-center justify-content-center py-5 text-center">
                    <i class="bi bi-chat-square-text review-empty__icon mb-3" aria-hidden="true"></i>
                    <h3 class="h5 mb-2"><c:out value="${reviewsEmptyTitle}"/></h3>
                    <p class="text-muted mb-0"><c:out value="${reviewsEmptyDesc}"/></p>
                </div>
            </c:when>
            <c:otherwise>
                <div class="review-list mb-4">
                    <c:forEach var="review" items="${reviews.content}">
                        <div class="review-card">
                            <div class="review-card__header">
                                <div class="review-card__meta">
                                    <span class="review-card__author">
                                        <c:out value="${review.reviewer.name}"/> <c:out value="${review.reviewer.surname}"/>
                                    </span>
                                    <span class="review-card__date"><c:out value="${review.createdAtFormatted}"/></span>
                                </div>
                                <div class="review-card__stars" aria-label="${review.rating}/5">
                                    <c:forEach var="i" begin="1" end="5">
                                        <i class="bi ${i le review.rating ? 'bi-star-fill' : 'bi-star'} review-star ${i le review.rating ? 'review-star--filled' : 'review-star--empty'}"></i>
                                    </c:forEach>
                                </div>
                            </div>
                            <c:if test="${not empty review.comment}">
                                <p class="review-card__comment"><c:out value="${review.comment}"/></p>
                            </c:if>
                        </div>
                    </c:forEach>
                </div>

                <c:url var="reviewPaginationBase" value="/products/${publication.id}"/>
                <paw:pagination
                    currentPage="${reviews.pageNumber}"
                    totalPages="${reviews.totalPages}"
                    baseUrl="${reviewPaginationBase}?" />
            </c:otherwise>
        </c:choose>

        <%-- Review submission form --%>
        <c:if test="${eligibleRentId != null}">
            <hr class="my-4" />
            <h3 class="h5 mb-3"><c:out value="${reviewsFormTitle}"/></h3>
            <c:url var="reviewSubmitUrl" value="/products/${publication.id}/reviews"/>
            <form method="post" action="${reviewSubmitUrl}" class="review-form">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                <input type="hidden" name="rentId" value="${eligibleRentId}" />

                <div class="mb-3">
                    <span class="review-form__rating-label me-2"><c:out value="${reviewsFormRatingLabel}"/></span>
                    <div class="review-input-stars" role="group">
                        <c:forEach var="i" begin="1" end="5">
                            <c:set var="ratingValue" value="${6 - i}" />
                            <input type="radio" id="star${ratingValue}" name="rating" value="${ratingValue}"
                                   class="review-input-stars__radio"
                                   <c:if test="${reviewForm.rating == ratingValue}">checked</c:if> />
                            <label for="star${ratingValue}" class="review-input-stars__label" aria-label="${ratingValue}">
                                <i class="bi bi-star-fill"></i>
                            </label>
                        </c:forEach>
                    </div>
                    <spring:hasBindErrors name="reviewForm">
                        <spring:bind path="reviewForm.rating">
                            <c:if test="${not empty status.errorMessage}">
                                <div class="invalid-feedback d-block">
                                    <c:out value="${status.errorMessage}"/>
                                </div>
                            </c:if>
                        </spring:bind>
                    </spring:hasBindErrors>
                </div>

                <div class="mb-3">
                    <textarea name="comment" rows="3" maxlength="500"
                              class="form-control"
                              placeholder="${reviewsFormCommentPlaceholder}"><c:out value="${reviewForm.comment}"/></textarea>
                    <spring:hasBindErrors name="reviewForm">
                        <spring:bind path="reviewForm.comment">
                            <c:if test="${not empty status.errorMessage}">
                                <div class="invalid-feedback d-block">
                                    <c:out value="${status.errorMessage}"/>
                                </div>
                            </c:if>
                        </spring:bind>
                    </spring:hasBindErrors>
                </div>

                <button type="submit" class="btn btn-custom btn-primary-custom btn-sm-custom">
                    <c:out value="${reviewsFormSubmit}"/>
                </button>
            </form>
        </c:if>

    </div>
</section>

<c:if test="${not isOwner}">
    <paw:modal productTitle="${publication.title}" productId="${publication.id}" blockedDates="${blockedDatesJson}"
               priceAmount="${publication.currentPrice.amount}" currencySymbol="${publication.currentPrice.currency.symbol}" />
</c:if>

<div class="modal fade" id="selfRentModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

            <button type="button" class="btn-close position-absolute modal-close-corner"
                    data-bs-dismiss="modal" aria-label="${confirmClose}"></button>

            <div class="px-4 pt-4 pb-0 text-center">
                <div class="feedback-modal__icon feedback-modal__icon--danger mb-3">
                    <i class="bi bi-x-circle-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--danger"></i>
                </div>
                <h5 class="feedback-modal__title mb-0"><c:out value="${prodSelfProviderModalTitle}"/></h5>
            </div>
            <div class="px-4 pt-3 pb-2 text-center">
                <p class="feedback-modal__body">
                    <c:out value="${prodSelfProviderModalDesc}"/>
                </p>
            </div>

            <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                <c:url var="myListingsUrl" value="/my-listings" />
                <a href="${myListingsUrl}"
                   class="btn btn-custom btn-primary-custom btn-md-custom px-4">
                    <c:out value="${prodSelfProviderModalCta}"/>
                </a>
            </div>

        </div>
    </div>
</div>

<div class="modal fade" id="rentSentModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

            <button type="button" class="btn-close position-absolute modal-close-corner"
                    data-bs-dismiss="modal" aria-label="${confirmClose}"></button>

            <c:choose>
                <c:when test="${rentSent eq 'true'}">
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                            <i class="bi bi-send-check-fill feedback-modal__icon-glyph"></i>
                        </div>
                        <h5 class="feedback-modal__title mb-0"><c:out value="${prodSentSuccessTitle}"/></h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body">
                            <c:out value="${prodSentSuccessDesc}"/>
                        </p>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--danger mb-3">
                            <i class="bi bi-x-circle-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--danger"></i>
                        </div>
                        <h5 class="feedback-modal__title mb-0"><c:out value="${prodSentErrorTitle}"/></h5>
                    </div>
                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body">
                            <c:out value="${prodSentErrorDesc}"/>
                        </p>
                    </div>
                </c:otherwise>
            </c:choose>

            <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                        data-bs-dismiss="modal">
                    <c:out value="${prodSentUnderstood}"/>
                </button>
            </div>

        </div>
    </div>
</div>

<c:url var="productCanonicalUrl" value="/products/${publication.id}" />

<c:choose>
    <c:when test="${selfProviderError eq true}">
        <script>
            history.replaceState(null, '', '${productCanonicalUrl}');
            document.addEventListener('DOMContentLoaded', function() {
                new bootstrap.Modal(document.getElementById('selfRentModal')).show();
            });
        </script>
    </c:when>
    <c:otherwise>
        <spring:hasBindErrors name="rentForm">
            <script>
                history.replaceState(null, '', '${productCanonicalUrl}');
                document.addEventListener('DOMContentLoaded', function() {
                    openModal();
                });
            </script>
        </spring:hasBindErrors>
    </c:otherwise>
</c:choose>

<c:if test="${not empty rentSent}">
    <script>
        history.replaceState(null, '', '${productCanonicalUrl}');
        document.addEventListener('DOMContentLoaded', function() {
            new bootstrap.Modal(document.getElementById('rentSentModal')).show();
        });
    </script>
</c:if>

<script type="application/json" id="product-special-prices">${productSpecialPricesJson}</script>
<script>
    window.productDefaultAmount = '<c:out value="${productDefaultAmount}"/>';
</script>
<script>
(function () {
    var specialPrices = JSON.parse(document.getElementById('product-special-prices').textContent || '[]');
    var defaultAmount = parseFloat(window.productDefaultAmount || '0');
    var currencySymbol = '<c:out value="${publication.currentPrice.currency.symbol}" />';

    var summaryEl  = document.getElementById('price-summary');
    var perDayEl   = document.getElementById('summary-per-day');
    var daysEl     = document.getElementById('summary-days');
    var totalEl    = document.getElementById('summary-total');

    function addDays(isoDate, n) {
        var d = new Date(isoDate + 'T00:00:00');
        d.setDate(d.getDate() + n);
        return d.toISOString().slice(0, 10);
    }

    function effectiveAmount(isoDate) {
        var sp = specialPrices.find(function (p) { return p.from <= isoDate && p.to >= isoDate; });
        return sp ? parseFloat(sp.amount) : defaultAmount;
    }

    function quoteRange(fromIso, toIso) {
        var segments = [];
        var cur = null;
        var d = fromIso;
        while (d <= toIso) {
            var amt = effectiveAmount(d);
            if (!cur || cur.amount !== amt) {
                if (cur) segments.push(cur);
                cur = { from: d, to: d, amount: amt, days: 1 };
            } else { cur.to = d; cur.days++; }
            d = addDays(d, 1);
        }
        if (cur) segments.push(cur);
        var total = segments.reduce(function (s, seg) { return s + seg.amount * seg.days; }, 0);
        return { total: total, segments: segments };
    }

    function updatePriceSummary(startDate, endDate) {
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var fromIso = startDate.toISOString().slice(0, 10);
        var toIso   = endDate.toISOString().slice(0, 10);
        var msPerDay  = 1000 * 60 * 60 * 24;
        var totalDays = Math.max(1, Math.round((endDate.getTime() - startDate.getTime()) / msPerDay));

        var quote = quoteRange(fromIso, toIso);
        var total = quote.total > 0 ? quote.total : 0;
        var singleSegment = quote.segments.length === 1;
        var perDay = singleSegment ? quote.segments[0].amount : (total / totalDays);

        if (perDayEl) perDayEl.textContent = currencySymbol + ' ' + perDay.toFixed(2);
        if (daysEl)   daysEl.textContent   = '\u00d7 ' + totalDays;
        if (totalEl)  totalEl.textContent  = currencySymbol + ' ' + total.toFixed(2);
        summaryEl.classList.remove('d-none');
    }

    document.addEventListener('DOMContentLoaded', function () {
        var pickerRoot = document.querySelector('[data-calendar-picker]');
        if (!pickerRoot) return;
        var instance = pickerRoot._calendarInstance;
        if (!instance) return;

        var origUpdate = instance.updateFieldValues.bind(instance);
        instance.updateFieldValues = function () {
            origUpdate();
            updatePriceSummary(instance.startDate, instance.endDate);
        };
    });
}());
</script>

<%-- Favorite button: hold the form submit briefly so the burst animation
     plays before the page reloads. --%>
<script>
(function () {
    var form = document.querySelector('.btn-fav-form');
    if (!form) return;
    var btn = form.querySelector('.btn-fav-custom');
    if (!btn) return;

    form.addEventListener('submit', function (e) {
        if (btn.dataset.bursting === '1') return;
        e.preventDefault();
        btn.dataset.bursting = '1';
        btn.classList.add('btn-fav--bursting');
        // Long enough for the heart pop + particle flight, short enough to
        // feel snappy.
        window.setTimeout(function () { form.submit(); }, 520);
    });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
