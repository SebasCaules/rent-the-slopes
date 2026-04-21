<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<spring:message code="form.section.details"        var="sectionTitle"/>
<spring:message code="form.label.title"            var="labelTitle"/>
<spring:message code="form.placeholder.title"      var="placeholderTitle"/>
<spring:message code="form.label.description"      var="labelDescription"/>
<spring:message code="form.placeholder.description" var="placeholderDescription"/>
<spring:message code="form.label.price"            var="labelPrice"/>
<spring:message code="form.placeholder.price"      var="placeholderPrice"/>
<spring:message code="form.label.currency"         var="labelCurrency"/>
<spring:message code="form.label.location"         var="labelLocation"/>
<spring:message code="form.label.category"         var="labelCategory"/>
<spring:message code="form.label.brand"            var="labelBrand"/>
<spring:message code="form.placeholder.brand"      var="placeholderBrand"/>
<spring:message code="form.label.size"             var="labelSize"/>
<spring:message code="form.label.gender"           var="labelGender"/>
<spring:message code="form.label.condition"        var="labelCondition"/>
<spring:message code="form.placeholder.select"     var="placeholderSelect"/>

<paw:form-section title="${sectionTitle}">
    <div class="publish-grid publish-grid--single">
        <paw:text-input path="title" id="title" label="${labelTitle}" placeholder="${placeholderTitle}" />
        <paw:text-input path="description" id="description" label="${labelDescription}" textarea="${true}" rows="${5}" placeholder="${placeholderDescription}" />
    </div>

    <div class="publish-grid publish-grid--two">
        <paw:text-input path="price" id="price" label="${labelPrice}" type="number" step="0.01" min="0.01" placeholder="${placeholderPrice}" />
        <paw:dropdown path="currency" id="currency" label="${labelCurrency}" options="${currencies}" placeholder="${placeholderSelect}" />
        <paw:dropdown path="location" id="location" label="${labelLocation}" options="${locations}" placeholder="${placeholderSelect}" />
        <paw:dropdown path="category" id="category" label="${labelCategory}" options="${categories}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.category" />
        <paw:text-input path="brand" id="brand" label="${labelBrand}" placeholder="${placeholderBrand}" />
        <paw:dropdown path="size" id="size" label="${labelSize}" options="${sizes}" placeholder="${placeholderSelect}" />
        <paw:dropdown path="gender" id="gender" label="${labelGender}" options="${genders}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.gender" />
        <paw:dropdown path="condition" id="condition" label="${labelCondition}" options="${conditions}" placeholder="${placeholderSelect}" msgKeyPrefix="enum.condition" />
    </div>
</paw:form-section>
