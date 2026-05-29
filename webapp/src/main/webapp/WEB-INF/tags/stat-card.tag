<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"   uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ attribute name="label"       required="true" %>
<%@ attribute name="value"       required="true" %>
<%@ attribute name="icon"        required="false" %>
<%@ attribute name="hint"        required="false" %>
<%@ attribute name="explanation" required="false" %>
<%@ attribute name="numeric"     required="false" %>

<c:choose>
    <c:when test="${not empty explanation}">
        <div class="stat-card"
             tabindex="0"
             data-bs-toggle="tooltip"
             data-bs-placement="top"
             data-bs-trigger="hover focus"
             title="<c:out value='${explanation}'/>">
            <c:if test="${not empty icon}">
                <div class="stat-card__icon"><i class="bi ${icon}"></i></div>
            </c:if>
            <div class="stat-card__value text text-h3">
                <c:choose>
                    <c:when test="${numeric}"><fmt:formatNumber value="${value}" type="number"/></c:when>
                    <c:otherwise><c:out value="${value}"/></c:otherwise>
                </c:choose>
            </div>
            <div class="stat-card__label text text-meta"><c:out value="${label}"/></div>
            <c:if test="${not empty hint}">
                <div class="stat-card__hint text text-meta"><c:out value="${hint}"/></div>
            </c:if>
        </div>
    </c:when>
    <c:otherwise>
        <div class="stat-card">
            <c:if test="${not empty icon}">
                <div class="stat-card__icon"><i class="bi ${icon}"></i></div>
            </c:if>
            <div class="stat-card__value text text-h3">
                <c:choose>
                    <c:when test="${numeric}"><fmt:formatNumber value="${value}" type="number"/></c:when>
                    <c:otherwise><c:out value="${value}"/></c:otherwise>
                </c:choose>
            </div>
            <div class="stat-card__label text text-meta"><c:out value="${label}"/></div>
            <c:if test="${not empty hint}">
                <div class="stat-card__hint text text-meta"><c:out value="${hint}"/></div>
            </c:if>
        </div>
    </c:otherwise>
</c:choose>
