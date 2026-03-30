<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="brand" required="true" type="java.lang.String" %>
<%@ attribute name="size" required="true" type="java.lang.String" %>
<%@ attribute name="category" required="true" type="java.lang.String" %>
<%@ attribute name="gender" required="true" type="java.lang.String" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<c:set var="gridClass" value="row g-2 product-attributes-grid" />
<c:if test="${not empty cssClass}">
    <c:set var="gridClass" value="${gridClass} ${cssClass}" />
</c:if>

<div class="${gridClass}">
    <div class="col-6">
        <paw:product-attribute label="Marca" value="${brand}" icon="B" />
    </div>
    <div class="col-6">
        <paw:product-attribute label="Talla" value="${size}" icon="S" />
    </div>
    <div class="col-6">
        <paw:product-attribute label="Categoria" value="${category}" icon="C" />
    </div>
    <div class="col-6">
        <paw:product-attribute label="Genero" value="${gender}" icon="G" />
    </div>
</div>
