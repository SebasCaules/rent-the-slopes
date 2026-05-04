<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <spring:message code="edit.title"             var="editTitle"/>
        <spring:message code="edit.subtitle"          var="editSubtitle"/>
        <spring:message code="edit.section.addPhotos" var="editAddPhotos"/>
        <spring:message code="edit.addPhotos.desc"    var="editAddPhotosDesc"/>
        <spring:message code="edit.images.max"        var="editImagesMax"/>
        <spring:message code="edit.btn.discard"               var="editBtnDiscard"/>
        <spring:message code="edit.btn.save"                  var="editBtnSave"/>
        <spring:message code="edit.specialConflict.modal.title"   var="conflictModalTitle"/>
        <spring:message code="edit.specialConflict.modal.body"    var="conflictModalBody"/>
        <spring:message code="edit.specialConflict.modal.confirm" var="conflictModalConfirm"/>
        <spring:message code="edit.specialConflict.modal.cancel"  var="conflictModalCancel"/>
        <title><c:out value="${editTitle}"/> — Rent The Slopes</title>
        <c:url var="stylesCssUrl" value="/css/styles.css"/>
        <link rel="stylesheet" href="${stylesCssUrl}" />
    </head>

    <body class="page-bg publish-page">
        <paw:navbar></paw:navbar>

        <div class="container">

            <section class="section-secondary text-center">
                <paw:h1 text="${editTitle}" cssClass="publish-hero__title" />
                <paw:p text="${editSubtitle}" color="slate-600" cssClass="mb-4" />
            </section>

            <main class="publish-layout">
                <c:url var="editActionUrl" value="/products/${productId}/edit"/>
                <form:form modelAttribute="publishForm" action="${editActionUrl}" method="post" enctype="multipart/form-data" cssClass="publish-form">
                    <c:if test="${not empty formError}">
                        <div class="publish-feedback">
                            <c:out value="${formError}" />
                        </div>
                    </c:if>

                    <%-- Galería interactiva de imágenes existentes --%>
                    <c:if test="${not empty publication.images}">
                        <spring:message code="edit.section.currentPhotos"     var="currentPhotosTitle"/>
                        <spring:message code="edit.section.currentPhotos.desc" var="currentPhotosDesc"/>
                        <paw:form-section title="${currentPhotosTitle}" description="${currentPhotosDesc}">
                            <div id="edit-image-gallery" class="image-preview-grid"
                                 data-context-path="${pageContext.request.contextPath}"></div>
                            <script id="edit-image-data" type="application/json">[<c:forEach var="img" items="${publication.images}" varStatus="s">${img.id}<c:if test="${!s.last}">,</c:if></c:forEach>]</script>
                            <%-- Los hidden inputs se sincronizan por JS --%>
                            <div id="existing-image-inputs"></div>
                            <form:errors path="productImages" cssClass="publish-field__error" element="span"/>
                        </paw:form-section>
                    </c:if>

                    <paw:product-images-section
                        title="${editAddPhotos}"
                        description="${editAddPhotosDesc}"
                        hintText="${editImagesMax}" />

                    <paw:product-details-fields publishForm="${publishForm}" currencyEditable="${false}" />

                    <div class="publish-actions">
                        <c:url var="discardUrl" value="/my-listings" />
                        <paw:button text="${editBtnDiscard}" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" href="${discardUrl}" />
                        <paw:button text="${editBtnSave}" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                    </div>
                </form:form>
            </main>
        </div>

        <div id="publish-form-config"
             data-config="<c:out value='${publishFormConfigJson}'/>"
             hidden></div>
        <script>
            (function () {
                var el = document.getElementById('publish-form-config');
                window.__publishFormConfig = JSON.parse(el.dataset.config);
            })();
        </script>
        <c:url var="editImagesJsUrl" value="/assets/js/edit-images.js"/>
        <script src="${editImagesJsUrl}"></script>
        <c:url var="publishFormJsUrl" value="/assets/js/publish-form.js"/>
        <script src="${publishFormJsUrl}"></script>

        <paw:confirm-modal modalId="special-default-conflict-modal"
                           title="${conflictModalTitle}"
                           confirmText="${conflictModalConfirm}"
                           cancelText="${conflictModalCancel}" />
        <div hidden id="special-default-conflict-modal-data"
             data-body="${fn:escapeXml(conflictModalBody)}"></div>

        <script>
        (function () {
            var form      = document.querySelector('.publish-form');
            var priceInput = document.getElementById('price');
            var modalEl   = document.getElementById('special-default-conflict-modal');
            var confirmBtn = document.getElementById('special-default-conflict-modal-confirm-btn');
            var bodyEl    = document.getElementById('special-default-conflict-modal-body');
            var modalData = document.getElementById('special-default-conflict-modal-data');
            var conflictBodyMsg = modalData ? (modalData.dataset.body || '') : '';

            if (!form || !priceInput || !modalEl || !confirmBtn) return;

            var bsModal = new bootstrap.Modal(modalEl);
            var pendingConflicts = [];

            function findConflictingCards() {
                var defaultVal = parseFloat(priceInput.value);
                if (isNaN(defaultVal)) return [];
                return Array.from(
                    document.querySelectorAll('#special-prices-list .publish-special-prices__card')
                ).filter(function (card) {
                    var amt = card.querySelector('input[name*=".amount"]');
                    return amt && amt.value !== '' && Math.abs(parseFloat(amt.value) - defaultVal) < 0.001;
                });
            }

            function reindex() {
                var list = document.getElementById('special-prices-list');
                if (!list) return;
                list.querySelectorAll('.publish-special-prices__card').forEach(function (card, idx) {
                    card.dataset.index = String(idx);
                    card.querySelectorAll('input').forEach(function (input) {
                        if (input.name) {
                            input.name = input.name.replace(/specialPrices\[\d+\]/, 'specialPrices[' + idx + ']');
                        }
                    });
                });
            }

            form.addEventListener('submit', function (e) {
                pendingConflicts = findConflictingCards();
                if (pendingConflicts.length === 0) return;
                e.preventDefault();
                if (bodyEl) bodyEl.textContent = conflictBodyMsg;
                bsModal.show();
            });

            confirmBtn.addEventListener('click', function () {
                bsModal.hide();
                pendingConflicts.forEach(function (card) { card.remove(); });
                reindex();
                form.submit();
            });
        }());
        </script>

        <paw:footer></paw:footer>
    </body>
</html>
