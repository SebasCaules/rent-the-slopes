<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="fmt"    uri="http://java.sun.com/jsp/jstl/fmt" %>

<spring:message code="productCard.edit"          var="pcEditText"/>
<spring:message code="productCard.view"          var="pcViewText"/>
<spring:message code="productCard.prev"          var="pcPrevText"/>
<spring:message code="productCard.next"          var="pcNextText"/>
<spring:message code="productCard.pause"         var="pcPauseText"/>
<spring:message code="productCard.activate"      var="pcActivateText"/>
<spring:message code="productCard.delete"        var="pcDeleteText"/>
<spring:message code="productCard.stats"         var="pcStatsText"/>
<spring:message code="productCard.availability"  var="pcAvailabilityText"/>
<spring:message code="productCard.moderation"    var="pcModerationText"/>
<spring:message code="productCard.replicate"      var="pcReplicateText"/>
<spring:message code="productCard.status.active" var="pcStatusActive"/>
<spring:message code="productCard.status.paused" var="pcStatusPaused"/>
<spring:message code="productCard.status.underReview" var="pcStatusUnderReview"/>
<spring:message code="productCard.status.noPickupSpot" var="pcStatusNoPickupSpot"/>
<spring:message code="productCard.reviews.none"        var="pcReviewsNone"/>

<%@ attribute name="publication" required="true" type="ar.edu.itba.paw.models.Product" %>
<%@ attribute name="price" required="true" type="java.lang.Object" %>
<%@ attribute name="rentTotal" required="false" type="java.lang.Object" %>
<%@ attribute name="rentDays" required="false" type="java.lang.Long" %>
<%@ attribute name="rentRangePill" required="false" type="java.lang.String" %>
<%@ attribute name="dateFrom" required="false" type="java.lang.String" %>
<%@ attribute name="dateTo" required="false" type="java.lang.String" %>
<%@ attribute name="editUrl" required="false" type="java.lang.String" %>
<%@ attribute name="isFavorite" required="false" type="java.lang.Boolean" %>
<%@ attribute name="noFavorite" required="false" type="java.lang.Boolean" %>
<%@ attribute name="stale" required="false" type="java.lang.Boolean" %>

<c:set var="resolvedId" value="${publication.id}" />
<c:set var="resolvedTitle" value="${publication.title}" />
<c:set var="resolvedLocation" value="${publication.location.name}" />
<spring:message code="enum.condition.${publication.condition.slug}" var="resolvedCondition"/>
<c:set var="resolvedConditionCode" value="${publication.condition.name()}" />
<spring:message code="enum.category.${publication.category.slug}" var="resolvedCategory"/>
<c:set var="resolvedBrand" value="${publication.brand}" />
<c:set var="resolvedSize" value=""/>
<c:if test="${not empty publication.size}">
    <spring:message code="enum.size.${publication.size.slug}" var="resolvedSize"/>
</c:if>
<spring:message code="enum.gender.${publication.gender.slug}" var="resolvedGender"/>
<spring:message code="enum.status.${publication.status.slug}" var="resolvedStatus"/>
<c:set var="resolvedImages" value="${publication.imageIds}" />
<%-- Carry the catalog's active date-range filter into the detail page so the rent
     date picker arrives pre-filled with the same range the user searched for. --%>
<c:url var="viewUrl" value="/products/${resolvedId}">
    <c:if test="${not empty dateFrom}"><c:param name="dateFrom" value="${dateFrom}" /></c:if>
    <c:if test="${not empty dateTo}"><c:param name="dateTo" value="${dateTo}" /></c:if>
</c:url>
<c:choose>
    <c:when test="${not empty editUrl}">
        <c:set var="resolvedHref" value="${editUrl}" />
    </c:when>
    <c:otherwise>
        <c:set var="resolvedHref" value="${viewUrl}" />
    </c:otherwise>
</c:choose>

<c:set var="hasMultiple" value="${not empty resolvedImages and fn:length(resolvedImages) gt 1}" />

