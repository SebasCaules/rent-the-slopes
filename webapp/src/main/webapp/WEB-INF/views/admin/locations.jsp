<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form"   uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.locations.title"          var="pageTitle"/>
<spring:message code="admin.locations.subtitle"       var="pageSubtitle"/>
<spring:message code="admin.locations.pending.empty"  var="emptyTitle"/>
<spring:message code="admin.locations.action.approve" var="approveLabel"/>
<spring:message code="admin.locations.action.reject"  var="rejectLabel"/>
<spring:message code="admin.locations.create.title"   var="createTitle"/>
<spring:message code="admin.locations.create.name"    var="createNameLabel"/>
<spring:message code="admin.locations.create.region"  var="createRegionLabel"/>
<spring:message code="admin.locations.create.submit"  var="createSubmitLabel"/>
<spring:message code="admin.locations.column.slug"    var="columnSlugLabel"/>
<spring:message code="admin.locations.create.slug"    var="createSlugLabel"/><spring:message code="admin.locations.pending.title"  var="pendingSectionTitle"/>
<spring:message code="admin.locations.active.title"   var="activeSectionTitle"/>
<spring:message code="admin.locations.active.empty"   var="activeEmptyTitle"/>
<spring:message code="admin.locations.pending.subtitle" var="pendingSectionSubtitle"/>
<spring:message code="admin.locations.active.subtitle"  var="activeSectionSubtitle"/>
<spring:message code="admin.locations.create.subtitle"  var="createSectionSubtitle"/>
<spring:message code="admin.locations.count.aria"       var="countAria"/>
<spring:message code="admin.locations.tile.slugLabel"   var="tileSlugLabel"/>
<spring:message code="admin.locations.create.city.placeholder"   var="createNamePlaceholder"/>
<spring:message code="admin.locations.create.region.placeholder" var="createRegionPlaceholder"/>
<spring:message code="admin.locations.create.slug.placeholder"   var="createSlugPlaceholder"/>
<spring:message code="admin.locations.approve.slug.placeholder"  var="approveSlugPlaceholder"/>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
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

        <paw:page-header
                title="${pageTitle}"
                subtitle="${pageSubtitle}"
                cssClass="admin-header"/>

        <paw:admin-tabs active="locations"/>

        <%-- ============ Pending location requests ============ --%>
        <c:set var="pendingCount" value="${empty pendingLocations ? 0 : fn:length(pendingLocations)}"/>
        <section class="admin-panel" aria-labelledby="adminLocationsPendingTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-hourglass-split"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminLocationsPendingTitle" class="admin-panel__title">
                            <c:out value="${pendingSectionTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${pendingSectionSubtitle}"/></p>
                    </div>
                </div>
                <span class="admin-panel__count<c:if test="${not empty pendingLocations}"> admin-panel__count--accent</c:if>"
                      aria-label="${countAria}">
                    <c:choose>
                        <c:when test="${empty pendingLocations}">0</c:when>
                        <c:otherwise><c:out value="${fn:length(pendingLocations)}"/></c:otherwise>
                    </c:choose>
                </span>
            </header>
            <div class="admin-panel__body">
                <c:choose>
                    <c:when test="${empty pendingLocations}">
                        <div class="admin-empty admin-empty--inline">
                            <div class="admin-empty__icon" aria-hidden="true">
                                <i class="bi bi-check2-circle"></i>
                            </div>
                            <paw:h3 cssClass="admin-empty__title" text="${emptyTitle}"/>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="admin-table-wrap">
                            <table class="admin-table">
                                <thead>
                                <tr>
                                    <th><spring:message code="admin.locations.column.name"/></th>
                                    <th><spring:message code="admin.locations.column.region"/></th>
                                    <th><spring:message code="admin.locations.column.requester"/></th>
                                    <th class="admin-table__cell-actions"><spring:message code="admin.locations.column.actions"/></th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="loc" items="${pendingLocations}">
                                    <tr>
                                        <td><strong><c:out value="${loc.name}"/></strong></td>
                                        <td><c:out value="${loc.countryRegion}"/></td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${not empty loc.requester}">
                                                    <c:out value="${loc.requester.name}"/> <c:out value="${loc.requester.surname}"/>
                                                </c:when>
                                                <c:otherwise><span class="text-muted">—</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="admin-table__cell-actions">
                                            <div class="admin-pending-review">
                                                <c:url var="approveUrl" value="/admin/locations/${loc.id}/approve"/>
                                                <form:form modelAttribute="approveLocationForm" action="${approveUrl}" method="post"
                                                           cssClass="admin-pending-review__form" novalidate="novalidate">
                                                    <c:set var="slugValue" value="${approveErrorLocationId == loc.id ? approveLocationForm.slug : ''}"/>
                                                    <div class="admin-pending-review__slug-row">
                                                        <label class="admin-pending-review__slug-wrap" for="approveSlug-${loc.id}">
                                                            <span class="admin-pending-review__slug-prefix" aria-hidden="true">
                                                                <i class="bi bi-link-45deg"></i>
                                                            </span>
                                                            <input type="text" name="slug"
                                                                   id="approveSlug-${loc.id}"
                                                                   class="form-control form-control-sm admin-pending-review__slug-input"
                                                                   placeholder="<c:out value='${approveSlugPlaceholder}'/>" maxlength="50"
                                                                   autocomplete="off"
                                                                   spellcheck="false"
                                                                   value="<c:out value='${slugValue}'/>"/>
                                                        </label>
                                                        <paw:button type="submit" variant="success-soft" size="sm"
                                                                    text="${approveLabel}"
                                                                    iconClass="bi-check2"
                                                                    cssClass="admin-pending-review__btn admin-pending-review__btn--approve"/>
                                                    </div>
                                                    <c:if test="${approveErrorLocationId == loc.id}">
                                                        <form:errors path="slug" cssClass="admin-pending-review__error" element="p"/>
                                                    </c:if>
                                                </form:form>
                                                <c:url var="rejectUrl" value="/admin/locations/${loc.id}/reject"/>
                                                <form:form modelAttribute="approveLocationForm" action="${rejectUrl}" method="post"
                                                           cssClass="admin-pending-review__reject-form" novalidate="novalidate">
                                                    <paw:button type="submit" variant="danger-soft" size="sm"
                                                                text="${rejectLabel}"
                                                                iconClass="bi-x-lg"
                                                                cssClass="admin-pending-review__btn admin-pending-review__btn--reject"/>
                                                </form:form>
                                            </div>
                                        </td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </section>

        <%-- ============ Active locations ============ --%>
        <section class="admin-panel" aria-labelledby="adminLocationsActiveTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-geo-alt-fill"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminLocationsActiveTitle" class="admin-panel__title">
                            <c:out value="${activeSectionTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${activeSectionSubtitle}"/></p>
                    </div>
                </div>
                <span class="admin-panel__count" aria-label="${countAria}">
                    <c:choose>
                        <c:when test="${empty activeLocations}">0</c:when>
                        <c:otherwise><c:out value="${fn:length(activeLocations)}"/></c:otherwise>
                    </c:choose>
                </span>
            </header>
            <div class="admin-panel__body">
                <c:choose>
                    <c:when test="${empty activeLocations}">
                        <div class="admin-empty admin-empty--inline">
                            <div class="admin-empty__icon" aria-hidden="true">
                                <i class="bi bi-geo-alt"></i>
                            </div>
                            <paw:h3 cssClass="admin-empty__title" text="${activeEmptyTitle}"/>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <ul class="admin-locations-grid" role="list">
                            <c:forEach var="loc" items="${activeLocations}">
                                <li class="admin-location-tile">
                                    <span class="admin-location-tile__pin" aria-hidden="true">
                                        <i class="bi bi-geo-alt-fill"></i>
                                    </span>
                                    <div class="admin-location-tile__body">
                                        <p class="admin-location-tile__name"><c:out value="${loc.name}"/></p>
                                        <p class="admin-location-tile__region"><c:out value="${loc.countryRegion}"/></p>
                                        <c:set var="slugTitle" value="${tileSlugLabel}: ${loc.slug}"/>
                                        <span class="admin-location-tile__slug" title="<c:out value='${slugTitle}'/>">
                                            <i class="bi bi-link-45deg admin-location-tile__slug-icon" aria-hidden="true"></i>
                                            <c:out value="${loc.slug}"/>
                                        </span>
                                    </div>
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </div>
        </section>

        <%-- ============ Admin direct create ============ --%>
        <section class="admin-panel admin-create-panel" aria-labelledby="adminLocationsCreateTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-plus-circle"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminLocationsCreateTitle" class="admin-panel__title">
                            <c:out value="${createTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${createSectionSubtitle}"/></p>
                    </div>
                </div>
            </header>
            <div class="admin-panel__body admin-panel__body--padded">
                <c:url var="createUrl" value="/admin/locations/create"/>
                <form:form modelAttribute="createLocationForm" action="${createUrl}" method="post"
                           cssClass="admin-create-panel__grid" novalidate="novalidate">
                    <div class="admin-create-panel__field">
                        <label for="createName" class="admin-create-panel__label">
                            <c:out value="${createNameLabel}"/>
                        </label>
                        <div class="publish-field__char-wrap" data-char-wrap="">
                            <form:input path="cityName" id="createName" cssClass="form-control form-control-sm"
                                        maxlength="100" autocomplete="off" data-char-input="true"/>
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>100</span>
                            </span>
                        </div>
                        <form:errors path="cityName" cssClass="formError" element="p"/>
                    </div>
                    <div class="admin-create-panel__field">
                        <label for="createRegion" class="admin-create-panel__label">
                            <c:out value="${createRegionLabel}"/>
                        </label>
                        <div class="publish-field__char-wrap" data-char-wrap="">
                            <form:input path="countryRegion" id="createRegion" cssClass="form-control form-control-sm"
                                        maxlength="100" data-char-input="true"/>
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>100</span>
                            </span>
                        </div>
                        <form:errors path="countryRegion" cssClass="formError" element="p"/>
                    </div>
                    <div class="admin-create-panel__field">
                        <label for="createSlug" class="admin-create-panel__label">
                            <c:out value="${createSlugLabel}"/>
                        </label>
                        <div class="publish-field__char-wrap" data-char-wrap="">
                            <form:input path="slug" id="createSlug" cssClass="form-control form-control-sm"
                                        maxlength="50" data-char-input="true"/>
                            <span class="publish-field__char-count" data-char-count aria-live="polite">
                                <span data-char-current>0</span>/<span data-char-max>50</span>
                            </span>
                        </div>
                        <form:errors path="slug" cssClass="formError" element="p"/>
                    </div>
                    <paw:text-input id="createName" path="cityName" label="${createNameLabel}"
                                    placeholder="${createNamePlaceholder}" maxlength="${100}"
                                    cssClass="admin-create-panel__field"/>
                    <paw:text-input id="createRegion" path="countryRegion" label="${createRegionLabel}"
                                    placeholder="${createRegionPlaceholder}" maxlength="${100}"
                                    cssClass="admin-create-panel__field"/>
                    <paw:text-input id="createSlug" path="slug" label="${createSlugLabel}"
                                    placeholder="${createSlugPlaceholder}" maxlength="${50}"
                                    cssClass="admin-create-panel__field"/>
                    <div class="admin-create-panel__submit">
                        <paw:button type="submit" variant="primary" size="md" text="${createSubmitLabel}"/>
                    </div>
                </form:form>
            </div>
        </section>

    </div>
</section>

<paw:footer></paw:footer>
</body>
</html>
