<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="productCard.edit"          var="pcEditText"/>
<spring:message code="productCard.view"          var="pcViewText"/>
<spring:message code="productCard.prev"          var="pcPrevText"/>
<spring:message code="productCard.next"          var="pcNextText"/>
<spring:message code="productCard.pause"         var="pcPauseText"/>
<spring:message code="productCard.activate"      var="pcActivateText"/>
<spring:message code="productCard.delete"        var="pcDeleteText"/>
<spring:message code="productCard.status.active" var="pcStatusActive"/>
<spring:message code="productCard.status.paused" var="pcStatusPaused"/>

<%@ attribute name="publication" required="true" type="ar.edu.itba.paw.models.Product" %>
<%@ attribute name="price" required="true" type="java.lang.Object" %>
<%@ attribute name="editUrl" required="false" type="java.lang.String" %>
<%@ attribute name="isFavorite" required="false" type="java.lang.Boolean" %>

<c:set var="resolvedId" value="${publication.id}" />
<c:set var="resolvedTitle" value="${publication.title}" />
<c:set var="resolvedLocation" value="${publication.location.displayName}" />
<spring:message code="enum.condition.${publication.condition.slug}" var="resolvedCondition" text="${publication.condition.displayName}"/>
<c:set var="resolvedConditionCode" value="${publication.condition.name()}" />
<spring:message code="enum.category.${publication.category.slug}" var="resolvedCategory" text="${publication.category.displayName}"/>
<c:set var="resolvedBrand" value="${publication.brand}" />
<c:set var="resolvedSize" value="${publication.size.displayName}" />
<spring:message code="enum.gender.${publication.gender.slug}" var="resolvedGender" text="${publication.gender.displayName}"/>
<spring:message code="enum.status.${publication.status.slug}" var="resolvedStatus" text="${publication.status.displayName}"/>
<c:set var="resolvedImages" value="${publication.images}" />
<c:url var="viewUrl" value="/products/${resolvedId}" />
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
    <div class="product-card__image-wrapper" data-pc-id="${resolvedId}">

        <c:choose>
            <c:when test="${not empty resolvedImages}">
                <c:forEach var="img" items="${resolvedImages}" varStatus="loop">
                    <c:url var="imgUrl" value="/images/${img.id}"/>
                    <img class="product-card__image${loop.first ? ' product-card__image--active' : ''}"
                         src="${imgUrl}"
                         alt="<spring:message code='productCard.imageAlt' arguments='${fn:escapeXml(resolvedTitle)}'/>" />
                </c:forEach>
            </c:when>
            <c:otherwise>
                <c:url var="placeholderUrl" value="/assets/images/product-placeholder.jpg"/>
                <img class="product-card__image product-card__image--active"
                     src="${placeholderUrl}"
                     alt="Imagen del producto: ${fn:escapeXml(resolvedTitle)}" />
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

        <c:choose>
            <c:when test="${not empty loggedUser and loggedUser.id != publication.providerId}">
                <spring:message code="${isFavorite ? 'favorite.remove' : 'favorite.add'}" var="pcFavLabel"/>
                <c:url var="pcFavUrl" value="/favorites/${resolvedId}/${isFavorite ? 'remove' : 'add'}"/>
                <button type="button"
                        class="product-card__favorite-btn${isFavorite ? ' is-active' : ''}"
                        data-pc-fav-url="${pcFavUrl}"
                        data-pc-fav-add-url="<c:url value='/favorites/${resolvedId}/add'/>"
                        data-pc-fav-remove-url="<c:url value='/favorites/${resolvedId}/remove'/>"
                        data-pc-csrf-param="${_csrf.parameterName}"
                        data-pc-csrf-token="${_csrf.token}"
                        title="${pcFavLabel}"
                        aria-label="${pcFavLabel}"
                        aria-pressed="${isFavorite}"
                        onclick="pcToggleFavorite(event)">
                    <span class="product-card__favorite-burst" aria-hidden="true">
                        <i class="bi bi-heart-fill product-card__favorite-particle"></i>
                        <i class="bi bi-heart-fill product-card__favorite-particle"></i>
                        <i class="bi bi-heart-fill product-card__favorite-particle"></i>
                        <i class="bi bi-heart-fill product-card__favorite-particle"></i>
                    </span>
                    <i class="bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'}" aria-hidden="true"></i>
                </button>
            </c:when>
            <c:when test="${isFavorite}">
                <spring:message code="favorite.indicator" var="pcFavIndicator"/>
                <span class="product-card__favorite-badge" title="${pcFavIndicator}" aria-label="${pcFavIndicator}">
                    <i class="bi bi-heart-fill" aria-hidden="true"></i>
                </span>
            </c:when>
        </c:choose>
    </div>

    <div class="product-card__body">
        <h3 class="product-card__title" title="${fn:escapeXml(resolvedTitle)}">
            <c:out value="${resolvedTitle}" />
        </h3>

        <c:set var="resolvedSubtitle" value="${empty resolvedBrand ? resolvedCategory : resolvedCategory.concat(' • ').concat(resolvedBrand)}" />
        <p class="product-card__subtitle" title="${fn:escapeXml(resolvedSubtitle)}">
            <c:out value="${resolvedCategory}" />
            <c:if test="${not empty resolvedBrand}">
                <span aria-hidden="true">&bull;</span> <c:out value="${resolvedBrand}" />
            </c:if>
        </p>

        <div class="product-card__badges">
            <c:if test="${not empty resolvedSize}">
                <paw:product-badge text="${resolvedSize}" />
            </c:if>
            <paw:product-badge text="${resolvedGender}" />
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

