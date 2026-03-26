<%@ tag language="java" pageEncoding="UTF-8" %>

<%@ attribute name="text" required="true" %>
<%@ attribute name="color" required="false" %>
<%@ attribute name="mode" required="false" %>
<%@ attribute name="size" required="false" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" %>
<%@ attribute name="cssClass" required="false" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<c:set var="btnColor" value="${not empty color ? color : 'rich-cerulean'}" />
<c:set var="btnMode" value="${not empty mode ? mode : 'solid'}" />
<c:set var="btnSize" value="${not empty size ? size : 'md'}" />
<c:set var="btnDisabled" value="${disabled ne null ? disabled : false}" />
<c:set var="btnCssClass" value="${not empty cssClass ? cssClass : ''}" />

<c:set var="classes" value="btn btn-${btnSize} btn-${btnColor}-${btnMode} ${btnCssClass}" />

<button
    type="button"
    class="${classes}"
    <c:if test="${btnDisabled}">disabled="disabled"</c:if>>
    <c:out value="${text}" />
</button>