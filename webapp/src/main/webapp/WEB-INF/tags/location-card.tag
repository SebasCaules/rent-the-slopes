<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<spring:message code="location.viewCatalog" var="viewCatalogText"/>

<%@ attribute name="name" required="true" type="java.lang.String" %>
<%@ attribute name="imageUrl" required="true" type="java.lang.String" %>
<%@ attribute name="href" required="true" type="java.lang.String" %>
<%@ attribute name="productCount" required="false" type="java.lang.Integer" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="cardClass" value="location-card" />
<c:if test="${not empty cssClass}">
    <c:set var="cardClass" value="${cardClass} ${cssClass}" />
</c:if>

<div class="${cardClass}">
    <div class="location-card__image-wrapper">
        <img src="${imageUrl}"
             alt="${fn:escapeXml(name)}"
             class="location-card__image">
    </div>

    <div class="location-card__body">
        <h3 class="location-card__title">
            <c:out value="${name}" />
        </h3>

<%--        <p class="location-card__subtitle">--%>
<%--            <c:choose>--%>
<%--                <c:when test="${not empty productCount}">--%>
<%--                    <c:out value="${productCount}" /> productos disponibles--%>
<%--                </c:when>--%>
<%--                <c:otherwise>--%>
<%--                    Productos disponibles--%>
<%--                </c:otherwise>--%>
<%--            </c:choose>--%>
<%--        </p>--%>

        <div class="location-card__footer">
<%--            <a href="${href}" class="location-card__cta">--%>
<%--                Ver catálogo--%>
<%--            </a>--%>
            <paw:button text="${viewCatalogText}" variant="primary" size="sm" cssClass="location-card__cta" href="${href}"/>

        </div>
    </div>
</div>