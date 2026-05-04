<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="confirm.close" var="closeLabel"/>

<%@ attribute name="modalId"        required="true"  type="java.lang.String" %>
<%@ attribute name="iconClass"      required="true"  type="java.lang.String" %>
<%@ attribute name="iconTone"       required="false" type="java.lang.String" %>
<%@ attribute name="title"          required="true"  type="java.lang.String" %>
<%@ attribute name="body"           required="true"  type="java.lang.String" %>
<%@ attribute name="ctaText"        required="true"  type="java.lang.String" %>
<%@ attribute name="staticBackdrop" required="false" type="java.lang.Boolean" %>

<c:set var="safeId"   value="${fn:escapeXml(modalId)}" />
<c:set var="labelId"  value="${safeId}-label" />
<c:if test="${empty iconTone}">       <c:set var="iconTone"       value="success" /> </c:if>
<c:if test="${empty staticBackdrop}"> <c:set var="staticBackdrop" value="${false}" /> </c:if>

<c:set var="iconBgClass"
       value="feedback-modal__icon ${iconTone eq 'danger' ? 'feedback-modal__icon--danger' : 'feedback-modal__icon--success'} mb-3" />
<c:set var="iconGlyphClass"
       value="${iconClass} feedback-modal__icon-glyph${iconTone eq 'danger' ? ' feedback-modal__icon-glyph--danger' : ''}" />

<div class="modal fade"
     id="${safeId}"
     tabindex="-1"
     aria-labelledby="${labelId}"
     aria-hidden="true"
     <c:if test="${staticBackdrop}">data-bs-backdrop="static" data-bs-keyboard="false"</c:if>>
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

            <c:if test="${not staticBackdrop}">
                <button type="button" class="btn-close position-absolute modal-close-corner"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>
            </c:if>

            <div class="px-4 pt-4 pb-0 text-center">
                <div class="${iconBgClass}">
                    <i class="${iconGlyphClass}"></i>
                </div>
                <h5 class="feedback-modal__title mb-0" id="${labelId}">
                    <c:out value="${title}" />
                </h5>
            </div>

            <div class="px-4 pt-3 pb-2 text-center">
                <p class="feedback-modal__body mb-0">
                    <c:out value="${body}" />
                </p>
            </div>

            <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                <button type="button"
                        class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                        data-bs-dismiss="modal">
                    <c:out value="${ctaText}" />
                </button>
            </div>

        </div>
    </div>
</div>
