<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <%@ include file="/WEB-INF/views/layout/head.jsp" %>
        <spring:message code="edit.title"                 var="editTitle"/>
        <spring:message code="edit.subtitle"              var="editSubtitle"/>
        <spring:message code="edit.section.currentPhotos" var="editCurrentPhotos"/>
        <spring:message code="edit.currentPhotos.desc"    var="editCurrentPhotosDesc"/>
        <spring:message code="edit.photo.alt"             var="editPhotoAlt"/>
        <spring:message code="edit.section.addPhotos"     var="editAddPhotos"/>
        <spring:message code="edit.addPhotos.desc"        var="editAddPhotosDesc"/>
        <spring:message code="edit.images.max"            var="editImagesMax"/>
        <spring:message code="edit.btn.discard"           var="editBtnDiscard"/>
        <spring:message code="edit.btn.save"              var="editBtnSave"/>
        <title><c:out value="${editTitle}"/> — Rent The Slopes</title>
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css" />
    </head>

    <body class="page-bg publish-page">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
        <paw:navbar></paw:navbar>

        <div class="container">

            <section class="section-secondary text-center">
                <paw:h1 text="${editTitle}" cssClass="publish-hero__title" />
                <paw:p text="${editSubtitle}" color="slate-600" cssClass="mb-4" />
            </section>

            <main class="publish-layout">
                <form:form modelAttribute="publishForm" action="${pageContext.request.contextPath}/products/${productId}/edit" method="post" enctype="multipart/form-data" cssClass="publish-form">
                    <c:if test="${not empty formError}">
                        <div class="publish-feedback">
                            <c:out value="${formError}" />
                        </div>
                    </c:if>

                    <c:if test="${not empty publication.images}">
                        <paw:form-section title="${editCurrentPhotos}" description="${editCurrentPhotosDesc}">
                            <div class="image-preview-grid" style="display: grid;">
                                <c:forEach var="img" items="${publication.images}">
                                    <div class="image-preview-card">
                                        <div class="image-preview-card__thumb-wrap">
                                            <img class="image-preview-card__thumb"
                                                 src="${pageContext.request.contextPath}/images/${img.id}"
                                                 alt="${editPhotoAlt}" />
                                        </div>
                                    </div>
                                </c:forEach>
                            </div>
                        </paw:form-section>
                    </c:if>

                    <paw:product-images-section
                        title="${editAddPhotos}"
                        description="${editAddPhotosDesc}"
                        hintText="${editImagesMax}" />

                    <paw:product-details-fields />

                    <div class="publish-actions">
                        <c:url var="discardUrl" value="/my-listings" />
                        <paw:button text="${editBtnDiscard}" variant="outline" size="lg" cssClass="publish-actions__button publish-actions__button--secondary" href="${discardUrl}" />
                        <paw:button text="${editBtnSave}" variant="primary" size="lg" cssClass="publish-actions__button publish-actions__button--primary" type="submit" />
                    </div>
                </form:form>
            </main>
        </div>

        <script>
            window.__publishFormConfig = {
                maxMb: 10,
                maxFiles: 7,
                showCoverBadge: false,
                requirePhotos: false,
                categoryGroupMap: {
                    <c:forEach items="${categoryGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
                },
                sizeGroupMap: {
                    <c:forEach items="${sizeGroupMap}" var="entry" varStatus="vs">"${entry.key}": "${entry.value}"<c:if test="${!vs.last}">, </c:if></c:forEach>
                }
            };
        </script>
        <script src="${pageContext.request.contextPath}/assets/js/publish-form.js"></script>

        <paw:footer></paw:footer>
    </body>
</html>