<c:set var="resolvedPriceTitle" value="${price.currency.symbol}${price.amount}" />
            <paw:price amount="${price.amount}" currencySymbol="${price.currency.symbol}" title="${fn:escapeXml(resolvedPriceTitle)}" />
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
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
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
            <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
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
                           onchange="pcSubmitToggleForm(event)" />
                    <label class="form-check-label product-card-status-label" for="status-toggle-${resolvedId}">
                        <c:out value="${pcStatusPaused}"/>
                    </label>
                </div>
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
                <c:if test="${publication.status.name() != 'DELETED'}">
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

    window.pcSubmitToggleForm = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        var form = document.getElementById('toggle-status-form-' + productId);
        if (form) form.submit();
    };

    window.confirmPauseProductFromInput = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmPauseProduct === 'function') {
            window.confirmPauseProduct(productId);
        }
    };

    window.confirmDeleteProductFromButton = function (e) {
        var productId = e.currentTarget.getAttribute('data-pc-product-id');
        if (typeof window.confirmDeleteProduct === 'function') {
            window.confirmDeleteProduct(productId);
        }
    };

    window.pcToggleFavorite = function (e) {
        e.preventDefault();
        e.stopPropagation();
        var btn = e.currentTarget;
        if (btn.getAttribute('data-pc-fav-pending') === '1') return;
        var url       = btn.getAttribute('data-pc-fav-url');
        var addUrl    = btn.getAttribute('data-pc-fav-add-url');
        var removeUrl = btn.getAttribute('data-pc-fav-remove-url');
        var csrfParam = btn.getAttribute('data-pc-csrf-param');
        var csrfToken = btn.getAttribute('data-pc-csrf-token');
        if (!url || !csrfParam || !csrfToken) return;
        btn.setAttribute('data-pc-fav-pending', '1');
        var body = encodeURIComponent(csrfParam) + '=' + encodeURIComponent(csrfToken);
        fetch(url, {
            method: 'POST',
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: body
        }).then(function (response) {
            btn.removeAttribute('data-pc-fav-pending');
            if (!response.ok) return;
            var nowActive = !btn.classList.contains('is-active');
            // Re-trigger animations: remove first, force reflow, then add the right class
            btn.classList.remove('is-bursting', 'is-unfaving');
            void btn.offsetWidth;
            btn.classList.toggle('is-active', nowActive);
            btn.setAttribute('aria-pressed', nowActive ? 'true' : 'false');
            btn.setAttribute('data-pc-fav-url', nowActive ? removeUrl : addUrl);
            var icon = btn.querySelector(':scope > .bi');
            if (icon) {
                icon.classList.toggle('bi-heart-fill', nowActive);
                icon.classList.toggle('bi-heart', !nowActive);
            }
            btn.classList.add(nowActive ? 'is-bursting' : 'is-unfaving');
        }).catch(function () {
            btn.removeAttribute('data-pc-fav-pending');
        });
    };

    // Strip the burst/unfav class once the animation finishes so it can replay next time.
    document.addEventListener('animationend', function (e) {
        var name = e.animationName;
        if (name === 'pcFavHeartPop' || name === 'pcFavParticleFly1' ||
            name === 'pcFavParticleFly2' || name === 'pcFavParticleFly3' ||
            name === 'pcFavParticleFly4' || name === 'pcFavHeartShrink') {
            var btn = e.target.closest('.product-card__favorite-btn');
            if (!btn) return;
            // Wait until all particles + the heart pop are done; the longest is ~0.55s.
            // Use the heart pop / shrink as the gate — they always fire.
            if (name === 'pcFavHeartPop' || name === 'pcFavHeartShrink') {
                btn.classList.remove('is-bursting', 'is-unfaving');
            }
        }
    });
}());
</script>
