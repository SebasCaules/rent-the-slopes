<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="form" uri="http://www.springframework.org/tags/form" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="publishForm" required="false" type="ar.edu.itba.paw.webapp.form.PublishProductForm" %>

<spring:message code="form.section.details"        var="sectionTitle"/>
<spring:message code="form.label.title"            var="labelTitle"/>
<spring:message code="form.placeholder.title"      var="placeholderTitle"/>
<spring:message code="form.label.description"      var="labelDescription"/>
<spring:message code="form.placeholder.description" var="placeholderDescription"/>
<spring:message code="form.label.defaultPrice"     var="labelPrice"/>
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
<spring:message code="form.label.specialPrices"    var="labelSpecialPrices"/>
<spring:message code="form.label.specialPrice.from" var="labelSpFrom"/>
<spring:message code="form.label.specialPrice.to"  var="labelSpTo"/>
<spring:message code="form.label.specialPrice.amount" var="labelSpAmount"/>
<spring:message code="form.addSpecialPrice"        var="labelAddSpecial"/>
<spring:message code="form.removeSpecialPrice"     var="labelRemoveSpecial"/>
<spring:message code="form.specialPrice.none"      var="labelNoSpecials"/>
<spring:message code="form.specialPrice.note"      var="labelSpecialNote"/>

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

    <%-- Special Prices Panel --%>
    <div class="publish-field mt-3">
        <label class="publish-field__label"><c:out value="${labelSpecialPrices}"/></label>
        <p class="publish-field__hint mb-2"><c:out value="${labelSpecialNote}"/></p>

        <%-- Cross-form error for overlapping special prices --%>
        <form:errors path="specialPrices" cssClass="publish-field__error" element="p" />

        <div id="special-prices-list">
            <c:choose>
                <c:when test="${not empty publishForm and not empty publishForm.specialPrices}">
                    <c:forEach var="sp" items="${publishForm.specialPrices}" varStatus="loop">
                        <div class="special-price-row d-flex gap-2 align-items-start mb-2" data-index="${loop.index}">
                            <div class="publish-field flex-fill">
                                <label class="publish-field__label publish-field__label--sm"><c:out value="${labelSpFrom}"/></label>
                                <form:input path="specialPrices[${loop.index}].priceFrom" type="date" cssClass="publish-field__control" />
                                <form:errors path="specialPrices[${loop.index}].priceFrom" cssClass="publish-field__error" element="p" />
                            </div>
                            <div class="publish-field flex-fill">
                                <label class="publish-field__label publish-field__label--sm"><c:out value="${labelSpTo}"/></label>
                                <form:input path="specialPrices[${loop.index}].priceTo" type="date" cssClass="publish-field__control" />
                                <form:errors path="specialPrices[${loop.index}].priceTo" cssClass="publish-field__error" element="p" />
                            </div>
                            <div class="publish-field flex-fill">
                                <label class="publish-field__label publish-field__label--sm"><c:out value="${labelSpAmount}"/></label>
                                <form:input path="specialPrices[${loop.index}].amount" type="number" step="0.01" min="0.01" cssClass="publish-field__control" />
                                <form:errors path="specialPrices[${loop.index}].amount" cssClass="publish-field__error" element="p" />
                            </div>
                            <div class="publish-field flex-shrink-0 d-flex align-items-end pb-1">
                                <button type="button" class="btn btn-sm btn-outline-danger sp-remove-btn" aria-label="${labelRemoveSpecial}">
                                    <i class="bi bi-trash" aria-hidden="true"></i>
                                </button>
                            </div>
                        </div>
                    </c:forEach>
                </c:when>
                <c:otherwise>
                    <p class="sp-empty-msg text-muted small"><c:out value="${labelNoSpecials}"/></p>
                </c:otherwise>
            </c:choose>
        </div>

        <%-- Hidden template row — __INDEX__ is replaced by JS before appending --%>
        <template id="special-price-template">
            <div class="special-price-row d-flex gap-2 align-items-start mb-2">
                <div class="publish-field flex-fill">
                    <label class="publish-field__label publish-field__label--sm"><c:out value="${labelSpFrom}"/></label>
                    <input type="date" name="specialPrices[__INDEX__].priceFrom" class="publish-field__control" />
                </div>
                <div class="publish-field flex-fill">
                    <label class="publish-field__label publish-field__label--sm"><c:out value="${labelSpTo}"/></label>
                    <input type="date" name="specialPrices[__INDEX__].priceTo" class="publish-field__control" />
                </div>
                <div class="publish-field flex-fill">
                    <label class="publish-field__label publish-field__label--sm"><c:out value="${labelSpAmount}"/></label>
                    <input type="number" step="0.01" min="0.01" name="specialPrices[__INDEX__].amount" class="publish-field__control" />
                </div>
                <div class="publish-field flex-shrink-0 d-flex align-items-end pb-1">
                    <button type="button" class="btn btn-sm btn-outline-danger sp-remove-btn" aria-label="${labelRemoveSpecial}">
                        <i class="bi bi-trash" aria-hidden="true"></i>
                    </button>
                </div>
            </div>
        </template>

        <button type="button" id="sp-add-btn" class="btn btn-sm btn-outline-secondary mt-1">
            <i class="bi bi-plus" aria-hidden="true"></i> <c:out value="${labelAddSpecial}"/>
        </button>
    </div>
</paw:form-section>

<script>
(function () {
    var list      = document.getElementById('special-prices-list');
    var addBtn    = document.getElementById('sp-add-btn');
    var template  = document.getElementById('special-price-template');
    var emptyMsg  = list ? list.querySelector('.sp-empty-msg') : null;

    var counter   = list ? list.querySelectorAll('.special-price-row').length : 0;

    function removeRow(row) {
        row.remove();
        reindex();
        if (list.querySelectorAll('.special-price-row').length === 0) {
            if (!emptyMsg) {
                emptyMsg = document.createElement('p');
                emptyMsg.className = 'sp-empty-msg text-muted small';
                emptyMsg.textContent = list.dataset.emptyMsg || '';
                list.appendChild(emptyMsg);
            } else {
                emptyMsg.style.display = '';
            }
        }
    }

    function reindex() {
        list.querySelectorAll('.special-price-row').forEach(function (row, idx) {
            row.querySelectorAll('input').forEach(function (input) {
                input.name = input.name.replace(/specialPrices\[\d+\]/, 'specialPrices[' + idx + ']');
            });
        });
        counter = list.querySelectorAll('.special-price-row').length;
    }

    function attachRemove(row) {
        var btn = row.querySelector('.sp-remove-btn');
        if (btn) btn.addEventListener('click', function () { removeRow(row); });
    }

    if (list) {
        list.querySelectorAll('.special-price-row').forEach(attachRemove);
    }

    if (addBtn && template && list) {
        addBtn.addEventListener('click', function () {
            if (emptyMsg) emptyMsg.style.display = 'none';
            var clone = template.content.cloneNode(true);
            var row   = clone.querySelector('.special-price-row');
            row.querySelectorAll('input').forEach(function (input) {
                input.name = input.name.replace('__INDEX__', counter);
            });
            attachRemove(row);
            list.appendChild(row);
            counter++;
        });
    }
}());
</script>
