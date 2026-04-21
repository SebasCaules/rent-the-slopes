<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="product.attr.brand"    var="attrBrand"    />
<spring:message code="product.attr.size"     var="attrSize"     />
<spring:message code="product.attr.category" var="attrCategory" />
<spring:message code="product.attr.gender"   var="attrGender"   />

<%@ attribute name="brand" required="false" type="java.lang.String" %>
<%@ attribute name="size" required="false" type="java.lang.String" %>
<%@ attribute name="category" required="true" type="java.lang.String" %>
<%@ attribute name="gender" required="true" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="gridClass" value="row g-2 product-attributes-grid" />
<c:if test="${not empty cssClass}">
    <c:set var="gridClass" value="${gridClass} ${cssClass}" />
</c:if>

<div class="${gridClass}">
    <c:if test="${not empty brand}">
        <div class="col-6">
            <paw:product-attribute label="${attrBrand}" value="${brand}" iconClass="bi-tag" />
        </div>
    </c:if>
    <c:if test="${not empty size}">
        <div class="col-6">
            <paw:product-attribute label="${attrSize}" value="${size}" iconClass="bi-rulers" />
        </div>
    </c:if>
    <div class="col-6">
        <paw:product-attribute label="${attrCategory}" value="${category}" iconClass="bi-box-seam" />
    </div>
    <div class="col-6">
        <paw:product-attribute label="${attrGender}" value="${gender}" iconClass="bi-people" />
    </div>
</div>
