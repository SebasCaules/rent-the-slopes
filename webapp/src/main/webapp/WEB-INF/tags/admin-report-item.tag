<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%--
  Canonical "one report in a list" card. Single source of truth for how a report is rendered
  across every admin surface (reports-by-product dashboard, the repeated-reports modal for a
  product or a reported user, etc.). Header: #id + status badge + created date. Body: a
  definition list with product (optional), reporter (avatar + email), reason (reason-chip) and
  comment. Footer: a "view detail" CTA. All user text is escaped with c:out.
--%>
<%@ attribute name="report"   required="true"  type="ar.edu.itba.paw.models.Report" %>
<%@ attribute name="showProduct"             required="false" type="java.lang.Boolean" %>
<%@ attribute name="coverImageByProductId"   required="false" type="java.util.Map" %>
<%@ attribute name="profilePictureByUserId"  required="false" type="java.util.Map" %>

<spring:message code="admin.report.item.product"    var="lblItemProduct"/>
<spring:message code="admin.report.item.reporter"   var="lblItemReporter"/>
<spring:message code="admin.report.item.reason"     var="lblItemReason"/>
<spring:message code="admin.report.item.comments"   var="lblItemComments"/>
<spring:message code="admin.report.item.viewDetail" var="lblItemViewDetail"/>

<c:url var="reportItemDetailUrl"  value="/admin/reports/${report.id}"/>
<c:url var="reportItemProductUrl" value="/products/${report.product.id}"/>

<spring:message code="report.status.${report.status}" var="reportItemStatusLbl"/>
<spring:message code="report.reason.${report.reason}" var="reportItemReasonLbl"/>

<c:set var="reportItemStatusClass" value="admin-report-badge--rejected"/>
<c:if test="${report.status == 'PENDING'}"><c:set var="reportItemStatusClass" value="admin-report-badge--pending"/></c:if>
<c:if test="${report.status == 'RESOLVED'}"><c:set var="reportItemStatusClass" value="admin-report-badge--resolved"/></c:if>

<c:set var="reportItemReasonModifier" value=""/>
<c:if test="${report.reason == 'INAPPROPRIATE_CONTENT'}"><c:set var="reportItemReasonModifier" value="reason-chip--inappropriate"/></c:if>
<c:if test="${report.reason == 'FRAUDULENT_LISTING'}"><c:set var="reportItemReasonModifier" value="reason-chip--fraudulent"/></c:if>
<c:if test="${report.reason == 'MISLEADING_INFO'}"><c:set var="reportItemReasonModifier" value="reason-chip--misleading"/></c:if>
<c:if test="${report.reason == 'PROHIBITED_ITEM'}"><c:set var="reportItemReasonModifier" value="reason-chip--prohibited"/></c:if>
<c:if test="${report.reason == 'SPAM_DUPLICATE'}"><c:set var="reportItemReasonModifier" value="reason-chip--spam"/></c:if>
<c:if test="${report.reason == 'OTHER'}"><c:set var="reportItemReasonModifier" value="reason-chip--other"/></c:if>

<c:set var="reportItemCreated" value="${fn:replace(fn:substring(report.createdAt, 0, 16), 'T', ' ')}"/>

<li class="admin-report-item">
    <div class="admin-report-item__head">
        <span class="admin-report-item__id">#<c:out value="${report.id}"/></span>
        <span class="admin-report-badge ${reportItemStatusClass}">
            <c:out value="${reportItemStatusLbl}"/>
        </span>
        <span class="admin-report-item__date">
            <i class="bi bi-clock" aria-hidden="true"></i>
            <c:out value="${reportItemCreated}"/>
        </span>
    </div>

    <dl class="admin-report-item__meta">
        <c:if test="${showProduct eq true}">
            <c:set var="reportItemCoverId" value="${coverImageByProductId[report.product.id]}"/>
            <div class="admin-report-item__meta-row">
                <dt><c:out value="${lblItemProduct}"/></dt>
                <dd class="admin-report-item__media-cell">
                    <c:choose>
                        <c:when test="${not empty reportItemCoverId}">
                            <c:url var="reportItemCoverUrl" value="/images/${reportItemCoverId}"/>
                            <img class="admin-report-item__cover" src="${reportItemCoverUrl}"
                                 alt="<c:out value='${report.product.title}'/>"/>
                        </c:when>
                        <c:otherwise>
                            <c:url var="reportItemPlaceholderUrl" value="/assets/images/product-placeholder.jpg"/>
                            <img class="admin-report-item__cover admin-report-item__cover--placeholder"
                                 src="${reportItemPlaceholderUrl}" alt=""/>
                        </c:otherwise>
                    </c:choose>
                    <a href="${reportItemProductUrl}" class="admin-report-item__link">
                        <c:out value="${report.product.title}"/>
                    </a>
                </dd>
            </div>
        </c:if>

        <c:set var="reportItemReporterAvatarId" value="${profilePictureByUserId[report.reporter.id]}"/>
        <div class="admin-report-item__meta-row">
            <dt><c:out value="${lblItemReporter}"/></dt>
            <dd class="admin-report-item__media-cell">
                <c:choose>
                    <c:when test="${not empty reportItemReporterAvatarId}">
                        <c:url var="reportItemAvatarUrl" value="/images/${reportItemReporterAvatarId}"/>
                        <img class="admin-report-item__avatar" src="${reportItemAvatarUrl}" alt=""/>
                    </c:when>
                    <c:otherwise>
                        <span class="admin-report-item__avatar admin-report-item__avatar--placeholder" aria-hidden="true">
                            <i class="bi bi-person-fill"></i>
                        </span>
                    </c:otherwise>
                </c:choose>
                <span class="admin-report-item__reporter-email"><c:out value="${report.reporter.email}"/></span>
            </dd>
        </div>

        <div class="admin-report-item__meta-row">
            <dt><c:out value="${lblItemReason}"/></dt>
            <dd>
                <span class="reason-chip ${reportItemReasonModifier}">
                    <span class="reason-chip__dot" aria-hidden="true"></span>
                    <c:out value="${reportItemReasonLbl}"/>
                </span>
            </dd>
        </div>

        <c:if test="${not empty report.comments}">
            <div class="admin-report-item__meta-row">
                <dt><c:out value="${lblItemComments}"/></dt>
                <dd class="admin-report-item__comment"><c:out value="${report.comments}"/></dd>
            </div>
        </c:if>
    </dl>

    <div class="admin-report-item__actions">
        <a href="${reportItemDetailUrl}" class="btn btn-custom btn-outline-custom btn-sm-custom">
            <i class="bi bi-eye-fill btn-custom__icon" aria-hidden="true"></i>
            <c:out value="${lblItemViewDetail}"/>
        </a>
    </div>
</li>
