<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="rentTotal.label" var="rentTotalLabel"/>

<%@ attribute name="amount" required="true" type="java.lang.Object" %>
<%@ attribute name="currencySymbol" required="false" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="resolvedCurrencySymbol" value="${empty currencySymbol ? '$' : currencySymbol}" />

<c:set var="priceClass" value="price" />
<c:if test="${not empty cssClass}">
    <c:set var="priceClass" value="${priceClass} ${cssClass}" />
</c:if>

<span class="${priceClass}">
    <span class="price__main">
        <c:out value="${resolvedCurrencySymbol}" /><c:out value="${amount}" />
    </span>
    <span class="price__period">
        <c:out value="${rentTotalLabel}"/>
    </span>
</span>
