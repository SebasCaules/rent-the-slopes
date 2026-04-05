<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <title>Catálogo - ${location.displayName}</title>

    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">

    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/colors.css" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/components.css" />
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<div class="page-shell">
    <div class="mb-4">
        <paw:h1 text="Equipo disponible en ${location.displayName}" cssClass="mb-2" />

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
</body>
</html>