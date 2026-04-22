<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title><spring:message code="myListings.title"/> — Rent The Slopes</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary">
    <div class="container">
        <c:if test="${editSuccess}">
            <div class="alert alert-success border-0" role="alert" style="border-radius: 1rem;">
                <spring:message code="myListings.flash.editSaved"/>
            </div>
        </c:if>
        <c:if test="${statusActivated}">
            <div class="alert alert-success border-0" role="alert" style="border-radius: 1rem;">
                <spring:message code="myListings.flash.statusActivated"/>
            </div>
        </c:if>
        <c:if test="${statusPaused}">
            <div class="alert alert-success border-0" role="alert" style="border-radius: 1rem;">
                <spring:message code="myListings.flash.statusPaused"/>
            </div>
        </c:if>
        <c:if test="${statusDeleted}">
            <div class="alert alert-success border-0" role="alert" style="border-radius: 1rem;">
                <spring:message code="myListings.flash.statusDeleted"/>
            </div>
        </c:if>

        <spring:message code="myListings.title"        var="myListingsTitle"/>
        <spring:message code="catalog.count.single"   var="mlCountSingle"/>
        <spring:message code="catalog.count.many"     var="mlCountMany" arguments="${fn:length(publications)}"/>
        <spring:message code="myListings.empty.title"  var="mlEmptyTitle"/>
        <spring:message code="myListings.empty.desc"   var="mlEmptyDesc"/>
        <spring:message code="myListings.empty.publish" var="mlEmptyPublish"/>
        <spring:message code="myListings.delete.title"  var="mlDeleteTitle"/>
        <spring:message code="myListings.delete.confirm" var="mlDeleteConfirm"/>
        <spring:message code="myListings.delete.cancel"  var="mlDeleteCancel"/>
        <spring:message code="myListings.delete.body"   var="mlDeleteBody"/>

        <div class="mb-4">
            <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${myListingsTitle}"/></paw:h1>

            <c:set var="productCount" value="${fn:length(publications)}" />
            <c:choose>
                <c:when test="${productCount == 1}">
                    <paw:p text="${mlCountSingle}" />
                </c:when>
                <c:otherwise>
                    <paw:p text="${mlCountMany}" />
                </c:otherwise>
            </c:choose>
        </div>

        <c:choose>
            <c:when test="${empty publications}">
                <c:url var="publishUrl" value="/publish" />
                <div class="d-flex flex-column align-items-center justify-content-center py-5" style="text-align: center;">
                    <div style="font-size: 6rem; margin-bottom: 15px; color: #5c636a;">
                        <i class="bi bi-bag-x"></i>
                    </div>
                    <paw:h2 text="${mlEmptyTitle}" cssClass="mb-3 fw-bold" />
                    <paw:p text="${mlEmptyDesc}" cssClass="mb-4 text-muted fs-5" />
                    <paw:button text="${mlEmptyPublish}" variant="primary" size="lg" href="${publishUrl}" />
                </div>
            </c:when>
            <c:otherwise>
                <div class="row g-4">
                    <c:forEach var="publication" items="${publications}">
                        <c:url var="editUrl" value="/products/${publication.id}/edit" />

                        <div class="col-12 col-md-6 col-xl-3">
                            <paw:product-card
                                    publication="${publication}"
                                    price="${publication.currentPrice}"
                                    editUrl="${editUrl}"
                                    />
                        </div>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</section>

<span id="delete-confirm-body-text" class="visually-hidden"><c:out value="${mlDeleteBody}"/></span>
<paw:confirm-modal modalId="delete-product-confirm-modal"
                   title="${mlDeleteTitle}"
                   confirmText="${mlDeleteConfirm}"
                   cancelText="${mlDeleteCancel}" />

<script>
(function () {
    var modalEl    = document.getElementById('delete-product-confirm-modal');
    if (!modalEl) return;
    var bodyEl     = document.getElementById('delete-product-confirm-modal-body');
    var confirmBtn = document.getElementById('delete-product-confirm-modal-confirm-btn');
    var iconBg     = document.getElementById('delete-product-confirm-modal-icon-bg');
    var iconEl     = document.getElementById('delete-product-confirm-modal-icon');
    var bsModal    = new bootstrap.Modal(modalEl);

    iconBg.style.background = '#fee2e2';
    iconEl.className        = 'bi bi-trash';
    iconEl.style.color      = '#dc2626';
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

<paw:footer></paw:footer>
</body>
</html>
