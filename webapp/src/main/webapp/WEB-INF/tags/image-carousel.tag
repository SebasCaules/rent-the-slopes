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
        <c:if test="${not empty images}">
            <img id="carousel-main-img"
                 src="/images/${images[0].id}"
                 alt="Imagen principal"
                 class="image-carousel__main-img--clickable"
                 onclick="openLightbox(this.src)" />
        </c:if>
    </div>

    <%-- Thumbnails --%>
    <t:image-gallery images="${images}" />

</div>

<%-- Lightbox overlay --%>
<div id="carousel-lightbox" class="lightbox-overlay" onclick="closeLightbox()">
    <button class="lightbox__close" onclick="closeLightbox()" aria-label="Cerrar">&times;</button>
    <img id="carousel-lightbox-img" class="lightbox__img" src="" alt="Imagen ampliada" onclick="event.stopPropagation()" />
</div>

<script>
    function showImage(imageId) {
        document.getElementById('carousel-main-img').src = '/images/' + imageId;
    }

    function openLightbox(src) {
        document.getElementById('carousel-lightbox-img').src = src;
        document.getElementById('carousel-lightbox').classList.add('lightbox-overlay--visible');
        document.body.style.overflow = 'hidden';
    }

    function closeLightbox() {
        document.getElementById('carousel-lightbox').classList.remove('lightbox-overlay--visible');
        document.body.style.overflow = '';
    }

    document.addEventListener('keydown', function(e) {
        if (e.key === 'Escape') closeLightbox();
    });
</script>