<a class="product-card" href="${resolvedHref}">
    <c:if test="${not empty editUrl}">
        <span class="product-card__edit-backdrop" aria-hidden="true"></span>
        <span class="product-card__edit-overlay" title="${pcEditText}" aria-label="${pcEditText}">
            <i class="bi bi-pencil-square" aria-hidden="true"></i>
        </span>
    </c:if>
    <div class="product-card__image-wrapper" data-pc-id="${resolvedId}">

        <c:choose>
            <c:when test="${not empty resolvedImages}">
                <c:forEach var="img" items="${resolvedImages}" varStatus="loop">
                    <c:url var="imgUrl" value="/images/${img}"/>
                    <img class="product-card__image${loop.first ? ' product-card__image--active' : ''}"
                         src="${imgUrl}"
                         alt="<spring:message code='productCard.imageAlt' arguments='${fn:escapeXml(resolvedTitle)}'/>"
                         loading="lazy" />
                </c:forEach>
            </c:when>
            <c:otherwise>
                <c:url var="placeholderUrl" value="/assets/images/product-placeholder.jpg"/>
                <img class="product-card__image product-card__image--active"
                     src="${placeholderUrl}"
                     alt="<spring:message code='productCard.imageAlt' arguments='${fn:escapeXml(resolvedTitle)}'/>"
                     loading="lazy" />
            </c:otherwise>
        </c:choose>

        <c:if test="${hasMultiple}">
            <button class="product-card__arrow product-card__arrow--prev"
                    type="button"
                    data-pc-card-id="${resolvedId}" data-pc-direction="-1"
                    onclick="pcNavFromButton(event)"
                    aria-label="${pcPrevText}">
                <i class="bi bi-chevron-left"></i>
            </button>
            <button class="product-card__arrow product-card__arrow--next"
                    type="button"
                    data-pc-card-id="${resolvedId}" data-pc-direction="1"
                    onclick="pcNavFromButton(event)"
                    aria-label="${pcNextText}">
                <i class="bi bi-chevron-right"></i>
            </button>
        </c:if>

        <span class="product-card__condition product-card__condition--${fn:replace(fn:replace(fn:toLowerCase(resolvedConditionCode), '_', '-'), ' ', '-')}">
            <c:out value="${resolvedCondition}" />
        </span>


        <c:if test="${not (noFavorite eq true)}">
            <c:choose>
                <c:when test="${not empty loggedUser and loggedUser.id != publication.providerId}">
                    <spring:message code="${isFavorite ? 'favorite.remove' : 'favorite.add'}" var="pcFavLabel"/>
                    <c:url var="pcFavUrl" value="/favorites/${resolvedId}/${isFavorite ? 'remove' : 'add'}"/>
                    <form method="post" action="${pcFavUrl}" class="product-card__favorite-form" onclick="event.stopPropagation()">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                        <button type="submit"
                                class="product-card__favorite-btn${isFavorite ? ' is-active' : ''}"
                                title="${pcFavLabel}"
                                aria-label="${pcFavLabel}"
                                aria-pressed="${isFavorite}">
                            <i class="bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'}" aria-hidden="true"></i>
                        </button>
                    </form>
                </c:when>
                <c:when test="${isFavorite}">
                    <spring:message code="favorite.indicator" var="pcFavIndicator"/>
                    <span class="product-card__favorite-badge" title="${pcFavIndicator}" aria-label="${pcFavIndicator}">
                        <i class="bi bi-heart-fill" aria-hidden="true"></i>
                    </span>
                </c:when>
            </c:choose>
        </c:if>

        <%-- Stale indicator: overlays the image (no added height → no grid reflow).
             The provider passes stale=true when this product has had no
             reservations in 30+ days; the staleness decision lives in the
             controller/service, this tag only renders it. --%>
        <c:if test="${stale eq true}">
            <spring:message code="myListings.stale.badge"      var="pcStaleText"/>
            <spring:message code="myListings.stale.hint"       var="pcStaleHint"/>
            <spring:message code="myListings.stale.badge.aria" var="pcStaleAria"/>
            <span class="product-card__stale-scrim" aria-hidden="true"></span>
            <span class="product-card__stale-badge" role="status"
                  title="${pcStaleHint}" aria-label="${pcStaleAria}">
                <i class="bi bi-clock-history" aria-hidden="true"></i>
                <span class="product-card__stale-badge-text"><c:out value="${pcStaleText}"/></span>
            </span>
        </c:if>
    </div>

    <div class="product-card__body">
        <c:if test="${not empty rentRangePill}">
            <span class="filter-clear-chip product-card__rent-range mb-2" role="status">
                <i class="bi bi-calendar3" aria-hidden="true"></i>
                <c:out value="${rentRangePill}"/>
            </span>
        </c:if>

        <h3 class="product-card__title" title="${fn:escapeXml(resolvedTitle)}">
            <c:out value="${resolvedTitle}" />
        </h3>

        <%-- Reputación: el rating viaja con el Product (@Formula). --%>
        <div class="product-card__rating">
            <c:choose>
                <c:when test="${publication.ratingCount > 0}">
                    <spring:message code="productCard.rating.aria" arguments="${publication.rating}" var="pcRatingAria"/>
                    <span class="product-card__rating-stars" aria-label="${pcRatingAria}">
                        <c:forEach var="star" begin="1" end="5">
                            <c:choose>
                                <c:when test="${publication.rating >= star}"><i class="bi bi-star-fill product-card__rating-star" aria-hidden="true"></i></c:when>
                                <c:when test="${publication.rating >= star - 0.5}"><i class="bi bi-star-half product-card__rating-star" aria-hidden="true"></i></c:when>
                                <c:otherwise><i class="bi bi-star product-card__rating-star" aria-hidden="true"></i></c:otherwise>
                            </c:choose>
                        </c:forEach>
                    </span>
                    <span class="product-card__rating-score">
                        <fmt:formatNumber value="${publication.rating}" minFractionDigits="1" maxFractionDigits="1"/>
                    </span>
                    <span class="product-card__rating-count">
                        (<spring:message code="reviews.count" arguments="${publication.ratingCount}" var="pcReviewsCount"/><c:out value="${pcReviewsCount}"/>)
                    </span>
                </c:when>
                <c:otherwise>
                    <span class="product-card__rating-stars product-card__rating-stars--empty" aria-hidden="true">
                        <c:forEach var="star" begin="1" end="5"><i class="bi bi-star product-card__rating-star"></i></c:forEach>
                    </span>
                    <span class="product-card__rating-none"><c:out value="${pcReviewsNone}"/></span>
                </c:otherwise>
            </c:choose>
        </div>

        <c:set var="resolvedSubtitle" value="${empty resolvedBrand ? resolvedCategory : resolvedCategory.concat(' • ').concat(resolvedBrand)}" />
        <p class="product-card__subtitle" title="${fn:escapeXml(resolvedSubtitle)}">
            <c:out value="${resolvedCategory}" />
            <c:if test="${not empty resolvedBrand}">
                <span aria-hidden="true">&bull;</span> <c:out value="${resolvedBrand}" />
            </c:if>
        </p>

        <%-- Gender → matching Bootstrap gender glyph --%>
        <c:choose>
            <c:when test="${publication.gender.slug eq 'men'}"><c:set var="genderIcon" value="bi-gender-male" /></c:when>
            <c:when test="${publication.gender.slug eq 'women'}"><c:set var="genderIcon" value="bi-gender-female" /></c:when>
            <c:otherwise><c:set var="genderIcon" value="bi-gender-ambiguous" /></c:otherwise>
        </c:choose>

        <div class="product-card__badges">
            <c:if test="${not empty resolvedSize}">
                <paw:product-badge text="${resolvedSize}" iconClass="bi-rulers" />
            </c:if>
            <paw:product-badge text="${resolvedGender}" iconClass="${genderIcon}" />
        </div>

        <div class="product-card__footer">
            <span class="product-card__location">
                <span class="product-card__location-icon" aria-hidden="true">
                    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" xmlns="http://www.w3.org/2000/svg" role="img" focusable="false">
                        <path d="M12 21C15.9 16.2 18 13.2 18 10.5C18 7.46243 15.5376 5 12.5 5C9.46243 5 7 7.46243 7 10.5C7 13.2 9.1 16.2 13 21" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
                        <circle cx="12.5" cy="10.5" r="2" fill="currentColor"/>
                    </svg>
                </span>
                <span class="product-card__location-text" title="${fn:escapeXml(resolvedLocation)}"><c:out value="${resolvedLocation}" /></span>
            </span>

