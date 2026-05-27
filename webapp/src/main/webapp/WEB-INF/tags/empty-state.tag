<%@ tag language="java" pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%--
    Canonical empty-state shell.

    Renders a centered, vertically-padded block with:
      - icon disc (uses .empty-state__icon — same shape across all variants)
      - h2 title
      - optional description paragraph
      - optional CTA button (primary, large) via ctaText + ctaHref
      - optional body content (jsp:doBody) for custom action markup

    Use this for "the list is empty" placeholders on full-page lists
    (favorites, history, my-listings, my-listings/reports, my-listings/product-reports,
    catalog). Variants like `admin-empty` and `dashboard-empty` are deliberately
    distinct (dashed-border callout look) and stay as-is.

    Attributes:
      icon         — Bootstrap icon class (e.g. "bi-heart"); rendered inside the disc.
      title        — heading text.
      description  — optional supporting paragraph.
      ctaText      — optional primary button label.
      ctaHref      — optional primary button href.
      variant      — optional visual variant:
                       "" / "hero" (default) — big icon disc, used for full-page empties.
                       "compact"             — same shell but plain (no disc background),
                                               for in-section empties (my-listings/*).
      cssClass     — optional extra class on the outer wrapper.
--%>

<%@ attribute name="icon"        required="true"  type="java.lang.String" %>
<%@ attribute name="title"       required="true"  type="java.lang.String" %>
<%@ attribute name="description" required="false" type="java.lang.String" %>
<%@ attribute name="ctaText"     required="false" type="java.lang.String" %>
<%@ attribute name="ctaHref"     required="false" type="java.lang.String" %>
<%@ attribute name="variant"     required="false" type="java.lang.String" %>
<%@ attribute name="cssClass"    required="false" type="java.lang.String" %>

<c:set var="emptyVariant" value="${empty variant ? 'hero' : variant}" />
<c:set var="shellClass" value="empty-state empty-state--${emptyVariant}" />
<c:if test="${not empty cssClass}">
    <c:set var="shellClass" value="${shellClass} ${cssClass}" />
</c:if>

<div class="${shellClass}">
    <div class="empty-state__icon" aria-hidden="true">
        <i class="bi ${fn:escapeXml(icon)}"></i>
    </div>
    <paw:h2 text="${title}" cssClass="empty-state__title" />
    <c:if test="${not empty description}">
        <paw:p text="${description}" cssClass="empty-state__description" />
    </c:if>
    <c:if test="${not empty ctaText and not empty ctaHref}">
        <div class="empty-state__cta">
            <paw:button text="${ctaText}" variant="primary" size="lg" href="${ctaHref}" />
        </div>
    </c:if>
    <jsp:doBody />
</div>
