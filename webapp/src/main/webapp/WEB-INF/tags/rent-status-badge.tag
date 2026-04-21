<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="status" required="true" type="ar.edu.itba.paw.models.enums.RentStatus" %>

<c:set var="badgeModifier" value="default" />
<c:set var="badgeKey" value="rent.status.badge.pending" />
<c:choose>
    <c:when test="${status.name() == 'PENDING'}">
        <c:set var="badgeModifier" value="pending" />
        <c:set var="badgeKey" value="rent.status.badge.pending" />
    </c:when>
    <c:when test="${status.name() == 'APPROVED'}">
        <c:set var="badgeModifier" value="approved" />
        <c:set var="badgeKey" value="rent.status.badge.approved" />
    </c:when>
    <c:when test="${status.name() == 'REJECTED'}">
        <c:set var="badgeModifier" value="rejected" />
        <c:set var="badgeKey" value="rent.status.badge.rejected" />
    </c:when>
    <c:when test="${status.name() == 'CANCELLED'}">
        <c:set var="badgeModifier" value="cancelled" />
        <c:set var="badgeKey" value="rent.status.badge.cancelled" />
    </c:when>
</c:choose>

<spring:message code="${badgeKey}" var="badgeLabel" />

<div style="position: absolute; top: 12px; left: 12px; z-index: 10;">
    <span class="badge product-badge product-badge--${badgeModifier}">
        <c:out value="${badgeLabel}" />
    </span>
</div>
