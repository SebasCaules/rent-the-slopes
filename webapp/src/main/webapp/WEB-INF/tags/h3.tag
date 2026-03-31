<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="text" required="false" %>
<%@ attribute name="color" required="false" %>
<%@ attribute name="truncate" required="false" type="java.lang.Boolean" %>
<%@ attribute name="cssClass" required="false" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<c:set var="txt" value="${not empty text ? text : ''}" />
<c:set var="c" value="${not empty color ? color : ''}" />
<c:set var="extra" value="${not empty cssClass ? cssClass : ''}" />
<c:set var="truncateClass" value="${truncate ? 'text-h3--truncate' : ''}" />
<c:set var="colorClass" value="${not empty c ? 'text-color-' += c : ''}" />

<h3 class="text text-h3 ${truncateClass} ${colorClass} ${extra}">
  <c:out value="${txt}" />
</h3>
