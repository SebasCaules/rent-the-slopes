<%@ tag language="java" pageEncoding="UTF-8" %>

<%@ attribute name="imageUrl" required="true" %>
<%@ attribute name="imageAlt" required="true" %>
<%@ attribute name="title" required="true" %>
<%@ attribute name="description" required="true" %>
<%@ attribute name="productSize" required="true" %>
<%@ attribute name="brand" required="true" %>
<%@ attribute name="pricePerDay" required="true" %>
<%@ attribute name="cardSize" required="false" %>
<%@ attribute name="cssClass" required="false" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>


<c:set var="size" value="${not empty cardSize ? cardSize : 'md'}" />
<c:set var="extra" value="${not empty cssClass ? cssClass : ''}" />
<c:set var="classes" value="product-card product-card-${size} ${extra}" />

<article class="${classes}">
    <div class="product-card-image-wrap">
        <img class="product-card-image"
             src="${fn:escapeXml(imageUrl)}"
             alt="${fn:escapeXml(imageAlt)}" />
    </div>

    <div class="product-card-body">
        <paw:h3 text="${title}" color="prussian-blue" cssClass="product-card-title" />
        <paw:p text="${description}" color="faded-copper" cssClass="product-card-description" />

        <div class="product-card-meta">
            <paw:p text="Talle: ${productSize}" color="prussian-blue" cssClass="product-card-meta-item" />
            <paw:p text="Marca: ${brand}" color="prussian-blue" cssClass="product-card-meta-item" />
        </div>

        <paw:p text="${pricePerDay} / dia" color="rich-cerulean" cssClass="product-card-price" />
    </div>

    <div class="product-card-footer">
        <paw:button text="Reservar" color="rich-cerulean" mode="solid" size="${size}" cssClass="product-card-cta" />
    </div>
</article>
