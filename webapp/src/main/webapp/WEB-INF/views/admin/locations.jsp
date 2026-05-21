<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.locations.title"          var="pageTitle"/>
<spring:message code="admin.locations.subtitle"       var="pageSubtitle"/>
<spring:message code="admin.locations.pending.empty"  var="emptyTitle"/>
<spring:message code="admin.locations.action.approve" var="approveLabel"/>
<spring:message code="admin.locations.action.reject"  var="rejectLabel"/>
<spring:message code="admin.tab.users"                var="tabUsersLabel"/>
<spring:message code="admin.tab.products"             var="tabProductsLabel"/>
<spring:message code="admin.tab.locations"            var="tabLocationsLabel"/>
<spring:message code="admin.locations.create.title"   var="createTitle"/>
<spring:message code="admin.locations.create.name"    var="createNameLabel"/>
<spring:message code="admin.locations.create.region"  var="createRegionLabel"/>
<spring:message code="admin.locations.create.submit"  var="createSubmitLabel"/>
<spring:message code="admin.locations.column.slug"    var="columnSlugLabel"/>
<spring:message code="admin.locations.create.slug"    var="createSlugLabel"/>
<spring:message code="admin.locations.approve.slug"   var="approveSlugLabel"/>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css" />
    <link rel="stylesheet" href="${adminCssUrl}" />
    <title><c:out value="${pageTitle}"/> — Rent The Slopes</title>
</head>
<body class="page-bg">

<paw:navbar />

<c:if test="${not empty locationApproved}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.locations.flash.approved"/>
    </span>
</c:if>
<c:if test="${not empty locationRejected}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.locations.flash.rejected"/>
    </span>
</c:if>
<c:if test="${not empty locationCreated}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.locations.flash.created"/>
    </span>
</c:if>

<section class="section-secondary">
    <div class="container">

        <header class="admin-header">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${pageTitle}"/></paw:h1>
            <p class="admin-header__subtitle"><c:out value="${pageSubtitle}"/></p>
        </header>

        <c:url var="usersTabUrl"     value="/admin/users"/>
        <c:url var="productsTabUrl"  value="/admin/products"/>
        <c:url var="locationsTabUrl" value="/admin/locations"/>
        <nav class="admin-tabs" aria-label="Admin sections">
            <a class="admin-tabs__link" href="${usersTabUrl}">
                <i class="bi bi-people" aria-hidden="true"></i>
                <span><c:out value="${tabUsersLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${productsTabUrl}">
                <i class="bi bi-box-seam" aria-hidden="true"></i>
                <span><c:out value="${tabProductsLabel}"/></span>
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${locationsTabUrl}">
                <i class="bi bi-geo-alt" aria-hidden="true"></i>
                <span><c:out value="${tabLocationsLabel}"/></span>
            </a>
        </nav>

        <%-- Pending location requests --%>
        <c:choose>
            <c:when test="${empty pendingLocations}">
                <div class="admin-empty">
                    <div class="admin-empty__icon" aria-hidden="true">
                        <i class="bi bi-geo-alt"></i>
                    </div>
                    <paw:h3 cssClass="admin-empty__title"><c:out value="${emptyTitle}"/></paw:h3>
                </div>
            </c:when>
            <c:otherwise>
                <div class="admin-table-wrap">
                    <table class="admin-table">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-id"><spring:message code="admin.locations.column.id"/></th>
                            <th><spring:message code="admin.locations.column.name"/></th>
                            <th><spring:message code="admin.locations.column.region"/></th>
                            <th><spring:message code="admin.locations.column.requester"/></th>
                            <th class="admin-table__cell-actions"><spring:message code="admin.locations.column.actions"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="loc" items="${pendingLocations}">
                            <tr>
                                <td class="admin-table__cell-id"><c:out value="${loc.id}"/></td>
                                <td><c:out value="${loc.name}"/></td>
                                <td><c:out value="${loc.countryRegion}"/></td>
                                <td>
                                    <c:choose>
                                        <c:when test="${not empty loc.requester}">
                                            <c:out value="${loc.requester.name}"/> <c:out value="${loc.requester.surname}"/>
                                        </c:when>
                                        <c:otherwise>—</c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-actions">
                                    <c:url var="approveUrl" value="/admin/locations/${loc.id}/approve"/>
                                    <form method="post" action="${approveUrl}" class="d-inline-flex gap-1 align-items-start flex-wrap">
                                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                        <div>
                                            <input type="text" name="slug" class="form-control form-control-sm"
                                                   placeholder="${approveSlugLabel}" maxlength="50"
                                                   value="${approveErrorLocationId == loc.id ? approveLocationForm.slug : ''}"/>
                                            <c:if test="${approveErrorLocationId == loc.id}">
                                                <p class="formError"><spring:message code="location.slug.invalid"/></p>
                                            </c:if>
                                        </div>
                                        <button type="submit" class="btn btn-sm btn-success">
                                            <c:out value="${approveLabel}"/>
                                        </button>
                                    </form>
                                    <c:url var="rejectUrl" value="/admin/locations/${loc.id}/reject"/>
                                    <form method="post" action="${rejectUrl}" class="d-inline ms-1">
                                        <input type="hidden" name="${_csrf.parameterName}" value="${_csrf.token}"/>
                                        <button type="submit" class="btn btn-sm btn-outline-danger">
                                            <c:out value="${rejectLabel}"/>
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

        <%-- Admin direct create --%>
        <div class="admin-invite-panel mt-5">
            <div class="mb-2">
                <strong><c:out value="${createTitle}"/></strong>
            </div>
            <c:url var="createUrl" value="/admin/locations/create"/>
            <form:form modelAttribute="createLocationForm" action="${createUrl}" method="post"
                       cssClass="d-flex gap-2 flex-wrap align-items-start">
                <div>
                    <label for="createName"><c:out value="${createNameLabel}"/></label>
                    <form:input path="name" id="createName" cssClass="form-control form-control-sm"
                                maxlength="100"/>
                    <form:errors path="name" cssClass="formError" element="p"/>
                </div>
                <div>
                    <label for="createRegion"><c:out value="${createRegionLabel}"/></label>
                    <form:input path="countryRegion" id="createRegion" cssClass="form-control form-control-sm"
                                maxlength="100"/>
                    <form:errors path="countryRegion" cssClass="formError" element="p"/>
                </div>
                <div>
                    <label for="createSlug"><c:out value="${createSlugLabel}"/></label>
                    <form:input path="slug" id="createSlug" cssClass="form-control form-control-sm"
                                maxlength="50"/>
                    <form:errors path="slug" cssClass="formError" element="p"/>
                </div>
                <div class="align-self-end">
                    <button type="submit" class="btn btn-primary btn-sm">
                        <c:out value="${createSubmitLabel}"/>
                    </button>
                </div>
            </form:form>
        </div>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
