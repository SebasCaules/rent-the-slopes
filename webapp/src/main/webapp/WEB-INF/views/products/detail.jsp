<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>
<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%-- The model attribute is exposed as "publication" (ProductController), not "product"; using
         ${product.*} here left the meta description as an empty " — ". head.jsp <c:out>-escapes it. --%>
    <c:set var="metaDescription" value="${publication.title} — ${publication.description}"/>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="carouselCssUrl" value="/css/carousel.css" />
    <c:url var="publishCssUrl"  value="/css/publish.css" />
    <link rel="stylesheet" href="${carouselCssUrl}" />
    <link rel="stylesheet" href="${publishCssUrl}" />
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
    <spring:message code="reviews.section.title"          var="reviewsSectionTitle"/>
    <spring:message code="reviews.empty.title"             var="reviewsEmptyTitle"/>
    <spring:message code="reviews.empty.desc"              var="reviewsEmptyDesc"/>
    <spring:message code="reviews.count"                   var="reviewsCountText" arguments="${reviews.totalCount}"/>
    <c:url var="reviewsCssUrl" value="/css/reviews.css" />
    <link rel="stylesheet" href="${reviewsCssUrl}" />
    <sec:authorize access="hasRole('ADMIN')">
        <c:url var="adminCssUrl" value="/css/admin.css" />
        <link rel="stylesheet" href="${adminCssUrl}" />
    </sec:authorize>
    <title><c:out value="${publication.title}" /> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary ">

    <div class="container">
    <c:if test="${publishSuccess}">
        <span class="d-none rts-flash" data-type="success"><spring:message code="publish.flash.success"/></span>
    </c:if>
    <%-- Successful report is confirmed with the #reportSentModal feedback modal below, not a toast. --%>
    <c:if test="${reportFlashError == 'self'}">
        <span class="d-none rts-flash" data-type="error"><spring:message code="product.report.flash.error.self"/></span>
    </c:if>
    <c:if test="${reportFlashError == 'invalid'}">
        <span class="d-none rts-flash" data-type="error"><spring:message code="product.report.flash.error.invalid"/></span>
    </c:if>
    <c:if test="${favoriteAdded}">
        <span class="d-none rts-flash" data-type="success"><spring:message code="favorite.flash.added"/></span>
    </c:if>
    <c:if test="${favoriteRemoved}">
        <span class="d-none rts-flash" data-type="info"><spring:message code="favorite.flash.removed"/></span>
    </c:if>
    <c:if test="${selfProviderError}">
        <span class="d-none rts-flash" data-type="error"><spring:message code="product.flash.selfProviderError"/></span>
    </c:if>

    <c:set var="isOwner" value="${loggedUser != null and loggedUser.id == publication.providerId}" />

    <%-- Historical (read-only) mode: a non-ACTIVE publication is no longer a live page.
         The service already 404s anonymous viewers; here every action is hidden so the
         authenticated viewer only sees the data. Derived from the domain getter. --%>
    <c:set var="historical" value="${not publication.active}" />

    <c:if test="${historical}">
        <spring:message code="product.historical.title" var="historicalTitle"/>
        <spring:message code="product.historical.desc"  var="historicalDesc"/>
        <div class="alert alert-secondary d-flex align-items-start gap-2 mb-4" role="status">
            <i class="bi bi-archive flex-shrink-0 mt-1" aria-hidden="true"></i>
            <div>
                <strong><c:out value="${historicalTitle}"/></strong>
                <div class="small mb-0"><c:out value="${historicalDesc}"/></div>
            </div>
        </div>
    </c:if>

    <%--
        Special-price rows are carried as a JSON string for the calendar/modal
        tags. Each field is escaped with <c:out> instead of interpolating raw EL
        (${sp.priceFrom} / ${sp.amount}) into the literal: the values are
        controlled (LocalDate ISO + BigDecimal), but escaping keeps any value
        from ever reaching a <script> unescaped.
    --%>
    <c:set var="specialPricesJson"><c:forEach var="sp" items="${publication.effectiveSpecialPrices}" varStatus="loop"><c:choose><c:when test="${loop.first}">[</c:when><c:otherwise>,</c:otherwise></c:choose>{"from":"<c:out value='${sp.priceFrom}'/>","to":"<c:out value='${sp.priceTo}'/>","amount":"<c:out value='${sp.amount}'/>"}<c:if test="${loop.last}">]</c:if></c:forEach><c:if test="${empty publication.effectiveSpecialPrices}">[]</c:if></c:set>

    <spring:message code="product.detail.owner.edit"                 var="ownerEditLabel"/>
    <spring:message code="product.pauses.manage"                     var="ownerPausesLabel"/>
    <spring:message code="product.detail.owner.replicate"            var="ownerReplicateLabel"/>
    <spring:message code="product.detail.admin.label"                var="adminActionsLabel"/>
    <spring:message code="admin.products.action.pause"               var="adminPauseLabel"/>
    <spring:message code="admin.products.action.resume"              var="adminResumeLabel"/>
    <spring:message code="admin.products.action.delete"              var="adminDeleteLabel"/>
    <spring:message code="admin.products.pause.confirm.title"        var="detailAdminPauseTitle"/>
    <spring:message code="admin.products.pause.confirm.body"         var="detailAdminPauseBody"/>
    <spring:message code="admin.products.pause.confirm.confirm"      var="detailAdminPauseConfirm"/>
    <spring:message code="admin.products.pause.confirm.cancel"       var="detailAdminPauseCancel"/>
    <spring:message code="admin.products.delete.confirm.title"       var="detailAdminDeleteTitle"/>
    <spring:message code="admin.products.delete.confirm.body"        var="detailAdminDeleteBody"/>
    <spring:message code="admin.products.delete.confirm.confirm"     var="detailAdminDeleteConfirm"/>
    <spring:message code="admin.products.delete.confirm.cancel"      var="detailAdminDeleteCancel"/>

    <div class="row g-4">

        <spring:message code="enum.condition.${publication.condition.slug}" var="i18nCondition"/>
        <spring:message code="enum.category.${publication.category.slug}"   var="i18nCategory"/>
        <spring:message code="enum.gender.${publication.gender.slug}"       var="i18nGender"/>
        <c:set var="i18nSize" value=""/>
        <c:if test="${not empty publication.size}">
            <spring:message code="enum.size.${publication.size.slug}" var="i18nSize"/>
        </c:if>

        <div class="col-12 col-md-6">
            <div class="product-detail__image-wrap">
                <paw:image-carousel images="${publication.imageIds}" />
                <paw:product-badge text="${i18nCondition}" cssClass="product-badge--condition-${publication.condition.slug} product-detail__condition" />

                <sec:authorize access="hasRole('ADMIN')">
                    <c:if test="${not isOwner and not historical}">
                        <div class="dropdown product-detail__admin product-detail__admin--floating">
                            <button class="product-detail__admin-trigger"
                                    type="button"
                                    id="adminActionsTrigger"
                                    data-bs-toggle="dropdown"
                                    aria-expanded="false"
                                    aria-haspopup="menu"
                                    aria-label="${adminActionsLabel}">
                                <i class="bi bi-shield-lock product-detail__admin-icon" aria-hidden="true"></i>
                                <span class="product-detail__admin-label"><c:out value="${adminActionsLabel}"/></span>
                                <span class="admin-status-badge admin-status-badge--${publication.status.slug} product-detail__admin-status">
                                    <spring:message code="enum.status.${publication.status.slug}"/>
                                </span>
                                <i class="bi bi-caret-down-fill product-detail__admin-caret" aria-hidden="true"></i>
                            </button>
                            <ul class="dropdown-menu product-detail__admin-menu" aria-labelledby="adminActionsTrigger">
                                <c:if test="${not publication.deleted}">
                                    <c:choose>
                                        <c:when test="${publication.paused}">
                                            <li>
                                                <button class="dropdown-item product-detail__admin-action" type="button"
                                                        onclick="window.detailAdminResume()">
                                                    <i class="bi bi-play-circle text-success" aria-hidden="true"></i>
                                                    <span><c:out value="${adminResumeLabel}"/></span>
                                                </button>
                                            </li>
                                        </c:when>
                                        <c:otherwise>
                                            <li>
                                                <button class="dropdown-item product-detail__admin-action" type="button"
                                                        onclick="window.detailAdminConfirmPause()">
                                                    <i class="bi bi-pause-circle text-warning" aria-hidden="true"></i>
                                                    <span><c:out value="${adminPauseLabel}"/></span>
                                                </button>
                                            </li>
                                        </c:otherwise>
                                    </c:choose>
                                    <li><hr class="dropdown-divider my-1"></li>
                                    <li>
                                        <button class="dropdown-item product-detail__admin-action product-detail__admin-action--danger" type="button"
                                                onclick="window.detailAdminConfirmDelete()">
                                            <i class="bi bi-trash" aria-hidden="true"></i>
                                            <span><c:out value="${adminDeleteLabel}"/></span>
                                        </button>
                                    </li>
                                </c:if>
                            </ul>
                            <c:if test="${not publication.deleted}">
                                <c:url var="detailAdminPauseUrl"  value="/admin/products/${publication.id}/pause"/>
                                <c:url var="detailAdminResumeUrl" value="/admin/products/${publication.id}/resume"/>
                                <c:url var="detailAdminDeleteUrl" value="/admin/products/${publication.id}/delete"/>
                                <form id="detail-admin-pause-form"  action="${detailAdminPauseUrl}"  method="post" class="is-hidden"></form>
                                <form id="detail-admin-resume-form" action="${detailAdminResumeUrl}" method="post" class="is-hidden"></form>
                                <form id="detail-admin-delete-form" action="${detailAdminDeleteUrl}" method="post" class="is-hidden"></form>
                            </c:if>
                        </div>
                    </c:if>
                </sec:authorize>
            </div>
        </div>

        <div class="col-12 col-md-6">

            <spring:message code="product.share.button"        var="shareButtonLabel"/>
            <spring:message code="product.detail.report.button" var="reportButtonLabel"/>

            <paw:h1 text="${publication.title}" cssClass="publish-hero__title mb-3"/>

            <%--
                Action bar: compartir / favoritos / reportar. Los tres botones
                comparten exactamente el mismo estilo (outline custom, tamaño sm,
                ícono + texto) y viven juntos en esta posición, debajo del título.
            --%>
            <c:if test="${not historical}">
            <div class="product-detail__actions d-flex flex-wrap align-items-center gap-2 mb-3">

                <%-- Compartir: disponible siempre; abre el modal de compartir. --%>
                <button type="button"
                        class="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--share"
                        data-bs-toggle="modal"
                        data-bs-target="#shareProductModal"
                        data-no-spinner>
                    <i class="bi bi-share me-1" aria-hidden="true"></i>
                    <c:out value="${shareButtonLabel}"/>
                </button>

                <%-- Favoritos: solo usuario logueado que no sea el dueño; POST que togglea add/remove. --%>
                <c:if test="${not empty loggedUser and not isOwner}">
                    <c:url var="favActionUrl" value="/favorites/${publication.id}/${isFavorite ? 'remove' : 'add'}"/>
                    <spring:message code="${isFavorite ? 'favorite.remove' : 'favorite.add'}" var="favBtnLabel"/>
                    <form method="post" action="${favActionUrl}" class="d-inline-flex m-0">
                        <button type="submit"
                                class="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--fav"
                                aria-pressed="${isFavorite}">
                            <i class="bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'} me-1" aria-hidden="true"></i>
                            <c:out value="${favBtnLabel}"/>
                        </button>
                    </form>
                </c:if>

                <%-- Reportar: solo si no es el dueño. Logueado abre el modal;
                     anónimo va primero al login. --%>
                <c:if test="${not isOwner}">
                    <c:choose>
                        <c:when test="${not empty loggedUser}">
                            <button type="button"
                                    class="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--report"
                                    data-bs-toggle="modal"
                                    data-bs-target="#reportProductModal"
                                    data-no-spinner>
                                <i class="bi bi-flag me-1" aria-hidden="true"></i>
                                <c:out value="${reportButtonLabel}"/>
                            </button>
                        </c:when>
                        <c:otherwise>
                            <c:url var="reportLoginUrl" value="/login"/>
                            <a href="${reportLoginUrl}"
                               class="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--report">
                                <i class="bi bi-flag me-1" aria-hidden="true"></i>
                                <c:out value="${reportButtonLabel}"/>
                            </a>
                        </c:otherwise>
                    </c:choose>
                </c:if>

            </div>
            </c:if>

            <div class="d-flex justify-content-between align-items-center gap-3 mb-3">
                <div class="product-detail__location">
                    <i class="bi bi-geo-alt-fill"></i>
                    <span><c:out value="${publication.location.name}" /></span>
                </div>
                <spring:message code="currency.symbol.${publication.effectivePrice.currency.slug}" var="detailCurrencySym"/>
                <paw:price amount="${publication.effectivePrice.amount}"
                    currencySymbol="${detailCurrencySym}"
                    cssClass="price--detail" />
            </div>

            <%--
                Call to action: calendario, total estimado y botón de reserva.
                Va envuelto en una tarjeta sutil para que se lea como la acción
                principal de la página y separarlo de la información secundaria.
            --%>
            <c:if test="${not historical}">
            <div class="reserve-card rounded-3 shadow-sm p-3 mb-4">
                <c:choose>
                    <c:when test="${isOwner}">
                        <c:url var="ownerEditUrl"      value="/products/${publication.id}/edit"/>
                        <c:url var="ownerReplicateUrl" value="/products/${publication.id}/replicate"/>
                        <c:url var="ownerPausesUrl"    value="/products/${publication.id}/pauses"/>
                        <paw:button text="${ownerEditLabel}"
                            variant="primary"
                            size="lg"
                            cssClass="w-100 mb-2"
                            href="${ownerEditUrl}" />
                        <paw:button text="${ownerReplicateLabel}"
                            variant="outline"
                            size="lg"
                            cssClass="w-100 mb-2"
                            href="${ownerReplicateUrl}" />

                        <paw:button text="${ownerPausesLabel}"
                            variant="outline"
                            size="lg"
                            cssClass="w-100 mb-2"
                            href="${ownerPausesUrl}" />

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
                            startValue="${rentForm.startDate}"
                            endValue="${rentForm.endDate}"
                            placeholder="${prodRentDatesPlaceholder}"
                            blockedRanges="${blockedDatesJson}"
                            genericBlocked="${true}"
                            defaultPrice="${publication.defaultPrice.amount}"
                            specialPricesJson="${specialPricesJson}"
                            currencySymbol="${detailCurrencySym}"
                            cssClass="mb-3" />

                        <paw:product-attribute-total
                            label="${prodTotal}"
                            pricePerDay="${not empty publication.effectivePrice.amount ? publication.effectivePrice.amount : '0'}"
                            totalDays="0"
                            totalPrice="0"
                            perDayLabel="${prodPerDay}"
                            totalDaysLabel="${prodTotalDays}"
                            iconClass="${publication.effectivePrice.currency.name() == 'EUR' ? 'bi-currency-euro' : 'bi-currency-dollar'}"
                            currencySymbol="${detailCurrencySym}"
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
            </c:if>

            <hr class="product-detail__divider" />

            <div class="mb-4">
                <paw:h4 text="${prodDescription}" cssClass="mb-2" />
                <paw:p text="${publication.description}" />
            </div>

            <paw:product-attributes-grid
                brand="${publication.brand}"
                size="${i18nSize}"
                category="${i18nCategory}"
                gender="${i18nGender}"
                cssClass="mb-0" />

            <%-- Pickup spots offered by this product, each rendered as an
                 attribute-style card (matching brand/size/category/gender)
                 with its own schedule (info only). --%>
            <c:if test="${not empty pickupSpots}">
                <spring:message code="product.pickupSpots.label" var="spotsLabel"/>
                <c:set var="spotCount" value="${fn:length(pickupSpots)}"/>
                <%-- Show the first 2 spots; the rest collapse behind a CSS-only
                     "Ver más / Ver menos" toggle so a long catalog can't blow up
                     the layout. The hidden checkbox drives the reveal via ~ selectors. --%>
                <div class="product-pickup-spots mt-3">
                    <span class="product-pickup-spots__label"><c:out value="${spotsLabel}"/></span>
                    <input type="checkbox" id="pickup-spots-more" class="product-pickup-spots__toggle-check visually-hidden"/>
                    <ul class="product-pickup-spots__list">
                        <c:forEach var="spot" items="${pickupSpots}" varStatus="st">
                            <li class="product-attribute product-pickup-spot${st.index >= 2 ? ' product-pickup-spot--overflow' : ''}">
                                <span class="product-attribute__icon" aria-hidden="true">
                                    <i class="bi bi-geo-alt-fill"></i>
                                </span>
                                <span class="product-attribute__text">
                                    <span class="product-attribute__value"><c:out value="${spot.description}"/></span>
                                    <span class="product-attribute__label product-pickup-spot__schedule">
                                        <i class="bi bi-clock" aria-hidden="true"></i>
                                        <spring:message code="product.pickupSpots.schedule">
                                            <spring:argument value="${spot.availabilityFrom}"/>
                                            <spring:argument value="${spot.availabilityTo}"/>
                                        </spring:message>
                                    </span>
                                </span>
                            </li>
                        </c:forEach>
                    </ul>
                    <c:if test="${spotCount > 2}">
                        <spring:message code="product.pickupSpots.showMore" var="spotsShowMore" arguments="${spotCount - 2}"/>
                        <spring:message code="product.pickupSpots.showLess" var="spotsShowLess"/>
                        <label for="pickup-spots-more" class="product-pickup-spots__toggle">
                            <span class="product-pickup-spots__toggle-more"><c:out value="${spotsShowMore}"/> <i class="bi bi-chevron-down" aria-hidden="true"></i></span>
                            <span class="product-pickup-spots__toggle-less"><c:out value="${spotsShowLess}"/> <i class="bi bi-chevron-up" aria-hidden="true"></i></span>
                        </label>
                    </c:if>
                </div>
            </c:if>

            <%-- Payment methods this publication currently offers (display only). --%>
            <c:if test="${not empty publication.paymentPreference}">
                <spring:message code="product.detail.paymentMethods.label" var="paymentMethodsLabel"/>
                <div class="product-pickup-spots mt-3">
                    <span class="product-pickup-spots__label"><c:out value="${paymentMethodsLabel}"/></span>
                    <ul class="product-pickup-spots__list product-pickup-spots__list--inline">
                        <c:if test="${publication.paymentPreference.acceptsCash()}">
                            <li class="product-attribute">
                                <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-cash-coin"></i></span>
                                <span class="product-attribute__text">
                                    <span class="product-attribute__value"><spring:message code="product.payment.cash.label"/></span>
                                </span>
                            </li>
                        </c:if>
                        <c:if test="${publication.paymentPreference.acceptsBankTransfer()}">
                            <li class="product-attribute">
                                <span class="product-attribute__icon" aria-hidden="true"><i class="bi bi-bank"></i></span>
                                <span class="product-attribute__text">
                                    <span class="product-attribute__value"><spring:message code="product.payment.bankTransfer.label"/></span>
                                </span>
                            </li>
                        </c:if>
                    </ul>
                </div>
            </c:if>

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
            <c:if test="${publication.ratingCount > 0}">
                <div class="review-summary">
                    <span class="review-summary__stars" aria-hidden="true">
                        <c:forEach var="i" begin="1" end="5">
                            <c:choose>
                                <c:when test="${publication.rating >= i}"><i class="bi bi-star-fill review-summary__star"></i></c:when>
                                <c:when test="${publication.rating >= i - 0.5}"><i class="bi bi-star-half review-summary__star"></i></c:when>
                                <c:otherwise><i class="bi bi-star review-summary__star"></i></c:otherwise>
                            </c:choose>
                        </c:forEach>
                    </span>
                    <span class="review-summary__score"><fmt:formatNumber value="${publication.rating}" maxFractionDigits="1"/></span>
                    <span class="review-summary__count">
                        (<c:out value="${reviewsCountText}"/>)
                    </span>
                </div>
            </c:if>
        </div>

        <c:choose>
            <c:when test="${reviews.totalCount == 0}">
                <paw:empty-state icon="bi-chat-square-text" title="${reviewsEmptyTitle}" description="${reviewsEmptyDesc}"/>
            </c:when>
            <c:otherwise>
                <div class="review-list mb-4">
                    <c:forEach var="review" items="${reviews.content}">
                        <paw:review-card review="${review}"/>
                    </c:forEach>
                </div>

                <c:url var="reviewPaginationBase" value="/products/${publication.id}"/>
                <paw:pagination
                    currentPage="${reviews.pageNumber}"
                    totalPages="${reviews.totalPages}"
                    baseUrl="${reviewPaginationBase}" />
            </c:otherwise>
        </c:choose>

    </div>
