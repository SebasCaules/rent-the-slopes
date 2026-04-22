<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html>
<head>
    <title>Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

<paw:navbar></paw:navbar>
<section class=" section-secondary">
    <div class="container">
    <paw:h1 cssClass="publish-hero__title mb-2"><c:out value="${pageTitle}"/></paw:h1>

    <c:if test="${empty pendingRents and empty activeRents and empty closedRents}">
        <c:choose>
            <c:when test="${role eq 'provider'}">
                <c:url var="actionUrl" value="/publish" />
                <c:set var="actionText" value="Publicar producto" />
            </c:when>
            <c:otherwise>
                <c:url var="actionUrl" value="/catalog" />
                <c:set var="actionText" value="Ver catálogo" />
            </c:otherwise>
        </c:choose>
        <div class="d-flex flex-column align-items-center justify-content-center py-5" style="text-align: center;">
            <div style="font-size: 6rem; margin-bottom: 15px; color: #5c636a;">
                <i class="bi bi-inbox"></i>
            </div>
            <paw:h2 text="No hay reservas" cssClass="mb-3 fw-bold" />
            <paw:p text="${emptyMessage}" cssClass="mb-4 text-muted fs-5" />
            <paw:button text="${actionText}" variant="primary" size="lg" href="${actionUrl}" />
        </div>
    </c:if>

    <c:if test="${not empty pendingRents}">
        <paw:h2 cssClass="mt-4 mb-3" text="Solicitudes"></paw:h2>
        <div class="row">
            <c:forEach var="rentInfo" items="${pendingRents}">
                <div class="col-12 col-md-6 col-xl-3 mb-4">
                    <paw:rent-card rentData="${rentInfo}" role="${role}" />
                </div>
            </c:forEach>
        </div>
    </c:if>

    <c:if test="${not empty activeRents}">
        <paw:h2 cssClass="mt-4 mb-3" text="En curso"></paw:h2>
        <div class="row">
            <c:forEach var="rentInfo" items="${activeRents}">
                <div class="col-12 col-md-6 col-xl-3 mb-4">
                    <paw:rent-card rentData="${rentInfo}" role="${role}" />
                </div>
            </c:forEach>
        </div>
    </c:if>

    <c:if test="${not empty closedRents}">
        <paw:h2 cssClass="mt-4 mb-3" text="Finalizadas y canceladas"></paw:h2>
        <div class="row">
            <c:forEach var="rentInfo" items="${closedRents}">
                <div class="col-12 col-md-6 col-xl-3 mb-4">
                    <paw:rent-card rentData="${rentInfo}" role="${role}" />
                </div>
            </c:forEach>
        </div>
    </c:if>
    </div>
</section>

<paw:footer></paw:footer>

</body>
</html>