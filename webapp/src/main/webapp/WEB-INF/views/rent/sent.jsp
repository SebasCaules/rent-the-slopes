<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Consulta enviada — Rent The Slopes</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet"
          integrity="sha384-sRIl4kxILFvY47J16cr9ZwB07vP4J8+LH7qKQnuqkuIAvNWLzeN8tE5YBujZqJLB" crossorigin="anonymous">
    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/colors.css"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/components.css"/>
</head>
<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI"
        crossorigin="anonymous"></script>

<div class="page-shell d-flex align-items-center justify-content-center" style="min-height:80vh;">
    <div class="text-center" style="max-width:480px;">
        <div class="mb-4 d-flex justify-content-center">
            <c:choose>
                <c:when test="${error}">
                    <div style="width:80px;height:80px;border-radius:50%;
                                background:linear-gradient(135deg,#fee2e2 0%,#fecaca 100%);
                                border:2px solid #fca5a5;
                                display:flex;align-items:center;justify-content:center;">
                        <i class="bi bi-x-circle-fill" style="font-size:2.2rem;color:#dc2626;"></i>
                    </div>
                </c:when>
                <c:otherwise>
                    <div style="width:80px;height:80px;border-radius:50%;
                                background:linear-gradient(135deg,#ecfeff 0%,#cffafe 100%);
                                border:2px solid #a5f3fc;
                                display:flex;align-items:center;justify-content:center;">
                        <i class="bi bi-send-check-fill" style="font-size:2.2rem;color:#0891b2;"></i>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>

        <c:choose>
            <c:when test="${error}">
                <paw:h2 text="Algo salió mal" cssClass="mb-2"/>
                <paw:p text="No pudimos enviar tu consulta. Revisá los datos e intentá de nuevo." cssClass="mb-4" color="slate-600"/>
            </c:when>
            <c:otherwise>
                <paw:h2 text="¡Consulta enviada!" cssClass="mb-2"/>
                <paw:p text="Tu solicitud fue enviada con éxito. El vendedor recibirá tus datos y se pondrá en contacto a la brevedad." cssClass="mb-4" color="slate-600"/>
            </c:otherwise>
        </c:choose>

        <a href="${pageContext.request.contextPath}/components"
           class="btn btn-custom btn-primary-custom btn-md-custom">
            Volver al inicio
        </a>
    </div>
</div>
</body>
</html>