</section>

<c:if test="${not isOwner and not historical}">
    <paw:modal productTitle="${publication.title}" productId="${publication.id}" blockedDates="${blockedDatesJson}"
               priceAmount="${publication.effectivePrice.amount}" currencySymbol="${detailCurrencySym}"
               defaultPrice="${publication.defaultPrice.amount}" specialPricesJson="${specialPricesJson}"
               pickupSpots="${pickupSpots}" />
</c:if>

<c:choose>
    <c:when test="${rentSent eq 'true'}">
        <c:set var="rentSentIconClass" value="bi bi-send-check-fill" />
        <c:set var="rentSentIconTone"  value="success" />
        <c:set var="rentSentTitle"     value="${prodSentSuccessTitle}" />
        <c:set var="rentSentBody"      value="${prodSentSuccessDesc}" />
    </c:when>
    <c:otherwise>
        <c:set var="rentSentIconClass" value="bi bi-x-circle-fill" />
        <c:set var="rentSentIconTone"  value="danger" />
        <c:set var="rentSentTitle"     value="${prodSentErrorTitle}" />
        <c:set var="rentSentBody"      value="${prodSentErrorDesc}" />
    </c:otherwise>
</c:choose>
<paw:feedback-modal modalId="rentSentModal"
                    iconClass="${rentSentIconClass}"
                    iconTone="${rentSentIconTone}"
                    title="${rentSentTitle}"
                    body="${rentSentBody}"
                    ctaText="${prodSentUnderstood}" />

