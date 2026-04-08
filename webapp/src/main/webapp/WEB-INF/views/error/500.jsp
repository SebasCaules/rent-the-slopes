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
    <div style="font-size: 6rem; margin-bottom: 15px; color: #dc3545;">
        <i class="bi bi-snow"></i>
    </div>
    <paw:h1 text="500" cssClass="mb-2 text-danger display-1 fw-bold" />
    <paw:h2 text="Avalancha en el servidor" cssClass="mb-3 fw-bold" />
    <paw:p text="Tuvimos un contratiempo técnico en la montaña. Volvé a intentarlo en un rato." cssClass="mb-4 text-muted fs-5" />
    <paw:button text="Volver al refugio" variant="primary" size="lg" href="${homeUrl}" cssClass="px-4 py-2 fw-semibold rounded-pill" />
</div>
</body>
</html>
