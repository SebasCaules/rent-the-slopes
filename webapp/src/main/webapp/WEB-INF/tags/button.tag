<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="id"   required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="text" required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="variant" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="size" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="type" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="onclick" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="href" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="iconClass" required="false" type="java.lang.String" rtexprvalue="true" %>
<%-- Bootstrap modal data-attributes (rendered only when set) --%>
<%@ attribute name="bsToggle" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="bsTarget" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="bsDismiss" required="false" type="java.lang.String" rtexprvalue="true" %>
<%-- Auto-spinner contract (head.jsp submit handler reads these) --%>
<%@ attribute name="noSpinner" required="false" type="java.lang.Boolean" rtexprvalue="true" %>
<%@ attribute name="loadingText" required="false" type="java.lang.String" rtexprvalue="true" %>
<%-- Accessibility --%>
<%@ attribute name="ariaLabel" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="title" required="false" type="java.lang.String" rtexprvalue="true" %>

<c:set var="buttonVariantClass" value="btn-primary-custom" />
<c:choose>
    <c:when test="${variant eq 'secondary'}">
        <c:set var="buttonVariantClass" value="btn-secondary-custom" />
    </c:when>
    <c:when test="${variant eq 'outline'}">
        <c:set var="buttonVariantClass" value="btn-outline-custom" />
    </c:when>
    <c:when test="${variant eq 'danger'}">
        <c:set var="buttonVariantClass" value="btn-danger-custom" />
    </c:when>
    <c:when test="${variant eq 'danger-soft'}">
        <c:set var="buttonVariantClass" value="btn-danger-soft-custom" />
    </c:when>
    <c:when test="${variant eq 'success'}">
        <c:set var="buttonVariantClass" value="btn-success-custom" />
    </c:when>
    <c:when test="${variant eq 'success-soft'}">
        <c:set var="buttonVariantClass" value="btn-success-soft-custom" />
    </c:when>
</c:choose>

<c:set var="buttonSizeClass" value="btn-md-custom" />
<c:choose>
    <c:when test="${size eq 'sm'}">
        <c:set var="buttonSizeClass" value="btn-sm-custom" />
    </c:when>
    <c:when test="${size eq 'lg'}">
        <c:set var="buttonSizeClass" value="btn-lg-custom" />
    </c:when>
</c:choose>

<c:set var="buttonType" value="button" />
<c:choose>
    <c:when test="${type eq 'submit'}">
        <c:set var="buttonType" value="submit" />
    </c:when>
    <c:when test="${type eq 'reset'}">
        <c:set var="buttonType" value="reset" />
    </c:when>
    <c:when test="${type eq 'button'}">
        <c:set var="buttonType" value="button" />
    </c:when>
</c:choose>

<c:set var="buttonClasses" value="btn btn-custom ${buttonVariantClass} ${buttonSizeClass}" />
<c:if test="${not empty cssClass}">
    <c:set var="buttonClasses" value="${buttonClasses} ${cssClass}" />
</c:if>

<c:choose>
    <c:when test="${not empty href}">
        <a href="${href}"
           class="${buttonClasses}"
           <c:if test="${not empty id}"> id="${fn:escapeXml(id)}"</c:if>
           <c:if test="${disabled eq true}"> aria-disabled="true" tabindex="-1"</c:if>
           <c:if test="${not empty onclick}"> onclick="${fn:escapeXml(onclick)}"</c:if>
           <c:if test="${not empty bsToggle}"> data-bs-toggle="${fn:escapeXml(bsToggle)}"</c:if>
           <c:if test="${not empty bsTarget}"> data-bs-target="${fn:escapeXml(bsTarget)}"</c:if>
           <c:if test="${not empty bsDismiss}"> data-bs-dismiss="${fn:escapeXml(bsDismiss)}"</c:if>
           <c:if test="${not empty ariaLabel}"> aria-label="${fn:escapeXml(ariaLabel)}"</c:if>
           <c:if test="${not empty title}"> title="${fn:escapeXml(title)}"</c:if>>
            <c:if test="${not empty iconClass}">
                <i class="bi ${fn:escapeXml(iconClass)} btn-custom__icon" aria-hidden="true"></i>
            </c:if>
            <c:out value="${text}" />
        </a>
    </c:when>

    <c:otherwise>
        <button type="${buttonType}" class="${buttonClasses}"
                <c:if test="${not empty id}"> id="${fn:escapeXml(id)}"</c:if>
                <c:if test="${disabled eq true}"> disabled="disabled"</c:if>
                <c:if test="${not empty onclick}"> onclick="${fn:escapeXml(onclick)}"</c:if>
                <c:if test="${not empty bsToggle}"> data-bs-toggle="${fn:escapeXml(bsToggle)}"</c:if>
                <c:if test="${not empty bsTarget}"> data-bs-target="${fn:escapeXml(bsTarget)}"</c:if>
                <c:if test="${not empty bsDismiss}"> data-bs-dismiss="${fn:escapeXml(bsDismiss)}"</c:if>
                <c:if test="${noSpinner eq true}"> data-no-spinner</c:if>
                <c:if test="${not empty loadingText}"> data-loading-text="${fn:escapeXml(loadingText)}"</c:if>
                <c:if test="${not empty ariaLabel}"> aria-label="${fn:escapeXml(ariaLabel)}"</c:if>
                <c:if test="${not empty title}"> title="${fn:escapeXml(title)}"</c:if>>
            <c:if test="${not empty iconClass}">
                <i class="bi ${fn:escapeXml(iconClass)} btn-custom__icon" aria-hidden="true"></i>
            </c:if>
            <c:out value="${text}" />
        </button>
    </c:otherwise>
</c:choose>