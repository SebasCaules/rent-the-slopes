<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="text" required="false" %>
<%@ attribute name="color" required="false" %>
<%@ attribute name="variant" required="false" %>
<%@ attribute name="cssClass" required="false" %>

<c:set var="txt" value="${not empty text ? text : ''}" />
<c:set var="c" value="${not empty color ? color : ''}" />
<c:set var="v" value="${not empty variant ? variant : ''}" />
<c:set var="extra" value="${not empty cssClass ? cssClass : ''}" />
<c:set var="variantClass" value="${not empty v ? 'text-h1--' += v : ''}" />
<c:set var="colorClass" value="${not empty c ? 'text-color-' += c : ''}" />

<h1 class="text text-h1 ${variantClass} ${colorClass} ${extra}">
  <c:choose>
    <c:when test="${not empty text}">
      <c:out value="${txt}" />
    </c:when>
    <c:otherwise>
      <jsp:doBody />
    </c:otherwise>
  </c:choose>
</h1>
