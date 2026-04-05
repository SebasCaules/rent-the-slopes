<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="id" required="true" type="java.lang.String" %>
<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="price" required="true" type="java.lang.Object" %>
<%@ attribute name="location" required="true" type="java.lang.Object" %>
<%@ attribute name="condition" required="true" type="java.lang.String" %>
<%@ attribute name="category" required="true" type="java.lang.String" %>
<%@ attribute name="brand" required="true" type="java.lang.String" %>
<%@ attribute name="size" required="true" type="java.lang.String" %>
<%@ attribute name="gender" required="true" type="java.lang.String" %>
<%@ attribute name="imageId" required="false" type="java.lang.String" %>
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

<%
    final Object locationValue = pageContext.findAttribute("location");
    final String locationText;
    if (locationValue instanceof ar.edu.itba.paw.models.enums.Location) {
        locationText = ((ar.edu.itba.paw.models.enums.Location) locationValue).getDisplayName();
    } else {
        locationText = locationValue != null ? locationValue.toString() : "";
    }
    pageContext.setAttribute("locationText", locationText);
%>

<a class="${cardClass}" href="${resolvedHref}">
    <c:set var="imageSrc" value="${not empty imageId ? '/images/'.concat(imageId) : '/images/product-placeholder.jpg'}" />
    <div class="product-card__image-wrapper">
        <img
            class="product-card__image"
            src="${imageSrc}"
            alt="Imagen del producto: ${fn:escapeXml(title)}" />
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
                <c:out value="${locationText}" />
            </span>

            <paw:price amount="${price}" />
        </div>
    </div>
</a>
