<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><spring:message code="product.pauses.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">

        <spring:message code="product.pauses.title"       var="pageTitle"/>
        <spring:message code="product.pauses.create"      var="createLabel"/>
        <spring:message code="product.pauses.delete"      var="deleteLabel"/>
        <spring:message code="product.pauses.from"        var="fromLabel"/>
        <spring:message code="product.pauses.to"          var="toLabel"/>
        <spring:message code="product.pauses.empty"       var="emptyLabel"/>
        <spring:message code="product.pauses.form.range"  var="pauseRangeLabel"/>
        <spring:message code="availability.title"         var="availabilityTitle"/>

        <c:choose>
            <c:when test="${fromAvailability}">
                <c:set var="backLabel" value="${availabilityTitle}"/>
                <c:url var="backUrl" value="/products/${product.id}/availability"/>
            </c:when>
            <c:otherwise>
                <c:set var="backLabel" value="${product.title}"/>
                <c:url var="backUrl" value="/products/${product.id}"/>
            </c:otherwise>
        </c:choose>

        <div class="mb-3">
            <a href="${backUrl}" class="btn btn-custom btn-outline-custom btn-sm-custom">
                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                <c:out value="${backLabel}"/>
            </a>
        </div>
        <div class="mb-4">
            <paw:h1 text="${pageTitle}"/>
        </div>

        <%-- List of existing pauses --%>
        <div class="surface-card rounded-3 shadow-sm p-4 mb-4">
            <c:choose>
                <c:when test="${empty pauses}">
                    <paw:p text="${emptyLabel}" cssClass="text-muted mb-0"/>
                </c:when>
                <c:otherwise>
                    <div class="table-responsive">
                        <table class="table table-hover align-middle mb-0">
                            <thead>
                                <tr>
                                    <th><c:out value="${fromLabel}"/></th>
                                    <th><c:out value="${toLabel}"/></th>
                                    <th></th>
                                </tr>
                            </thead>
                            <tbody>
                                <c:forEach var="pause" items="${pauses}">
                                    <tr>
                                        <td><c:out value="${pause.blockFrom}"/></td>
                                        <td><c:out value="${pause.blockTo}"/></td>
                                        <td class="text-end">
                                            <c:url var="deleteUrl" value="/products/${product.id}/pauses/${pause.id}/delete"/>
                                            <form method="post" action="${deleteUrl}" class="d-inline">
                                                <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                                <c:if test="${fromAvailability}">
                                                    <input type="hidden" name="from" value="availability"/>
                                                </c:if>
                                                <paw:button text="${deleteLabel}" type="submit" variant="danger-soft" size="sm"/>
                                            </form>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>

        <%-- Create new pause form --%>
        <div class="surface-card rounded-3 shadow-sm p-4">
            <paw:h2 text="${createLabel}"/>
            <c:url var="formAction" value="/products/${product.id}/pauses"/>
            <c:if test="${fromAvailability}">
                <c:set var="formAction" value="${formAction}?from=availability"/>
            </c:if>
            <form:form modelAttribute="pauseForm" action="${formAction}" method="post">
                <paw:calendar
                    id="pauseDateRange"
                    label="${pauseRangeLabel}"
                    startName="pauseFrom"
                    endName="pauseTo"
                    startValue="${pauseForm.pauseFrom}"
                    endValue="${pauseForm.pauseTo}"
                    blockedRanges="${pausesJson}"
                    rentedRangesJson="${rentedRangesJson}"
                    cssClass="mb-3"/>
                <form:errors path="pauseTo" cssClass="invalid-feedback d-block" element="div"/>
                <paw:button text="${createLabel}" type="submit" variant="primary"/>
            </form:form>
        </div>

    </div>
</section>

<paw:footer />

</body>
</html>
