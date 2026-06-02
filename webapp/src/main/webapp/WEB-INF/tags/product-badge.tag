<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ attribute name="text" required="true" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>
<%@ attribute name="iconClass" required="false" type="java.lang.String" %>

<c:set var="badgeClass" value="badge product-badge" />
<c:if test="${not empty cssClass}">
    <c:set var="badgeClass" value="${badgeClass} ${cssClass}" />
</c:if>

<span class="${badgeClass}">
    <c:if test="${not empty iconClass}">
        <i class="bi ${iconClass} product-badge__icon" aria-hidden="true"></i>
    </c:if>
    <c:out value="${text}" />
</span>
