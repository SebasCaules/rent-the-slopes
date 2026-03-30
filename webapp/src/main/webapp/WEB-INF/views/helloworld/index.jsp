<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html>
    <head>
        <meta charset="UTF-8">
        
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/css/bootstrap.min.css" rel="stylesheet" integrity="sha384-sRIl4kxILFvY47J16cr9ZwB07vP4J8+LH7qKQnuqkuIAvNWLzeN8tE5YBujZqJLB" crossorigin="anonymous">
        
        <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
        
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/colors.css" />
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/components.css" />
        

    </head>

    <body class="p-4">
        <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>
    
        <span class="badge badge-pill badge-primary">Primary</span>
        <span class="badge bg-primary rounded-pill">Primary</span>

        <paw:product-badge text="170cm" />
        <paw:product-badge text="Unisex" />

    <div class="d-flex gap-3 flex-wrap align-items-center">
         <h1 class="mb-4">Button component preview</h1>

        <div class="mb-5">
            <h2 class="h4 mb-3">Primary</h2>
            <div class="d-flex flex-wrap gap-3 align-items-center">
                <paw:button text="small primary" variant="primary" size="sm" />
                <paw:button text="medium primary" variant="primary" size="md" />
                <paw:button text="large primary" variant="primary" size="lg" />

                <paw:button text="small primary disabled" variant="primary" size="sm" disabled="${true}" />
                <paw:button text="medium primary disabled" variant="primary" size="md" disabled="${true}" />
                <paw:button text="large primary disabled" variant="primary" size="lg" disabled="${true}" />
            </div>
        </div>

        <div class="mb-5">
            <h2 class="h4 mb-3">Secondary</h2>
            <div class="d-flex flex-wrap gap-3 align-items-center">
                <paw:button text="small secondary" variant="secondary" size="sm" />
                <paw:button text="medium secondary" variant="secondary" size="md" />
                <paw:button text="large secondary" variant="secondary" size="lg" />

                <paw:button text="small secondary disabled" variant="secondary" size="sm" disabled="${true}" />
                <paw:button text="medium secondary disabled" variant="secondary" size="md" disabled="${true}" />
                <paw:button text="large secondary disabled" variant="secondary" size="lg" disabled="${true}" />
            </div>
        </div>

        <div class="mb-5">
            <h2 class="h4 mb-3">Outline</h2>
            <div class="d-flex flex-wrap gap-3 align-items-center">
                <paw:button text="small outline" variant="outline" size="sm" />
                <paw:button text="medium outline" variant="outline" size="md" />
                <paw:button text="large outline" variant="outline" size="lg" />

                <paw:button text="small outline disabled" variant="outline" size="sm" disabled="${true}" />
                <paw:button text="medium outline disabled" variant="outline" size="md" disabled="${true}" />
                <paw:button text="large outline disabled" variant="outline" size="lg" disabled="${true}" />
            </div>
        </div>
    </div>

<paw:filter-panel title="Filtros" sticky="${true}">
    <paw:filter-section title="Categoría" sectionId="category">
        <paw:filter-checkbox text="Esquís" name="category" value="skis" />
        <paw:filter-checkbox text="Snowboard" name="category" value="snowboard" />
        <paw:filter-checkbox text="Botas" name="category" value="boots" />
        <paw:filter-checkbox text="Chaquetas" name="category" value="jackets" />
    </paw:filter-section>

    <paw:filter-section title="Talla" sectionId="size">
        <paw:filter-checkbox text="S" name="size" value="s" />
        <paw:filter-checkbox text="M" name="size" value="m" />
    </paw:filter-section>

    <paw:filter-section title="Marca" sectionId="brand">
        <paw:filter-checkbox text="Rossignol" name="brand" value="rossignol" />
        <paw:filter-checkbox text="Burton" name="brand" value="burton" />
    </paw:filter-section>
</paw:filter-panel>


<paw:price amount="45" />
<paw:price amount="30" currencySymbol="€" period="/día" />
<paw:price amount="12000" currencySymbol="$" period="/día" />


</html>

