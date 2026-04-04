<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="catalogUrl" value="/catalog" />
<c:url var="colorsCssUrl" value="/css/colors.css" />
<c:url var="componentsCssUrl" value="/css/components.css" />
<c:url var="heroImgUrl" value="/assets/images/hero-1.jpeg" />


<!DOCTYPE html>
<html>
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">

        <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" integrity="sha384-sRIl4kxILFvY47J16cr9ZwB07vP4J8+LH7qKQnuqkuIAvNWLzeN8tE5YBujZqJLB" crossorigin="anonymous">
        <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
        <link rel="stylesheet" href="${colorsCssUrl}" />
        <link rel="stylesheet" href="${componentsCssUrl}" />
    </head>

    <body class="page-bg">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

        <paw:navbar></paw:navbar>
        <section class="hero position-relative">
            <img src="${heroImgUrl}" alt="Ski background" class="hero_image">
            <div class="hero_overlay"></div>
            <div class="hero_content text-center text-white">
                <paw:h1 text="Alquila Equipamiento Premium" variant="hero" cssClass="mb-2" />
                <paw:p text="Conecta con otros esquiadores y encuentra el equipo perfecto para tu próxima aventura" variant="subtitle" color="cyan-100" cssClass="fw-bold mt-2 mb-5" />
                <paw:search-bar></paw:search-bar>
            </div>
        </section>
        <section class="section-secondary section-secondary--soft">
            <div class="container text-center">
                <paw:h2 text="Ubicaciones destacadas" cssClass="mt-3" />
                <paw:p text="Descubre algunas de las ubicaciones más populares de nuestra comunidad" cssClass="mb-4" />

                <paw:button text="Ver todo el catálogo" variant="primary" size="lg" href="${catalogUrl}"></paw:button>
            </div>
        </section>
    </body>
</html>