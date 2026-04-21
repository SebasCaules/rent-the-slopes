<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<paw:form-section title="Detalles del producto">
    <div class="publish-grid publish-grid--single">
        <paw:text-input path="title" id="title" label="Título del producto *" placeholder="Ej.: Campera Rossignol Hero" />
        <paw:text-input path="description" id="description" label="Descripción *" textarea="${true}" rows="${5}" placeholder="Describe las características y el estado de tu equipamiento..." />
    </div>

    <div class="publish-grid publish-grid--two">
        <paw:text-input path="price" id="price" label="Precio por día *" type="number" step="0.01" min="0.01" placeholder="Ej.: 45" />
        <paw:dropdown path="currency" id="currency" label="Moneda *" options="${currencies}" placeholder="Seleccionar..." />
        <paw:dropdown path="location" id="location" label="Ubicación *" options="${locations}" placeholder="Seleccionar..." />
        <paw:dropdown path="category" id="category" label="Categoría *" options="${categories}" placeholder="Seleccionar..." />
        <paw:text-input path="brand" id="brand" label="Marca" placeholder="Ej.: Rossignol" />
        <paw:dropdown path="size" id="size" label="Talla" options="${sizes}" placeholder="Seleccionar..." />
        <paw:dropdown path="gender" id="gender" label="Género *" options="${genders}" placeholder="Seleccionar..." />
        <paw:dropdown path="condition" id="condition" label="Condición *" options="${conditions}" placeholder="Seleccionar..." />
    </div>
</paw:form-section>
