<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"   uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%-- =========================================================================
     <paw:empty-state>
     Canonical empty-state block: round accent icon badge + title + optional
     description + optional primary CTA.

     Strings are i18n-resolved by the caller (same convention as page-header.tag).
     CTA renders only when both ctaText and ctaHref are present.

     Attributes:
       - icon        (required) Bootstrap-icon class, e.g. "bi-heart"
       - title       (required) resolved heading text
       - description (optional) resolved body text
       - ctaText     (optional) resolved button label
       - ctaHref     (optional) button target URL
       - compact     (optional) tighter vertical padding for use inside dense
                     panels/tables (e.g. admin views); same accent badge + h2.
     ========================================================================= --%>

<%@ attribute name="icon"        required="true"  type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="title"       required="true"  type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="description" required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="ctaText"     required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="ctaHref"     required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="compact"     required="false" type="java.lang.Boolean" rtexprvalue="true" %>

<div class="empty-state${compact ? ' empty-state--compact' : ''}">
    <div class="empty-state__icon" aria-hidden="true"><i class="bi ${icon}"></i></div>
    <c:choose>
        <c:when test="${compact}">
            <%-- Plain h2 without text-h2 so compact CSS has full control over font-size. --%>
            <h2 class="empty-state__title"><c:out value="${title}"/></h2>
        </c:when>
        <c:otherwise>
            <paw:h2 text="${title}" cssClass="empty-state__title"/>
        </c:otherwise>
    </c:choose>
    <c:if test="${not empty description}">
        <paw:p text="${description}" cssClass="empty-state__desc"/>
    </c:if>
    <c:if test="${not empty ctaText and not empty ctaHref}">
        <paw:button text="${ctaText}" variant="primary" size="lg" href="${ctaHref}"/>
    </c:if>
</div>
