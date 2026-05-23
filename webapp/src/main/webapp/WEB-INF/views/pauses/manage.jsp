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
        <spring:message code="product.pauses.form.pauseFrom" var="pauseFromLabel"/>
        <spring:message code="product.pauses.form.pauseTo"   var="pauseToLabel"/>
        <spring:message code="product.detail.owner.edit"  var="backToProductLabel"/>

        <div class="d-flex align-items-center gap-3 mb-4">
            <c:url var="productUrl" value="/products/${product.id}"/>
            <a href="${productUrl}" class="btn btn-custom btn-outline-custom btn-sm-custom">
                <i class="bi bi-arrow-left" aria-hidden="true"></i>
                <c:out value="${product.title}"/>
            </a>
            <paw:h1 text="${pageTitle}"/>
        </div>

        <%-- List of existing pauses --%>
        <div class="surface-card rounded-3 shadow-sm p-4 mb-4">
            <c:choose>
                <c:when test="${empty pauses}">
                    <p class="text-muted mb-0"><c:out value="${emptyLabel}"/></p>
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
                                                <button type="submit"
                                                        class="btn btn-custom btn-danger-soft-custom btn-sm-custom">
                                                    <c:out value="${deleteLabel}"/>
                                                </button>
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
            <form:form modelAttribute="pauseForm" action="${formAction}" method="post">
                <div class="row g-3">
                    <div class="col-12 col-md-5">
                        <label for="pauseFrom" class="form-label">
                            <c:out value="${pauseFromLabel}"/>
                        </label>
                        <form:input path="pauseFrom" type="date" id="pauseFrom"
                                    cssClass="form-control"
                                    cssErrorClass="form-control is-invalid"/>
                        <form:errors path="pauseFrom" cssClass="invalid-feedback" element="div"/>
                    </div>
                    <div class="col-12 col-md-5">
                        <label for="pauseTo" class="form-label">
                            <c:out value="${pauseToLabel}"/>
                        </label>
                        <form:input path="pauseTo" type="date" id="pauseTo"
                                    cssClass="form-control"
                                    cssErrorClass="form-control is-invalid"/>
                        <form:errors path="pauseTo" cssClass="invalid-feedback" element="div"/>
                    </div>
                    <div class="col-12 col-md-2 d-flex align-items-end">
                        <paw:button text="${createLabel}" type="submit" variant="primary" cssClass="w-100"/>
                    </div>
                </div>
            </form:form>
        </div>

    </div>
</section>

<paw:footer />

</body>
</html>
