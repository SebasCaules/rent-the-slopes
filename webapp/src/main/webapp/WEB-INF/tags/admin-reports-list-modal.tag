<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt"    uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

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
<spring:message code="admin.reports.repeated.modal.column.reporter" var="reporterLabel"/>
<spring:message code="admin.reports.repeated.modal.column.reason"   var="reasonLabel"/>
<spring:message code="admin.reports.repeated.modal.column.status"   var="statusLabel"/>
<spring:message code="admin.reports.repeated.modal.column.created"  var="createdLabel"/>
<spring:message code="admin.reports.repeated.modal.column.comments" var="commentsLabel"/>
<spring:message code="admin.reports.repeated.modal.column.product"  var="productLabel"/>
<spring:message code="admin.reports.repeated.modal.action.view"     var="viewLabel"/>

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
                        <ul class="admin-reports-modal__list">
                            <c:forEach var="r" items="${reports}">
                                <c:url var="reportDetailUrl" value="/admin/reports/${r.id}"/>
                                <c:url var="productDetailUrl" value="/products/${r.product.id}"/>
                                <spring:message code="report.status.${r.status}" var="rStatusLabel"/>
                                <spring:message code="report.reason.${r.reason}" var="rReasonLabel"/>
                                <c:set var="statusClass" value="admin-report-badge--rejected"/>
                                <c:if test="${r.status == 'PENDING'}"><c:set var="statusClass" value="admin-report-badge--pending"/></c:if>
                                <c:if test="${r.status == 'RESOLVED'}"><c:set var="statusClass" value="admin-report-badge--resolved"/></c:if>
                                <c:set var="createdMinutes" value="${fn:substring(r.createdAt, 0, 16)}"/>
                                <fmt:parseDate value="${createdMinutes}" pattern="yyyy-MM-dd'T'HH:mm" type="both" var="createdDate"/>
                                <fmt:formatDate value="${createdDate}" pattern="yyyy-MM-dd HH:mm" var="createdDisplay"/>

                                <li class="admin-reports-modal__item">
                                    <div class="admin-reports-modal__item-row">
                                        <span class="admin-reports-modal__item-id">#<c:out value="${r.id}"/></span>
                                        <span class="admin-report-badge ${statusClass}">
                                            <c:out value="${rStatusLabel}"/>
                                        </span>
                                        <span class="admin-reports-modal__item-date">
                                            <i class="bi bi-clock" aria-hidden="true"></i>
                                            <c:out value="${createdDisplay}"/>
                                        </span>
                                    </div>

                                    <dl class="admin-reports-modal__meta">
                                        <c:if test="${showProductColumn eq true}">
                                            <c:set var="itemCoverImageId" value="${coverImageByProductId[r.product.id]}"/>
                                            <div class="admin-reports-modal__meta-row">
                                                <dt><c:out value="${productLabel}"/></dt>
                                                <dd class="admin-reports-modal__product-cell">
                                                    <c:choose>
                                                        <c:when test="${not empty itemCoverImageId}">
                                                            <c:url var="itemCoverUrl" value="/images/${itemCoverImageId}"/>
                                                            <img class="admin-reports-modal__item-cover"
                                                                 src="${itemCoverUrl}"
                                                                 alt="<c:out value='${r.product.title}'/>"/>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <c:url var="itemPlaceholderUrl" value="/assets/images/product-placeholder.jpg"/>
                                                            <img class="admin-reports-modal__item-cover admin-reports-modal__item-cover--placeholder"
                                                                 src="${itemPlaceholderUrl}"
                                                                 alt=""/>
                                                        </c:otherwise>
                                                    </c:choose>
                                                    <a href="${productDetailUrl}" class="admin-reports-modal__link">
                                                        <c:out value="${r.product.title}"/>
                                                    </a>
                                                </dd>
                                            </div>
                                        </c:if>
                                        <c:set var="reporterAvatarId" value="${profilePictureByUserId[r.reporter.id]}"/>
                                        <div class="admin-reports-modal__meta-row">
                                            <dt><c:out value="${reporterLabel}"/></dt>
                                            <dd class="admin-reports-modal__reporter-cell">
                                                <c:choose>
                                                    <c:when test="${not empty reporterAvatarId}">
                                                        <c:url var="reporterAvatarUrl" value="/images/${reporterAvatarId}"/>
                                                        <img class="admin-reports-modal__item-avatar"
                                                             src="${reporterAvatarUrl}"
                                                             alt=""/>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span class="admin-reports-modal__item-avatar admin-reports-modal__item-avatar--placeholder"
                                                              aria-hidden="true">
                                                            <i class="bi bi-person-fill"></i>
                                                        </span>
                                                    </c:otherwise>
                                                </c:choose>
                                                <span><c:out value="${r.reporter.email}"/></span>
                                            </dd>
                                        </div>
                                        <div class="admin-reports-modal__meta-row">
                                            <dt><c:out value="${reasonLabel}"/></dt>
                                            <dd><c:out value="${rReasonLabel}"/></dd>
                                        </div>
                                        <c:if test="${not empty r.comments}">
                                            <div class="admin-reports-modal__meta-row admin-reports-modal__meta-row--comments">
                                                <dt><c:out value="${commentsLabel}"/></dt>
                                                <dd><c:out value="${r.comments}"/></dd>
                                            </div>
                                        </c:if>
                                    </dl>

                                    <div class="admin-reports-modal__item-actions">
                                        <a href="${reportDetailUrl}"
                                           class="btn btn-custom btn-outline-custom btn-sm-custom">
                                            <i class="bi bi-eye-fill btn-custom__icon" aria-hidden="true"></i>
                                            <c:out value="${viewLabel}"/>
                                        </a>
                                    </div>
                                </li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </div>

        </div>
    </div>
</div>
