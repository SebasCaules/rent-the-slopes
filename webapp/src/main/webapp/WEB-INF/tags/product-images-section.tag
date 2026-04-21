<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ attribute name="title" required="true" type="java.lang.String" %>
<%@ attribute name="description" required="true" type="java.lang.String" %>
<%@ attribute name="hintText" required="true" type="java.lang.String" %>

<paw:form-section title="${title}" description="${description}">
    <paw:image-upload
        id="product-images"
        path="productImages"
        title="Arrastra imágenes aquí o"
        ctaText="navega"
        description="PNG, JPG hasta 10MB"
        hintText="${hintText}" />
    <div id="image-preview-grid" class="image-preview-grid" style="display:none"></div>
</paw:form-section>
