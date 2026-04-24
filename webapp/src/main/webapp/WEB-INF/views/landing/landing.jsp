<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<%--<c:url var="catalogUrl" value="/catalog" />--%>
<c:url var="heroImgUrl" value="/assets/images/hero-1.jpeg" />
<c:url var="barilocheUrl" value="/catalog?location=bariloche" />
<c:url var="lasLenasUrl" value="/catalog?location=mendoza" />
<c:url var="sanMartinUrl" value="/catalog?location=san-martin" />
<c:url var="ushuaiaUrl" value="/catalog?location=ushuaia" />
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

        <spring:message code="landing.hero.title"         var="heroTitle"/>
        <spring:message code="landing.hero.subtitle"      var="heroSubtitle"/>
        <spring:message code="landing.hero.imageAlt"      var="heroImageAlt"/>
        <spring:message code="landing.locations.title"    var="locTitle"/>
        <spring:message code="landing.locations.subtitle" var="locSubtitle"/>
        <spring:message code="enum.location.bariloche"    var="locNameBariloche"/>
        <spring:message code="enum.location.san-martin"   var="locNameSanMartin"/>
        <spring:message code="enum.location.mendoza"      var="locNameMendoza"/>
        <spring:message code="enum.location.ushuaia"      var="locNameUshuaia"/>

        <paw:navbar></paw:navbar>
        <section class="hero position-relative">
            <img src="${heroImgUrl}" alt="<c:out value='${heroImageAlt}'/>" class="hero_image">
            <div class="hero_overlay"></div>
            <div class="hero_content text-center  text-white">
                <paw:h1 text="${heroTitle}" color="#ffffff" cssClass="publish-hero__title mb-2" />
                <paw:p text="${heroSubtitle}" variant="subtitle" color="cyan-100" cssClass="fw-bold mt-2 mb-4" />
                <paw:search-bar></paw:search-bar>
            </div>
        </section>


        <section class="section-secondary ">
            <div class="container text-center">
                <paw:h2 text="${locTitle}" />
                <paw:p text="${locSubtitle}" cssClass="mb-4" />
                <div class="location-card-grid">

                    <paw:location-card
                            name="${locNameBariloche}"
                            imageUrl="${barilocheImg}"
                            href="${barilocheUrl}" />

                    <paw:location-card
                            name="${locNameSanMartin}"
                            imageUrl="${sanMartinImg}"
                            href="${sanMartinUrl}" />

                    <paw:location-card
                            name="${locNameMendoza}"
                            imageUrl="${lasLenasImg}"
                            href="${lasLenasUrl}" />

                    <paw:location-card
                            name="${locNameUshuaia}"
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
                        <paw:h2 text="${hiwTitle}" />
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow" style="width: 80px; height: 80px; font-size: 2.2rem; background: linear-gradient(135deg, var(--btn-cyan-600) 0%, #0369a1 100%); color: white;">
                            <i class="bi bi-search"></i>
                        </div>
                        <paw:h3 text="${step1Title}"/>
                        <paw:p text="${step1Desc}" />
                    </div>

                    <div class="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
                        <i class="bi bi-arrow-right text-color-slate-400 fs-1" style="opacity: 0.3;"></i>
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow" style="width: 80px; height: 80px; font-size: 2.2rem; background: linear-gradient(135deg, var(--btn-cyan-600) 0%, #0369a1 100%); color: white;">
                            <i class="bi bi-calendar2-check"></i>
                        </div>
                        <paw:h3 text="${step2Title}" />
                        <paw:p text="${step2Desc}" />
                    </div>

                    <div class="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
                        <i class="bi bi-arrow-right text-color-slate-400 fs-1" style="opacity: 0.3;"></i>
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow" style="width: 80px; height: 80px; font-size: 2.2rem; background: linear-gradient(135deg, var(--btn-cyan-600) 0%, #0369a1 100%); color: white;">
                            <i class="bi bi-stars"></i>
                        </div>
                        <paw:h3 text="${step3Title}" />
                        <paw:p text="${step3Desc}" />
                    </div>
                </div>
            </div>
        </section>
        <paw:footer></paw:footer>

        <c:if test="${verifySuccess}">
            <spring:message code="auth.verifySuccess.home.title" var="vsTitle" />
            <spring:message code="auth.verifySuccess.home.desc" var="vsDesc" />
            <div class="modal fade" id="verifySuccessModal" tabindex="-1" aria-hidden="true"
                 data-bs-backdrop="static" data-bs-keyboard="false">
                <div class="modal-dialog modal-dialog-centered">
                    <div class="modal-content border-0 shadow-lg rounded-4">
                        <div class="px-4 pt-4 pb-0 text-center">
                            <div class="feedback-modal__icon feedback-modal__icon--success mb-3">
                                <i class="bi bi-check-circle-fill feedback-modal__icon-glyph"></i>
                            </div>
                            <h5 class="feedback-modal__title mb-0">
                                <c:out value="${vsTitle}" />
                            </h5>
                        </div>
                        <div class="px-4 pt-3 pb-2 text-center">
                            <p class="feedback-modal__body mb-0">
                                <c:out value="${vsDesc}" />
                            </p>
                        </div>
                        <div class="d-flex justify-content-center px-4 pb-4 pt-2">
                            <button type="button" class="btn btn-custom btn-primary-custom btn-md-custom px-4"
                                    data-bs-dismiss="modal">
                                <spring:message code="auth.verify.success.goHome" />
                            </button>
                        </div>
                    </div>
                </div>
            </div>
            <script>
                (function () {
                    document.addEventListener('DOMContentLoaded', function () {
                        var modalEl = document.getElementById('verifySuccessModal');
                        if (modalEl && typeof bootstrap !== 'undefined') {
                            new bootstrap.Modal(modalEl).show();
                        }
                    });
                }());
            </script>
        </c:if>

    </body>
</html>