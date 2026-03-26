<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="text" required="false" %>
<%@ attribute name="color" required="false" %>
<%@ attribute name="cssClass" required="false" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<c:set var="txt" value="${not empty text ? text : ''}" />
<c:set var="c" value="${not empty color ? color : 'prussian-blue'}" />
<c:set var="extra" value="${not empty cssClass ? cssClass : ''}" />

<h1 class="text text-h1 text-color-${c} ${extra}">
  <c:out value="${txt}" />
</h1>
