<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ attribute name="label" required="true" type="java.lang.String" %>
<%@ attribute name="value" required="true" type="java.lang.String" %>
<%@ attribute name="icon" required="false" type="java.lang.String" %>
<%@ attribute name="iconClass" required="false" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="resolvedIcon" value="${empty icon ? '+' : icon}" />

<c:set var="itemClass" value="product-attribute" />
<c:if test="${not empty cssClass}">
	<c:set var="itemClass" value="${itemClass} ${cssClass}" />
</c:if>

<div class="${itemClass}">
	<span class="product-attribute__icon" aria-hidden="true">
		<c:choose>
			<c:when test="${not empty iconClass}">
				<i class="bi ${iconClass}"></i>
			</c:when>
			<c:otherwise>
				<c:out value="${resolvedIcon}" />
			</c:otherwise>
		</c:choose>
	</span>

	<span class="product-attribute__text">
		<span class="product-attribute__label">
			<c:out value="${label}" />
		</span>
		<span class="product-attribute__value">
			<c:out value="${value}" />
		</span>
	</span>
</div>
