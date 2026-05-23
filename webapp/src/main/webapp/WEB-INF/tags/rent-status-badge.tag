<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="status" required="true" type="ar.edu.itba.paw.models.enums.RentStatus" %>

<c:set var="badgeModifier" value="pending" />
<c:set var="badgeKey"      value="rent.status.badge.pending" />
<c:set var="badgeIcon"     value="bi-hourglass-split" />
<c:choose>
    <c:when test="${status.name() == 'PENDING'}">
        <c:set var="badgeModifier" value="pending" />
        <c:set var="badgeKey"      value="rent.status.badge.pending" />
        <c:set var="badgeIcon"     value="bi-hourglass-split" />
    </c:when>
    <c:when test="${status.name() == 'APPROVED'}">
        <c:set var="badgeModifier" value="approved" />
        <c:set var="badgeKey"      value="rent.status.badge.approved" />
        <c:set var="badgeIcon"     value="bi-check-circle" />
    </c:when>
    <c:when test="${status.name() == 'PAYMENT_PENDING'}">
        <c:set var="badgeModifier" value="payment-pending" />
        <c:set var="badgeKey"      value="rent.status.badge.payment-pending" />
        <c:set var="badgeIcon"     value="bi-credit-card" />
    </c:when>
    <c:when test="${status.name() == 'PAYMENT_ACCEPTED'}">
        <c:set var="badgeModifier" value="payment-accepted" />
        <c:set var="badgeKey"      value="rent.status.badge.payment-accepted" />
        <c:set var="badgeIcon"     value="bi-check-circle-fill" />
    </c:when>
    <c:when test="${status.name() == 'PAYMENT_CANCELLED'}">
        <c:set var="badgeModifier" value="payment-cancelled" />
        <c:set var="badgeKey"      value="rent.status.badge.payment-cancelled" />
        <c:set var="badgeIcon"     value="bi-x-circle" />
    </c:when>
    <c:when test="${status.name() == 'PAYMENT_EXPIRED'}">
        <c:set var="badgeModifier" value="payment-expired" />
        <c:set var="badgeKey"      value="rent.status.badge.payment-expired" />
        <c:set var="badgeIcon"     value="bi-clock-history" />
    </c:when>
    <c:when test="${status.name() == 'PAYMENT_ACCEPTANCE_EXPIRED'}">
        <c:set var="badgeModifier" value="payment-expired" />
        <c:set var="badgeKey"      value="rent.status.badge.payment-acceptance-expired" />
        <c:set var="badgeIcon"     value="bi-clock-history" />
    </c:when>
    <c:when test="${status.name() == 'REJECTED'}">
        <c:set var="badgeModifier" value="rejected" />
        <c:set var="badgeKey"      value="rent.status.badge.rejected" />
        <c:set var="badgeIcon"     value="bi-x-circle-fill" />
    </c:when>
    <c:when test="${status.name() == 'CANCELLED'}">
        <c:set var="badgeModifier" value="cancelled" />
        <c:set var="badgeKey"      value="rent.status.badge.cancelled" />
        <c:set var="badgeIcon"     value="bi-slash-circle" />
    </c:when>
    <c:when test="${status.name() == 'EXPIRED'}">
        <c:set var="badgeModifier" value="expired" />
        <c:set var="badgeKey"      value="rent.status.badge.expired" />
        <c:set var="badgeIcon"     value="bi-clock-history" />
    </c:when>
    <c:when test="${status.name() == 'RETURN_PENDING'}">
        <c:set var="badgeModifier" value="return-pending" />
        <c:set var="badgeKey"      value="rent.status.badge.return-pending" />
        <c:set var="badgeIcon"     value="bi-box-arrow-in-left" />
    </c:when>
    <c:when test="${status.name() == 'RETURNED'}">
        <c:set var="badgeModifier" value="returned" />
        <c:set var="badgeKey"      value="rent.status.badge.returned" />
        <c:set var="badgeIcon"     value="bi-check2-all" />
    </c:when>
    <c:when test="${status.name() == 'RETURN_LATE'}">
        <c:set var="badgeModifier" value="return-late" />
        <c:set var="badgeKey"      value="rent.status.badge.return-late" />
        <c:set var="badgeIcon"     value="bi-exclamation-triangle" />
    </c:when>
</c:choose>

<spring:message code="${badgeKey}" var="badgeLabel" />

<div class="rent-status-badge-anchor">
    <span class="badge rent-badge rent-badge--${badgeModifier}">
        <i class="bi ${badgeIcon}" aria-hidden="true"></i>
        <c:out value="${badgeLabel}" />
    </span>
</div>
