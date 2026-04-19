<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="status" required="true" type="ar.edu.itba.paw.models.enums.RentStatus" %>

<%-- Lógica para el color del Badge según el Status --%>
<c:set var="badgeBgColor" value="#6c757d" /> <%-- gris por defecto --%>
<c:set var="badgeTextColor" value="#ffffff" />
<c:choose>
    <c:when test="${status.name() == 'PENDING'}">
        <c:set var="badgeBgColor" value="#ffc107" /> <%-- amarillo --%>
        <c:set var="badgeTextColor" value="#000000" />
    </c:when>
    <c:when test="${status.name() == 'APPROVED'}">
        <c:set var="badgeBgColor" value="#198754" /> <%-- verde --%>
    </c:when>
    <c:when test="${status.name() == 'REJECTED' || status.name() == 'CANCELLED'}">
        <c:set var="badgeBgColor" value="#dc3545" /> <%-- rojo --%>
    </c:when>
</c:choose>

<div style="position: absolute; top: 12px; left: 12px; z-index: 10; transform: scale(1.3); transform-origin: top left;">
    <span class="badge product-badge" style="background-color: ${badgeBgColor}; color: ${badgeTextColor} !important;">
        <c:out value="${status}" />
    </span>
</div>