<%-- Report submitted successfully → confirm with a success modal (shown on page reload after the PRG redirect). --%>
<c:if test="${reportFlashSuccess}">
    <spring:message code="product.report.sent.title"   var="reportSentTitle"/>
    <spring:message code="product.report.flash.success" var="reportSentBody"/>
    <paw:feedback-modal modalId="reportSentModal"
                        iconClass="bi bi-check-circle-fill"
                        iconTone="success"
                        title="${reportSentTitle}"
                        body="${reportSentBody}"
                        ctaText="${prodSentUnderstood}" />
    <script>
        (function () {
            document.addEventListener('DOMContentLoaded', function () {
                var modalEl = document.getElementById('reportSentModal');
                if (modalEl && typeof bootstrap !== 'undefined') {
                    new bootstrap.Modal(modalEl).show();
                }
            });
        }());
    </script>
</c:if>

<c:url var="productCanonicalUrl" value="/products/${publication.id}" />
<paw:share-link-modal modalId="shareProductModal" shareUrl="${productCanonicalUrl}"/>
<div id="product-navigation-data"
     data-canonical-url="${fn:escapeXml(productCanonicalUrl)}"
     hidden></div>

<spring:hasBindErrors name="rentForm">
    <script>
        history.replaceState(null, '', document.getElementById('product-navigation-data').dataset.canonicalUrl);
        document.addEventListener('DOMContentLoaded', function() {
            openModal();
        });
    </script>
