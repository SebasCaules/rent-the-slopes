<%@ tag language="java" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"   uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"  uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%-- =========================================================================
     <paw:page-header>
     Canonical header block: optional back-link + title + optional subtitle
     + optional count line + optional right-aligned action slot (body).

     Attributes:
       - title           (required) i18n-resolved label string.
       - titleCssClass   (optional) defaults to "publish-hero__title mb-2".
       - subtitle        (optional) i18n-resolved description text below the title.
       - subtitleCssClass (optional) defaults to "page-header__subtitle".
       - count           (optional) integer quantity; rendered with countLabel below subtitle.
       - countLabel      (optional) i18n-resolved noun to accompany count (e.g. "productos encontrados").
       - backHref        (optional) URL; when present, renders <paw:back-link>.
       - backText        (required iff backHref present) i18n-resolved label.
       - cssClass        (optional) composed onto outer <header>
                          (e.g. "admin-header", "dashboard-header").
       - Body            rendered as right-aligned action slot in title row.
     ========================================================================= --%>

<%@ attribute name="title"            required="true"  type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="titleCssClass"    required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="subtitle"         required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="subtitleCssClass" required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="count"            required="false" type="java.lang.Integer" rtexprvalue="true" %>
<%@ attribute name="countLabel"       required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="backHref"         required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="backText"         required="false" type="java.lang.String"  rtexprvalue="true" %>
<%@ attribute name="cssClass"         required="false" type="java.lang.String"  rtexprvalue="true" %>

<c:set var="titleClasses" value="${not empty titleCssClass ? titleCssClass : 'publish-hero__title mb-2'}"/>
<c:set var="subtitleClasses" value="${not empty subtitleCssClass ? subtitleCssClass : 'page-header__subtitle'}"/>
<c:set var="headerClasses" value="page-header"/>
<c:if test="${not empty cssClass}">
    <c:set var="headerClasses" value="${headerClasses} ${cssClass}"/>
</c:if>

<c:if test="${not empty backHref}">
    <paw:back-link href="${backHref}" text="${backText}" cssClass="mb-3"/>
</c:if>

<header class="${headerClasses}">
    <div class="page-header__title-row d-flex justify-content-between align-items-center">
        <paw:h1 cssClass="${titleClasses}" text="${title}"/>
        <jsp:doBody/>
    </div>
    <c:if test="${not empty subtitle}">
        <p class="${subtitleClasses}"><c:out value="${subtitle}"/></p>
    </c:if>
    <c:if test="${count != null}">
        <p class="page-header__count">
            <c:out value="${count}"/>
            <c:if test="${not empty countLabel}">&nbsp;<c:out value="${countLabel}"/></c:if>
        </p>
    </c:if>
</header>
