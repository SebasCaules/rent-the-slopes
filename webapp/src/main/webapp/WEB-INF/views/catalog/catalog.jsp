<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title>Catálogo - ${location.displayName}</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary">
    <div class="container">
    <div class="mb-4">
        <paw:h1 text="Productos disponibles en ${location.displayName}"  cssClass="publish-hero__title mb-2" />

        <c:set var="productCount" value="${fn:length(products)}" />
        <c:choose>
            <c:when test="${productCount == 1}">
                <paw:p text="1 producto" />
            </c:when>
            <c:otherwise>
                <paw:p text="${productCount} productos" />
            </c:otherwise>
        </c:choose>
    </div>

    <c:choose>
        <c:when test="${empty products}">
            <div class="bg-white rounded-3 p-4">
                <paw:p text="No hay productos disponibles" cssClass="mb-0" />
            </div>
        </c:when>
        <c:otherwise>
            <div class="row g-4">
                <c:forEach var="product" items="${products}">
                    <c:set var="price" value="${pricesByProductId[product.id]}" />
                    <c:set var="imageId" value="" />
                    <c:if test="${not empty product.images}">
                        <c:set var="imageId" value="${product.images[0].id}" />
                    </c:if>

                    <div class="col-12 col-md-6 col-xl-3">
                        <paw:product-card
                                id="${product.id}"
                                title="${product.title}"
                                price="${price.amount}"
                                location="${product.location.displayName}"
                                condition="${product.condition}"
                                category="${product.category}"
                                brand="${product.brand}"
                                size="${product.size}"
                                gender="${product.gender}"
                                imageId="${imageId}"
                                href="/products/${product.id}" />
                    </div>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>
    </div>
    </section>
</body>
</html>