</spring:hasBindErrors>

<c:if test="${not empty rentSent}">
    <script>
        history.replaceState(null, '', document.getElementById('product-navigation-data').dataset.canonicalUrl);
        document.addEventListener('DOMContentLoaded', function() {
        });
    </script>
</c:if>

<c:url value="/products/${publication.id}/quote" var="productQuoteUrl"/>
<div id="product-price-data"
     data-quote-url="${productQuoteUrl}"
     data-product-id="${publication.id}"
     hidden></div>
<script>
(function () {
    var priceData = document.getElementById('product-price-data').dataset;
    var quoteUrl  = priceData.quoteUrl;
    var productId = priceData.productId;
    var storageKey = 'paw.rent.dates.' + productId;

    var summaryEl  = document.getElementById('price-summary');
    var perDayEl   = document.getElementById('summary-per-day');
    var daysEl     = document.getElementById('summary-days');
    var totalEl    = document.getElementById('summary-total');

    function safeStorage() {
        try { return window.localStorage; } catch (e) { return null; }
    }

    function isIsoDate(value) {
        return typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value);
    }

    function readPersistedDates() {
        var store = safeStorage();
        if (!store) return null;
        var raw;
        try { raw = store.getItem(storageKey); } catch (e) { return null; }
        if (!raw) return null;
        var parsed;
        try { parsed = JSON.parse(raw); } catch (e) {
            try { store.removeItem(storageKey); } catch (e2) { /* ignore */ }
            return null;
        }
        if (!parsed || !isIsoDate(parsed.from) || !isIsoDate(parsed.to)) {
            try { store.removeItem(storageKey); } catch (e) { /* ignore */ }
            return null;
        }
        return parsed;
    }

    function persistDates(fromIso, toIso) {
        var store = safeStorage();
        if (!store) return;
        try {
            if (isIsoDate(fromIso) && isIsoDate(toIso)) {
                store.setItem(storageKey, JSON.stringify({ from: fromIso, to: toIso }));
            } else {
                store.removeItem(storageKey);
            }
        } catch (e) { /* quota or disabled \u2014 ignore */ }
    }

    function clearPersistedDates() {
        var store = safeStorage();
        if (!store) return;
        try { store.removeItem(storageKey); } catch (e) { /* ignore */ }
    }

    function updatePriceSummary(startDate, endDate) {
        if (!startDate || !endDate) {
            summaryEl.classList.add('d-none');
            return;
        }
        var fromIso = startDate.toISOString().slice(0, 10);
        var toIso   = endDate.toISOString().slice(0, 10);

        fetch(quoteUrl + '?from=' + fromIso + '&to=' + toIso)
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (quote) {
                if (!quote || !quote.total) {
                    summaryEl.classList.add('d-none');
                    return;
                }
                var totalDays = quote.segments.reduce(function (s, seg) { return s + seg.days; }, 0);
                var sym = quote.currencySymbol;
                var singleSegment = quote.segments.length === 1;
                var perDay = singleSegment
                    ? Number(quote.segments[0].pricePerDay)
                    : Number(quote.total) / totalDays;

                if (perDayEl) perDayEl.textContent = sym + ' ' + perDay.toFixed(2);
                if (daysEl)   daysEl.textContent   = '\u00d7 ' + totalDays;
                if (totalEl)  totalEl.textContent  = sym + ' ' + Number(quote.total).toFixed(2);
                summaryEl.classList.remove('d-none');
            })
            .catch(function () { summaryEl.classList.add('d-none'); });
    }

    document.addEventListener('DOMContentLoaded', function () {
        // Only the page-level calendar (the one outside the reservation modal)
        // drives the price summary and the persisted-date state.
        var pickerRoot = document.querySelector('[data-calendar-picker]:not(#reservationModal [data-calendar-picker])');
        if (!pickerRoot) return;
        var instance = pickerRoot._calendarInstance;
        if (!instance) return;

        // Override updateFieldValues to (1) refresh the price summary and
        // (2) persist or clear the selected range in localStorage.
        var origUpdate = instance.updateFieldValues.bind(instance);
        instance.updateFieldValues = function () {
            origUpdate();
            updatePriceSummary(instance.startDate, instance.endDate);
            var startField = pickerRoot.querySelector('.calendar-picker__start-value');
            var endField   = pickerRoot.querySelector('.calendar-picker__end-value');
            persistDates(startField ? startField.value : '', endField ? endField.value : '');
        };

        // Restore persisted dates only if the calendar arrived empty (e.g.,
        // no bound form values from a previous validation error re-render).
        var startField = pickerRoot.querySelector('.calendar-picker__start-value');
        var endField   = pickerRoot.querySelector('.calendar-picker__end-value');
        var startEmpty = !startField || !startField.value;
        var endEmpty   = !endField   || !endField.value;
        if (startEmpty && endEmpty) {
            var saved = readPersistedDates();
            if (saved) {
                instance.setDates(saved.from, saved.to);
            }
        } else {
            // The calendar already has a range (bound from the form). Re-sync
            // the price summary so it matches the visible selection.
            updatePriceSummary(instance.startDate, instance.endDate);
        }

        // Clear the persisted range right before the rent request actually
        // leaves the browser \u2014 by that point the user has confirmed and the
        // page will navigate to the dashboard on success. If the server
        // rejects the submission and re-renders this page, the bound form
        // values will repopulate the calendar via Spring, so no state is
        // lost from the user's perspective.
        var modalForm = document.querySelector('#reservationModal form');
        if (modalForm) {
            modalForm.addEventListener('submit', function () {
                if (typeof validateModalForm === 'function' && !validateModalForm()) {
                    return;
                }
                clearPersistedDates();
            });
        }
    });
}());
</script>

