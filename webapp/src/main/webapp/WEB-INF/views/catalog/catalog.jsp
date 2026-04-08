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
        <paw:h1 cssClass="publish-hero__title mb-2">
            <span class="text-muted fs-4 fw-normal me-2">Productos disponibles en</span><c:out value="${location.displayName}"/>
        </paw:h1>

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

                    <div class="col-12 col-md-6 col-xl-3">
                        <paw:product-card
                                product="${product}"
                                price="${price}"
                                />
                    </div>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>
    </div>
    </section>
</body>
</html>