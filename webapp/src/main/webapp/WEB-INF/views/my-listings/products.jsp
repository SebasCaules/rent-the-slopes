<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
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
        <c:url var="myListingsUrl" value="/my-listings"/>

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

        <div class="row g-4 align-items-start">
            <%-- ── Left column: filters (status + category + search) ── --%>
            <div class="col-12 col-lg-3">
                <spring:message code="myListings.filter.status.title"   var="mlFilterStatusTitle"/>
                <spring:message code="myListings.filter.category.title" var="mlFilterCategoryTitle"/>
                <spring:message code="myListings.filter.search.label"   var="mlFilterSearchLabel"/>
                <spring:message code="myListings.filter.search.placeholder" var="mlFilterSearchPlaceholder"/>
                <spring:message code="myListings.filter.search.submit"  var="mlFilterSearchSubmit"/>
                <spring:message code="myListings.filter.clear"          var="mlFilterClearLabel"/>

                <c:set var="hasFilters"
                       value="${not empty selectedStatusSlugs or not empty selectedCategorySlugs or not empty searchQuery}"/>

                <%-- Single unified GET form: changing any filter resets page to 1
                     via the hidden page=1 input. Search and filter selections coexist. --%>
                <form method="get" action="${myListingsUrl}" id="my-listings-filter-form">
                    <input type="hidden" name="page" value="1" />

                    <paw:filter-panel sticky="true">

                        <c:if test="${hasFilters}">
                            <a href="${myListingsUrl}" class="filter-clear-chip">
                                <i class="bi bi-x-circle" aria-hidden="true"></i>
                                <c:out value="${mlFilterClearLabel}"/>
                            </a>
                        </c:if>

                        <%-- Search: in-filter-panel text input so it submits with the same form. --%>
                        <paw:filter-section title="${mlFilterSearchLabel}" sectionId="search" expanded="${not empty searchQuery}">
                            <div class="d-flex flex-column gap-2">
                                <label for="my-listings-search" class="visually-hidden">
                                    <c:out value="${mlFilterSearchLabel}"/>
                                </label>
                                <input
                                        id="my-listings-search"
                                        class="form-control"
                                        type="search"
                                        name="search"
                                        value="${fn:escapeXml(searchQuery)}"
                                        placeholder="${mlFilterSearchPlaceholder}"
                                        aria-label="${mlFilterSearchLabel}" />
                                <paw:button text="${mlFilterSearchSubmit}" variant="primary" size="sm" type="submit" />
                            </div>
                        </paw:filter-section>

                        <paw:filter-section title="${mlFilterStatusTitle}" sectionId="status" expanded="${not empty selectedStatusSlugs}">
                            <c:forEach var="statusOpt" items="${filterableStatuses}">
                                <spring:message code="enum.status.${statusOpt.slug}" var="statusText"/>
                                <paw:filter-checkbox
                                        text="${statusText}"
                                        name="status"
                                        value="${statusOpt.slug}"
                                        checked="${selectedStatusSlugs.contains(statusOpt.slug)}" />
                            </c:forEach>
                        </paw:filter-section>

                        <paw:filter-section title="${mlFilterCategoryTitle}" sectionId="category" expanded="${not empty selectedCategorySlugs}">
                            <c:forEach var="categoryOpt" items="${categories}">
                                <spring:message code="enum.category.${categoryOpt.slug}" var="catText"/>
                                <paw:filter-checkbox
                                        text="${catText}"
                                        name="category"
                                        value="${categoryOpt.slug}"
                                        checked="${selectedCategorySlugs.contains(categoryOpt.slug)}" />
                            </c:forEach>
                        </paw:filter-section>

                    </paw:filter-panel>
                </form>
            </div>

            <%-- ── Right column: results + pagination ── --%>
            <div class="col-12 col-lg-9">
                <c:choose>
                    <c:when test="${empty publications}">
                        <c:choose>
                            <c:when test="${hasFilters}">
                                <%-- "Empty due to filters" — distinct from "no products at all". --%>
                                <spring:message code="myListings.filter.empty.title" var="mlFilterEmptyTitle"/>
                                <spring:message code="myListings.filter.empty.desc"  var="mlFilterEmptyDesc"/>
                                <spring:message code="myListings.filter.empty.clear" var="mlFilterEmptyClear"/>
                                <paw:empty-state
                                        icon="bi-funnel"
                                        title="${mlFilterEmptyTitle}"
                                        description="${mlFilterEmptyDesc}"
                                        ctaText="${mlFilterEmptyClear}"
                                        ctaHref="${myListingsUrl}"/>
                            </c:when>
                            <c:otherwise>
                                <c:url var="publishUrl" value="/publish" />
                                <paw:empty-state
                                        icon="bi-bag-x"
                                        title="${mlEmptyTitle}"
                                        description="${mlEmptyDesc}"
                                        ctaText="${mlEmptyPublish}"
                                        ctaHref="${publishUrl}"/>
                            </c:otherwise>
                        </c:choose>
                    </c:when>
                    <c:otherwise>
                        <div class="row g-4">
                            <c:forEach var="publication" items="${publications}">
                                <c:url var="editUrl" value="/products/${publication.id}/edit" />
                                <c:set var="isStale" value="${staleProductIds.contains(publication.id)}"/>

                                <div class="col-12 col-md-6 col-xl-4">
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
                            <%-- Build the pagination base URL via <c:url> so slug values and the
                                 search query are properly encoded. --%>
                            <c:url var="paginationBaseUrl" value="/my-listings">
                                <c:forEach var="s" items="${selectedStatusSlugs}">
                                    <c:param name="status"   value="${s}" />
                                </c:forEach>
                                <c:forEach var="cat" items="${selectedCategorySlugs}">
                                    <c:param name="category" value="${cat}" />
                                </c:forEach>
                                <c:if test="${not empty searchQuery}">
                                    <c:param name="search" value="${searchQuery}" />
                                </c:if>
                            </c:url>
                            <paw:pagination
                                    currentPage="${page.pageNumber}"
                                    totalPages="${page.totalPages}"
                                    baseUrl="${paginationBaseUrl}" />
                        </c:if>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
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

<%-- Auto-submit the filter form when a status/category checkbox is toggled so the panel
     behaves like the catalog (no "Apply" button needed for filters). The search input
     still requires explicit submission via the search button or Enter. --%>
<script>
(function () {
    var form = document.getElementById('my-listings-filter-form');
    if (!form) return;
    form.querySelectorAll('input[type="checkbox"][name="status"], input[type="checkbox"][name="category"]')
        .forEach(function (cb) {
            cb.addEventListener('change', function () {
                form.submit();
            });
        });
}());
</script>

<paw:footer></paw:footer>
</body>
</html>