<c:if test="${publishSuccess}">
<script>sessionStorage.setItem('fromPublishForm', '1');</script>
</c:if>

<sec:authorize access="hasRole('ADMIN')">
    <c:if test="${not isOwner and not publication.deleted and not historical}">
        <span id="detail-admin-pause-body-text" class="visually-hidden"><c:out value="${detailAdminPauseBody}"/></span>
        <paw:confirm-modal modalId="detail-admin-pause-confirm-modal"
                           title="${detailAdminPauseTitle}"
                           confirmText="${detailAdminPauseConfirm}"
                           cancelText="${detailAdminPauseCancel}" />

        <span id="detail-admin-delete-body-text" class="visually-hidden"><c:out value="${detailAdminDeleteBody}"/></span>
        <paw:confirm-modal modalId="detail-admin-delete-confirm-modal"
                           title="${detailAdminDeleteTitle}"
                           confirmText="${detailAdminDeleteConfirm}"
                           cancelText="${detailAdminDeleteCancel}" />

        <script>
        (function () {
            const modalEl = document.getElementById('detail-admin-pause-confirm-modal');
            if (!modalEl) return;
            const bodyEl     = document.getElementById('detail-admin-pause-confirm-modal-body');
            const confirmBtn = document.getElementById('detail-admin-pause-confirm-modal-confirm-btn');
            const iconBg     = document.getElementById('detail-admin-pause-confirm-modal-icon-bg');
            const iconEl     = document.getElementById('detail-admin-pause-confirm-modal-icon');
            const bsModal    = new bootstrap.Modal(modalEl);
            iconBg.classList.add('feedback-modal__icon--warning');
            iconEl.classList.add('bi', 'bi-pause-circle', 'feedback-modal__icon-glyph--warning', 'feedback-modal__icon-glyph--lg');
            bodyEl.textContent      = document.getElementById('detail-admin-pause-body-text').textContent;
            window.detailAdminConfirmPause = function () { bsModal.show(); };
            confirmBtn.addEventListener('click', function () {
                confirmBtn.disabled = true;
                const f = document.getElementById('detail-admin-pause-form');
                if (f) f.submit();
            });
        }());
        </script>

        <script>
        (function () {
            const modalEl = document.getElementById('detail-admin-delete-confirm-modal');
            if (!modalEl) return;
            const bodyEl     = document.getElementById('detail-admin-delete-confirm-modal-body');
            const confirmBtn = document.getElementById('detail-admin-delete-confirm-modal-confirm-btn');
            const iconBg     = document.getElementById('detail-admin-delete-confirm-modal-icon-bg');
            const iconEl     = document.getElementById('detail-admin-delete-confirm-modal-icon');
            const bsModal    = new bootstrap.Modal(modalEl);
            iconBg.classList.add('feedback-modal__icon--danger');
            iconEl.classList.add('bi', 'bi-trash', 'feedback-modal__icon-glyph--danger', 'feedback-modal__icon-glyph--lg');
            bodyEl.textContent      = document.getElementById('detail-admin-delete-body-text').textContent;
            confirmBtn.classList.remove('btn-primary-custom');
            confirmBtn.classList.add('btn-danger-custom');
            window.detailAdminConfirmDelete = function () { bsModal.show(); };
            confirmBtn.addEventListener('click', function () {
                confirmBtn.disabled = true;
                const f = document.getElementById('detail-admin-delete-form');
                if (f) f.submit();
            });
        }());
        </script>

        <script>
        (function () {
            window.detailAdminResume = function () {
                const f = document.getElementById('detail-admin-resume-form');
                if (f) f.submit();
            };
        }());
        </script>
    </c:if>
