<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title>Mis publicaciones</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary">
    <div class="container">
        <div class="mb-4">
            <paw:h1 cssClass="publish-hero__title mb-2">Mis publicaciones</paw:h1>

            <c:set var="productCount" value="${fn:length(publications)}" />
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
            <c:when test="${empty publications}">
                <c:url var="publishUrl" value="/publish" />
                <div class="d-flex flex-column align-items-center justify-content-center py-5" style="text-align: center;">
                    <div style="font-size: 6rem; margin-bottom: 15px; color: #5c636a;">
                        <i class="bi bi-bag-x"></i>
                    </div>
                    <paw:h2 text="Todavía no publicaste ningún producto" cssClass="mb-3 fw-bold" />
                    <paw:p text="¿Querés poner tu equipo a disposición de otros esquiadores?" cssClass="mb-4 text-muted fs-5" />
                    <paw:button text="Publicar producto" variant="primary" size="lg" href="${publishUrl}" />
                </div>
            </c:when>
            <c:otherwise>
                <div class="row g-4">
                    <c:forEach var="publication" items="${publications}">
                        <c:set var="product" value="${publication.product}" />
                        <c:set var="price" value="${publication.currentPrice}" />
                        <c:url var="editUrl" value="/products/${product.id}/edit" />

                        <div class="col-12 col-md-6 col-xl-3">
                            <paw:product-card
                                    product="${product}"
                                    price="${price}"
                                    showStatus="${true}"
                                    editUrl="${editUrl}"
                                    />
                        </div>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</section>
<paw:footer></paw:footer>
</body>
</html>
