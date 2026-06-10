<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="adminCssUrl" value="/css/admin.css"/>
    <link rel="stylesheet" href="${adminCssUrl}"/>
    <title><spring:message code="myListings.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">
        <c:if test="${editSuccess}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="myListings.flash.editSaved"/></span>
        </c:if>
        <c:if test="${statusActivated}">
            <span class="d-none rts-flash" data-type="success"><spring:message code="myListings.flash.statusActivated"/></span>
        </c:if>
        <c:if test="${statusPaused}">
            <span class="d-none rts-flash" data-type="info"><spring:message code="myListings.flash.statusPaused"/></span>
        </c:if>
        <c:if test="${statusDeleted}">
            <span class="d-none rts-flash" data-type="warning"><spring:message code="myListings.flash.statusDeleted"/></span>
        </c:if>

        <spring:message code="myListings.title"          var="myListingsTitle"/>
        <spring:message code="myListings.subtitle"        var="myListingsSubtitle"/>
        <spring:message code="catalog.count"          var="mlCountText" arguments="${page.totalCount}"/>
        <spring:message code="myListings.empty.title"  var="mlEmptyTitle"/>
        <spring:message code="myListings.empty.desc"   var="mlEmptyDesc"/>
        <spring:message code="myListings.empty.publish" var="mlEmptyPublish"/>
        <spring:message code="myListings.delete.title"  var="mlDeleteTitle"/>
        <spring:message code="myListings.delete.confirm" var="mlDeleteConfirm"/>
        <spring:message code="myListings.delete.cancel"  var="mlDeleteCancel"/>
        <spring:message code="myListings.delete.body"   var="mlDeleteBody"/>
        <spring:message code="myListings.pause.title"   var="mlPauseTitle"/>
        <spring:message code="myListings.pause.body"    var="mlPauseBody"/>
        <spring:message code="myListings.pause.confirm" var="mlPauseConfirm"/>
        <spring:message code="myListings.pause.cancel"  var="mlPauseCancel"/>
        <spring:message code="myListings.activate.title"   var="mlActivateTitle"/>
        <spring:message code="myListings.activate.body"    var="mlActivateBody"/>
        <spring:message code="myListings.activate.confirm" var="mlActivateConfirm"/>
        <spring:message code="myListings.activate.cancel"  var="mlActivateCancel"/>

        <c:url var="moderationInboxUrl" value="/my-listings/reports"/>

        <paw:page-header title="${myListingsTitle}" subtitle="${myListingsSubtitle}" countText="${mlCountText}">
            <%-- Persistent secondary link to the moderation inbox. --%>
            <a href="${moderationInboxUrl}" class="my-listings-inbox-link">
                <i class="bi bi-chat-left-dots" aria-hidden="true"></i>
                <span><spring:message code="myListings.reports.entryPoint.link"/></span>
                <c:if test="${reportsAwaitingCount > 0}">
                    <span class="my-listings-inbox-link__count">
                        <c:out value="${reportsAwaitingCount}"/>
                    </span>
                </c:if>
            </a>
        </paw:page-header>

        <%-- Highlighted callout: only when the provider has pending admin questions. --%>
        <c:if test="${reportsAwaitingCount > 0}">
            <div class="admin-callout admin-callout--warning admin-callout--with-cta mb-4">
                <span class="admin-callout__icon" aria-hidden="true">
                    <i class="bi bi-chat-left-dots"></i>
                </span>
                <div class="admin-callout__body">
                    <p class="admin-callout__title">
                        <spring:message code="myListings.reports.entryPoint.banner.title"
                                        arguments="${reportsAwaitingCount}"/>
                    </p>
                    <p class="admin-callout__text">
                        <spring:message code="myListings.reports.entryPoint.banner.text"/>
                    </p>
                </div>
                <div class="d-flex align-items-center">
                    <spring:message code="myListings.reports.entryPoint.banner.cta" var="inboxCtaLabel"/>
                    <paw:button text="${inboxCtaLabel}" variant="primary" size="sm" href="${moderationInboxUrl}"/>
                </div>
            </div>
        </c:if>

        <c:if test="${staleCount > 0}">
            <div class="admin-callout admin-callout--warning mb-4">
                <span class="admin-callout__icon" aria-hidden="true">
                    <i class="bi bi-exclamation-triangle"></i>
                </span>
                <div class="admin-callout__body">
                    <p class="admin-callout__title">
                        <spring:message code="myListings.stale.banner.title" arguments="${staleCount}"/>
                    </p>
                    <p class="admin-callout__text">
                        <spring:message code="myListings.stale.banner.text"/>
                    </p>
                </div>
            </div>
        </c:if>

        <c:choose>
            <c:when test="${empty publications}">
                <c:url var="publishUrl" value="/publish" />
                <paw:empty-state
                        icon="bi-bag-x"
                        title="${mlEmptyTitle}"
                        description="${mlEmptyDesc}"
                        ctaText="${mlEmptyPublish}"
                        ctaHref="${publishUrl}"/>
            </c:when>
            <c:otherwise>
                <div class="row g-4">
                    <c:forEach var="publication" items="${publications}">
                        <c:url var="editUrl" value="/products/${publication.id}/edit" />
                        <c:set var="isStale" value="${staleProductIds.contains(publication.id)}"/>

                        <div class="col-12 col-md-6 col-xl-3">
                            <paw:product-card
                                    publication="${publication}"
                                    price="${publication.effectivePrice}"
                                    editUrl="${editUrl}"
                                    stale="${isStale}"
                                    />
                        </div>
                    </c:forEach>
                </div>

                <c:if test="${page.totalPages gt 1}">
                    <c:url var="paginationBaseUrl" value="/my-listings"/>
                    <paw:pagination
                            currentPage="${page.pageNumber}"
                            totalPages="${page.totalPages}"
                            baseUrl="${paginationBaseUrl}" />
                </c:if>
            </c:otherwise>
        </c:choose>
    </div>