</sec:authorize>

<c:if test="${not empty loggedUser and not isOwner and not historical}">
    <%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
    <spring:message code="product.report.modal.title"        var="reportModalTitle"/>
    <spring:message code="product.report.modal.intro"        var="reportModalIntro"/>
    <spring:message code="product.report.reason.label"       var="reportReasonLabel"/>
    <spring:message code="product.report.reason.placeholder" var="reportReasonPlaceholder"/>
    <spring:message code="product.report.comments.label"     var="reportCommentsLabel"/>
    <spring:message code="product.report.comments.placeholder" var="reportCommentsPlaceholder"/>
    <spring:message code="product.report.submit"             var="reportSubmitLabel"/>
    <spring:message code="product.report.cancel"             var="reportCancelLabel"/>
    <spring:message code="product.report.confirm.title"      var="reportConfirmTitle"/>
    <spring:message code="product.report.confirm.body"       var="reportConfirmBody"/>
    <spring:message code="product.report.confirm.confirmBtn" var="reportConfirmBtn"/>
    <spring:message code="product.report.confirm.cancelBtn"  var="reportConfirmCancelBtn"/>
    <c:url var="reportSubmitUrl" value="/products/${publication.id}/report"/>

    <div class="modal fade report-modal" id="reportProductModal" tabindex="-1"
         aria-labelledby="reportProductModalLabel" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered report-modal__dialog">
            <div class="modal-content">
                <form:form modelAttribute="reportProductForm" action="${reportSubmitUrl}" method="post" cssClass="m-0" novalidate="novalidate">
                    <button type="button" class="btn-close position-absolute modal-close-corner"
                            data-bs-dismiss="modal" aria-label="${confirmClose}"></button>
                    <div class="report-modal__body">
                        <span class="report-modal__icon" aria-hidden="true">
                            <i class="bi bi-flag-fill"></i>
                        </span>
                        <h5 class="report-modal__title" id="reportProductModalLabel">
                            <c:out value="${reportModalTitle}"/>
                        </h5>
                        <p class="report-modal__intro"><c:out value="${reportModalIntro}"/></p>
                        <paw:dropdown id="reportReason"
                                      path="reason"
                                      label="${reportReasonLabel}"
                                      options="${reportReasonOptions}"
                                      optionMsgPrefix="report.reason"
                                      placeholder="${reportReasonPlaceholder}"
                                      required="true"
                                      cssClass="mb-3"/>
                        <paw:text-input id="reportComments"
                                        path="comments"
                                        label="${reportCommentsLabel}"
                                        placeholder="${reportCommentsPlaceholder}"
                                        textarea="true"
                                        rows="4"
                                        maxlength="1000"/>
                    </div>
                    <div class="report-modal__footer">
                        <button type="button" class="btn btn-custom btn-secondary-custom btn-md-custom"
                                data-bs-dismiss="modal" data-no-spinner>
                            <c:out value="${reportCancelLabel}"/>
                        </button>
                        <button type="button" id="reportSubmitBtn" class="btn btn-custom btn-primary-custom btn-md-custom">
                            <i class="bi bi-send me-1" aria-hidden="true"></i>
                            <c:out value="${reportSubmitLabel}"/>
                        </button>
                    </div>
                </form:form>
            </div>
        </div>
    </div>

    <%-- Confirmation step: "Send report" opens this modal; confirming actually submits the form.
         Body text is injected by JS (shared confirm-modal tag renders an empty body node). --%>
    <span id="report-confirm-body-text" hidden><c:out value="${reportConfirmBody}"/></span>
    <paw:confirm-modal modalId="reportConfirmModal"
                       title="${reportConfirmTitle}"
                       confirmText="${reportConfirmBtn}"
                       cancelText="${reportConfirmCancelBtn}"/>

    <%-- Keep "Send report" disabled until a reason is chosen (server-side safety net: @ReportReasonRequired). --%>
    <script>
    (function () {
        var modal  = document.getElementById('reportProductModal');
        if (!modal) { return; }
        var reason = document.getElementById('reportReason');
        var submit = document.getElementById('reportSubmitBtn');
        if (!reason || !submit) { return; }

        function syncSubmitState() {
            // reason.value is "" (falsy) for the placeholder, a non-empty enum name otherwise.
            submit.disabled = !reason.value;
        }

        reason.addEventListener('change', syncSubmitState);
        modal.addEventListener('shown.bs.modal', syncSubmitState);
        syncSubmitState(); // set the initial state on page load
    }());
    </script>

    <%-- Confirmation flow: clicking "Send report" swaps the form modal for the confirm modal.
         Confirming submits the report; cancelling brings the form back with the input intact. --%>
    <script>
    (function () {
        var reportModalEl  = document.getElementById('reportProductModal');
        var confirmModalEl = document.getElementById('reportConfirmModal');
        if (!reportModalEl || !confirmModalEl || !window.bootstrap) { return; }

        var trigger    = document.getElementById('reportSubmitBtn');
        var reason     = document.getElementById('reportReason');
        var form       = reportModalEl.querySelector('form');
        var confirmBtn = document.getElementById('reportConfirmModal-confirm-btn');
        var iconBg     = document.getElementById('reportConfirmModal-icon-bg');
        var iconEl     = document.getElementById('reportConfirmModal-icon');
        var bodyEl     = document.getElementById('reportConfirmModal-body');
        var bodyText   = document.getElementById('report-confirm-body-text');
        if (!trigger || !form || !confirmBtn) { return; }

        var reportModal  = bootstrap.Modal.getOrCreateInstance(reportModalEl);
        var confirmModal = bootstrap.Modal.getOrCreateInstance(confirmModalEl);

        // Style the shared confirm modal for the "report" action (flag + warning accent).
        if (iconBg) { iconBg.className = 'feedback-modal__icon mb-3 feedback-modal__icon--warning'; }
        if (iconEl) { iconEl.className = 'bi bi-flag-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--warning'; }
        if (bodyEl && bodyText) { bodyEl.textContent = bodyText.textContent; }

        var goingToConfirm = false;
        var confirmed = false;

        trigger.addEventListener('click', function () {
            if (reason && !reason.value) { return; } // button is disabled anyway; double safety
            goingToConfirm = true;
            reportModal.hide();
        });

        // Chain the modals on the hide transition so the backdrop swaps cleanly.
        reportModalEl.addEventListener('hidden.bs.modal', function () {
            if (goingToConfirm) {
                goingToConfirm = false;
                confirmModal.show();
            }
        });

        confirmBtn.addEventListener('click', function () {
            confirmed = true;
            confirmBtn.disabled = true;
            form.submit();
        });

        // Cancelled (or dismissed) → reopen the report form so the typed input isn't lost.
        confirmModalEl.addEventListener('hidden.bs.modal', function () {
            if (!confirmed) { reportModal.show(); }
        });
    }());
    </script>
