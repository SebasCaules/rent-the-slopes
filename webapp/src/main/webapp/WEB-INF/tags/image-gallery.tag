<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ attribute name="images" required="true" type="java.util.List" %>
<%-- Importa JSTL para poder usar <c:forEach>. --%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}" />

<%--
    NOTA: Este tag está pensado para usarse dentro de image-carousel.tag.
    Los thumbnails llaman a showImage(imageId) al ser clickeados,
    función que debe estar definida en el contexto donde se use este tag.
--%>

<div class="image-gallery">
    <%-- Es un for loop. Recorre la lista images y en cada vuelta guarda el elemento actual en la variable image --%>
    <c:forEach var="image" items="${images}" varStatus="status">
        <%-- Cada thumbnail es un div con clase "image-gallery__thumb". Al hacer click, llama a showImage() con el ID de la imagen. --%>
        <div class="image-gallery__thumb" onclick="showImage(${image})">
            <%-- src="/images/${image}" → image es el id; construye la URL para que el browser pida la imagen al ImageController. alt → texto alternativo para accesibilidad, muestra la posición (1-based) de la imagen en la galería --%>
            <spring:message code="imageGallery.thumb.alt" arguments="${status.count}" var="thumbAlt"/>
            <img src="${ctx}/images/${image}" alt="<c:out value='${thumbAlt}'/>" />
        </div>
    </c:forEach>
</div>