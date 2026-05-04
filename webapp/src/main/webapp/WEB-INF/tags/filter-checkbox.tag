<!--
text=texto que acompaña el checkbox que lee el usuario.
Ej: "Esquís"

name=nombre del campo que se envía al backend. 
Agrupa checkboxes del mismo tipo de filtro.
Ej: "category"

value:
Es el valor específico que representa este checkbox.
Es lo que realmente recibe el backend si está seleccionado.
Ej: "skis"

Cuando el usuario selecciona uno o más checkboxes y envía el form, se envía:
category=skis&category=snowboard
Esto permite en backend obtener múltiples valores:
request.getParameterValues("category")
→ ["skis", "snowboard"]

- id:
Se genera automáticamente como combinación de name + value.
Se usa para conectar el <input> con el <label> y permitir que al hacer click en el texto
también se seleccione el checkbox.
-->

<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="text" required="true" type="java.lang.String" %>
<%@ attribute name="name" required="true" type="java.lang.String" %>
<%@ attribute name="value" required="true" type="java.lang.String" %>
<%@ attribute name="checked" required="false" type="java.lang.Boolean" %>
<%@ attribute name="disabled" required="false" type="java.lang.Boolean" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" %>

<%-- Generar id automáticamente: name + value --%>
<c:set var="sanitizedValue" value="${fn:replace(value, ' ', '-')}" />
<c:set var="inputId" value="${name}-${sanitizedValue}" />

<c:set var="wrapperClass" value="form-check" />
<c:if test="${not empty cssClass}">
    <c:set var="wrapperClass" value="${wrapperClass} ${cssClass}" />
</c:if>

<div class="${wrapperClass}">
    <input
        class="form-check-input"
        type="checkbox"
        id="${inputId}"
        name="${name}"
        value="${fn:escapeXml(value)}"
        <c:if test="${checked eq true}">checked="checked"</c:if>
        <c:if test="${disabled eq true}">disabled="disabled"</c:if>
    />

    <label class="form-check-label" for="${inputId}">
        <c:out value="${text}" />
    </label>
</div>