</c:if>

<script>
(function () {
    var modal = document.getElementById('shareProductModal');
    if (!modal) return;

    var navData  = document.getElementById('product-navigation-data');
    var path     = navData ? navData.dataset.canonicalUrl : window.location.pathname;
    var shareUrl = window.location.origin + path;

    modal.addEventListener('show.bs.modal', function () {
        document.getElementById('shareProductModal-url').value = shareUrl;
        var encoded = encodeURIComponent(shareUrl);
        var wa = document.getElementById('shareProductModal-whatsapp');
        var fb = document.getElementById('shareProductModal-facebook');
        if (wa) wa.href = 'https://wa.me/?text=' + encoded;
        if (fb) fb.href = 'https://www.facebook.com/sharer/sharer.php?u=' + encoded;
    });

    var copyBtn = document.getElementById('shareProductModal-copy-btn');
    var copyTimer = null;

    function flashCopied() {
        var icon = copyBtn.querySelector('i');
        if (!icon) return;
        if (copyTimer) { window.clearTimeout(copyTimer); }
        icon.className = 'bi bi-check2';
        icon.style.color = 'var(--color-success)';
        copyBtn.classList.add('share-modal__copy-btn--copied');
        copyTimer = window.setTimeout(function () {
            icon.className = 'bi bi-copy';
            icon.style.color = '';
            copyBtn.classList.remove('share-modal__copy-btn--copied');
            copyTimer = null;
        }, 1500);
    }

    modal.addEventListener('hidden.bs.modal', function () {
        if (copyTimer) {
            window.clearTimeout(copyTimer);
            copyTimer = null;
            var icon = copyBtn.querySelector('i');
            if (icon) { icon.className = 'bi bi-copy'; icon.style.color = ''; }
            copyBtn.classList.remove('share-modal__copy-btn--copied');
        }
    });

    // Copy via the shared HTTP-safe helper — production is served over HTTP,
    // where navigator.clipboard is unavailable, so this routes through the same
    // execCommand fallback used for copying emails/CBU. See clipboard-copy.js.
    copyBtn.addEventListener('click', function () {
        window.pawCopyToClipboard(shareUrl, flashCopied);
    });
}());
</script>

<spring:message code="carousel.close" var="reviewLightboxCloseLabel"/>
<spring:message code="carousel.prev"  var="reviewLightboxPrevLabel"/>
<spring:message code="carousel.next"  var="reviewLightboxNextLabel"/>
<span id="review-lightbox-close-label" hidden><c:out value="${reviewLightboxCloseLabel}"/></span>
<span id="review-lightbox-prev-label"  hidden><c:out value="${reviewLightboxPrevLabel}"/></span>
<span id="review-lightbox-next-label"  hidden><c:out value="${reviewLightboxNextLabel}"/></span>
<c:url var="reviewPhotosJsUrl" value="/assets/js/review-photos.js"/>
<script src="${reviewPhotosJsUrl}"></script>
<paw:footer></paw:footer>
</body>
</html>
