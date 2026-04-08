<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%--<c:url var="catalogUrl" value="/catalog" />--%>
<c:url var="heroImgUrl" value="/assets/images/hero-1.jpeg" />
<c:url var="barilocheUrl" value="catalog/bariloche" />
<c:url var="lasLenasUrl" value="catalog/mendoza" />
<c:url var="sanMartinUrl" value="catalog/san-martin" />
<c:url var="ushuaiaUrl" value="catalog/ushuaia" />
<c:url var="barilocheImg" value="/assets/images/locations/bariloche.jpg" />
<c:url var="lasLenasImg" value="/assets/images/locations/mendoza.png" />
<c:url var="sanMartinImg" value="/assets/images/locations/san-martin.jpg" />
<c:url var="ushuaiaImg" value="/assets/images/locations/ushuaia.jpg" />



<!DOCTYPE html>
<html>
    <head>
        <title>Rent The Slopes</title>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    </head>

    <body class="page-bg">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

        <paw:navbar></paw:navbar>
        <section class="hero position-relative">
            <img src="${heroImgUrl}" alt="Ski background" class="hero_image">
            <div class="hero_overlay"></div>
            <div class="hero_content text-center  text-white">
                <paw:h1 text="Alquilá equipamiento para la nieve" color="#ffffff" cssClass="publish-hero__title mb-2" />
                <paw:p text="Conectá con otros fanáticos de la nieve y encontrá el equipo perfecto para tu próxima aventura" variant="subtitle" color="cyan-100" cssClass="fw-bold mt-2 mb-0" />
<%--                <paw:search-bar></paw:search-bar>--%>
            </div>
        </section>


        <section class="section-secondary ">
            <div class="container text-center">
                <paw:h2 text="Ubicaciones destacadas" />
                <paw:p text="Descubrí las ubicaciones más populares de nuestra comunidad" cssClass="mb-4" />
                <div class="location-card-grid">

                    <paw:location-card
                            name="Bariloche"
                            imageUrl="${barilocheImg}"
                            href="${barilocheUrl}" />

                    <paw:location-card
                            name="San Martín de los Andes"
                            imageUrl="${sanMartinImg}"
                            href="${sanMartinUrl}" />

                    <paw:location-card
                            name="Mendoza"
                            imageUrl="${lasLenasImg}"
                            href="${lasLenasUrl}" />

                    <paw:location-card
                            name="Ushuaia"
                            imageUrl="${ushuaiaImg}"
                            href="${ushuaiaUrl}" />

                </div>
                <%--                <paw:button text="Ver todo el catálogo" variant="primary" size="lg" href="${catalogUrl}"></paw:button>--%>
            </div>
        </section>

        <%-- Sección Cómo funciona (3 grandes puntos centrados) --%>
        <section class="py-5">
            <div class="container">
                <spring:message code="landing.howitworks.title" var="hiwTitle" />
                <spring:message code="landing.howitworks.step1.title" var="step1Title" />
                <spring:message code="landing.howitworks.step1.desc" var="step1Desc" />
                <spring:message code="landing.howitworks.step2.title" var="step2Title" />
                <spring:message code="landing.howitworks.step2.desc" var="step2Desc" />
                <spring:message code="landing.howitworks.step3.title" var="step3Title" />
                <spring:message code="landing.howitworks.step3.desc" var="step3Desc" />

                <div class="row mb-5 justify-content-center text-center">
                    <div class="col-12 mb-5">
                        <paw:h2 text="${hiwTitle}" cssClass="text-uppercase mb-0 mt-3" />
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow" style="width: 80px; height: 80px; font-size: 2.2rem; background: linear-gradient(135deg, var(--btn-cyan-600) 0%, #0369a1 100%); color: white;">
                            <i class="bi bi-search"></i>
                        </div>
                        <paw:h3 text="${step1Title}" cssClass="fs-5 mb-2 fw-semibold" />
                        <paw:p text="${step1Desc}" cssClass="text-color-slate-400" />
                    </div>

                    <div class="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
                        <i class="bi bi-arrow-right text-color-slate-400 fs-1" style="opacity: 0.3;"></i>
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow" style="width: 80px; height: 80px; font-size: 2.2rem; background: linear-gradient(135deg, var(--btn-cyan-600) 0%, #0369a1 100%); color: white;">
                            <i class="bi bi-calendar2-check"></i>
                        </div>
                        <paw:h3 text="${step2Title}" cssClass="fs-5 mb-2 fw-semibold" />
                        <paw:p text="${step2Desc}" cssClass="text-color-slate-400" />
                    </div>

                    <div class="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
                        <i class="bi bi-arrow-right text-color-slate-400 fs-1" style="opacity: 0.3;"></i>
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow" style="width: 80px; height: 80px; font-size: 2.2rem; background: linear-gradient(135deg, var(--btn-cyan-600) 0%, #0369a1 100%); color: white;">
                            <i class="bi bi-stars"></i>
                        </div>
                        <paw:h3 text="${step3Title}" cssClass="fs-5 mb-2 fw-semibold" />
                        <paw:p text="${step3Desc}" cssClass="text-color-slate-400" />
                    </div>
                </div>
            </div>
        </section>
        <paw:footer></paw:footer>
    </body>
</html>