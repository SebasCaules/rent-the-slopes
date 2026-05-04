<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="label"          required="true"  type="java.lang.String" %>
<%@ attribute name="pricePerDay"    required="false" type="java.lang.String" %>
<%@ attribute name="totalDays"      required="true"  type="java.lang.String" %>
<%@ attribute name="totalPrice"     required="true"  type="java.lang.String" %>
<%@ attribute name="iconClass"      required="false" type="java.lang.String" %>
<%@ attribute name="cssClass"       required="false" type="java.lang.String" %>
<%@ attribute name="currencySymbol" required="false" type="java.lang.String" %>
<%@ attribute name="perDayLabel" required="false" type="java.lang.String" %>
<%@ attribute name="totalDaysLabel" required="false" type="java.lang.String" %>
<%@ attribute name="containerId" required="false" type="java.lang.String" %>
<%@ attribute name="pricePerDayId" required="false" type="java.lang.String" %>
<%@ attribute name="totalDaysId" required="false" type="java.lang.String" %>
<%@ attribute name="totalPriceId" required="false" type="java.lang.String" %>

<c:set var="containerClass" value="product-attribute-total"/>
<c:set var="resolvedIconClass"      value="${empty iconClass      ? 'bi-currency-dollar' : iconClass}"/>
<c:set var="resolvedCurrencySymbol" value="${empty currencySymbol ? '$'               : currencySymbol}"/>
<spring:message code="product.perDay"    var="defaultPerDayLabel"/>
<spring:message code="product.totalDays" var="defaultTotalDaysLabel"/>
<c:set var="resolvedPerDayLabel"   value="${empty perDayLabel    ? defaultPerDayLabel    : perDayLabel}"/>
<c:set var="resolvedTotalDaysLabel" value="${empty totalDaysLabel ? defaultTotalDaysLabel : totalDaysLabel}"/>
<c:set var="resolvedContainerId" value="${empty containerId ? 'price-summary' : containerId}"/>
<c:set var="resolvedPricePerDayId" value="${empty pricePerDayId ? 'summary-per-day' : pricePerDayId}"/>
<c:set var="resolvedTotalDaysId" value="${empty totalDaysId ? 'summary-days' : totalDaysId}"/>
<c:set var="resolvedTotalPriceId" value="${empty totalPriceId ? 'summary-total' : totalPriceId}"/>
<c:if test="${not empty cssClass}">
    <c:set var="containerClass" value="${containerClass} ${cssClass}"/>
</c:if>

<div id="${resolvedContainerId}" class="${containerClass}">
    <c:if test="${not empty pricePerDay}">
    <div class="product-attribute-total__row">
        <span class="product-attribute-total__meta-label"><c:out value="${resolvedPerDayLabel}"/></span>
        <span id="${resolvedPricePerDayId}" class="product-attribute-total__meta-value">
            <c:out value="${resolvedCurrencySymbol}"/> <c:out value="${pricePerDay}"/>
        </span>
    </div>
    <div class="product-attribute-total__row">
        <span class="product-attribute-total__meta-label"><c:out value="${resolvedTotalDaysLabel}"/></span>
        <span id="${resolvedTotalDaysId}" class="product-attribute-total__meta-value">
            <c:out value="${totalDays}"/>
        </span>
    </div>
    </c:if>
    <div class="product-attribute-total__divider"></div>
    <div class="product-attribute-total__row product-attribute-total__row--total">
        <span class="product-attribute-total__label">
            <i class="bi ${resolvedIconClass}" aria-hidden="true"></i>
            <c:out value="${label}"/>
        </span>
        <span id="${resolvedTotalPriceId}" class="product-attribute-total__value">
            <c:out value="${resolvedCurrencySymbol}"/> <c:out value="${totalPrice}"/>
        </span>
    </div>
</div>
