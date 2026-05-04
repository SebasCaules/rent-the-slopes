<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw"    tagdir="/WEB-INF/tags" %>

<spring:message code="footer.brand.description"       var="brandDesc" />
<spring:message code="footer.destinations.title"     var="destTitle" />
<spring:message code="footer.links.title"            var="linksTitle" />
<spring:message code="footer.links.home"             var="linkHome" />
<spring:message code="footer.links.catalog"          var="linkCatalog" />
<spring:message code="footer.links.publish"          var="linkPublish" />
<spring:message code="footer.copyright"              var="copyright" />
<spring:message code="footer.faviconAlt"             var="faviconAlt" />
<spring:message code="enum.location.bariloche"       var="locBariloche" />
<spring:message code="enum.location.san-martin"      var="locSanMartin" />
<spring:message code="enum.location.mendoza"         var="locMendoza" />
<spring:message code="enum.location.ushuaia"         var="locUshuaia" />

<footer class="footer-wrapper mt-auto pt-5 pb-2">
    <div class="container">

        <div class="row g-5 mb-3 pb-3 footer-divider-row">

            <%-- Marca --%>
            <div class="col-12 col-lg-6 pe-lg-5 mb-4 mb-lg-0 text-center text-lg-start">
                <div class="d-flex align-items-center justify-content-center justify-content-lg-start mb-3">
                    <div class="d-inline-flex align-items-center justify-content-center rounded-circle me-3 footer-logo-circle">
                        <img src="<c:url value='/assets/favicon.ico'/>" alt="${faviconAlt}" class="footer-favicon" />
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

            <%-- Derecha: Destinos + Accesos rápidos --%>
            <div class="col-12 col-lg-6">
                <div class="row g-2 justify-content-lg-end">
                    <div class="col-6 col-md-4">
                        <div class="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                            <c:out value="${destTitle}" />
                        </div>
                        <a href="<c:url value='/catalog?location=bariloche'/>" class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${locBariloche}"/></a>
                        <a href="<c:url value='/catalog?location=san-martin'/>" class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${locSanMartin}"/></a>
                        <a href="<c:url value='/catalog?location=mendoza'/>"   class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${locMendoza}"/></a>
                        <a href="<c:url value='/catalog?location=ushuaia'/>"   class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last"><c:out value="${locUshuaia}"/></a>
                    </div>
                    <div class="col-6 col-md-4">
                        <div class="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                            <c:out value="${linksTitle}" />
                        </div>
                        <a href="<c:url value='/'/>"                  class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item"><c:out value="${linkHome}" /></a>
                        <a href="<c:url value='/publish'/>"           class="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last"><c:out value="${linkPublish}" /></a>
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
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
