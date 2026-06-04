<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>

<%-- =========================================================================
     <paw:expandable-text>
     Reusable, accessible "read more / read less" block. The author's text is
     clamped to a fixed number of lines; a subtle text-link toggle expands it.
     JS (expandable-text.js, loaded globally with defer) hides the toggle when
     the text does not actually overflow, so short text shows no useless control.

     Labels are resolved by the tag via common.showMore / common.showLess.
     Line breaks in the source text are preserved visually (CSS white-space:
     pre-wrap). The raw text is always escaped with <c:out>.

     Public contract:
       <paw:expandable-text text="${someUserText}" id="report-comments" lines="5"/>

     Attributes:
       - text     (required) raw user-provided text; escaped + pre-wrapped
       - id       (required) unique per instance; wires aria-controls + DOM hook
       - lines    (optional) lines before clamping; "3" or "5" (default "5")
       - cssClass (optional) extra class appended to the content element
     ========================================================================= --%>

<%@ attribute name="text"     required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="id"       required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="lines"    required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>

<%-- Map the lines attribute to a predefined clamp class (default clamp-5). --%>
<c:choose>
    <c:when test="${lines eq '3'}">
        <c:set var="clampClass" value="expandable-text__content--clamp-3"/>
    </c:when>
    <c:otherwise>
        <c:set var="clampClass" value="expandable-text__content--clamp-5"/>
    </c:otherwise>
</c:choose>

<c:set var="contentClasses" value="expandable-text__content ${clampClass}"/>
<c:if test="${not empty cssClass}">
    <c:set var="contentClasses" value="${contentClasses} ${cssClass}"/>
</c:if>

<div class="expandable-text" data-expandable-text>
    <div id="${fn:escapeXml(id)}-content"
         class="${contentClasses}"><c:out value="${text}"/></div>

    <button type="button"
            class="expandable-text__toggle"
            aria-expanded="false"
            aria-controls="${fn:escapeXml(id)}-content">
        <span class="expandable-text__more-label">
            <spring:message code="common.showMore"/>
        </span>
        <span class="expandable-text__less-label">
            <spring:message code="common.showLess"/>
        </span>
        <i class="bi bi-chevron-down expandable-text__chevron" aria-hidden="true"></i>
    </button>
</div>
