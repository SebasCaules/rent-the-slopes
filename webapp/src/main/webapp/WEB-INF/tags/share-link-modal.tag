<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="modalId"  required="true"  type="java.lang.String" %>
<%@ attribute name="shareUrl" required="true"  type="java.lang.String" %>

<spring:message code="product.share.modal.title"    var="shareTitle"       />
<spring:message code="product.share.modal.subtitle" var="shareSubtitle"    />
<spring:message code="product.share.copyBtn"        var="copyLabel"        />
<spring:message code="product.share.via"            var="shareViaLabel"    />
<spring:message code="product.share.whatsapp.aria"  var="whatsappAria"     />
<spring:message code="product.share.facebook.aria"  var="facebookAria"     />
<spring:message code="confirm.close"                var="closeLabel"       />

<c:set var="safeId"  value="${fn:escapeXml(modalId)}" />
<c:set var="labelId" value="${safeId}-label" />

<div class="modal fade"
     id="${safeId}"
     tabindex="-1"
     aria-labelledby="${labelId}"
     aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

            <button type="button"
                    class="btn-close position-absolute modal-close-corner"
                    data-bs-dismiss="modal"
                    aria-label="${closeLabel}"></button>

            <div class="px-4 pt-4 pb-0 text-center">
                <div class="share-modal__icon feedback-modal__icon feedback-modal__icon--success mb-3">
                    <i class="bi bi-share-fill feedback-modal__icon-glyph"></i>
                </div>
                <h5 class="feedback-modal__title mb-1" id="${labelId}">
                    <c:out value="${shareTitle}" />
                </h5>
                <p class="feedback-modal__body mb-0">
                    <c:out value="${shareSubtitle}" />
                </p>
            </div>

            <div class="px-4 pt-3 pb-4">
                <div class="share-modal__url-group">
                    <input id="${safeId}-url"
                           type="text"
                           class="share-modal__url-input"
                           value="${fn:escapeXml(shareUrl)}"
                           readonly
                           aria-label="${fn:escapeXml(shareTitle)}" />
                    <button type="button"
                            id="${safeId}-copy-btn"
                            class="btn btn-custom btn-sm-custom share-modal__copy-btn"
                            aria-label="${fn:escapeXml(copyLabel)}">
                        <i class="bi bi-copy" aria-hidden="true"></i>
                    </button>
                </div>

                <p class="share-modal__social-label">
                    <c:out value="${shareViaLabel}" />
                </p>
                <div class="share-modal__social-row">
                    <a id="${safeId}-whatsapp"
                       href="#"
                       target="_blank"
                       rel="noopener noreferrer"
                       class="share-modal__social-pill share-modal__social-pill--whatsapp"
                       aria-label="${fn:escapeXml(whatsappAria)}">
                        <i class="bi bi-whatsapp" aria-hidden="true"></i>
                        <span>WhatsApp</span>
                    </a>
                    <a id="${safeId}-facebook"
                       href="#"
                       target="_blank"
                       rel="noopener noreferrer"
                       class="share-modal__social-pill share-modal__social-pill--facebook"
                       aria-label="${fn:escapeXml(facebookAria)}">
                        <i class="bi bi-facebook" aria-hidden="true"></i>
                        <span>Facebook</span>
                    </a>
                </div>
            </div>

        </div>
    </div>
</div>
