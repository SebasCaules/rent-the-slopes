<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<c:set var="publishGateBlocked" value="${not empty missingPublishPrerequisites and not empty loggedUser}" />
<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
    <head>
        <%-- Head comun de la app (meta tags, favicons, fuentes, etc.). --%>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <c:url var="publishCssUrl" value="/css/publish.css" />
        <link rel="stylesheet" href="${publishCssUrl}" />
        <spring:message code="publish.title"          var="publishTitle"/>
        <spring:message code="publish.subtitle"       var="publishSubtitle"/>
        <spring:message code="publish.btn.cancel"     var="publishBtnCancel"/>
        <spring:message code="publish.btn.submit"     var="publishBtnSubmit"/>
        <spring:message code="form.section.images"    var="imgSectionTitle"/>
        <spring:message code="form.section.images.desc" var="imgSectionDesc"/>
        <spring:message code="form.section.images.max"  var="imgHintText"/>
        <title><c:out value="${publishTitle}"/> — Rent The Slopes</title>
    </head>

    <body class="page-bg publish-page${publishGateBlocked ? ' publish-page--gated' : ''}">
        <paw:navbar></paw:navbar>

        <section class="section-secondary">
            <div class="container">

            <%-- Encabezado de la pagina: explica el objetivo del formulario. --%>
            <div class="text-center">
                <paw:h1 text="${publishTitle}" cssClass="publish-hero__title" />
                <paw:p text="${publishSubtitle}" color="slate-600" cssClass="mb-4" />
            </div>

            <main class="publish-layout">
                <%--
                    Form principal.
                    - modelAttribute="publishForm": se vincula con PublishProductForm del controller.
                    - enctype multipart: necesario para subir imagenes.
                --%>
                <c:url var="publishActionUrl" value="/publish"/>
                <form:form modelAttribute="publishForm" action="${publishActionUrl}" method="post" enctype="multipart/form-data" cssClass="publish-form" novalidate="novalidate">
                    <%-- Mensaje general de error, si el controller lo envia en el modelo. --%>
                    <c:if test="${not empty formError}">
                        <div class="publish-feedback">
                            <c:out value="${formError}" />
                        </div>
                    </c:if>

                    <%-- Seccion de imagenes: usa un tag reutilizable con su propia UI de carga. --%>
                    <paw:product-images-section
                        title="${imgSectionTitle}"
                        description="${imgSectionDesc}"
                        hintText="${imgHintText}" />

                    <%-- Campos del producto (titulo, descripcion, categoria, precio, etc.). --%>
                    <paw:product-details-fields publishForm="${publishForm}" />

                    <%-- Acciones finales del formulario. --%>
                    <div class="publish-actions">
                        <paw:button text="${publishBtnCancel}" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" onclick="goBackOrHome(); return false;" />
                        <paw:button text="${publishBtnSubmit}" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                    </div>
                </form:form>
            </main>
            </div>
        </section>

        <c:url var="homeUrl" value="/" />
        <c:url var="myListingsUrl" value="/my-listings" />
        <div id="publish-form-config"
             data-config="<c:out value='${publishFormConfigJson}'/>"
             data-home="<c:out value='${homeUrl}'/>"
             data-my-listings="<c:out value='${myListingsUrl}'/>"
             hidden></div>

        <c:if test="${publishGateBlocked}">
            <c:url var="completeProfileUrl" value="/profile">
                <c:param name="intent" value="publish" />
            </c:url>
            <spring:message code="publish.gate.title"      var="gateTitle" />
            <spring:message code="publish.gate.subtitle"   var="gateSubtitle" />
            <spring:message code="publish.gate.cta"        var="gateCta" />
            <spring:message code="publish.gate.field.address"      var="gateFieldAddress" />
            <spring:message code="publish.gate.field.availability" var="gateFieldAvailability" />
            <spring:message code="publish.gate.field.cbu"          var="gateFieldCbu" />

            <div class="modal fade publish-gate-modal"
                 id="publishGateModal"
                 tabindex="-1"
                 aria-labelledby="publishGateModalLabel"
                 aria-hidden="true"
                 data-bs-backdrop="static"
                 data-bs-keyboard="false">
                <div class="modal-dialog modal-dialog-centered">
                    <div class="modal-content border-0 shadow-lg rounded-4">
                        <div class="modal-body px-4 py-4 text-center">
                            <div class="publish-gate-modal__icon mb-3" aria-hidden="true">
                                <i class="bi bi-shield-lock-fill"></i>
                            </div>
                            <h5 class="publish-gate-modal__title mb-2" id="publishGateModalLabel">
                                <c:out value="${gateTitle}" />
                            </h5>
                            <p class="publish-gate-modal__subtitle mb-3">
                                <c:out value="${gateSubtitle}" />
                            </p>
                            <ul class="publish-gate-modal__list mb-4">
                                <c:forEach var="field" items="${missingPublishPrerequisites}">
                                    <c:choose>
                                        <c:when test="${field eq 'ADDRESS'}">
                                            <li><i class="bi bi-geo-alt-fill"></i><span><c:out value="${gateFieldAddress}" /></span></li>
                                        </c:when>
                                        <c:when test="${field eq 'AVAILABILITY'}">
                                            <li><i class="bi bi-clock-fill"></i><span><c:out value="${gateFieldAvailability}" /></span></li>
                                        </c:when>
                                        <c:when test="${field eq 'CBU'}">
                                            <li><i class="bi bi-credit-card-2-front-fill"></i><span><c:out value="${gateFieldCbu}" /></span></li>
                                        </c:when>
                                    </c:choose>
                                </c:forEach>
                            </ul>
                            <a href="${completeProfileUrl}" class="btn btn-custom btn-primary-custom btn-md-custom px-4">
                                <c:out value="${gateCta}" />
                            </a>
                        </div>
                    </div>
                </div>
            </div>

            <script>
                document.addEventListener('DOMContentLoaded', function () {
                    var modalEl = document.getElementById('publishGateModal');
                    if (!modalEl) return;
                    new bootstrap.Modal(modalEl, { backdrop: 'static', keyboard: false }).show();
                });
            </script>
        </c:if>
        <script>
            (function () {
                if (sessionStorage.getItem('fromPublishForm')) {
                    sessionStorage.removeItem('fromPublishForm');
                    window.location.replace(document.getElementById('publish-form-config').dataset.myListings);
                }
            })();

            (function () {
                var el = document.getElementById('publish-form-config');
                window.__publishFormConfig = JSON.parse(el.dataset.config);
            })();

            // Si hay historial interno vuelve atras; si no, envia al home.
            function goBackOrHome() {
                var ref = document.referrer;
                if (ref && ref.indexOf(window.location.host) !== -1) {
                    history.back();
                } else {
                    window.location.href = document.getElementById('publish-form-config').dataset.home;
                }
            }
        </script>
        <c:url var="charCounterJsUrl"   value="/assets/js/char-counter.js"/>
        <script src="${charCounterJsUrl}"></script>
        <c:url var="uploadHandlerJsUrl" value="/assets/js/upload-handler.js"/>
        <script src="${uploadHandlerJsUrl}"></script>
        <c:url var="publishFormJsUrl"   value="/assets/js/publish-form.js"/>
        <script src="${publishFormJsUrl}"></script>

        <paw:footer></paw:footer>
    </body>
</html>