</section>

<span id="delete-confirm-body-text" class="visually-hidden"><c:out value="${mlDeleteBody}"/></span>
<paw:confirm-modal modalId="delete-product-confirm-modal"
                   title="${mlDeleteTitle}"
                   confirmText="${mlDeleteConfirm}"
                   cancelText="${mlDeleteCancel}" />

<span id="pause-confirm-body-text" class="visually-hidden"><c:out value="${mlPauseBody}"/></span>
<paw:confirm-modal modalId="pause-product-confirm-modal"
                   title="${mlPauseTitle}"
                   confirmText="${mlPauseConfirm}"
                   cancelText="${mlPauseCancel}" />

<span id="activate-confirm-body-text" class="visually-hidden"><c:out value="${mlActivateBody}"/></span>
<paw:confirm-modal modalId="activate-product-confirm-modal"
                   title="${mlActivateTitle}"
                   confirmText="${mlActivateConfirm}"
                   cancelText="${mlActivateCancel}" />

<script>
(function () {
    var modalEl    = document.getElementById('delete-product-confirm-modal');
    if (!modalEl) return;
    var bodyEl     = document.getElementById('delete-product-confirm-modal-body');
    var confirmBtn = document.getElementById('delete-product-confirm-modal-confirm-btn');
    var iconBg     = document.getElementById('delete-product-confirm-modal-icon-bg');
    var iconEl     = document.getElementById('delete-product-confirm-modal-icon');
    var bsModal    = new bootstrap.Modal(modalEl);

    iconBg.classList.add('modal-icon-bg--danger');
    iconEl.className = 'bi bi-trash modal-icon--danger';
    bodyEl.textContent      = document.getElementById('delete-confirm-body-text').textContent;
    confirmBtn.classList.remove('btn-primary-custom');
    confirmBtn.classList.add('btn-danger-custom');

    var pendingFormId = null;
    window.confirmDeleteProduct = function (productId) {
        pendingFormId = 'delete-product-form-' + productId;
        bsModal.show();
    };
    confirmBtn.addEventListener('click', function () {
        if (!pendingFormId) return;
        var form = document.getElementById(pendingFormId);
        if (form) {
            confirmBtn.disabled = true;
            form.submit();
        }
    });
}());
</script>

<script>
(function () {
    var modalEl    = document.getElementById('pause-product-confirm-modal');
    if (!modalEl) return;
    var bodyEl     = document.getElementById('pause-product-confirm-modal-body');
    var confirmBtn = document.getElementById('pause-product-confirm-modal-confirm-btn');
    var iconBg     = document.getElementById('pause-product-confirm-modal-icon-bg');
    var iconEl     = document.getElementById('pause-product-confirm-modal-icon');
    var bsModal    = new bootstrap.Modal(modalEl);

    iconBg.classList.add('modal-icon-bg--warning');
    iconEl.className = 'bi bi-pause-circle modal-icon--warning';
    bodyEl.textContent      = document.getElementById('pause-confirm-body-text').textContent;

    var pendingFormId = null;
    window.confirmPauseProduct = function (productId) {
        var toggle = document.getElementById('status-toggle-' + productId);
        if (toggle) toggle.checked = true;
        pendingFormId = 'toggle-status-form-' + productId;
        bsModal.show();
    };
    modalEl.addEventListener('hidden.bs.modal', function () {
        if (pendingFormId) {
            var toggle = document.getElementById(pendingFormId.replace('toggle-status-form-', 'status-toggle-'));
            if (toggle) toggle.checked = true;
        }
        pendingFormId = null;
    });
    confirmBtn.addEventListener('click', function () {
        if (!pendingFormId) return;
        var form = document.getElementById(pendingFormId);
        if (form) {
            confirmBtn.disabled = true;
            form.submit();
        }
    });
}());
</script>

<script>
(function () {
    var modalEl    = document.getElementById('activate-product-confirm-modal');
    if (!modalEl) return;
    var bodyEl     = document.getElementById('activate-product-confirm-modal-body');
    var confirmBtn = document.getElementById('activate-product-confirm-modal-confirm-btn');
    var iconBg     = document.getElementById('activate-product-confirm-modal-icon-bg');
    var iconEl     = document.getElementById('activate-product-confirm-modal-icon');
    var bsModal    = new bootstrap.Modal(modalEl);

    iconBg.classList.add('modal-icon-bg--success');
    iconEl.className = 'bi bi-play-circle modal-icon--success';
    bodyEl.textContent      = document.getElementById('activate-confirm-body-text').textContent;

    var pendingFormId = null;
    window.confirmActivateProduct = function (productId) {
        var toggle = document.getElementById('status-toggle-' + productId);
        if (toggle) toggle.checked = false;
        pendingFormId = 'toggle-status-form-' + productId;
        bsModal.show();
    };
    modalEl.addEventListener('hidden.bs.modal', function () {
        if (pendingFormId) {
            var toggle = document.getElementById(pendingFormId.replace('toggle-status-form-', 'status-toggle-'));
            if (toggle) toggle.checked = false;
        }
        pendingFormId = null;
    });
    confirmBtn.addEventListener('click', function () {
        if (!pendingFormId) return;
        var form = document.getElementById(pendingFormId);
        if (form) {
            confirmBtn.disabled = true;
            form.submit();
        }
    });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
