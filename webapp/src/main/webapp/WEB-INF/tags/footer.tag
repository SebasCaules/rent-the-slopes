<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="footer.brand.description"      var="brandDesc" />
<spring:message code="footer.explore.title"          var="exploreTitle" />
<spring:message code="footer.links.home"             var="linkHome" />
<spring:message code="footer.links.catalog"          var="linkCatalog" />
<spring:message code="footer.links.publish"          var="linkPublish" />
<spring:message code="footer.account.title"          var="accountTitle" />
<spring:message code="footer.links.profile"          var="linkProfile" />
<spring:message code="footer.links.favorites"        var="linkFavorites" />
<spring:message code="footer.links.my-history"       var="linkMyHistory" />
<spring:message code="footer.rentals.title"          var="rentalsTitle" />
<spring:message code="footer.links.my-rents"         var="linkMyRents" />
<spring:message code="footer.links.my-products-rents" var="linkMyProductsRents" />
<spring:message code="footer.links.my-listings"      var="linkMyListings" />
<spring:message code="footer.copyright"              var="copyright" />
<spring:message code="footer.logoAlt"               var="logoAlt" />

<footer class="footer-wrapper mt-auto pt-5 pb-2">
    <div class="container">

        <div class="row g-5 mb-3 pb-3 footer-divider-row">

            <%-- Marca --%>
            <div class="col-12 col-lg-4 pe-lg-5 mb-4 mb-lg-0 text-center text-lg-start">
                <div class="d-flex align-items-center justify-content-center justify-content-lg-start mb-3">
                    <div class="d-inline-flex align-items-center justify-content-center rounded-circle me-3 footer-logo-circle">
                        <img src="<c:url value='/assets/images/logo.png'/>" alt="${logoAlt}" class="footer-logo-img" width="38" height="38" />
                    </div>
                    <div class="d-flex flex-column align-items-start">
                        <span class="footer-brand-title mb-0">RENT THE SLOPES</span>
                        <div class="footer-brand-underline d-none d-lg-block"></div>
                    </div>
                </div>
                <div class="text-color-slate-400 fw-light mx-auto mx-lg-0 footer-tagline">
                    <c:out value="${brandDesc}" />
                </div>
            </div>

            <%-- Derecha: tres columnas de links --%>
            <div class="col-12 col-lg-8">
                <div class="row g-4 justify-content-center justify-content-lg-end">

                    <%-- Explorar --%>
                    <div class="col-6 col-md-3">
                        <div class="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                            <c:out value="${exploreTitle}" />
                        </div>
                        <a href="<c:url value='/'/>"        class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkHome}" /></a>
                        <a href="<c:url value='/catalog'/>" class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkCatalog}" /></a>
                        <a href="<c:url value='/publish'/>" class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last"><c:out value="${linkPublish}" /></a>
                    </div>

                    <%-- Mi cuenta --%>
                    <div class="col-6 col-md-3">
                        <div class="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                            <c:out value="${accountTitle}" />
                        </div>
                        <a href="<c:url value='/profile'/>"    class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkProfile}" /></a>
                        <a href="<c:url value='/favorites'/>"  class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkFavorites}" /></a>
                        <a href="<c:url value='/my-history'/>" class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last"><c:out value="${linkMyHistory}" /></a>
                    </div>

                    <%-- Reservas --%>
                    <div class="col-6 col-md-3">
                        <div class="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                            <c:out value="${rentalsTitle}" />
                        </div>
                        <a href="<c:url value='/dashboard/my-rents'/>"         class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkMyRents}" /></a>
                        <a href="<c:url value='/dashboard/my-products-rents'/>" class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkMyProductsRents}" /></a>
                        <a href="<c:url value='/my-listings'/>"                class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last"><c:out value="${linkMyListings}" /></a>
                    </div>

                </div>
            </div>

        </div>

        <div class="row align-items-center mt-1">
            <div class="col-12 text-center text-md-start footer-copy">
                <paw:p text="${copyright}" cssClass="footer-copy mb-0 fw-light" />
            </div>
        </div>

    </div>
</footer>

<div id="rts-toast-container" aria-live="polite" aria-atomic="false"></div>
