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
<spring:message code="admin.products.status.actions.aria" var="statusActionsAria"/>
<spring:message code="admin.products.status.review.aria"  var="statusReviewAria"/>
<spring:message code="admin.products.list.title"     var="listPanelTitle"/>
<spring:message code="admin.products.list.subtitle"  var="listPanelSubtitle"/>
<spring:message code="admin.panel.count.aria"        var="panelCountAria"/>
<spring:message code="admin.products.pause.confirm.title"   var="adminPauseConfirmTitle"/>
<spring:message code="admin.products.pause.confirm.body"    var="adminPauseConfirmBody"/>
<spring:message code="admin.products.pause.confirm.confirm" var="adminPauseConfirmText"/>
<spring:message code="admin.products.pause.confirm.cancel"  var="adminPauseCancelText"/>
<spring:message code="admin.products.delete.confirm.title"   var="adminDeleteConfirmTitle"/>
<spring:message code="admin.products.delete.confirm.body"    var="adminDeleteConfirmBody"/>
<spring:message code="admin.products.delete.confirm.confirm" var="adminDeleteConfirmText"/>
<spring:message code="admin.products.delete.confirm.cancel"  var="adminDeleteCancelText"/>
<spring:message code="admin.products.column.thumb.aria"      var="adminProductsColThumbAria"/>
<spring:message code="admin.products.column.actions"         var="adminProductsColActions"/>
<spring:message code="admin.products.action.view"            var="adminProductsViewLabel"/>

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

        <paw:page-header
                title="${pageTitle}"
                subtitle="${pageSubtitle}"
                cssClass="admin-header"/>

        <paw:admin-tabs active="products"/>

        <section class="admin-panel" aria-labelledby="adminProductsListTitle">
            <header class="admin-panel__header">
                <div class="admin-panel__heading">
                    <span class="admin-panel__icon" aria-hidden="true">
                        <i class="bi bi-box-seam"></i>
                    </span>
                    <div class="admin-panel__title-wrap">
                        <h2 id="adminProductsListTitle" class="admin-panel__title">
                            <c:out value="${listPanelTitle}"/>
                        </h2>
                        <p class="admin-panel__subtitle"><c:out value="${listPanelSubtitle}"/></p>
                    </div>
                </div>
                <span class="admin-panel__count" aria-label="${panelCountAria}">
                    <c:out value="${productsPage.totalCount}"/>
                </span>
            </header>
            <div class="admin-panel__body">
        <c:choose>
            <c:when test="${empty productsPage.content}">
                <paw:empty-state icon="bi-box-seam"
                                 title="${emptyTitle}"
                                 description="${emptyDescription}"
                                 compact="true"/>
            </c:when>
            <c:otherwise>
                <div class="admin-table-wrap">
                    <table class="admin-table admin-table--products">
                        <thead>
                        <tr>
                            <th class="admin-table__cell-thumb-col" aria-label="${adminProductsColThumbAria}">&nbsp;</th>
                            <th class="admin-table__cell-id"><spring:message code="admin.products.column.id"/></th>
                            <th><spring:message code="admin.products.column.title"/></th>
                            <th><spring:message code="admin.products.column.provider"/></th>
                            <th class="admin-table__cell-status-col"><spring:message code="admin.products.column.status"/></th>
                            <th class="admin-table__cell-actions"><c:out value="${adminProductsColActions}"/></th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="p" items="${productsPage.content}">
                            <c:set var="provider" value="${providersById[p.providerId]}"/>
                            <c:set var="firstImageId" value="${not empty p.imageIds ? p.imageIds[0] : null}"/>
                            <c:url var="detailUrl" value="/products/${p.id}"/>
                            <tr data-href="${detailUrl}">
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
                                    <spring:message code="enum.category.${p.category.slug}" var="adminCatText"/>
                                    <small><c:out value="${adminCatText}"/> &middot; <c:out value="${p.location.name}"/></small>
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
                                <td class="admin-table__cell-status">
                                    <%-- The status pill doubles as the actions trigger: clicking it opens a
                                         dropdown with Pause/Resume + Delete (same pattern as the product
                                         detail admin menu). DELETED is terminal → static pill, no menu.
                                         UNDER_REVIEW is owned by the moderation flow: no pause/delete here
                                         (resolving the report is the only way out), so the pill links to the
                                         product's reports dashboard instead. Pause/Delete reuse the existing
                                         confirm modals + hidden forms; Resume posts directly. --%>
                                    <c:choose>
                                        <c:when test="${p.deleted}">
                                            <span class="admin-status-badge admin-status-badge--${p.status.slug}">
                                                <spring:message code="enum.status.${p.status.slug}"/>
                                            </span>
                                        </c:when>
                                        <c:when test="${p.underReview}">
                                            <c:url var="reviewUrl" value="/admin/reports/by-product/${p.id}"/>
                                            <a href="${reviewUrl}"
                                               class="admin-status-badge admin-status-badge--${p.status.slug} admin-status-badge--interactive"
                                               title="${statusReviewAria}">
                                                <spring:message code="enum.status.${p.status.slug}"/>
                                                <i class="bi bi-chevron-right admin-status-badge__caret" aria-hidden="true"></i>
                                            </a>
                                        </c:when>
                                        <c:otherwise>
                                            <div class="dropdown admin-status-dropdown">
                                                <button type="button"
                                                        id="adminProductStatus-${p.id}"
                                                        class="admin-status-badge admin-status-badge--${p.status.slug} admin-status-badge--interactive"
                                                        data-bs-toggle="dropdown"
                                                        aria-expanded="false"
                                                        aria-haspopup="menu"
                                                        title="${statusActionsAria}">
                                                    <spring:message code="enum.status.${p.status.slug}"/>
                                                    <i class="bi bi-chevron-down admin-status-badge__caret" aria-hidden="true"></i>
                                                </button>
                                                <ul class="dropdown-menu admin-status-menu" aria-labelledby="adminProductStatus-${p.id}">
                                                    <c:choose>
                                                        <c:when test="${p.paused}">
                                                            <c:url var="resumeUrl" value="/admin/products/${p.id}/resume"/>
                                                            <li>
                                                                <form action="${resumeUrl}" method="post" class="m-0">
                                                                    <button type="submit" class="dropdown-item admin-status-menu__item">
                                                                        <i class="bi bi-play-circle text-success" aria-hidden="true"></i>
                                                                        <span><c:out value="${resumeLabel}"/></span>
                                                                    </button>
                                                                </form>
                                                            </li>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <li>
                                                                <button type="button" class="dropdown-item admin-status-menu__item"
                                                                        onclick="window.adminConfirmPauseProduct(${p.id})">
                                                                    <i class="bi bi-pause-circle text-warning" aria-hidden="true"></i>
                                                                    <span><c:out value="${pauseLabel}"/></span>
                                                                </button>
                                                            </li>
                                                        </c:otherwise>
                                                    </c:choose>
                                                    <li><hr class="dropdown-divider my-1"></li>
                                                    <li>
                                                        <button type="button" class="dropdown-item admin-status-menu__item admin-status-menu__item--danger"
                                                                onclick="window.adminConfirmDeleteProduct(${p.id})">
                                                            <i class="bi bi-trash" aria-hidden="true"></i>
                                                            <span><c:out value="${deleteLabel}"/></span>
                                                        </button>
                                                    </li>
                                                </ul>
                                            </div>
                                            <%-- Hidden forms submitted by the confirm modals (Pause/Delete). --%>
                                            <c:if test="${not p.paused}">
                                                <c:url var="pauseUrl" value="/admin/products/${p.id}/pause"/>
                                                <form id="admin-pause-form-${p.id}" action="${pauseUrl}" method="post" class="is-hidden"></form>
                                            </c:if>
                                            <c:url var="deleteUrl" value="/admin/products/${p.id}/delete"/>
                                            <form id="admin-delete-form-${p.id}" action="${deleteUrl}" method="post" class="is-hidden"></form>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td class="admin-table__cell-actions">
                                    <paw:button text="${adminProductsViewLabel}" variant="outline" size="sm"
                                                href="${detailUrl}" iconClass="bi-eye-fill"/>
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

        <c:if test="${not empty productsPage.content and productsPage.totalPages gt 1}">
            <c:url var="adminProductsUrl" value="/admin/products"/>
            <paw:pagination currentPage="${productsPage.pageNumber}"
                            totalPages="${productsPage.totalPages}"
                            baseUrl="${adminProductsUrl}"/>
        </c:if>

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

    iconBg.classList.add('feedback-modal__icon--warning');
    iconEl.classList.add('bi', 'bi-pause-circle', 'feedback-modal__icon-glyph--warning', 'feedback-modal__icon-glyph--lg');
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

    iconBg.classList.add('feedback-modal__icon--danger');
    iconEl.classList.add('bi', 'bi-trash', 'feedback-modal__icon-glyph--danger', 'feedback-modal__icon-glyph--lg');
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

<script>
(function () {
    document.querySelectorAll('.admin-table tbody tr[data-href]').forEach(function (row) {
        row.addEventListener('click', function (e) {
            if (e.target.closest('.admin-table__cell-status')) return;
            if (e.target.closest('.admin-table__cell-actions')) return;
            window.location.href = row.dataset.href;
        });
    });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
