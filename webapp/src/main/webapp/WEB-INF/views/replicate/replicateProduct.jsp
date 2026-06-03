<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
    <head>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <c:url var="publishCssUrl" value="/css/publish.css" />
        <link rel="stylesheet" href="${publishCssUrl}" />
        <spring:message code="replicate.title"             var="replicateTitle"/>
        <spring:message code="replicate.subtitle"          var="replicateSubtitle"/>
        <spring:message code="replicate.section.addPhotos" var="replicateAddPhotos"/>
        <spring:message code="replicate.addPhotos.desc"    var="replicateAddPhotosDesc"/>
        <spring:message code="replicate.images.max"        var="replicateImagesMax"/>
        <spring:message code="replicate.btn.discard"               var="replicateBtnDiscard"/>
        <spring:message code="replicate.btn.submit"                var="replicateBtnSubmit"/>
        <spring:message code="edit.specialConflict.modal.title"          var="conflictModalTitle"/>
        <spring:message code="edit.specialConflict.modal.body"           var="conflictModalSubtitle"/>
        <spring:message code="edit.specialConflict.modal.confirm"        var="conflictModalConfirm"/>
        <spring:message code="edit.specialConflict.modal.cancel"         var="conflictModalCancel"/>
        <spring:message code="edit.specialConflict.modal.defaultLabel"   var="conflictModalDefaultLabel"/>
        <spring:message code="edit.specialConflict.modal.conflictsLabel" var="conflictModalConflictsLabel"/>
        <spring:message code="edit.specialConflict.modal.rangeJoin"      var="conflictModalRangeJoin"/>
        <spring:message code="edit.specialConflict.modal.footnote"       var="conflictModalFootnote"/>
        <spring:message code="edit.specialConflict.modal.locale"         var="conflictModalLocale"/>
        <spring:message code="confirm.close"                             var="conflictModalCloseAria"/>
        <title><c:out value="${replicateTitle}"/> — Rent The Slopes</title>
    </head>

    <body class="page-bg publish-page">
        <paw:navbar></paw:navbar>

        <section class="section-secondary">
            <div class="container">

            <div class="text-center">
                <paw:h1 text="${replicateTitle}" cssClass="publish-hero__title" />
                <paw:p text="${replicateSubtitle}" color="slate-600" cssClass="mb-4" />
            </div>

            <main class="publish-layout">
                <c:url var="replicateActionUrl" value="/products/${productId}/replicate"/>
                <form:form modelAttribute="publishForm" action="${replicateActionUrl}" method="post" enctype="multipart/form-data" cssClass="publish-form" novalidate="novalidate">
                    <c:if test="${not empty formError}">
                        <div class="publish-feedback">
                            <c:out value="${formError}" />
                        </div>
                    </c:if>

                    <%-- Galería interactiva de imágenes del producto fuente --%>
                    <c:if test="${not empty publication.images}">
                        <spring:message code="replicate.section.sourcePhotos"     var="sourcePhotosTitle"/>
                        <spring:message code="replicate.section.sourcePhotos.desc" var="sourcePhotosDesc"/>
                        <paw:form-section title="${sourcePhotosTitle}" description="${sourcePhotosDesc}">
                            <div id="edit-image-gallery" class="image-preview-grid"
                                 data-context-path="${pageContext.request.contextPath}"></div>
                            <script id="edit-image-data" type="application/json">[<c:forEach var="img" items="${publication.images}" varStatus="s">${img.id}<c:if test="${!s.last}">,</c:if></c:forEach>]</script>
                            <%-- Los hidden inputs se sincronizan por JS --%>
                            <div id="existing-image-inputs"></div>
                            <form:errors path="productImages" cssClass="publish-field__error" element="span"/>
                        </paw:form-section>
                    </c:if>

                    <paw:product-images-section
                        title="${replicateAddPhotos}"
                        description="${replicateAddPhotosDesc}"
                        hintText="${replicateImagesMax}" />

                    <paw:product-details-fields publishForm="${publishForm}" />

                    <div class="publish-actions">
                        <c:url var="discardUrl" value="/products/${productId}" />
                        <paw:button text="${replicateBtnDiscard}" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" href="${discardUrl}" />
                        <paw:button text="${replicateBtnSubmit}" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                    </div>
                </form:form>
            </main>
            </div>
        </section>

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
        <c:url var="charCounterJsUrl"   value="/assets/js/char-counter.js"/>
        <script src="${charCounterJsUrl}"></script>
        <c:url var="uploadHandlerJsUrl" value="/assets/js/upload-handler.js"/>
        <script src="${uploadHandlerJsUrl}"></script>
        <c:url var="publishFormJsUrl"   value="/assets/js/publish-form.js"/>
        <script src="${publishFormJsUrl}"></script>

        <div class="modal fade"
             id="price-conflict-modal"
             tabindex="-1"
             aria-labelledby="price-conflict-modal__title"
             aria-hidden="true"
             data-currency-symbol="<c:out value='${publishForm.currency.symbol}'/>"
             data-locale="<c:out value='${conflictModalLocale}'/>">
            <div class="modal-dialog modal-dialog-centered">
                <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

                    <button type="button"
                            class="btn-close position-absolute modal-close-corner"
                            data-bs-dismiss="modal"
                            aria-label="${conflictModalCloseAria}"></button>

                    <div class="px-4 pt-4 pb-0 text-center">
                        <div class="feedback-modal__icon feedback-modal__icon--danger mb-3">
                            <i class="bi bi-exclamation-triangle feedback-modal__icon-glyph feedback-modal__icon-glyph--danger"></i>
                        </div>
                        <h5 class="feedback-modal__title mb-0" id="price-conflict-modal__title">
                            <c:out value="${conflictModalTitle}"/>
                        </h5>
                    </div>

                    <div class="px-4 pt-3 pb-2 text-center">
                        <p class="feedback-modal__body mb-0">
                            <c:out value="${conflictModalSubtitle}"/>
                        </p>
                    </div>

                    <div class="px-4 pt-3 pb-0">
                        <div class="price-conflict__default">
                            <span class="price-conflict__default-label">
                                <c:out value="${conflictModalDefaultLabel}"/>
                            </span>
                            <span class="price-conflict__default-amount">
                                <span id="price-conflict-modal__default-unit">$</span>&nbsp;<span id="price-conflict-modal__default-value">0.00</span>
                            </span>
                        </div>

                        <div class="price-conflict__heading">
                            <span class="price-conflict__heading-label">
                                <c:out value="${conflictModalConflictsLabel}"/>
                            </span>
                            <span class="price-conflict__heading-count" id="price-conflict-modal__count">0</span>
                        </div>

                        <ol id="price-conflict-modal__list" class="price-conflict__list"></ol>

                        <p class="price-conflict__footnote">
                            <i class="bi bi-info-circle" aria-hidden="true"></i>
                            <span><c:out value="${conflictModalFootnote}"/></span>
                        </p>
                    </div>

                    <div class="d-flex justify-content-center gap-2 flex-wrap px-4 pb-4 pt-2">
                        <button type="button"
                                class="btn btn-custom btn-secondary-custom btn-md-custom"
                                data-bs-dismiss="modal">
                            <c:out value="${conflictModalCancel}"/>
                        </button>
                        <button type="button"
                                id="price-conflict-modal__confirm"
                                class="btn btn-custom btn-primary-custom btn-md-custom">
                            <c:out value="${conflictModalConfirm}"/>
                        </button>
                    </div>

                </div>
            </div>
        </div>

        <template id="price-conflict-row-template">
            <li class="price-conflict__row">
                <span class="price-conflict__row-range">
                    <span data-slot="date-from">—</span>
                    <span class="price-conflict__row-arrow" aria-hidden="true"><c:out value="${conflictModalRangeJoin}"/></span>
                    <span data-slot="date-to">—</span>
                </span>
                <span class="price-conflict__row-amount">
                    <span data-slot="amount-unit">$</span>&nbsp;<span data-slot="amount-value">0.00</span>
                </span>
            </li>
        </template>

        <c:url var="priceConflictJsUrl" value="/assets/js/price-conflict-modal.js"/>
        <script src="${priceConflictJsUrl}"></script>

        <paw:footer></paw:footer>
    </body>
</html>