<c:choose>
                <c:when test="${not empty rentTotal}">
                    <spring:message code="catalog.days" var="pcDays" arguments="${rentDays}"/>
                    <spring:message code="productCard.totalDays" var="pcTotalDaysLabel"
                                    arguments="${pcDays}"/>
                    <spring:message code="currency.symbol.${rentTotal.currency.slug}" var="pcRentTotalSym"/>
                    <c:set var="resolvedRentTotalTitle" value="${pcRentTotalSym}${rentTotal.total}" />
                    <paw:price amount="${rentTotal.total}"
                               currencySymbol="${pcRentTotalSym}"
                               period="${pcTotalDaysLabel}"
                               title="${fn:escapeXml(resolvedRentTotalTitle)}" />
                </c:when>
                <c:otherwise>
                    <spring:message code="currency.symbol.${price.currency.slug}" var="pcPriceSym"/>
                    <c:set var="resolvedPriceTitle" value="${pcPriceSym}${price.amount}" />
                    <paw:price amount="${price.amount}" currencySymbol="${pcPriceSym}" title="${fn:escapeXml(resolvedPriceTitle)}" />
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</a>

<c:if test="${not empty editUrl}">
    <c:url var="statusActionUrl" value="/products/${resolvedId}/status" />

    <%-- Hidden toggle form: submits opposite status on switch change --%>
    <c:if test="${publication.status.name() != 'DELETED'}">
        <form id="toggle-status-form-${resolvedId}" method="post"
              action="${statusActionUrl}"
              class="is-hidden">
            <c:choose>
                <c:when test="${publication.status.name() == 'ACTIVE'}">
                    <input type="hidden" name="status" value="PAUSED" />
                </c:when>
                <c:otherwise>
                    <input type="hidden" name="status" value="ACTIVE" />
                </c:otherwise>
            </c:choose>
        </form>
    </c:if>

    <%-- Hidden delete form: submitted by confirmDeleteProduct --%>
    <c:if test="${publication.status.name() != 'DELETED'}">
        <form id="delete-product-form-${resolvedId}" method="post"
              action="${statusActionUrl}"
              class="is-hidden">
            <input type="hidden" name="status" value="DELETED" />
        </form>
    </c:if>

    <div class="product-card-status-row">

        <%-- Toggle switch (hidden for DELETED) --%>
        <c:choose>
            <c:when test="${publication.status.name() == 'ACTIVE'}">
                <div class="form-check form-switch product-card-status-form">
                    <input class="form-check-input product-card-status-toggle" type="checkbox" role="switch"
                           id="status-toggle-${resolvedId}"
                           checked
                           data-pc-product-id="${resolvedId}"
                           onchange="confirmPauseProductFromInput(event)" />
                    <label class="form-check-label product-card-status-label" for="status-toggle-${resolvedId}">
                        <c:out value="${pcStatusActive}"/>
                    </label>
                </div>
            </c:when>
            <c:when test="${publication.status.name() == 'PAUSED'}">
                <div class="form-check form-switch product-card-status-form">
                    <input class="form-check-input product-card-status-toggle" type="checkbox" role="switch"
                           id="status-toggle-${resolvedId}"
                           data-pc-product-id="${resolvedId}"
                           onchange="confirmActivateProductFromInput(event)" />
                    <label class="form-check-label product-card-status-label" for="status-toggle-${resolvedId}">
                        <c:out value="${pcStatusPaused}"/>
                    </label>
                </div>
            </c:when>
            <c:when test="${publication.status.name() == 'UNDER_REVIEW'}">
                <%-- Provider cannot toggle while under administrative review. Show locked label. --%>
                <span class="product-card-status-label product-card-status-label--review">
                    <i class="bi bi-shield-exclamation" aria-hidden="true"></i>
                    <c:out value="${pcStatusUnderReview}"/>
                </span>
            </c:when>
            <c:when test="${publication.status.name() == 'PAUSED_NO_PICKUP_SPOT'}">
                <%-- System-paused for lacking a pickup spot. No manual toggle: it auto-reactivates once the
                     provider sets up a pickup spot. Locked label explaining why. --%>
                <span class="product-card-status-label product-card-status-label--review">
                    <i class="bi bi-geo-alt" aria-hidden="true"></i>
                    <c:out value="${pcStatusNoPickupSpot}"/>
                </span>
            </c:when>
            <c:otherwise>
                <%-- DELETED: spacer so dropdown stays right-aligned --%>
                <span class="product-card-status-spacer"></span>
            </c:otherwise>
        </c:choose>

        <%-- Three-dots dropdown --%>
        <div class="dropdown">
            <button class="btn btn-custom btn-secondary-custom btn-sm-custom product-card-status-pill" type="button"
                    data-bs-toggle="dropdown" aria-expanded="false">
                <i class="bi bi-three-dots-vertical"></i>
            </button>
            <ul class="dropdown-menu dropdown-menu-end pc-dropdown-menu">
                <li>
                    <a class="dropdown-item" href="${viewUrl}">
                        <i class="bi bi-eye me-2"></i><c:out value="${pcViewText}"/>
                    </a>
                </li>
                <li>
                    <c:url var="statsUrl" value="/products/${resolvedId}/stats"/>
                    <a class="dropdown-item" href="${statsUrl}">
                        <i class="bi bi-bar-chart me-2"></i><c:out value="${pcStatsText}"/>
                    </a>
                </li>
                <li>
                    <c:url var="availabilityUrl" value="/products/${resolvedId}/availability"/>
                    <a class="dropdown-item" href="${availabilityUrl}">
                        <i class="bi bi-calendar3 me-2"></i><c:out value="${pcAvailabilityText}"/>
                    </a>
                </li>
                <li>
                    <c:url var="moderationUrl" value="/my-listings/products/${resolvedId}/reports"/>
                    <a class="dropdown-item" href="${moderationUrl}">
                        <i class="bi bi-shield-exclamation me-2"></i><c:out value="${pcModerationText}"/>
                    </a>
                </li>
                <c:if test="${publication.status.name() != 'DELETED'}">
                    <li>
                        <c:url var="pcReplicateUrl" value="/products/${resolvedId}/replicate"/>
                        <a class="dropdown-item" href="${pcReplicateUrl}">
                            <i class="bi bi-copy me-2"></i><c:out value="${pcReplicateText}"/>
                        </a>
                    </li>
                    <li><hr class="dropdown-divider my-1"></li>
                    <li>
                        <button class="dropdown-item dropdown-item--danger" type="button"
                                data-pc-product-id="${resolvedId}"
                                onclick="confirmDeleteProductFromButton(event)">
                            <i class="bi bi-trash me-2"></i><c:out value="${pcDeleteText}"/>
                        </button>
                    </li>
                </c:if>
            </ul>
        </div>
    </div>
