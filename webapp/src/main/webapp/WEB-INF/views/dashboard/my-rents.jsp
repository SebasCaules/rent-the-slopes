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
    <section class="section-secondary">
        <div class="container">
        <paw:h1 text="Mis reservas" cssClass="publish-hero__title mb-4" />
<%--        <paw:p text="Completa la información de tu producto para publicarlo"  color="slate-600" cssClass="mb-4" />--%>

    <div class="row">
        <c:forEach var="rentInfo" items="${rents}">
            <div class="col-12 col-md-6 col-xl-3">
                <paw:rent-card rentData="${rentInfo}" role="renter" />
            </div>
        </c:forEach>
        <c:if test="${empty rents}">
            <p>No tienes ninguna reserva activa.</p>
        </c:if>
    </div>
        </div>
</section>

</body>
</html>