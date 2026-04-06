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
            <c:if test="${images.size() > 1}">
                <button class="image-carousel__arrow image-carousel__arrow--prev" onclick="event.stopPropagation();carouselPrev()" aria-label="Anterior"><i class="bi bi-chevron-left"></i></button>
            </c:if>
            <img id="carousel-main-img"
                 src="/images/${images[0].id}"
                 alt="Imagen principal"
                 class="image-carousel__main-img--clickable"
                 onclick="openLightbox(this.src)" />
            <c:if test="${images.size() > 1}">
                <button class="image-carousel__arrow image-carousel__arrow--next" onclick="event.stopPropagation();carouselNext()" aria-label="Siguiente"><i class="bi bi-chevron-right"></i></button>
            </c:if>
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
    var carouselImages = [<c:forEach var="image" items="${images}" varStatus="s">${image.id}<c:if test="${!s.last}">,</c:if></c:forEach>];
    var carouselIndex = 0;

    function showImage(imageId) {
        carouselIndex = carouselImages.indexOf(imageId);
        document.getElementById('carousel-main-img').src = '/images/' + imageId;
    }

    function carouselPrev() {
        carouselIndex = (carouselIndex - 1 + carouselImages.length) % carouselImages.length;
        document.getElementById('carousel-main-img').src = '/images/' + carouselImages[carouselIndex];
    }

    function carouselNext() {
        carouselIndex = (carouselIndex + 1) % carouselImages.length;
        document.getElementById('carousel-main-img').src = '/images/' + carouselImages[carouselIndex];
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
