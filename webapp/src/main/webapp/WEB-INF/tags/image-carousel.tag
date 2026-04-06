<%@ tag language="java" pageEncoding="UTF-8" %>
<%--este tag recibe un parámetro llamado images que es una List --%>
<%@ attribute name="images" required="true" type="java.util.List" %>
<%-- c → JSTL, para usar <c:if>, <c:forEach>, etc. --%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%-- t → para poder usar <t:image-gallery> adentro --%>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>

<div class="image-carousel">

    <%-- Imagen principal grande --%>
    <div class="image-carousel__main">
        <%-- solo muestra la imagen si la lista images no está vacía --%>
        <c:if test="${not empty images}">
            <%-- carousel-main-img → para que el JavaScript lo pueda encontrar después --%>
            <%-- images[0] es la primera imagen de la lista, .id le pide el ID, entonces si el id es 5 queda src="/images/5", que es la URL de tu ImageController --%>
            <%-- Imagen principal es un texto alternativo para accesibilidad --%>
            <img id="carousel-main-img"
                 src="/images/${images[0].id}"
                 alt="Imagen principal" />
        </c:if>
    </div>

    <%-- Thumbnails --%>
    <%-- Llama al tag de thumbnails pasándole la misma lista. Los thumbnails al clickearse llaman a showImage() --%>
    <t:image-gallery images="${images}" />

</div>

<script>
    <%-- function showImage(imageId) -> Función JavaScript que se ejecuta cuando clickeás un thumbnail. --%>
    function showImage(imageId) {
        <%-- Cambia la imagen principal por la que se clickeó. Busca el elemento con id "carousel-main-img" y le cambia el src a "/images/" + imageId --%>
        document.getElementById('carousel-main-img').src = '/images/' + imageId;
    }
</script>
