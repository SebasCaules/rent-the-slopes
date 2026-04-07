<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ attribute name="label"       required="true"  type="java.lang.String" %>
<%@ attribute name="pricePerDay" required="true"  type="java.lang.String" %>
<%@ attribute name="totalDays"   required="true"  type="java.lang.String" %>
<%@ attribute name="totalPrice"  required="true"  type="java.lang.String" %>
<%@ attribute name="iconClass"   required="false" type="java.lang.String" %>
<%@ attribute name="cssClass"    required="false" type="java.lang.String" %>

<c:set var="containerClass" value="product-attribute-total"/>
<c:if test="${not empty cssClass}">
    <c:set var="containerClass" value="${containerClass} ${cssClass}"/>
</c:if>

<div class="${containerClass}">
    <div class="product-attribute-total__icon" aria-hidden="true">
        <c:choose>
            <c:when test="${not empty iconClass}">
                <i class="bi ${iconClass}"></i>
            </c:when>
            <c:otherwise>$</c:otherwise>
        </c:choose>
    </div>
    <div class="product-attribute-total__body">
        <div class="product-attribute-total__label">
            <c:out value="${label}"/>
        </div>
        <div class="product-attribute-total__breakdown">
            $ <c:out value="${pricePerDay}"/> &times; <c:out value="${totalDays}"/> días
        </div>
        <div class="product-attribute-total__divider"></div>
        <div class="product-attribute-total__value">
            $ <c:out value="${totalPrice}"/>
        </div>
    </div>
</div>
