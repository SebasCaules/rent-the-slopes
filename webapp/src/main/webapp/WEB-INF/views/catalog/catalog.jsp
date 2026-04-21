<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<!DOCTYPE html>
<html>
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <title>Catálogo — Rent The Slopes</title>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"></script>

<paw:navbar />

<section class="section-secondary">
    <div class="container">
    <div class="mb-4">
        <paw:h1 cssClass="publish-hero__title mb-2">
            Catálogo de productos
        </paw:h1>

        <c:set var="rangeStart" value="${(page.pageNumber - 1) * page.pageSize + 1}" />
        <c:set var="rangeEnd"   value="${page.pageNumber * page.pageSize}" />
        <c:if test="${rangeEnd > page.totalCount}">
            <c:set var="rangeEnd" value="${page.totalCount}" />
        </c:if>

        <c:choose>
            <c:when test="${page.totalCount == 1}">
                <paw:p text="1 producto encontrado" />
            </c:when>
            <c:otherwise>
                <paw:p text="${page.totalCount} productos encontrados" />
            </c:otherwise>
        </c:choose>
        <c:if test="${page.totalCount > 0}">
            <paw:p text="Mostrando ${rangeStart}–${rangeEnd} de ${page.totalCount}" cssClass="text-muted small mb-0" />
            <paw:p text="Página ${page.pageNumber} de ${page.totalPages}" cssClass="text-muted small" />
        </c:if>
    </div>

    <c:choose>
        <c:when test="${empty publications}">
            <c:url var="publishUrl" value="/publish" />
            <div class="d-flex flex-column align-items-center justify-content-center py-5" style="text-align: center;">
                <div style="font-size: 6rem; margin-bottom: 15px; color: #5c636a;">
                    <i class="bi bi-cloud-snow"></i>
                </div>
                <paw:h2 text="¡Aún no hay equipo en esta zona!" cssClass="mb-3 fw-bold" />
                <paw:p text="Nadie publicó productos aquí todavía. ¿Querés ser el primero?" cssClass="mb-4 text-muted fs-5" />
                <paw:button text="Publicar producto" variant="primary" size="lg" href="${publishUrl}" />
            </div>
        </c:when>
        <c:otherwise>
            <div class="row g-4">
                <c:forEach var="publication" items="${publications}">
                    <div class="col-12 col-md-6 col-xl-3">
                        <paw:product-card
                                publication="${publication}"
                                price="${publication.currentPrice}"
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