</c:if>

<script>
(function () {
    if (window.__pcNavInit) return;
    window.__pcNavInit = true;

    window.pcNavFromButton = function (e) {
        e.preventDefault();
        e.stopPropagation();
        var btn = e.currentTarget;
        var cardId = btn.getAttribute('data-pc-card-id');
        var dir = parseInt(btn.getAttribute('data-pc-direction'), 10);
        if (!cardId || !dir) return;
        var wrapper = document.querySelector('[data-pc-id="' + cardId + '"]');
        if (!wrapper) return;
        var imgs = wrapper.querySelectorAll('.product-card__image');
        if (imgs.length < 2) return;
        var active = wrapper.querySelector('.product-card__image--active');
        var idx = Array.prototype.indexOf.call(imgs, active);
        var next = (idx + dir + imgs.length) % imgs.length;
        active.classList.remove('product-card__image--active');
        imgs[next].classList.add('product-card__image--active');
    };

    window.confirmPauseProductFromInput = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmPauseProduct === 'function') {
            window.confirmPauseProduct(productId);
        }
    };

    window.confirmActivateProductFromInput = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmActivateProduct === 'function') {
            window.confirmActivateProduct(productId);
        }
    };

    window.confirmDeleteProductFromButton = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmDeleteProduct === 'function') {
            window.confirmDeleteProduct(productId);
        }
    };

}());
</script>
