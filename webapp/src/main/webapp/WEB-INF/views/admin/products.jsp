<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="admin.products.title"          var="pageTitle"/>
<spring:message code="admin.products.subtitle"       var="pageSubtitle"/>
<spring:message code="admin.products.empty"             var="emptyLabel"/>
<spring:message code="admin.products.empty.title"       var="emptyTitle"/>
<spring:message code="admin.products.empty.description" var="emptyDescription"/>
<spring:message code="admin.products.action.pause"   var="pauseLabel"/>
<spring:message code="admin.products.action.delete"  var="deleteLabel"/>
<spring:message code="admin.products.action.resume"  var="resumeLabel"/>
<spring:message code="admin.tab.users"               var="tabUsersLabel"/>
<spring:message code="admin.tab.products"            var="tabProductsLabel"/>
<spring:message code="admin.tab.reports"             var="tabReportsLabel"/>
<spring:message code="admin.tab.actions"             var="tabActionsLabel"/>
<spring:message code="admin.tab.locations"           var="tabLocationsLabel"/>
<spring:message code="admin.tabs.notification.reports"   var="adminTabDotAriaReports"/>
<spring:message code="admin.tabs.notification.locations" var="adminTabDotAriaLocations"/>
<spring:message code="admin.products.pause.confirm.title"   var="adminPauseConfirmTitle"/>
<spring:message code="admin.products.pause.confirm.body"    var="adminPauseConfirmBody"/>
<spring:message code="admin.products.pause.confirm.confirm" var="adminPauseConfirmText"/>
<spring:message code="admin.products.pause.confirm.cancel"  var="adminPauseCancelText"/>
<spring:message code="admin.products.delete.confirm.title"   var="adminDeleteConfirmTitle"/>
<spring:message code="admin.products.delete.confirm.body"    var="adminDeleteConfirmBody"/>
<spring:message code="admin.products.delete.confirm.confirm" var="adminDeleteConfirmText"/>
<spring:message code="admin.products.delete.confirm.cancel"  var="adminDeleteCancelText"/>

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

<c:if test="${not empty adminProductDeletedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.products.flash.deleted" arguments="${adminProductDeletedId}"/>
    </span>
</c:if>
<c:if test="${not empty adminProductPausedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.products.flash.paused" arguments="${adminProductPausedId}"/>
    </span>
