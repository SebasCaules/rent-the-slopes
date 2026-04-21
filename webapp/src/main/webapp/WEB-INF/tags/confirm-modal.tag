<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="confirm.title.default" var="defaultTitle"/>
<spring:message code="confirm.btn.default"   var="defaultConfirm"/>
<spring:message code="confirm.cancel.default" var="defaultCancel"/>
<spring:message code="confirm.close"         var="closeLabel"/>

<%@ attribute name="modalId"     required="true"  type="java.lang.String" %>
<%@ attribute name="title"       required="false" type="java.lang.String" %>
<%@ attribute name="confirmText" required="false" type="java.lang.String" %>
<%@ attribute name="cancelText"  required="false" type="java.lang.String" %>

<c:set var="safeId"      value="${fn:escapeXml(modalId)}" />
<c:set var="labelId"     value="${safeId}-label" />
<c:set var="bodyId"      value="${safeId}-body" />
<c:set var="confirmBtnId" value="${safeId}-confirm-btn" />

<c:if test="${empty title}">       <c:set var="title"       value="${defaultTitle}" /> </c:if>
<c:if test="${empty confirmText}"> <c:set var="confirmText" value="${defaultConfirm}" /> </c:if>
<c:if test="${empty cancelText}">  <c:set var="cancelText"  value="${defaultCancel}" /> </c:if>

<div class="modal fade"
     id="${safeId}"
     tabindex="-1"
     aria-labelledby="${labelId}"
     aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4 position-relative">

            <button type="button" class="btn-close position-absolute"
                    style="top:1rem;right:1rem;z-index:1;"
                    data-bs-dismiss="modal" aria-label="${closeLabel}"></button>

            <div class="px-4 pt-4 pb-0 text-center">
                <div class="feedback-modal__icon mb-3"
                     id="${safeId}-icon-bg">
                    <i id="${safeId}-icon" class="feedback-modal__icon-glyph"></i>
                </div>
                <h5 class="fw-bold mb-0 feedback-modal__title" id="${labelId}">
                    ${fn:escapeXml(title)}
                </h5>
            </div>

            <div class="px-4 pt-3 pb-2 text-center">
                <p id="${bodyId}" class="feedback-modal__body"></p>
            </div>

            <div class="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
                <button type="button"
                        class="btn btn-custom btn-secondary-custom btn-md-custom"
                        data-bs-dismiss="modal">
                    <c:out value="${cancelText}" />
                </button>
                <button type="button"
                        id="${confirmBtnId}"
                        class="btn btn-custom btn-primary-custom btn-md-custom">
                    <c:out value="${confirmText}" />
                </button>
            </div>

        </div>
    </div>
</div>
