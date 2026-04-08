<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<c:url var="homeUrl" value="/" />

<!DOCTYPE html>
<html>
    <head>
        <title>Error del servidor — Rent The Slopes</title>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    </head>

    <body class="page-bg">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

        <paw:navbar></paw:navbar>

        <div class="container d-flex flex-column align-items-center justify-content-center" style="min-height: 70vh; text-align: center;">
            <paw:h1 text="500" cssClass="mb-2" />
            <paw:h2 text="Algo salió mal" cssClass="mb-3" />
            <paw:p text="Ocurrió un error inesperado. Por favor, intentá de nuevo más tarde." cssClass="mb-4" />
            <paw:button text="Volver al inicio" variant="primary" size="lg" href="${homeUrl}" />
        </div>
    </body>
</html>