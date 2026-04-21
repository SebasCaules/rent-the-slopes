<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="productCard.edit"     var="pcEditText"/>
<spring:message code="productCard.prev"     var="pcPrevText"/>
<spring:message code="productCard.next"     var="pcNextText"/>
<spring:message code="productCard.pause"    var="pcPauseText"/>
<spring:message code="productCard.activate" var="pcActivateText"/>
<spring:message code="productCard.delete"   var="pcDeleteText"/>

<%@ attribute name="publication" required="true" type="ar.edu.itba.paw.models.Publication" %>
<%@ attribute name="price" required="true" type="java.lang.Object" %>
<%@ attribute name="showStatus" required="false" type="java.lang.Boolean" %>
<%@ attribute name="editUrl" required="false" type="java.lang.String" %>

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
<c:url var="resolvedHref" value="/products/${resolvedId}" />

<c:set var="hasMultiple" value="${not empty resolvedImages and fn:length(resolvedImages) gt 1}" />

<a class="product-card" href="${resolvedHref}">
    <div class="product-card__image-wrapper" data-pc-id="${resolvedId}">

        <c:choose>
            <c:when test="${not empty resolvedImages}">
                <c:forEach var="img" items="${resolvedImages}" varStatus="loop">
                    <img class="product-card__image${loop.first ? ' product-card__image--active' : ''}"
                         src="${pageContext.request.contextPath}/images/${img.id}"
                         alt="Imagen del producto: ${fn:escapeXml(resolvedTitle)}" />
                </c:forEach>
            </c:when>
            <c:otherwise>
                <img class="product-card__image product-card__image--active"
                     src="${pageContext.request.contextPath}/assets/images/product-placeholder.jpg"
                     alt="Imagen del producto: ${fn:escapeXml(resolvedTitle)}" />
            </c:otherwise>
        </c:choose>

        <c:if test="${hasMultiple}">
            <button class="product-card__arrow product-card__arrow--prev"
                    type="button"
                    onclick="pcNav(event,'${resolvedId}',-1)"
                    aria-label="${pcPrevText}">
                <i class="bi bi-chevron-left"></i>
            </button>
            <button class="product-card__arrow product-card__arrow--next"
                    type="button"
                    onclick="pcNav(event,'${resolvedId}',1)"
                    aria-label="${pcNextText}">
                <i class="bi bi-chevron-right"></i>
            </button>
        </c:if>

        <c:if test="${showStatus}">
            <span class="product-card__status product-card__status--${fn:toLowerCase(publication.status.name())}">
                <c:out value="${resolvedStatus}" />
            </span>
        </c:if>

        <span class="product-card__condition product-card__condition--${fn:replace(fn:replace(fn:toLowerCase(resolvedConditionCode), '_', '-'), ' ', '-')}">
            <c:out value="${resolvedCondition}" />
        </span>
    </div>

    <div class="product-card__body">
        <h3 class="product-card__title">
            <c:out value="${resolvedTitle}" />
        </h3>

        <p class="product-card__subtitle">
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
                <span class="product-card__location-text"><c:out value="${resolvedLocation}" /></span>
            </span>

            <paw:price amount="${price.amount}" currencySymbol="${price.currency.displayName}" />
        </div>
    </div>
</a>

<c:if test="${not empty editUrl}">
    <a href="${editUrl}" class="product-card__edit-btn">
        <i class="bi bi-pencil"></i> <c:out value="${pcEditText}"/>
    </a>

    <c:if test="${publication.status.name() != 'DELETED'}">
        <div class="d-flex gap-2 mt-2">
            <c:choose>
                <c:when test="${publication.status.name() == 'ACTIVE'}">
                    <form method="post" action="${pageContext.request.contextPath}/products/${publication.id}/status" class="flex-fill">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                        <input type="hidden" name="status" value="PAUSED" />
                        <paw:button text="${pcPauseText}" variant="secondary" size="sm" type="submit" cssClass="w-100" />
                    </form>
                </c:when>
                <c:when test="${publication.status.name() == 'PAUSED'}">
                    <form method="post" action="${pageContext.request.contextPath}/products/${publication.id}/status" class="flex-fill">
                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                        <input type="hidden" name="status" value="ACTIVE" />
                        <paw:button text="${pcActivateText}" variant="primary" size="sm" type="submit" cssClass="w-100" />
                    </form>
                </c:when>
            </c:choose>

            <form id="delete-product-form-${publication.id}"
                  method="post"
                  action="${pageContext.request.contextPath}/products/${publication.id}/status"
                  class="flex-fill">
                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}" />
                <input type="hidden" name="status" value="DELETED" />
                <paw:button text="${pcDeleteText}"
                            variant="danger"
                            size="sm"
                            type="button"
                            cssClass="w-100"
                            onclick="window.confirmDeleteProduct('${publication.id}')" />
            </form>
        </div>
    </c:if>
</c:if>

<script>
(function () {
    if (window.__pcNavInit) return;
    window.__pcNavInit = true;
    window.pcNav = function (e, cardId, dir) {
        e.preventDefault();
        e.stopPropagation();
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
}());
</script>
