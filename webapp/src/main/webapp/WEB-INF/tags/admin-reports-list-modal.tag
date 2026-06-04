<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<%@ attribute name="modalId"  required="true"  type="java.lang.String" %>
<%@ attribute name="title"    required="true"  type="java.lang.String" %>
<%@ attribute name="subtitle" required="false" type="java.lang.String" %>
<%@ attribute name="reports"  required="true"  type="java.util.List" %>
<%@ attribute name="showProductColumn"     required="false" type="java.lang.Boolean" %>
<%@ attribute name="headerCoverImageId"    required="false" type="java.lang.Long" %>
<%@ attribute name="headerAvatarId"        required="false" type="java.lang.Long" %>
<%@ attribute name="coverImageByProductId" required="false" type="java.util.Map" %>
<%@ attribute name="profilePictureByUserId" required="false" type="java.util.Map" %>

<spring:message code="admin.reports.repeated.modal.close"          var="closeLabel"/>
<spring:message code="admin.reports.repeated.modal.empty"          var="emptyLabel"/>

<c:set var="labelId" value="${modalId}-label"/>

<div class="modal fade admin-reports-modal"
     id="${fn:escapeXml(modalId)}"
     tabindex="-1"
     aria-labelledby="${fn:escapeXml(labelId)}"
     aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable modal-lg">
        <div class="modal-content border-0 shadow-lg rounded-4">

            <div class="modal-header admin-reports-modal__header">
                <c:if test="${not empty headerCoverImageId}">
                    <c:url var="headerCoverUrl" value="/images/${headerCoverImageId}"/>
                    <img class="admin-reports-modal__cover"
                         src="${headerCoverUrl}"
                         alt=""/>
                </c:if>
                <c:if test="${empty headerCoverImageId and not empty headerAvatarId}">
                    <c:url var="headerAvatarUrl" value="/images/${headerAvatarId}"/>
                    <img class="admin-reports-modal__avatar"
                         src="${headerAvatarUrl}"
                         alt=""/>
                </c:if>
                <div class="admin-reports-modal__heading">
                    <h5 class="modal-title admin-reports-modal__title" id="${fn:escapeXml(labelId)}">
                        <i class="bi bi-flag" aria-hidden="true"></i>
                        <c:out value="${title}"/>
                    </h5>
                    <c:if test="${not empty subtitle}">
                        <p class="admin-reports-modal__subtitle">
                            <c:out value="${subtitle}"/>
                        </p>
                    </c:if>
                </div>
                <button type="button" class="btn-close"
                        data-bs-dismiss="modal" aria-label="${closeLabel}"></button>
            </div>

            <div class="modal-body admin-reports-modal__body">
                <c:choose>
                    <c:when test="${empty reports}">
                        <p class="admin-reports-modal__empty">
                            <c:out value="${emptyLabel}"/>
                        </p>
                    </c:when>
                    <c:otherwise>
                        <ul class="admin-report-item-list">
                            <c:forEach var="r" items="${reports}">
                                <paw:admin-report-item report="${r}"
                                                       showProduct="${showProductColumn}"
                                                       coverImageByProductId="${coverImageByProductId}"
                                                       profilePictureByUserId="${profilePictureByUserId}"/>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </div>

        </div>
    </div>
</div>
