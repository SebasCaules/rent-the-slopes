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
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
    </head>

    <body class="page-bg publish-page">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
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
                <form:form modelAttribute="publishForm" action="${pageContext.request.contextPath}/publish" method="post" enctype="multipart/form-data" cssClass="publish-form">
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
                    <paw:product-details-fields />

                    <%-- Acciones finales del formulario. --%>
                    <div class="publish-actions">
                        <paw:button text="${publishBtnCancel}" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" onclick="goBackOrHome(); return false;" />
                        <paw:button text="${publishBtnSubmit}" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                    </div>
                </form:form>
            </main>
        </div>

        <script>
            // Configuracion que consume publish-form.js para validaciones/comportamientos del front.
            window.__publishFormConfig = {
                maxMb: 10,
                maxFiles: 7,
                showCoverBadge: true,
                // Mapa categoria -> grupo, generado en server para condicionar opciones de talle.
                categoryGroupMap: {
                    <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
                },
                // Mapa talle -> grupo, usado por JS para habilitar/ocultar talles segun categoria.
                sizeGroupMap: {
                    <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
                }
            };

            // Si hay historial interno vuelve atras; si no, envia al home.
            function goBackOrHome() {
                var ref = document.referrer;
                if (ref && ref.indexOf(window.location.host) !== -1) {
                    history.back();
                } else {
                    window.location.href = '${pageContext.request.contextPath}/';
                }
            }
        </script>
        <script src="${pageContext.request.contextPath}/assets/js/publish-form.js"></script>

        <paw:footer></paw:footer>
    </body>
</html>
