<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="ar.edu.itba.paw.models.enums.Location" %>
<%@ page import="ar.edu.itba.paw.models.enums.Category" %>
<%@ page import="ar.edu.itba.paw.models.enums.Size" %>
<%@ page import="ar.edu.itba.paw.models.enums.Gender" %>
<%@ page import="ar.edu.itba.paw.models.enums.Condition" %>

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
    <c:set var="locations" value="<%= Location.values() %>" />
    <c:set var="categories" value="<%= Category.values() %>" />
    <c:set var="sizes" value="<%= Size.values() %>" />
    <c:set var="genders" value="<%= Gender.values() %>" />
    <c:set var="conditions" value="<%= Condition.values() %>" />

    <div class="mb-4">
        <paw:h1 cssClass="publish-hero__title mb-3">
            Catálogo de productos
        </paw:h1>

        <div class="mt-4 mb-3">
            <paw:search-bar action="${pageContext.request.contextPath}/catalog" searchValue="${criteria.query}">
                <c:forEach var="location" items="${criteria.locations}">
                    <input type="hidden" name="location" value="${location.slug}" />
                </c:forEach>
                <c:forEach var="category" items="${criteria.categories}">
                    <input type="hidden" name="category" value="${category.slug}" />
                </c:forEach>
                <c:forEach var="gender" items="${criteria.genders}">
                    <input type="hidden" name="gender" value="${gender.slug}" />
                </c:forEach>
                <c:forEach var="condition" items="${criteria.conditions}">
                    <input type="hidden" name="condition" value="${condition.slug}" />
                </c:forEach>
                <%-- Filtro por talle deshabilitado temporalmente.
                <c:forEach var="size" items="${criteria.sizes}">
                    <input type="hidden" name="size" value="${size.slug}" />
                </c:forEach>
                --%>
                <input type="hidden" name="pageSize" value="${page.pageSize}" />
            </paw:search-bar>
        </div>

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

    <div class="row g-4 align-items-start">
        <div class="col-12 col-lg-3">
            <form method="get" action="${pageContext.request.contextPath}/catalog" id="catalog-filter-form">
                <paw:filter-panel sticky="true" title="Filtros">
                    <c:if test="${not empty criteria.query}">
                        <input type="hidden" name="search" value="${criteria.query}" />
                    </c:if>
                    <input type="hidden" name="pageSize" value="${page.pageSize}" />

                    <paw:filter-section title="Ubicación" sectionId="location" expanded="true">
                        <c:forEach var="locationOpt" items="${locations}">
                            <paw:filter-checkbox
                                    text="${locationOpt.displayName}"
                                    name="location"
                                    value="${locationOpt.slug}"
                                    checked="${criteria.locations.contains(locationOpt)}" />
                        </c:forEach>
                    </paw:filter-section>

                    <paw:filter-section title="Categoría" sectionId="category" expanded="true">
                        <c:forEach var="categoryOpt" items="${categories}">
                            <paw:filter-checkbox
                                    text="${categoryOpt.displayName}"
                                    name="category"
                                    value="${categoryOpt.slug}"
                                    checked="${criteria.categories.contains(categoryOpt)}" />
                        </c:forEach>
                    </paw:filter-section>

                    <%-- Filtro por talle deshabilitado temporalmente.
                    <paw:filter-section title="Talle" sectionId="size" expanded="false">
                        <c:forEach var="sizeOpt" items="${sizes}">
                            <paw:filter-checkbox
                                    text="${sizeOpt.displayName}"
                                    name="size"
                                    value="${sizeOpt.slug}"
                                    checked="${criteria.sizes.contains(sizeOpt)}" />
                        </c:forEach>
                    </paw:filter-section>
                    --%>

                    <paw:filter-section title="Género" sectionId="gender" expanded="false">
                        <c:forEach var="genderOpt" items="${genders}">
                            <paw:filter-checkbox
                                    text="${genderOpt.displayName}"
                                    name="gender"
                                    value="${genderOpt.slug}"
                                    checked="${criteria.genders.contains(genderOpt)}" />
                        </c:forEach>
                    </paw:filter-section>

                    <paw:filter-section title="Condición" sectionId="condition" expanded="false">
                        <c:forEach var="conditionOpt" items="${conditions}">
                            <paw:filter-checkbox
                                    text="${conditionOpt.displayName}"
                                    name="condition"
                                    value="${conditionOpt.slug}"
                                    checked="${criteria.conditions.contains(conditionOpt)}" />
                        </c:forEach>
                    </paw:filter-section>
                </paw:filter-panel>
            </form>
        </div>

        <div class="col-12 col-lg-9">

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

            <c:if test="${page.totalPages gt 1}">
                <c:set var="paginationBaseUrl"
                       value="${pageContext.request.contextPath}/catalog?${filterQueryString}" />
                <paw:pagination
                        currentPage="${page.pageNumber}"
                        totalPages="${page.totalPages}"
                        baseUrl="${paginationBaseUrl}" />
            </c:if>

        </div>
    </div>
    </div>
    </section>
    <script>
        (function () {
            var form = document.getElementById('catalog-filter-form');
            if (!form) return;

            form.addEventListener('change', function (event) {
                var target = event.target;
                if (target && target.matches('input[type="checkbox"]')) {
                    form.submit();
                }
            });
        })();
    </script>
    <paw:footer></paw:footer>
</body>
</html>
