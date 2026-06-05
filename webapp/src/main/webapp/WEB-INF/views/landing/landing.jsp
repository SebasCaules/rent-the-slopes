<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="heroImgUrl"      value="/assets/images/hero-1.jpeg" />
<c:url var="defaultLocImg"   value="/assets/images/locations/bariloche.jpg" />



<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
    <head>
        <title><spring:message code="landing.title"/> — Rent The Slopes</title>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <c:url var="landingCssUrl"    value="/css/landing.css" />
        <c:url var="searchBarCssUrl"  value="/css/search-bar.css" />
        <c:url var="publishCssUrl"    value="/css/publish.css" />
        <link rel="stylesheet" href="${landingCssUrl}" />
        <link rel="stylesheet" href="${searchBarCssUrl}" />
        <link rel="stylesheet" href="${publishCssUrl}" />
    </head>

    <body class="page-bg">

        <spring:message code="landing.hero.title"         var="heroTitle"/>
        <spring:message code="landing.hero.subtitle"      var="heroSubtitle"/>
        <spring:message code="landing.hero.imageAlt"      var="heroImageAlt"/>
        <spring:message code="landing.locations.title"    var="locTitle"/>
        <spring:message code="landing.locations.subtitle" var="locSubtitle"/>

        <paw:navbar></paw:navbar>
        <section class="hero position-relative">
            <img src="${heroImgUrl}" alt="<c:out value='${heroImageAlt}'/>" class="hero_image" fetchpriority="high">
            <div class="hero_overlay"></div>
            <div class="hero_content text-center  text-white">
                <paw:h1 text="${heroTitle}" cssClass="publish-hero__title mb-2" />
                <paw:p text="${heroSubtitle}" variant="subtitle" cssClass="fw-bold mt-2 mb-4" />
                <paw:search-bar></paw:search-bar>
            </div>
        </section>


        <section class="section-secondary ">
            <div class="container text-center">
                <paw:h2 text="${locTitle}" />
                <paw:p text="${locSubtitle}" cssClass="mb-4" />
                <div class="location-card-grid">
                    <c:forEach var="loc" items="${activeLocations}">
                        <c:url var="locCatalogUrl" value="/catalog">
                            <c:param name="location" value="${loc.slug}"/>
                        </c:url>
                        <c:choose>
                            <c:when test="${loc.slug == 'bariloche'}">
                                <c:url var="locImgUrl" value="/assets/images/locations/bariloche.jpg"/>
                            </c:when>
                            <c:when test="${loc.slug == 'san-martin'}">
                                <c:url var="locImgUrl" value="/assets/images/locations/san-martin.jpg"/>
                            </c:when>
                            <c:when test="${loc.slug == 'mendoza'}">
                                <c:url var="locImgUrl" value="/assets/images/locations/mendoza.png"/>
                            </c:when>
                            <c:when test="${loc.slug == 'ushuaia'}">
                                <c:url var="locImgUrl" value="/assets/images/locations/ushuaia.jpg"/>
                            </c:when>
                            <c:otherwise>
                                <c:set var="locImgUrl" value="${defaultLocImg}"/>
                            </c:otherwise>
                        </c:choose>
                        <paw:location-card
                                name="${loc.name}"
                                imageUrl="${locImgUrl}"
                                href="${locCatalogUrl}" />
                    </c:forEach>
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
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow landing-step-icon">
                            <i class="bi bi-search"></i>
                        </div>
                        <paw:h3 text="${step1Title}"/>
                        <paw:p text="${step1Desc}" />
                    </div>

                    <div class="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
                        <i class="bi bi-arrow-right text-color-slate-400 fs-1 landing-step-arrow"></i>
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow landing-step-icon">
                            <i class="bi bi-calendar2-check"></i>
                        </div>
                        <paw:h3 text="${step2Title}" />
                        <paw:p text="${step2Desc}" />
                    </div>

                    <div class="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
                        <i class="bi bi-arrow-right text-color-slate-400 fs-1 landing-step-arrow"></i>
                    </div>

                    <div class="col-12 col-md-3">
                        <div class="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow landing-step-icon">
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
            <spring:message code="auth.verifySuccess.home.desc"  var="vsDesc" />
            <spring:message code="auth.verify.success.goHome"    var="vsCta" />
            <paw:feedback-modal modalId="verifySuccessModal"
                                iconClass="bi bi-check-circle-fill"
                                iconTone="success"
                                title="${vsTitle}"
                                body="${vsDesc}"
                                ctaText="${vsCta}"
                                staticBackdrop="${true}" />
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