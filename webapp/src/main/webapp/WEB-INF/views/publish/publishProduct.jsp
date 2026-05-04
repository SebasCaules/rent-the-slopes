<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <%-- Head comun de la app (meta tags, favicons, fuentes, etc.). --%>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <spring:message code="publish.title"          var="publishTitle"/>
        <spring:message code="publish.subtitle"       var="publishSubtitle"/>
        <spring:message code="publish.btn.cancel"     var="publishBtnCancel"/>
        <spring:message code="publish.btn.submit"     var="publishBtnSubmit"/>
        <spring:message code="form.section.images"    var="imgSectionTitle"/>
        <spring:message code="form.section.images.desc" var="imgSectionDesc"/>
        <spring:message code="form.section.images.max"  var="imgHintText"/>
        <title><c:out value="${publishTitle}"/> — Rent The Slopes</title>
        <c:url var="stylesCssUrl" value="/css/styles.css"/>
        <link rel="stylesheet" href="${stylesCssUrl}" />
    </head>

    <body class="page-bg publish-page">
        <paw:navbar></paw:navbar>

        <div class="container">

            <%-- Encabezado de la pagina: explica el objetivo del formulario. --%>
            <section class="section-secondary text-center">
                <paw:h1 text="${publishTitle}" cssClass="publish-hero__title" />
                <paw:p text="${publishSubtitle}" color="slate-600" cssClass="mb-4" />
            </section>

            <main class="publish-layout">
                <%--
                    Form principal.
                    - modelAttribute="publishForm": se vincula con PublishProductForm del controller.
                    - enctype multipart: necesario para subir imagenes.
                --%>
                <c:url var="publishActionUrl" value="/publish"/>
                <form:form modelAttribute="publishForm" action="${publishActionUrl}" method="post" enctype="multipart/form-data" cssClass="publish-form">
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

        <c:url var="homeUrl" value="/" />
        <c:url var="myListingsUrl" value="/my-listings" />
        <div id="publish-form-config"
             data-config="<c:out value='${publishFormConfigJson}'/>"
             data-home="<c:out value='${homeUrl}'/>"
             data-my-listings="<c:out value='${myListingsUrl}'/>"
             hidden></div>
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
        <c:url var="publishFormJsUrl" value="/assets/js/publish-form.js"/>
        <script src="${publishFormJsUrl}"></script>

        <paw:footer></paw:footer>
    </body>
</html>
