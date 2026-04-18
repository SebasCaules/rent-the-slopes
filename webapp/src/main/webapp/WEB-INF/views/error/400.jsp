<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<c:url var="homeUrl" value="/" />

<!DOCTYPE html>
<html>
<head>
    <title>Operación no permitida — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

<div class="container d-flex flex-column align-items-center justify-content-center" style="min-height: 70vh; text-align: center;">
    <div style="font-size: 6rem; margin-bottom: 15px; color: #5c636a;">
        <i class="bi bi-exclamation-circle"></i>
    </div>
    <paw:h1 text="409" cssClass="mb-2 text-primary display-1 fw-bold" />
    <paw:h2 text="Operación no permitida" cssClass="mb-3 fw-bold" />
    <paw:p text="Esta reserva ya fue respondida y no puede modificarse." cssClass="mb-4 text-muted fs-5" />
    <paw:button text="Volver al refugio" variant="primary" size="lg" href="${homeUrl}" />
</div>
</body>
</html>
