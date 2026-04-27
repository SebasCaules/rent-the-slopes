<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="amount" required="true" type="java.lang.Object" %>
<%@ attribute name="currencySymbol" required="false" type="java.lang.String" %>
<%@ attribute name="period" required="false" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>
<%@ attribute name="title" required="false" type="java.lang.String" %>

<c:set var="resolvedCurrencySymbol" value="${empty currencySymbol ? '$' : currencySymbol}" />
<spring:message code="price.period.perDay" var="defaultPeriod" />
<c:set var="resolvedPeriod" value="${empty period ? defaultPeriod : period}" />

<c:set var="priceClass" value="price" />
<c:if test="${not empty cssClass}">
	<c:set var="priceClass" value="${priceClass} ${cssClass}" />
</c:if>

<c:choose>
	<c:when test="${not empty title}">
		<span class="${priceClass}" title="${fn:escapeXml(title)}">
	</c:when>
	<c:otherwise>
		<span class="${priceClass}">
	</c:otherwise>
</c:choose>
	<span class="price__main">
		<c:out value="${resolvedCurrencySymbol}" /><c:out value="${amount}" />
	</span>
	<span class="price__period">
		<c:out value="${resolvedPeriod}" />
	</span>
</span>
