<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <title>Publicar equipamiento</title>
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
    </head>

    <body class="page-bg publish-page">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
        <paw:navbar></paw:navbar>

        <div class="container">

        <c:set var="redirectTarget" value="${pageContext.request.contextPath}${successRedirectUrl}" />

            <section class="section-secondary text-center">
                <paw:h1 text="Publicar equipamiento" cssClass="publish-hero__title" />
                <paw:p text="Completa la información de tu producto para publicarlo" color="slate-600" cssClass="mb-4" />
            </section>

            <main class="publish-layout">
                <form:form modelAttribute="publishForm" action="${pageContext.request.contextPath}/publish" method="post" enctype="multipart/form-data" cssClass="publish-form">
                    <c:if test="${not empty formError}">
                        <div class="publish-feedback">
                            <c:out value="${formError}" />
                        </div>
                    </c:if>

                    <paw:product-images-section
                        title="Imágenes"
                        description="Añade hasta 7 fotos de tu equipamiento"
                        hintText="Podés subir un máximo de 7 imágenes." />

                    <paw:product-details-fields />

                    <div class="publish-actions">
                        <paw:button text="Cancelar" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" onclick="goBackOrHome(); return false;" />
                        <paw:button text="Publicar producto" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                    </div>
                </form:form>
            </main>

            <c:if test="${not empty publishSuccessMessage}">
                <div class="modal fade" id="publishSuccessModal" tabindex="-1" aria-labelledby="publishSuccessModalLabel" aria-hidden="true">
                    <div class="modal-dialog modal-dialog-centered">
                        <div class="modal-content publish-success-modal">
                            <div class="modal-body text-center">
                                <div class="publish-success-modal__icon">
                                    <i class="bi bi-check2-circle"></i>
                                </div>
                                <h2 class="publish-success-modal__title" id="publishSuccessModalLabel">Publicación creada</h2>
                                <p class="publish-success-modal__description">
                                    <c:out value="${publishSuccessMessage}" />
                                </p>
                                <p class="publish-success-modal__redirect">Te estamos redirigiendo a tu publicación.</p>
                            </div>
                        </div>
                    </div>
                </div>
            </c:if>
        </div>

        <script>
            window.__publishFormConfig = {
                maxMb: 10,
                maxFiles: 7,
                showCoverBadge: true,
                categoryGroupMap: {
                    <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
                },
                sizeGroupMap: {
                    <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
                }
            };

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

        <c:if test="${not empty publishSuccessMessage}">
            <script>
                (function () {
                    var modalElement = document.getElementById('publishSuccessModal');
                    if (!modalElement || typeof bootstrap === 'undefined') return;
                    var successModal = new bootstrap.Modal(modalElement, { backdrop: 'static', keyboard: false });
                    successModal.show();
                    window.setTimeout(function () {
                        window.location.href = '<c:out value="${redirectTarget}" />';
                    }, 1800);
                }());
            </script>
        </c:if>

        <paw:footer></paw:footer>
    </body>
</html>
