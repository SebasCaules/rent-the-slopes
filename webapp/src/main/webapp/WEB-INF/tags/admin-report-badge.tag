<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%--
    Status badge for product Report entities (PENDING / RESOLVED / REJECTED).
    Centralises the status → modifier mapping that was duplicated across
    admin/reports.jsp, admin/reports-by-product.jsp, admin/report-detail.jsp,
    my-listings/product-reports.jsp and admin-reports-list-modal.tag.

    Attributes:
      status   — string, the report status (PENDING / RESOLVED / REJECTED / other).
      size     — optional: "lg" applies the admin-report-badge--lg modifier.
      cssClass — optional extra class.
--%>

<%@ attribute name="status"   required="true"  type="java.lang.String" %>
<%@ attribute name="size"     required="false" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="statusModifier" value="admin-report-badge--rejected" />
<c:if test="${status == 'PENDING'}">
    <c:set var="statusModifier" value="admin-report-badge--pending" />
</c:if>
<c:if test="${status == 'RESOLVED'}">
    <c:set var="statusModifier" value="admin-report-badge--resolved" />
</c:if>

<c:set var="badgeClasses" value="admin-report-badge ${statusModifier}" />
<c:if test="${size eq 'lg'}">
    <c:set var="badgeClasses" value="${badgeClasses} admin-report-badge--lg" />
</c:if>
<c:if test="${not empty cssClass}">
    <c:set var="badgeClasses" value="${badgeClasses} ${cssClass}" />
</c:if>

<spring:message code="report.status.${status}" var="reportStatusLabel" />
<span class="${badgeClasses}">
    <c:out value="${reportStatusLabel}" />
</span>
