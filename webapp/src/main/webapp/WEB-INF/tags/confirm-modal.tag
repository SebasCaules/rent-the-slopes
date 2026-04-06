<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="modalId"     required="true"  type="java.lang.String" %>
<%@ attribute name="title"       required="false" type="java.lang.String" %>
<%@ attribute name="confirmText" required="false" type="java.lang.String" %>
<%@ attribute name="cancelText"  required="false" type="java.lang.String" %>

<c:set var="safeId"      value="${fn:escapeXml(modalId)}" />
<c:set var="labelId"     value="${safeId}-label" />
<c:set var="bodyId"      value="${safeId}-body" />
<c:set var="confirmBtnId" value="${safeId}-confirm-btn" />

<c:if test="${empty title}">       <c:set var="title"       value="¿Confirmar acción?" /> </c:if>
<c:if test="${empty confirmText}"> <c:set var="confirmText" value="Confirmar" /> </c:if>
<c:if test="${empty cancelText}">  <c:set var="cancelText"  value="Cancelar" /> </c:if>

<div class="modal fade"
     id="${safeId}"
     tabindex="-1"
     aria-labelledby="${labelId}"
     aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">

            <div class="modal-header border-0 px-4 pt-4 pb-2">
                <div>
                    <p class="text-uppercase fw-semibold mb-1"
                       style="font-size:.68rem;letter-spacing:.1em;color:#64748b;">
                        Rent The Slopes
                    </p>
                    <h5 class="modal-title fw-bold mb-0" id="${labelId}"
                        style="font-size:1.2rem;color:#0b132b;">
                        ${fn:escapeXml(title)}
                    </h5>
                </div>
                <button type="button" class="btn-close ms-auto"
                        data-bs-dismiss="modal" aria-label="Cerrar"></button>
            </div>

            <div class="modal-body px-4 pt-2 pb-3">
                <p id="${bodyId}" style="color:#475569;font-size:.95rem;margin:0;line-height:1.6;"></p>
            </div>

            <div class="modal-footer border-0 px-4 pb-4 pt-2 gap-2">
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