</c:if>
<c:if test="${not empty adminProductResumedId}">
    <span class="d-none rts-flash" data-type="success">
        <spring:message code="admin.products.flash.resumed" arguments="${adminProductResumedId}"/>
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
        <c:url var="reportsTabUrl"   value="/admin/reports"/>
        <c:url var="actionsTabUrl"   value="/admin/actions"/>
        <c:url var="locationsTabUrl" value="/admin/locations"/>
        <nav class="admin-tabs" aria-label="Admin sections">
            <a class="admin-tabs__link" href="${usersTabUrl}">
                <i class="bi bi-people" aria-hidden="true"></i>
                <span><c:out value="${tabUsersLabel}"/></span>
            </a>
            <a class="admin-tabs__link admin-tabs__link--active" href="${productsTabUrl}">
                <i class="bi bi-box-seam" aria-hidden="true"></i>
                <span><c:out value="${tabProductsLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${reportsTabUrl}">
                <i class="bi bi-flag" aria-hidden="true"></i>
                <span><c:out value="${tabReportsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminReportsPending}"
                                      ariaLabel="${adminTabDotAriaReports}"
                                      variant="tab" />
            </a>
            <a class="admin-tabs__link" href="${actionsTabUrl}">
                <i class="bi bi-clock-history" aria-hidden="true"></i>
                <span><c:out value="${tabActionsLabel}"/></span>
            </a>
            <a class="admin-tabs__link" href="${locationsTabUrl}">
                <i class="bi bi-geo-alt" aria-hidden="true"></i>
                <span><c:out value="${tabLocationsLabel}"/></span>
                <paw:notification-dot show="${navbarCounters.adminLocationsPending}"
                                      ariaLabel="${adminTabDotAriaLocations}"
                                      variant="tab" />
            </a>
        </nav>

        <c:choose>
            <c:when test="${empty productsPage.content}">
                <div class="admin-empty">
                    <div class="admin-empty__icon" aria-hidden="true">
                        <i class="bi bi-box-seam"></i>
                    </div>
                    <paw:h3 cssClass="admin-empty__title"><c:out value="${emptyTitle}"/></paw:h3>
                    <p class="admin-empty__description"><c:out value="${emptyDescription}"/></p>
                </div>
            </c:when>
            <c:otherwise>
                <div class="admin-table-wrap">
                    <table class="admin-table">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-thumb-col" aria-label="thumb">&nbsp;</th>
                            <th class="admin-table__cell-id"><spring:message code="admin.products.column.id"/></th>
                            <th><spring:message code="admin.products.column.title"/></th>
                            <th><spring:message code="admin.products.column.provider"/></th>
                            <th><spring:message code="admin.products.column.status"/></th>
                            <th class="admin-table__cell-actions"><spring:message code="admin.products.column.actions"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="p" items="${productsPage.content}">
                            <c:set var="provider" value="${providersById[p.providerId]}"/>
                            <c:set var="firstImageId" value="${not empty p.images ? p.images[0].id : null}"/>
                            <c:url var="detailUrl" value="/products/${p.id}"/>
                            <tr class="admin-table__row--clickable">
                                <td class="admin-table__cell-thumb-col">
                                    <a href="${detailUrl}" class="admin-table__thumb-link" aria-label="<c:out value='${p.title}'/>">
                                        <c:choose>
                                            <c:when test="${not empty firstImageId}">
                                                <c:url var="thumbUrl" value="/images/${firstImageId}"/>
                                                <img src="${thumbUrl}" alt="" class="admin-product-thumb"/>
                                            </c:when>
                                            <c:otherwise>
                                                <span class="admin-product-thumb admin-product-thumb--placeholder" aria-hidden="true">
                                                    <i class="bi bi-image"></i>
                                                </span>
                                            </c:otherwise>
                                        </c:choose>
                                    </a>
                                </td>
                                <td class="admin-table__cell-id">#<c:out value="${p.id}"/></td>
                                <td class="admin-table__cell-title">
                                    <a href="${detailUrl}" class="admin-table__title-link">
                                        <c:out value="${p.title}"/>
                                    </a>
                                    <small><c:out value="${p.category.displayName}"/> &middot; <c:out value="${p.location.displayName}"/></small>
                                </td>
                                <td class="admin-table__cell-provider">
                                    <c:choose>
                                        <c:when test="${not empty provider}">
                                            <c:out value="${provider.name}"/>&nbsp;<c:out value="${provider.surname}"/>
                                            <small><c:out value="${provider.email}"/></small>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="text-muted">#<c:out value="${p.providerId}"/></span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <span class="admin-status-badge admin-status-badge--${p.status.slug}">
                                        <spring:message code="admin.products.status.${p.status.slug}"/>
                                    </span>
                                </td>
                                <td class="admin-table__cell-actions">
                                    <c:if test="${not p.deleted}">
                                        <c:choose>
                                            <c:when test="${p.paused}">
                                                <c:url var="resumeUrl" value="/admin/products/${p.id}/resume"/>
                                                <form action="${resumeUrl}" method="post" class="admin-table__action-form">
                                                    <paw:button text="${resumeLabel}" variant="success-soft" size="sm" type="submit"/>
                                                </form>
                                            </c:when>
                                            <c:otherwise>
                                                <c:url var="pauseUrl" value="/admin/products/${p.id}/pause"/>
                                                <form id="admin-pause-form-${p.id}" action="${pauseUrl}" method="post" class="admin-table__action-form is-hidden"></form>
                                                <paw:button text="${pauseLabel}" variant="outline" size="sm" type="button"
                                                            onclick="window.adminConfirmPauseProduct(${p.id})"/>
                                            </c:otherwise>
                                        </c:choose>
                                        <c:url var="deleteUrl" value="/admin/products/${p.id}/delete"/>
                                        <form id="admin-delete-form-${p.id}" action="${deleteUrl}" method="post" class="admin-table__action-form is-hidden"></form>
                                        <paw:button text="${deleteLabel}" variant="danger-soft" size="sm" type="button"
                                                    onclick="window.adminConfirmDeleteProduct(${p.id})"/>
                                    </c:if>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>

                <c:if test="${productsPage.totalPages gt 1}">
                    <c:url var="adminProductsUrl" value="/admin/products"/>
                    <paw:pagination currentPage="${productsPage.pageNumber}"
                                    totalPages="${productsPage.totalPages}"
                                    baseUrl="${adminProductsUrl}?"/>
                </c:if>
            </c:otherwise>
        </c:choose>

    </div>
