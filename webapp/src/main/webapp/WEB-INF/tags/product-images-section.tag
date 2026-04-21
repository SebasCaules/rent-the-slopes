<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="description" required="true" type="java.lang.String" %>
<%@ attribute name="hintText" required="true" type="java.lang.String" %>

<spring:message code="form.section.images.drag"   var="imgDragText"/>
<spring:message code="form.section.images.browse" var="imgBrowseText"/>
<spring:message code="form.section.images.formats" var="imgFormatsText"/>

<paw:form-section title="${title}" description="${description}">
    <paw:image-upload
        id="product-images"
        path="productImages"
        title="${imgDragText}"
        ctaText="${imgBrowseText}"
        description="${imgFormatsText}"
        hintText="${hintText}" />
    <div id="image-preview-grid" class="image-preview-grid" style="display:none"></div>
</paw:form-section>
