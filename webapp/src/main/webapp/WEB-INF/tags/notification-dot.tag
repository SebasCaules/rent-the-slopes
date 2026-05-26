<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%--
    Renders a small red notification dot positioned absolutely over its parent.
    The parent must establish a positioning context (position: relative).

    Attributes:
      show     — boolean, mandatory. When false, nothing renders.
      ariaLabel — accessible description of WHY there's a notification.
      variant  — optional: "default" (8px corner dot) or "inline" (6px inline dot for menu items).
--%>

<%@ attribute name="show" required="false" type="java.lang.Boolean" %>
<%@ attribute name="ariaLabel" required="true" type="java.lang.String" %>
<%@ attribute name="variant" required="false" type="java.lang.String" %>

<c:if test="${not empty show and show}">
    <c:set var="dotClass" value="notification-dot" />
    <c:choose>
        <c:when test="${variant eq 'inline'}">
            <c:set var="dotClass" value="${dotClass} notification-dot--inline" />
        </c:when>
        <c:when test="${variant eq 'tab'}">
            <c:set var="dotClass" value="${dotClass} notification-dot--tab" />
        </c:when>
        <c:otherwise>
            <c:set var="dotClass" value="${dotClass} notification-dot--corner" />
        </c:otherwise>
    </c:choose>
    <span class="${dotClass}" role="status" aria-label="<c:out value='${ariaLabel}'/>"></span>
</c:if>