</section>

<span id="admin-pause-confirm-body-text" class="visually-hidden"><c:out value="${adminPauseConfirmBody}"/></span>
<paw:confirm-modal modalId="admin-pause-product-confirm-modal"
                   title="${adminPauseConfirmTitle}"
                   confirmText="${adminPauseConfirmText}"
                   cancelText="${adminPauseCancelText}" />

<span id="admin-delete-confirm-body-text" class="visually-hidden"><c:out value="${adminDeleteConfirmBody}"/></span>
<paw:confirm-modal modalId="admin-delete-product-confirm-modal"
                   title="${adminDeleteConfirmTitle}"
                   confirmText="${adminDeleteConfirmText}"
                   cancelText="${adminDeleteCancelText}" />

<script>
(function () {
    const modalEl = document.getElementById('admin-pause-product-confirm-modal');
    if (!modalEl) return;
    const bodyEl     = document.getElementById('admin-pause-product-confirm-modal-body');
    const confirmBtn = document.getElementById('admin-pause-product-confirm-modal-confirm-btn');
    const iconBg     = document.getElementById('admin-pause-product-confirm-modal-icon-bg');
    const iconEl     = document.getElementById('admin-pause-product-confirm-modal-icon');
    const bsModal    = new bootstrap.Modal(modalEl);

    iconBg.style.background = '#fef3c7';
    iconEl.className        = 'bi bi-pause-circle';
    iconEl.style.color      = '#d97706';
    iconEl.style.fontSize   = '2.5rem';
    bodyEl.textContent      = document.getElementById('admin-pause-confirm-body-text').textContent;

    let pendingFormId = null;
    window.adminConfirmPauseProduct = function (productId) {
        pendingFormId = 'admin-pause-form-' + productId;
        bsModal.show();
    };
    confirmBtn.addEventListener('click', function () {
        if (!pendingFormId) return;
        const form = document.getElementById(pendingFormId);
        if (form) { confirmBtn.disabled = true; form.submit(); }
    });
}());
</script>

<script>
(function () {
    const modalEl = document.getElementById('admin-delete-product-confirm-modal');
    if (!modalEl) return;
    const bodyEl     = document.getElementById('admin-delete-product-confirm-modal-body');
    const confirmBtn = document.getElementById('admin-delete-product-confirm-modal-confirm-btn');
    const iconBg     = document.getElementById('admin-delete-product-confirm-modal-icon-bg');
    const iconEl     = document.getElementById('admin-delete-product-confirm-modal-icon');
    const bsModal    = new bootstrap.Modal(modalEl);

    iconBg.style.background = '#fee2e2';
    iconEl.className        = 'bi bi-trash';
    iconEl.style.color      = '#dc2626';
    iconEl.style.fontSize   = '2.5rem';
    bodyEl.textContent      = document.getElementById('admin-delete-confirm-body-text').textContent;
    confirmBtn.classList.remove('btn-primary-custom');
    confirmBtn.classList.add('btn-danger-custom');

    let pendingFormId = null;
    window.adminConfirmDeleteProduct = function (productId) {
        pendingFormId = 'admin-delete-form-' + productId;
        bsModal.show();
    };
    confirmBtn.addEventListener('click', function () {
        if (!pendingFormId) return;
        const form = document.getElementById(pendingFormId);
        if (form) { confirmBtn.disabled = true; form.submit(); }
    });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
