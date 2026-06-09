<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<!DOCTYPE html>
<html lang="${pageContext.response.locale}">
<head>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
    <c:url var="catalogCssUrl"   value="/css/catalog.css" />
    <c:url var="searchBarCssUrl" value="/css/search-bar.css" />
    <link rel="stylesheet" href="${catalogCssUrl}" />
    <link rel="stylesheet" href="${searchBarCssUrl}" />
    <spring:message code="catalog.heading" var="catalogHeading"/>
    <spring:message code="catalog.subtitle" var="catalogSubtitle"/>
    <title><c:out value="${catalogHeading}"/> — Rent The Slopes</title>
</head>

<body class="page-bg">

<paw:navbar />

<section class="section-secondary">
    <div class="container">

    <spring:message code="catalog.count"         var="catalogCountText"  arguments="${page.totalCount}"/>
    <spring:message code="catalog.empty.title"   var="catalogEmptyTitle"/>
    <spring:message code="catalog.empty.desc"    var="catalogEmptyDesc"/>
    <spring:message code="catalog.empty.publish" var="catalogEmptyPublish"/>

    <paw:page-header title="${catalogHeading}" subtitle="${catalogSubtitle}" countText="${catalogCountText}"/>

    <div class="row g-4">
        <div class="col-12 col-lg-3">
            <c:url var="catalogUrl" value="/catalog"/>
            <form method="get" action="${catalogUrl}" id="catalog-filter-form" class="h-100">
                <paw:filter-panel sticky="true">
                    <c:if test="${not empty criteria.query}">
                        <input type="hidden" name="search" value="${fn:escapeXml(criteria.query)}" />
                    </c:if>
                    <input type="hidden" name="orderBy"   id="hidden-orderBy"   value="${fn:escapeXml(currentOrderBy)}" />
                    <input type="hidden" name="direction" id="hidden-direction" value="${fn:escapeXml(currentDirection)}" />

                    <spring:message code="filter.label.location"  var="filterLabelLocation"/>
                    <spring:message code="filter.label.category"  var="filterLabelCategory"/>
                    <spring:message code="filter.label.gender"    var="filterLabelGender"/>
                    <spring:message code="filter.label.condition" var="filterLabelCondition"/>
                    <spring:message code="filter.label.currency"  var="filterLabelCurrency"/>
                    <spring:message code="filter.priceRange.min" var="filterPriceRangeMin"/>
                    <spring:message code="filter.priceRange.max" var="filterPriceRangeMax"/>
                    <spring:message code="filter.sizes.nested.title" var="filterSizesNestedTitle"/>
                    <spring:message code="filter.clear" var="filterClearLabel"/>

                    <%-- Clear-filters chip: shown only when at least one filter is active.
                         Preserves current sort (orderBy/direction) so clearing filters doesn't reset ordering. --%>
                    <c:set var="hasDateFilter" value="${not empty criteria.dateFrom and not empty criteria.dateTo}"/>
                    <c:set var="hasFilters" value="${not empty selectedLocationSlugs or not empty criteria.categories or not empty criteria.genders or not empty criteria.conditions or not empty criteria.currencies or hasDateFilter or not empty currentMinRating}"/>
                    <c:if test="${hasFilters}">
                        <c:url var="clearFiltersUrl" value="/catalog">
                            <c:if test="${not empty criteria.query}">
                                <c:param name="search" value="${criteria.query}"/>
                            </c:if>
                            <c:param name="orderBy"   value="${currentOrderBy}"/>
                            <c:param name="direction" value="${currentDirection}"/>
                        </c:url>
                        <a href="${clearFiltersUrl}" class="filter-clear-chip">
                            <i class="bi bi-x-circle" aria-hidden="true"></i>
                            <c:out value="${filterClearLabel}"/>
                        </a>
                    </c:if>

                    <spring:message code="filter.label.dateRange" var="filterLabelDateRange"/>
                    <paw:filter-section title="${filterLabelDateRange}" sectionId="dateRange" expanded="${hasDateFilter or hasDateRangeError}">
                        <paw:calendar
                                id="catalog-date-range"
                                startName="dateFrom"
                                endName="dateTo"
                                startValue="${fn:escapeXml(criteria.dateFrom)}"
                                endValue="${fn:escapeXml(criteria.dateTo)}" />
                        <%-- Errors taken straight from the BindingResult (@FutureOrPresentDate on dateFrom,
                             @ValidDateRange on dateTo) — same mechanism as the publish form's <form:errors>. --%>
                        <spring:bind path="catalogDateRangeForm.dateFrom">
                            <c:if test="${status.error}">
                                <p class="formError"><c:out value="${status.errorMessage}"/></p>
                            </c:if>
                        </spring:bind>
                        <spring:bind path="catalogDateRangeForm.dateTo">
                            <c:if test="${status.error}">
                                <p class="formError"><c:out value="${status.errorMessage}"/></p>
                            </c:if>
                        </spring:bind>
                    </paw:filter-section>

                    <paw:filter-section title="${filterLabelLocation}" sectionId="location" expanded="${not empty selectedLocationSlugs}">
                        <c:forEach var="locationOpt" items="${locations}">
                            <paw:filter-checkbox
                                    text="${locationOpt.name}"
                                    name="location"
                                    value="${locationOpt.slug}"
                                    checked="${selectedLocationSlugs.contains(locationOpt.slug)}" />
                        </c:forEach>
                    </paw:filter-section>

                    <paw:filter-section title="${filterLabelCategory}" sectionId="category" expanded="${not empty criteria.categories}">
                        <c:forEach var="categoryOpt" items="${categories}">
                            <spring:message code="enum.category.${categoryOpt.slug}" var="catText"/>
                            <paw:filter-checkbox
                                    text="${catText}"
                                    name="category"
                                    value="${categoryOpt.slug}"
                                    checked="${criteria.categories.contains(categoryOpt)}" />

                            <c:set var="catSizes" value="${applicableSizesByCategory[categoryOpt]}" />
                            <c:if test="${not empty catSizes and criteria.categories.contains(categoryOpt)}">
                                <div class="filter-subblock ms-3 mt-1 mb-2">
                                    <div class="filter-subblock__title small text-muted mb-1">
                                        <c:out value="${filterSizesNestedTitle}" />
                                    </div>
                                    <c:forEach var="sizeOpt" items="${catSizes}">
                                        <spring:message code="enum.size.${sizeOpt.slug}" var="sizeText"/>
                                        <paw:filter-checkbox
                                                text="${sizeText}"
                                                name="size.${categoryOpt.slug}"
                                                value="${sizeOpt.slug}"
                                                checked="${criteria.categoryFilters[categoryOpt].contains(sizeOpt)}" />
                                    </c:forEach>
                                </div>
                            </c:if>
                        </c:forEach>
                    </paw:filter-section>

                    <paw:filter-section title="${filterLabelGender}" sectionId="gender" expanded="${not empty criteria.genders}">
                        <c:forEach var="genderOpt" items="${genders}">
                            <spring:message code="enum.gender.${genderOpt.slug}" var="genText"/>
                            <paw:filter-checkbox
                                    text="${genText}"
                                    name="gender"
                                    value="${genderOpt.slug}"
                                    checked="${criteria.genders.contains(genderOpt)}" />
                        </c:forEach>
                    </paw:filter-section>

                    <paw:filter-section title="${filterLabelCondition}" sectionId="condition" expanded="${not empty criteria.conditions}">
                        <c:forEach var="conditionOpt" items="${conditions}">
                            <spring:message code="enum.condition.${conditionOpt.slug}" var="condText"/>
                            <paw:filter-checkbox
                                    text="${condText}"
                                    name="condition"
                                    value="${conditionOpt.slug}"
                                    checked="${criteria.conditions.contains(conditionOpt)}" />
                        </c:forEach>
                    </paw:filter-section>

                    <paw:filter-section title="${filterLabelCurrency}" sectionId="currency" expanded="${not empty criteria.currencies}">
                        <p class="filter-section__hint"><spring:message code="filter.currency.hint"/></p>
                        <c:forEach var="currencyOpt" items="${currencies}">
                            <spring:message code="enum.currency.${currencyOpt.slug}" var="currText"/>
                            <c:set var="currencyChecked" value="${criteria.currencies.contains(currencyOpt)}" />
                            <paw:filter-checkbox
                                    text="${currText}"
                                    name="currency"
                                    value="${currencyOpt.slug}"
                                    checked="${currencyChecked}" />

                            <%-- Per-currency price range. Inputs render hidden unless the currency is
                                 checked; the script at the bottom toggles them on checkbox change.
                                 Values come straight from the submitted params so an invalid entry
                                 stays visible next to its error. --%>
                            <c:set var="minPriceKey" value="minPrice.${currencyOpt.slug}" />
                            <c:set var="maxPriceKey" value="maxPrice.${currencyOpt.slug}" />
                            <spring:message code="currency.symbol.${currencyOpt.slug}" var="currencyOptSym"/>
                            <div class="currency-price-range${currencyChecked ? '' : ' d-none'}"
                                 data-currency="${currencyOpt.slug}">
                                <div class="currency-price-range__row">
                                    <div class="currency-price-range__field">
                                        <span class="currency-price-range__symbol" aria-hidden="true"><c:out value="${currencyOptSym}" /></span>
                                        <input type="number" step="0.01" min="0.01"
                                               class="form-control form-control-sm currency-price-range__input"
                                               name="${minPriceKey}"
                                               value="<c:out value='${priceRangeInputs[minPriceKey]}'/>"
                                               placeholder="${fn:escapeXml(filterPriceRangeMin)}"
                                               aria-label="${fn:escapeXml(filterPriceRangeMin)} ${fn:escapeXml(currText)}" />
                                    </div>
                                    <span class="currency-price-range__sep" aria-hidden="true">–</span>
                                    <div class="currency-price-range__field">
                                        <span class="currency-price-range__symbol" aria-hidden="true"><c:out value="${currencyOptSym}" /></span>
                                        <input type="number" step="0.01" min="0.01"
                                               class="form-control form-control-sm currency-price-range__input"
                                               name="${maxPriceKey}"
                                               value="<c:out value='${priceRangeInputs[maxPriceKey]}'/>"
                                               placeholder="${fn:escapeXml(filterPriceRangeMax)}"
                                               aria-label="${fn:escapeXml(filterPriceRangeMax)} ${fn:escapeXml(currText)}" />
                                    </div>
                                </div>
                                <%-- Per-currency validation error, taken straight from the BindingResult
                                     (@Positive / @ValidPriceRange / non-numeric) and rendered right under
                                     this currency's inputs so it never shifts the other currencies' layout.
                                     min>max binds to maxPrice; an invalid amount binds to its own field. --%>
                                <spring:bind path="catalogPriceRangeForm.minPrice.${currencyOpt.slug}">
                                    <c:if test="${status.error}">
                                        <p class="formError currency-price-range__error"><c:out value="${status.errorMessage}"/></p>
                                    </c:if>
                                </spring:bind>
                                <spring:bind path="catalogPriceRangeForm.maxPrice.${currencyOpt.slug}">
                                    <c:if test="${status.error}">
                                        <p class="formError currency-price-range__error"><c:out value="${status.errorMessage}"/></p>
                                    </c:if>
                                </spring:bind>
                            </div>
                        </c:forEach>
                    </paw:filter-section>

                    <%-- Half-star rating filter. The hidden input carries the selected minimum
                         (e.g. 3.5); the clickable stars below are a presentation widget driven by
                         the script at the bottom of the page. Clicking the active value clears it. --%>
                    <spring:message code="filter.label.minRating"  var="filterLabelMinRating"/>
                    <spring:message code="filter.minRating.any"    var="filterMinRatingAny"/>
                    <spring:message code="filter.minRating.suffix" var="filterMinRatingSuffix"/>
                    <paw:filter-section title="${filterLabelMinRating}" sectionId="minRating" expanded="${not empty currentMinRating}">
                        <input type="hidden" name="minRating" id="hidden-minRating" value="${fn:escapeXml(currentMinRating)}" />
                        <div class="rating-filter" id="rating-filter"
                             data-value="${fn:escapeXml(currentMinRating)}"
                             data-any-label="${fn:escapeXml(filterMinRatingAny)}"
                             data-suffix-label="${fn:escapeXml(filterMinRatingSuffix)}"
                             aria-label="${fn:escapeXml(filterLabelMinRating)}">
                            <div class="rating-filter__stars">
                                <c:forEach var="i" begin="1" end="5">
                                    <span class="rating-filter__star" data-index="${i}">
                                        <i class="bi bi-star rating-filter__icon" aria-hidden="true"></i>
                                        <span class="rating-filter__hit rating-filter__hit--left"  data-value="${i - 0.5}"></span>
                                        <span class="rating-filter__hit rating-filter__hit--right" data-value="${i}"></span>
                                    </span>
                                </c:forEach>
                            </div>
                            <span class="rating-filter__text" id="rating-filter-text"></span>
                        </div>
                    </paw:filter-section>
                </paw:filter-panel>
            </form>
        </div>

        <div class="col-12 col-lg-9">

            <div class="search-bar-row">
            <div class="catalog-header">
                <div class="d-flex align-items-center gap-4">
                    <div class="flex-grow-1">
                        <%-- A new search must preserve every active filter + the current sort
                             and date range, resetting only the page. One hidden input per active
                             filter/sort/date param mirrors what the filter form and pagination
                             links already carry. --%>
                        <paw:search-bar action="${catalogUrl}" searchValue="${criteria.query}">
                            <c:forEach var="locSlug" items="${selectedLocationSlugs}">
                                <input type="hidden" name="location" value="${locSlug}" />
                            </c:forEach>
                            <c:forEach var="category" items="${criteria.categories}">
                                <input type="hidden" name="category" value="${category.slug}" />
                            </c:forEach>
                            <c:forEach var="gender" items="${criteria.genders}">
                                <input type="hidden" name="gender" value="${gender.slug}" />
                            </c:forEach>
                            <c:forEach var="condition" items="${criteria.conditions}">
                                <input type="hidden" name="condition" value="${condition.slug}" />
                            </c:forEach>
                            <c:forEach var="currency" items="${criteria.currencies}">
                                <input type="hidden" name="currency" value="${currency.slug}" />
                            </c:forEach>
                            <c:forEach var="priceInput" items="${priceRangeInputs}">
                                <input type="hidden" name="${priceInput.key}" value="<c:out value='${priceInput.value}'/>" />
                            </c:forEach>
                            <c:forEach var="catEntry" items="${criteria.categoryFilters}">
                                <c:forEach var="sizeOpt" items="${catEntry.value}">
                                    <input type="hidden" name="size.${catEntry.key.slug}" value="${sizeOpt.slug}" />
                                </c:forEach>
                            </c:forEach>
                            <c:if test="${not empty currentMinRating}">
                                <input type="hidden" name="minRating" value="${currentMinRating}" />
                            </c:if>
                            <input type="hidden" name="orderBy"   value="${currentOrderBy}" />
                            <input type="hidden" name="direction" value="${currentDirection}" />
                            <c:if test="${not empty criteria.dateFrom}">
                                <input type="hidden" name="dateFrom" value="<c:out value='${criteria.dateFrom}'/>" />
                            </c:if>
                            <c:if test="${not empty criteria.dateTo}">
                                <input type="hidden" name="dateTo" value="<c:out value='${criteria.dateTo}'/>" />
                            </c:if>
                            <%-- New search always lands on page 1. --%>
                            <input type="hidden" name="page" value="1" />
                        </paw:search-bar>
                    </div>

                    <spring:message code="catalog.sort.label" var="catalogSortLabel"/>
                    <paw:dropdown
                            id="catalog-sort-select"
                            label="${catalogSortLabel}"
                            optionsMap="${sortOptions}"
                            selected="${currentOrderBy}-${currentDirection}"
                            cssClass="catalog-sort" />
                </div>

            </div>
            </div>

            <%-- Pre-compute the per-card pill text once for the whole page when the date filter
                 is active. Cards receive it via the rentRangePill attribute. --%>
            <c:if test="${not empty criteria.dateFrom and not empty criteria.dateTo}">
                <fmt:parseDate value="${criteria.dateFrom}" pattern="yyyy-MM-dd" var="parsedDateFrom" type="date"/>
                <fmt:parseDate value="${criteria.dateTo}"   pattern="yyyy-MM-dd" var="parsedDateTo"   type="date"/>
                <fmt:formatDate value="${parsedDateFrom}" pattern="dd/MM/yyyy" var="formattedDateFrom"/>
                <fmt:formatDate value="${parsedDateTo}"   pattern="dd/MM/yyyy" var="formattedDateTo"/>
                <spring:message code="catalog.days" var="pillDays" arguments="${daysCount}"/>
                <spring:message code="catalog.dateRange.pill" var="catalogDateRangePill"
                                arguments="${formattedDateFrom},${formattedDateTo},${pillDays}"/>
            </c:if>

            <div class="mt-3">
    <c:choose>
        <c:when test="${empty items}">
            <c:url var="publishUrl" value="/publish" />
            <paw:empty-state
                    icon="bi-cloud-snow"
                    title="${catalogEmptyTitle}"
                    description="${catalogEmptyDesc}"
                    ctaText="${catalogEmptyPublish}"
                    ctaHref="${publishUrl}"/>
        </c:when>
        <c:otherwise>
            <div class="row g-4">
                <c:forEach var="item" items="${items}">
                    <c:set var="publication" value="${item.product}" />
                    <div class="col-12 col-sm-6 col-lg-6 col-xl-4">
                        <paw:product-card
                                publication="${publication}"
                                price="${publication.effectivePrice}"
                                rentTotal="${item.rentTotal}"
                                rentDays="${daysCount}"
                                rentRangePill="${catalogDateRangePill}"
                                dateFrom="${criteria.dateFrom}"
                                dateTo="${criteria.dateTo}"
                                isFavorite="${not empty favoriteProductIds and favoriteProductIds.contains(publication.id)}" />
                    </div>
                </c:forEach>
            </div>
        </c:otherwise>
    </c:choose>

            <c:if test="${page.totalPages gt 1}">
                <%-- Pagination URL built with <c:url>+<c:param> so every value is properly URL-encoded. --%>
                <c:url var="paginationBaseUrl" value="/catalog">
                    <c:forEach var="slug" items="${selectedLocationSlugs}">
                        <c:param name="location" value="${slug}" />
                    </c:forEach>
                    <c:forEach var="cat" items="${criteria.categories}">
                        <c:param name="category" value="${cat.slug}" />
                    </c:forEach>
                    <c:forEach var="g" items="${criteria.genders}">
                        <c:param name="gender" value="${g.slug}" />
                    </c:forEach>
                    <c:forEach var="cond" items="${criteria.conditions}">
                        <c:param name="condition" value="${cond.slug}" />
                    </c:forEach>
                    <c:forEach var="cur" items="${criteria.currencies}">
                        <c:param name="currency" value="${cur.slug}" />
                    </c:forEach>
                    <c:forEach var="priceInput" items="${priceRangeInputs}">
                        <c:param name="${priceInput.key}" value="${priceInput.value}" />
                    </c:forEach>
                    <c:forEach var="entry" items="${criteria.categoryFilters}">
                        <c:forEach var="sz" items="${entry.value}">
                            <c:param name="size.${entry.key.slug}" value="${sz.slug}" />
                        </c:forEach>
                    </c:forEach>
                    <c:if test="${not empty criteria.query}">
                        <c:param name="search" value="${criteria.query}" />
                    </c:if>
                    <c:param name="orderBy"   value="${currentOrderBy}" />
                    <c:param name="direction" value="${currentDirection}" />
                    <c:if test="${not empty criteria.dateFrom}">
                        <c:param name="dateFrom" value="${fn:escapeXml(criteria.dateFrom)}" />
                    </c:if>
                    <c:if test="${not empty criteria.dateTo}">
                        <c:param name="dateTo" value="${fn:escapeXml(criteria.dateTo)}" />
                    </c:if>
                    <c:if test="${not empty currentMinRating}">
                        <c:param name="minRating" value="${currentMinRating}" />
                    </c:if>
                </c:url>
                <paw:pagination
                        currentPage="${page.pageNumber}"
                        totalPages="${page.totalPages}"
                        baseUrl="${paginationBaseUrl}" />
            </c:if>

            </div><%-- /mt-3 (products + pagination) --%>

        </div>
    </div>
    </div>
    </section>
    <script>
        (function () {
            var form = document.getElementById('catalog-filter-form');
            if (!form) return;

            // GET forms serialize every named input, including empty ones, which would leave
            // stray params like dateFrom=&minPrice.usd=&minRating= in the URL. Disabling the
            // empty-valued fields before submit drops them from the query string (the page
            // navigates away afterwards, so re-enabling them is unnecessary). Checkboxes are
            // left untouched: unchecked ones aren't serialized and checked ones carry a slug.
            function submitForm() {
                form.querySelectorAll('input[name]').forEach(function (input) {
                    if (input.type === 'checkbox' || input.type === 'radio') return;
                    if (input.value.trim() === '') {
                        input.disabled = true;
                    }
                });
                form.submit();
            }

            form.addEventListener('change', function (event) {
                var target = event.target;
                if (!target) return;

                if (target.matches('input[type="checkbox"]')) {
                    if (target.name === 'category' && !target.checked) {
                        form.querySelectorAll('input[name="size.' + target.value + '"]')
                            .forEach(function(cb) { cb.checked = false; });
                    }
                    if (target.name === 'currency') {
                        // Reveal/hide the currency's price-range inputs; clearing them on uncheck so a
                        // stale value isn't carried into the URL (the server ignores ranges for
                        // unchecked currencies anyway, but this keeps the link clean).
                        var range = form.querySelector(
                            '.currency-price-range[data-currency="' + target.value + '"]');
                        if (range) {
                            range.classList.toggle('d-none', !target.checked);
                            if (!target.checked) {
                                range.querySelectorAll('.currency-price-range__input')
                                    .forEach(function (input) { input.value = ''; });
                            }
                        }
                    }
                    submitForm();
                    return;
                }

                // Price-range inputs submit on change (blur / Enter), never on every keystroke.
                if (target.matches('.currency-price-range__input')) {
                    submitForm();
                }
            });

            // Half-star rating filter: a presentation widget over a hidden input.
            // Hover previews a value; clicking sets it (left half = .5, right half = full),
            // and clicking the active value clears the filter. Any change submits the form.
            (function () {
                var widget = document.getElementById('rating-filter');
                if (!widget) return;
                var hidden = document.getElementById('hidden-minRating');
                var label  = document.getElementById('rating-filter-text');
                var stars  = widget.querySelectorAll('.rating-filter__star');
                var hits   = widget.querySelectorAll('.rating-filter__hit');
                var anyLabel = widget.getAttribute('data-any-label') || '';
                var suffix   = widget.getAttribute('data-suffix-label') || '';

                function toNumber(raw) {
                    var v = parseFloat(raw);
                    return isNaN(v) ? 0 : v;
                }
                function format(v) {
                    return Number.isInteger(v) ? String(v) : v.toFixed(1);
                }
                function labelFor(v) {
                    return v > 0 ? (format(v) + ' ' + suffix) : anyLabel;
                }
                function render(value) {
                    stars.forEach(function (star) {
                        var idx = parseInt(star.getAttribute('data-index'), 10);
                        var icon = star.querySelector('.rating-filter__icon');
                        icon.classList.remove('bi-star', 'bi-star-half', 'bi-star-fill');
                        if (value >= idx)            icon.classList.add('bi-star-fill');
                        else if (value >= idx - 0.5) icon.classList.add('bi-star-half');
                        else                         icon.classList.add('bi-star');
                    });
                    label.textContent = labelFor(value);
                }

                var selected = toNumber(widget.getAttribute('data-value'));

                hits.forEach(function (hit) {
                    var value = toNumber(hit.getAttribute('data-value'));
                    hit.addEventListener('mouseenter', function () { render(value); });
                    hit.addEventListener('click', function () {
                        selected = (selected === value) ? 0 : value;
                        hidden.value = selected > 0 ? format(selected) : '';
                        submitForm();
                    });
                });
                widget.addEventListener('mouseleave', function () { render(selected); });

                render(selected);
            })();

            // Calendar picker emits 'calendar:change' on its root with detail={from, to}.
            // The picker ALSO emits one event on bootstrap with the initial DOM values —
            // ignore it (it would cause an infinite reload loop). Only act on subsequent
            // user-initiated events: submit when both bounds are set (new range) or both
            // empty (range cleared via the calendar's Clear button).
            var calendarBootstrapped = false;
            form.addEventListener('calendar:change', function (event) {
                if (!calendarBootstrapped) {
                    calendarBootstrapped = true;
                    return;
                }
                var detail = event.detail || {};
                var hasFrom = !!detail.from;
                var hasTo   = !!detail.to;
                if ((hasFrom && hasTo) || (!hasFrom && !hasTo)) {
                    submitForm();
                }
            });

            // Sort dropdown lives outside the filter form: map its combined value
            // ("title-asc" / "price-desc" / "total-price-asc" / ...) into the two hidden inputs and submit.
            // Split on the LAST hyphen: the orderBy slug itself may contain one ("total-price"), so the
            // direction is always the suffix after the final '-'.
            var sortSelect = document.getElementById('catalog-sort-select');
            if (sortSelect) {
                sortSelect.addEventListener('change', function (e) {
                    var value = e.target.value;
                    var i = value.lastIndexOf('-');
                    if (i < 0) return;
                    document.getElementById('hidden-orderBy').value   = value.substring(0, i);
                    document.getElementById('hidden-direction').value = value.substring(i + 1);
                    submitForm();
                });
            }
        })();
    </script>
    <paw:footer></paw:footer>
</body>
</html>
