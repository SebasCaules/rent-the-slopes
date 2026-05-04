<%@ tag language="java" pageEncoding="UTF-8" %>
<%--este tag recibe un parámetro llamado images que es una List --%>
<%@ attribute name="images" required="true" type="java.util.List" %>
<%@ attribute name="noLightbox" required="false" type="java.lang.Boolean" %>
<%@ attribute name="href" required="false" type="java.lang.String" %>
<%-- c → JSTL, para usar <c:if>, <c:forEach>, etc. --%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%-- t → para poder usar <t:image-gallery> adentro --%>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="ctx" value="${pageContext.request.contextPath}" />
<spring:message code="carousel.prev"        var="carouselPrevLabel"/>
<spring:message code="carousel.next"        var="carouselNextLabel"/>
<spring:message code="carousel.close"       var="carouselCloseLabel"/>
<spring:message code="carousel.mainAlt"     var="carouselMainAlt"/>
<spring:message code="carousel.expandedAlt" var="carouselExpandedAlt"/>

<div class="image-carousel">

    <%-- Imagen principal grande --%>
    <div class="image-carousel__main">
        <c:if test="${not empty images}">
            <c:if test="${images.size() > 1}">
                <button class="image-carousel__arrow image-carousel__arrow--prev" onclick="event.stopPropagation();carouselPrev()" aria-label="${carouselPrevLabel}"><i class="bi bi-chevron-left"></i></button>
            </c:if>
            <c:choose>
                <c:when test="${noLightbox}">
                    <img id="carousel-main-img"
                         src="${ctx}/images/${images[0].id}"
                         alt="${carouselMainAlt}"
                         class="image-carousel__main-img--clickable"
                         data-href="<c:out value='${href}'/>"
                         onclick="carouselNavigate(this)" />
                </c:when>
                <c:otherwise>
                    <img id="carousel-main-img"
                         src="${ctx}/images/${images[0].id}"
                         alt="${carouselMainAlt}"
                         class="image-carousel__main-img--clickable"
                         onclick="openLightbox(this.src)" />
                </c:otherwise>
            </c:choose>
            <c:if test="${images.size() > 1}">
                <button class="image-carousel__arrow image-carousel__arrow--next" onclick="event.stopPropagation();carouselNext()" aria-label="${carouselNextLabel}"><i class="bi bi-chevron-right"></i></button>
            </c:if>
        </c:if>
    </div>

    <%-- Thumbnails --%>
    <t:image-gallery images="${images}" />

</div>

<%-- Lightbox overlay (omitido cuando noLightbox es true) --%>
<c:if test="${not noLightbox}">
    <div id="carousel-lightbox" class="lightbox-overlay" onclick="closeLightbox()">
        <button class="lightbox__close" onclick="closeLightbox()" aria-label="${carouselCloseLabel}">&times;</button>
        <c:if test="${images.size() > 1}">
            <button class="lightbox__arrow lightbox__arrow--prev" onclick="event.stopPropagation();lightboxPrev()" aria-label="${carouselPrevLabel}"><i class="bi bi-chevron-left"></i></button>
        </c:if>
        <img id="carousel-lightbox-img" class="lightbox__img" src="" alt="${carouselExpandedAlt}" onclick="event.stopPropagation()" />
        <c:if test="${images.size() > 1}">
            <button class="lightbox__arrow lightbox__arrow--next" onclick="event.stopPropagation();lightboxNext()" aria-label="${carouselNextLabel}"><i class="bi bi-chevron-right"></i></button>
        </c:if>
    </div>
</c:if>

<script>
    var carouselImages = [<c:forEach var="image" items="${images}" varStatus="s"><c:out value="${image.id}"/><c:if test="${!s.last}">,</c:if></c:forEach>];
    var carouselIndex = 0;

    var carouselCtx = "<c:out value='${ctx}' escapeXml='true'/>";

    function showImage(imageId) {
        carouselIndex = carouselImages.indexOf(imageId);
        document.getElementById('carousel-main-img').src = carouselCtx + '/images/' + imageId;
    }

    function carouselPrev() {
        carouselIndex = (carouselIndex - 1 + carouselImages.length) % carouselImages.length;
        document.getElementById('carousel-main-img').src = carouselCtx + '/images/' + carouselImages[carouselIndex];
    }

    function carouselNext() {
        carouselIndex = (carouselIndex + 1) % carouselImages.length;
        document.getElementById('carousel-main-img').src = carouselCtx + '/images/' + carouselImages[carouselIndex];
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

    function carouselNavigate(el) {
        var href = el.getAttribute('data-href');
        if (href) {
            window.location.href = href;
        }
    }

    function lightboxPrev() {
        carouselIndex = (carouselIndex - 1 + carouselImages.length) % carouselImages.length;
        var src = carouselCtx + '/images/' + carouselImages[carouselIndex];
        document.getElementById('carousel-lightbox-img').src = src;
        document.getElementById('carousel-main-img').src = src;
    }

    function lightboxNext() {
        carouselIndex = (carouselIndex + 1) % carouselImages.length;
        var src = carouselCtx + '/images/' + carouselImages[carouselIndex];
        document.getElementById('carousel-lightbox-img').src = src;
        document.getElementById('carousel-main-img').src = src;
    }

    document.addEventListener('keydown', function(e) {
        var lightbox = document.getElementById('carousel-lightbox');
        if (!lightbox || !lightbox.classList.contains('lightbox-overlay--visible')) return;
        if (e.key === 'Escape') closeLightbox();
        else if (e.key === 'ArrowLeft') lightboxPrev();
        else if (e.key === 'ArrowRight') lightboxNext();
    });
</script>
