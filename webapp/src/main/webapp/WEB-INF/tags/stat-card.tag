<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="value" required="true" %>
<%@ attribute name="icon"  required="false" %>
<%@ attribute name="hint"  required="false" %>

<div class="stat-card">
    <c:if test="${not empty icon}">
        <div class="stat-card__icon"><i class="bi ${icon}"></i></div>
    </c:if>
    <div class="stat-card__value"><c:out value="${value}"/></div>
    <div class="stat-card__label"><c:out value="${label}"/></div>
    <c:if test="${not empty hint}">
        <div class="stat-card__hint"><c:out value="${hint}"/></div>
    </c:if>
</div>
