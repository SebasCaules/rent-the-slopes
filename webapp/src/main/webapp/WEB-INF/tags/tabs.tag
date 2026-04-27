<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%-- Generic tabs renderer. Items must expose: slug, labelCode, count (nullable),
     href, active (boolean), urgent (boolean). Works with any bean or Map exposing
     those properties via EL. --%>
<%@ attribute name="items"     required="true" type="java.util.List" %>
<%@ attribute name="size"      required="false" type="java.lang.String" %>
<%@ attribute name="ariaLabel" required="false" type="java.lang.String" %>
<%@ attribute name="cssClass"  required="false" type="java.lang.String" %>

<c:set var="resolvedSize" value="${empty size ? 'md' : size}" />
<c:set var="navClass" value="paw-tabs paw-tabs--${resolvedSize}" />
<c:if test="${not empty cssClass}">
    <c:set var="navClass" value="${navClass} ${cssClass}" />
</c:if>

<nav class="${navClass}" role="tablist" <c:if test="${not empty ariaLabel}">aria-label="<c:out value='${ariaLabel}'/>"</c:if>>
    <c:forEach var="item" items="${items}">
        <c:set var="itemActive" value="${item.active eq true}" />
        <c:set var="hasCount" value="${not empty item.count}" />
        <c:set var="badgeUrgent" value="${item.urgent eq true and hasCount and item.count gt 0}" />
        <c:set var="tabClass" value="paw-tabs__item" />
        <c:if test="${itemActive}">
            <c:set var="tabClass" value="${tabClass} paw-tabs__item--active" />
        </c:if>

        <a class="${tabClass}"
           role="tab"
           aria-selected="${itemActive}"
           href="<c:out value='${item.href}'/>">
            <span class="paw-tabs__label">
                <spring:message code="${item.labelCode}" />
            </span>
            <c:if test="${hasCount}">
                <c:set var="badgeClass" value="paw-tabs__badge" />
                <c:if test="${item.count == 0}">
                    <c:set var="badgeClass" value="${badgeClass} paw-tabs__badge--empty" />
                </c:if>
                <c:if test="${badgeUrgent and not itemActive}">
                    <c:set var="badgeClass" value="${badgeClass} paw-tabs__badge--urgent" />
                </c:if>
                <span class="${badgeClass}"><c:out value="${item.count}" /></span>
            </c:if>
        </a>
    </c:forEach>
</nav>
