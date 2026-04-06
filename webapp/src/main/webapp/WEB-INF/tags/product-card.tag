<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="id" required="true" type="java.lang.String" %>
<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="price" required="true" type="java.lang.Object" %>
<%@ attribute name="location" required="true" type="java.lang.String" %>
<%@ attribute name="condition" required="true" type="java.lang.String" %>
<%@ attribute name="category" required="true" type="java.lang.String" %>
<%@ attribute name="brand" required="true" type="java.lang.String" %>
<%@ attribute name="size" required="true" type="java.lang.String" %>
<%@ attribute name="gender" required="true" type="java.lang.String" %>
<%@ attribute name="imageId" required="false" type="java.lang.String" %>
<%@ attribute name="images" required="false" type="java.util.List" %>
<%@ attribute name="href" required="false" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="resolvedHref" value="${empty href ? '/product/'.concat(id) : href}" />
<c:set var="conditionKey" value="${fn:toLowerCase(condition)}" />
<c:set var="conditionCode" value="${fn:toUpperCase(fn:replace(condition, ' ', '_'))}" />
<c:set var="conditionLabel" value="${condition}" />

<c:choose>
    <c:when test="${conditionCode == 'NEW'}">
        <c:set var="conditionLabel" value="Nuevo" />
    </c:when>
    <c:when test="${conditionCode == 'LIKE_NEW'}">
        <c:set var="conditionLabel" value="Como nuevo" />
    </c:when>
    <c:when test="${conditionCode == 'GOOD'}">
        <c:set var="conditionLabel" value="Buen estado" />
    </c:when>
    <c:when test="${conditionCode == 'FAIR'}">
        <c:set var="conditionLabel" value="Usado" />
    </c:when>
    <c:when test="${conditionCode == 'POOR'}">
        <c:set var="conditionLabel" value="Muy usado" />
    </c:when>
</c:choose>

<c:set var="cardClass" value="product-card" />
<c:if test="${not empty cssClass}">
    <c:set var="cardClass" value="${cardClass} ${cssClass}" />
</c:if>

<c:set var="hasMultiple" value="${not empty images and fn:length(images) gt 1}" />

<a class="${cardClass}" href="${resolvedHref}">
    <div class="product-card__image-wrapper" data-pc-id="${id}">

        <c:choose>
            <c:when test="${not empty images}">
                <c:forEach var="img" items="${images}" varStatus="loop">
                    <img class="product-card__image${loop.first ? ' product-card__image--active' : ''}"
                         src="${pageContext.request.contextPath}/images/${img.id}"
                         alt="Imagen del producto: ${fn:escapeXml(title)}" />
                </c:forEach>
            </c:when>
            <c:otherwise>
                <c:choose>
                    <c:when test="${not empty imageId}">
                        <img class="product-card__image product-card__image--active"
                             src="${pageContext.request.contextPath}/images/${imageId}"
                             alt="Imagen del producto: ${fn:escapeXml(title)}" />
                    </c:when>
                    <c:otherwise>
                        <img class="product-card__image product-card__image--active"
                             src="${pageContext.request.contextPath}/assets/images/product-placeholder.jpg"
                             alt="Imagen del producto: ${fn:escapeXml(title)}" />
                    </c:otherwise>
                </c:choose>
            </c:otherwise>
        </c:choose>

        <c:if test="${hasMultiple}">
            <button class="product-card__arrow product-card__arrow--prev"
                    type="button"
                    onclick="pcNav(event,'${id}',-1)"
                    aria-label="Foto anterior">
                <i class="bi bi-chevron-left"></i>
            </button>
            <button class="product-card__arrow product-card__arrow--next"
                    type="button"
                    onclick="pcNav(event,'${id}',1)"
                    aria-label="Foto siguiente">
                <i class="bi bi-chevron-right"></i>
            </button>
        </c:if>

        <span class="product-card__condition product-card__condition--${fn:replace(fn:replace(conditionKey, '_', '-'), ' ', '-')}">
            <c:out value="${conditionLabel}" />
        </span>
    </div>

    <div class="product-card__body">
        <h3 class="product-card__title">
            <c:out value="${title}" />
        </h3>

        <p class="product-card__subtitle">
            <c:out value="${category}" /> <span aria-hidden="true">&bull;</span> <c:out value="${brand}" />
        </p>

        <div class="product-card__badges">
            <paw:product-badge text="${size}" />
            <paw:product-badge text="${gender}" />
        </div>

        <div class="product-card__footer">
            <span class="product-card__location">
                <span class="product-card__location-icon" aria-hidden="true">
                    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" xmlns="http://www.w3.org/2000/svg" role="img" focusable="false">
                        <path d="M12 21C15.9 16.2 18 13.2 18 10.5C18 7.46243 15.5376 5 12.5 5C9.46243 5 7 7.46243 7 10.5C7 13.2 9.1 16.2 13 21" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
                        <circle cx="12.5" cy="10.5" r="2" fill="currentColor"/>
                    </svg>
                </span>
                <c:out value="${location}" />
            </span>

            <paw:price amount="${price}" />
        </div>
    </div>
</a>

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
