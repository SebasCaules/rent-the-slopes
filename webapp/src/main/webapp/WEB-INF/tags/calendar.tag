<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="id"           required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="label"        required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="startName"    required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="endName"      required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="placeholder"  required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="min"          required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="max"          required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="startValue"   required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="endValue"     required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass"     required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="blockedRanges" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="defaultPrice"      required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="specialPricesJson" required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="currencySymbol"    required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="allowPast"         required="false" type="java.lang.Boolean" rtexprvalue="true" %>

<spring:message code="calendar.label"              var="defaultLabel"/>
<spring:message code="calendar.placeholder"        var="defaultPlaceholder"/>
<spring:message code="calendar.ariaLabel"          var="calAriaLabel"/>
<spring:message code="calendar.prevYear"           var="calPrevYear"/>
<spring:message code="calendar.nextYear"           var="calNextYear"/>
<spring:message code="calendar.prevMonth"          var="calPrevMonth"/>
<spring:message code="calendar.nextMonth"          var="calNextMonth"/>
<spring:message code="calendar.clear"              var="calClear"/>
<spring:message code="calendar.months"             var="calMonths"/>
<spring:message code="calendar.days"               var="calDays"/>
<spring:message code="calendar.msg.cleared"        var="calMsgCleared"/>
<spring:message code="calendar.msg.startSelected"  var="calMsgStartSelected"/>
<spring:message code="calendar.msg.startUpdated"   var="calMsgStartUpdated"/>
<spring:message code="calendar.msg.rangeUnavailable" var="calMsgRangeUnavailable"/>
<spring:message code="calendar.msg.rangeSelected"  var="calMsgRangeSelected"/>

<c:set var="calDaysArr" value="${fn:split(calDays, ',')}" />

<c:set var="safeId"               value="${fn:escapeXml(id)}" />
<c:set var="resolvedLabel"        value="${not empty label        ? label        : defaultLabel}" />
<c:set var="resolvedPlaceholder"  value="${not empty placeholder  ? placeholder  : defaultPlaceholder}" />
<c:set var="resolvedStartName"    value="${not empty startName    ? startName    : 'startDate'}" />
<c:set var="resolvedEndName"      value="${not empty endName      ? endName      : 'endDate'}" />
<c:set var="resolvedBlockedRanges" value="${not empty blockedRanges ? blockedRanges : '[]'}" />
<c:set var="resolvedSpecialPrices" value="${not empty specialPricesJson ? specialPricesJson : '[]'}" />
<c:set var="resolvedDefaultPrice"  value="${not empty defaultPrice ? defaultPrice : ''}" />
<c:set var="resolvedCurrency"      value="${not empty currencySymbol ? currencySymbol : ''}" />
<c:set var="wrapperClass"         value="calendar-picker" />
<c:if test="${not empty cssClass}">
    <c:set var="wrapperClass" value="${wrapperClass} ${cssClass}" />
</c:if>

<div
    class="${wrapperClass}"
    data-calendar-picker
    data-min="${fn:escapeXml(min)}"
    data-max="${fn:escapeXml(max)}"
    data-allow-past="${allowPast eq true ? 'true' : 'false'}"
    data-blocked-ranges="${fn:escapeXml(resolvedBlockedRanges)}"
    data-special-prices="${fn:escapeXml(resolvedSpecialPrices)}"
    data-default-price="${fn:escapeXml(resolvedDefaultPrice)}"
    data-currency-symbol="${fn:escapeXml(resolvedCurrency)}"
    data-months="${fn:escapeXml(calMonths)}"
    data-msg-cleared="${fn:escapeXml(calMsgCleared)}"
    data-msg-start-selected="${fn:escapeXml(calMsgStartSelected)}"
    data-msg-start-updated="${fn:escapeXml(calMsgStartUpdated)}"
    data-msg-range-unavailable="${fn:escapeXml(calMsgRangeUnavailable)}"
    data-msg-range-selected="${fn:escapeXml(calMsgRangeSelected)}">

    <label for="${safeId}" class="form-label publish-field__label">
        <c:out value="${resolvedLabel}" />
    </label>

    <div class="calendar-picker__control">
        <input
            id="${safeId}"
            type="text"
            class="form-control calendar-picker__input publish-field__control"
            placeholder="${fn:escapeXml(resolvedPlaceholder)}"
            readonly="readonly"
            aria-haspopup="dialog"
            aria-expanded="false"
            aria-controls="${safeId}-popover" />
        <span class="calendar-picker__control-icon" aria-hidden="true">
            <i class="bi bi-calendar3"></i>
        </span>
    </div>

    <input type="hidden" class="calendar-picker__start-value"
           name="${fn:escapeXml(resolvedStartName)}"
           value="${fn:escapeXml(startValue)}" />
    <input type="hidden" class="calendar-picker__end-value"
           name="${fn:escapeXml(resolvedEndName)}"
           value="${fn:escapeXml(endValue)}" />

    <div
        id="${safeId}-popover"
        class="calendar-picker__popover surface-card"
        role="dialog"
        aria-label="${fn:escapeXml(calAriaLabel)}"
        aria-hidden="true">

        <div class="calendar-picker__header">
            <div class="calendar-picker__year-row">
                <button type="button" class="calendar-picker__nav" data-calendar-nav="prev-year" aria-label="${fn:escapeXml(calPrevYear)}">
                    <i class="bi bi-chevron-left"></i>
                </button>
                <div class="calendar-picker__year" data-calendar-year></div>
                <button type="button" class="calendar-picker__nav" data-calendar-nav="next-year" aria-label="${fn:escapeXml(calNextYear)}">
                    <i class="bi bi-chevron-right"></i>
                </button>
            </div>
        </div>

        <div class="calendar-picker__months">
            <div class="calendar-picker__month-panel">
                <div class="calendar-picker__month-header">
                    <button type="button" class="calendar-picker__nav" data-calendar-nav="prev" aria-label="${fn:escapeXml(calPrevMonth)}">
                        <i class="bi bi-chevron-left"></i>
                    </button>
                    <div class="calendar-picker__month" data-calendar-month></div>
                    <button type="button" class="calendar-picker__nav calendar-picker__nav--single-next" data-calendar-nav="next" aria-label="${fn:escapeXml(calNextMonth)}">
                        <i class="bi bi-chevron-right"></i>
                    </button>
                </div>
                <div class="calendar-picker__weekdays" aria-hidden="true">
                    <span><c:out value="${calDaysArr[0]}"/></span><span><c:out value="${calDaysArr[1]}"/></span><span><c:out value="${calDaysArr[2]}"/></span>
                    <span><c:out value="${calDaysArr[3]}"/></span><span><c:out value="${calDaysArr[4]}"/></span><span><c:out value="${calDaysArr[5]}"/></span><span><c:out value="${calDaysArr[6]}"/></span>
                </div>
                <div class="calendar-picker__grid" role="grid" data-calendar-grid></div>
            </div>

            <div class="calendar-picker__month-panel">
                <div class="calendar-picker__month-header">
                    <div class="calendar-picker__month" data-calendar-month></div>
                    <button type="button" class="calendar-picker__nav" data-calendar-nav="next" aria-label="${fn:escapeXml(calNextMonth)}">
                        <i class="bi bi-chevron-right"></i>
                    </button>
                </div>
                <div class="calendar-picker__weekdays" aria-hidden="true">
                    <span><c:out value="${calDaysArr[0]}"/></span><span><c:out value="${calDaysArr[1]}"/></span><span><c:out value="${calDaysArr[2]}"/></span>
                    <span><c:out value="${calDaysArr[3]}"/></span><span><c:out value="${calDaysArr[4]}"/></span><span><c:out value="${calDaysArr[5]}"/></span><span><c:out value="${calDaysArr[6]}"/></span>
                </div>
                <div class="calendar-picker__grid" role="grid" data-calendar-grid></div>
            </div>
        </div>

        <div class="calendar-picker__footer">
            <button type="button" class="calendar-picker__clear" data-calendar-clear><c:out value="${calClear}"/></button>
        </div>

        <p id="${safeId}-status" class="calendar-picker__status visually-hidden" aria-live="polite"></p>
    </div>
</div>

<script>
(function () {
  "use strict";

  if (window.__calendarPickerBootstrapped) {
    return;
  }
  window.__calendarPickerBootstrapped = true;

  function getMonthNames(root) {
    var raw = root.getAttribute('data-months') || '';
    return raw.split(',');
  }

  function formatMonthLabel(date, monthNames) {
    return monthNames[date.getMonth()] || String(date.getMonth() + 1);
  }

  function parseIsoDate(raw) {
    if (!raw) {
      return null;
    }

    var parts = raw.split("-");
    if (parts.length !== 3) {
      return null;
    }

    var year = Number(parts[0]);
    var month = Number(parts[1]) - 1;
    var day = Number(parts[2]);
    var parsed = new Date(year, month, day);

    if (Number.isNaN(parsed.getTime())) {
      return null;
    }

    return parsed;
  }

  function normalizeDate(date) {
    return new Date(date.getFullYear(), date.getMonth(), date.getDate());
  }

  function formatIsoDate(date) {
    var year = String(date.getFullYear());
    var month = String(date.getMonth() + 1).padStart(2, "0");
    var day = String(date.getDate()).padStart(2, "0");
    return year + "-" + month + "-" + day;
  }

  function formatDisplayDate(date) {
    var day = String(date.getDate()).padStart(2, "0");
    var month = String(date.getMonth() + 1).padStart(2, "0");
    var year = String(date.getFullYear());
    return day + "/" + month + "/" + year;
  }

  function sameDay(first, second) {
    return first && second && first.getTime() === second.getTime();
  }

  function isBetween(target, start, end) {
    return !!(target && start && end && target.getTime() > start.getTime() && target.getTime() < end.getTime());
  }

  function CalendarPicker(root) {
    this.root = root;
    this.input = root.querySelector(".calendar-picker__input");
    this.startField = root.querySelector(".calendar-picker__start-value");
    this.endField = root.querySelector(".calendar-picker__end-value");
    this.popover = root.querySelector(".calendar-picker__popover");
    this.yearLabel = root.querySelector("[data-calendar-year]");
    this.monthLabels = root.querySelectorAll("[data-calendar-month]");
    this.grids = root.querySelectorAll("[data-calendar-grid]");
    this.clearButton = root.querySelector("[data-calendar-clear]");
    this.status = root.querySelector(".calendar-picker__status");
    this.minDate = parseIsoDate(root.getAttribute("data-min"));
    this.maxDate = parseIsoDate(root.getAttribute("data-max"));
    this.allowPast = root.getAttribute("data-allow-past") === "true";
    this.monthNames = getMonthNames(root);

    this.msgCleared          = root.getAttribute('data-msg-cleared')           || '';
    this.msgStartSelected    = root.getAttribute('data-msg-start-selected')    || '';
    this.msgStartUpdated     = root.getAttribute('data-msg-start-updated')     || '';
    this.msgRangeUnavailable = root.getAttribute('data-msg-range-unavailable') || '';
    this.msgRangeSelected    = root.getAttribute('data-msg-range-selected')    || '';

    var rawBlocked = root.getAttribute("data-blocked-ranges");
    try {
      var parsed = JSON.parse(rawBlocked || "[]");
      this.blockedRanges = parsed.map(function (r) {
        return { from: parseIsoDate(r.from), to: parseIsoDate(r.to) };
      }).filter(function (r) { return r.from && r.to; });
    } catch (e) {
      this.blockedRanges = [];
    }

    var rawDefault = root.getAttribute("data-default-price");
    this.defaultPrice = (rawDefault !== null && rawDefault !== "") ? parseFloat(rawDefault) : null;

    var rawSymbol = root.getAttribute("data-currency-symbol") || "";
    var compactSymbols = { "AR$": "$", "US$": "U$", "EUR€": "€" };
    this.currencySymbol = compactSymbols[rawSymbol] || rawSymbol;

    try {
      this.specialPrices = JSON.parse(root.getAttribute("data-special-prices") || "[]");
    } catch (e) {
      this.specialPrices = [];
    }

    this.hasPricing = this.defaultPrice !== null && !Number.isNaN(this.defaultPrice);

    if (this.hasPricing) {
      root.classList.add("calendar-picker--with-prices");
    }

    this.startDate = parseIsoDate(this.startField.value);
    this.endDate = parseIsoDate(this.endField.value);
    this.hoverDate = null;

    if (this.startDate && this.endDate && this.endDate.getTime() < this.startDate.getTime()) {
      this.endDate = null;
    }

    this.viewDate = normalizeDate(this.startDate || new Date());
    this.viewDate.setDate(1);

    this.bindEvents();
    this.updateFieldValues();
    this.render();
  }

  CalendarPicker.prototype.bindEvents = function () {
    var self = this;

    this.input.addEventListener("click", function () {
      self.togglePopover();
    });

    this.input.addEventListener("keydown", function (event) {
      if (event.key === "Enter" || event.key === " " || event.key === "ArrowDown") {
        event.preventDefault();
        self.openPopover();
      }
    });

    this.popover.addEventListener("click", function (event) {
      event.stopPropagation();

      var action = event.target.closest("[data-calendar-nav]");
      if (action) {
        var navAction = action.getAttribute("data-calendar-nav");
        if (navAction === "prev") {
          self.changeMonth(-1);
        } else if (navAction === "next") {
          self.changeMonth(1);
        } else if (navAction === "prev-year") {
          self.changeYear(-1);
        } else {
          self.changeYear(1);
        }
        return;
      }

      var dayButton = event.target.closest(".calendar-picker__day");
      if (dayButton && dayButton.dataset.date) {
        self.selectDate(parseIsoDate(dayButton.dataset.date));
      }
    });

    this.popover.addEventListener("mouseover", function (event) {
      var dayButton = event.target.closest(".calendar-picker__day");
      if (!dayButton || !dayButton.dataset.date || !self.startDate || self.endDate) {
        return;
      }

      var hoverDate = parseIsoDate(dayButton.dataset.date);
      if (!hoverDate || self.isDisabled(hoverDate) || hoverDate.getTime() <= self.startDate.getTime()) {
        if (self.hoverDate) {
          self.hoverDate = null;
          self.render();
        }
        return;
      }

      if (!self.hoverDate || self.hoverDate.getTime() !== hoverDate.getTime()) {
        self.hoverDate = hoverDate;
        self.render();
      }
    });

    this.grids.forEach(function (grid) {
      grid.addEventListener("mouseleave", function () {
        if (self.hoverDate && !self.endDate) {
          self.hoverDate = null;
          self.render();
        }
      });
    });

    this.popover.addEventListener("keydown", function (event) {
      if (event.key === "Escape") {
        event.preventDefault();
        self.closePopover();
        self.input.focus();
      }
    });

    this.clearButton.addEventListener("click", function () {
      self.startDate = null;
      self.endDate = null;
      self.updateFieldValues();
      self.render();
      self.announce(self.msgCleared);
      self.closePopover();
    });

    document.addEventListener("click", function (event) {
      if (!self.root.contains(event.target) && !self.popover.contains(event.target)) {
        self.closePopover();
      }
    });
  };

  CalendarPicker.prototype.openPopover = function () {
    this.root.classList.add("calendar-picker--open");
    this.popover.setAttribute("aria-hidden", "false");
    this.input.setAttribute("aria-expanded", "true");
    if (!this._portalParent) {
      this._portalParent = this.popover.parentNode;
      this._portalNextSibling = this.popover.nextSibling;
      document.body.appendChild(this.popover);
    }
    this._repositionPopover();
    var self = this;
    if (!this._scrollHandler) {
      this._scrollHandler = function () { self._repositionPopover(); };
      window.addEventListener('scroll', this._scrollHandler, { passive: true });
    }
  };

  CalendarPicker.prototype._repositionPopover = function () {
    var rect = this.root.getBoundingClientRect();
    this.popover.style.position = 'fixed';
    this.popover.style.top = (rect.bottom + 9) + 'px';
    this.popover.style.left = rect.left + 'px';
    this.popover.style.zIndex = '9000';
    this.popover.style.display = 'block';
  };

  CalendarPicker.prototype.closePopover = function () {
    this.hoverDate = null;
    this.root.classList.remove("calendar-picker--open");
    this.popover.setAttribute("aria-hidden", "true");
    this.input.setAttribute("aria-expanded", "false");
    if (this._portalParent) {
      this._portalParent.insertBefore(this.popover, this._portalNextSibling || null);
      this._portalParent = null;
      this._portalNextSibling = null;
    }
    this.popover.style.position = '';
    this.popover.style.top = '';
    this.popover.style.left = '';
    this.popover.style.zIndex = '';
    this.popover.style.display = '';
    if (this._scrollHandler) {
      window.removeEventListener('scroll', this._scrollHandler);
      this._scrollHandler = null;
    }
  };

  CalendarPicker.prototype.togglePopover = function () {
    if (this.root.classList.contains("calendar-picker--open")) {
      this.closePopover();
    } else {
      this.openPopover();
    }
  };

  CalendarPicker.prototype.changeMonth = function (diff) {
    this.viewDate = new Date(this.viewDate.getFullYear(), this.viewDate.getMonth() + diff, 1);
    this.render();
  };

  CalendarPicker.prototype.changeYear = function (diff) {
    this.viewDate = new Date(this.viewDate.getFullYear() + diff, this.viewDate.getMonth(), 1);
    this.render();
  };

  CalendarPicker.prototype.effectivePriceAt = function (isoDate) {
    if (!this.hasPricing) {
      return null;
    }
    for (var i = 0; i < this.specialPrices.length; i++) {
      var p = this.specialPrices[i];
      if (p.from <= isoDate && p.to >= isoDate) {
        return parseFloat(p.amount);
      }
    }
    return this.defaultPrice;
  };

  CalendarPicker.prototype.formatPriceLabel = function (amount) {
    if (amount < 1000) {
      return String(Math.round(amount));
    }
    var k = amount / 1000;
    if (k >= 10) {
      return Math.round(k) + "k";
    }
    var oneDecimal = Math.round(k * 10) / 10;
    var label = oneDecimal % 1 === 0 ? String(oneDecimal) : oneDecimal.toFixed(1);
    return label + "k";
  };

  CalendarPicker.prototype.isBlocked = function (date) {
    var t = date.getTime();
    for (var i = 0; i < this.blockedRanges.length; i++) {
      var r = this.blockedRanges[i];
      if (t >= r.from.getTime() && t <= r.to.getTime()) {
        return true;
      }
    }
    return false;
  };

  CalendarPicker.prototype.rangeContainsBlocked = function (start, end) {
    for (var i = 0; i < this.blockedRanges.length; i++) {
      var r = this.blockedRanges[i];
      if (r.from.getTime() <= end.getTime() && r.to.getTime() >= start.getTime()) {
        return true;
      }
    }
    return false;
  };

  CalendarPicker.prototype.isDisabled = function (date) {
    var today = normalizeDate(new Date());

    if (!this.allowPast && date.getTime() < today.getTime()) {
      return true;
    }

    if (this.minDate && date.getTime() < this.minDate.getTime()) {
      return true;
    }

    if (this.maxDate && date.getTime() > this.maxDate.getTime()) {
      return true;
    }

    return this.isBlocked(date);
  };

  CalendarPicker.prototype.selectDate = function (date) {
    if (!date || this.isDisabled(date)) {
      return;
    }

    if (!this.startDate) {
      this.startDate = date;
      this.endDate = null;
      this.hoverDate = null;
      this.announce(this.msgStartSelected);
      this.openPopover();
    } else if (!this.endDate) {
      if (date.getTime() <= this.startDate.getTime()) {
        this.startDate = date;
        this.hoverDate = null;
        this.announce(this.msgStartUpdated);
        this.openPopover();
      } else if (this.rangeContainsBlocked(this.startDate, date)) {
        this.startDate = date;
        this.hoverDate = null;
        this.announce(this.msgRangeUnavailable);
        this.openPopover();
      } else {
        this.endDate = date;
        this.hoverDate = null;
        this.announce(this.msgRangeSelected);
        this.closePopover();
      }
    } else {
      this.startDate = date;
      this.endDate = null;
      this.hoverDate = null;
      this.announce(this.msgStartSelected);
      this.openPopover();
    }

    this.updateFieldValues();
    this.render();
  };

  CalendarPicker.prototype.updateFieldValues = function () {
    this.startField.value = this.startDate ? formatIsoDate(this.startDate) : "";
    this.endField.value = this.endDate ? formatIsoDate(this.endDate) : "";

    if (this.startDate && this.endDate) {
      this.input.value = formatDisplayDate(this.startDate) + " - " + formatDisplayDate(this.endDate);
    } else if (this.startDate) {
      this.input.value = formatDisplayDate(this.startDate) + " - ...";
    } else {
      this.input.value = "";
    }

    try {
      this.root.dispatchEvent(new CustomEvent("calendar:change", {
        bubbles: true,
        detail: { from: this.startField.value, to: this.endField.value }
      }));
    } catch (e) {
      var ev = document.createEvent("CustomEvent");
      ev.initCustomEvent("calendar:change", true, false, { from: this.startField.value, to: this.endField.value });
      this.root.dispatchEvent(ev);
    }
  };

  CalendarPicker.prototype.setBlockedRanges = function (ranges) {
    this.blockedRanges = (ranges || []).map(function (r) {
      return { from: parseIsoDate(r.from), to: parseIsoDate(r.to) };
    }).filter(function (r) { return r.from && r.to; });
    this.render();
  };

  CalendarPicker.prototype.announce = function (message) {
    if (this.status) {
      this.status.textContent = message;
    }
  };

  CalendarPicker.prototype.renderMonthIntoGrid = function (monthDate, grid, monthLabel) {
    monthLabel.textContent = formatMonthLabel(monthDate, this.monthNames);
    grid.innerHTML = "";

    var firstDay = new Date(monthDate.getFullYear(), monthDate.getMonth(), 1);
    var daysInMonth = new Date(monthDate.getFullYear(), monthDate.getMonth() + 1, 0).getDate();
    var leadingEmptyDays = (firstDay.getDay() + 6) % 7;
    var today = normalizeDate(new Date());
    var previewStart = null;
    var previewEnd = null;
    var activeRangeEnd;
    var hasRangeSpan;
    var self = this;

    if (this.startDate && !this.endDate && this.hoverDate && this.hoverDate.getTime() > this.startDate.getTime()) {
      previewStart = this.startDate;
      previewEnd = this.hoverDate;
    }

    activeRangeEnd = this.endDate || previewEnd;
    hasRangeSpan = !!(this.startDate && activeRangeEnd && activeRangeEnd.getTime() > this.startDate.getTime());

    function appendDayButton(currentDate, dayNumber, isOutsideMonth) {
      var button = document.createElement("button");
      var isStart = sameDay(currentDate, self.startDate);
      var isEnd = sameDay(currentDate, self.endDate);
      var isPreviewEnd = !!(previewEnd && sameDay(currentDate, previewEnd));
      var isoDate = formatIsoDate(currentDate);
      var disabled = self.isDisabled(currentDate);

      button.type = "button";
      button.className = "calendar-picker__day";
      button.dataset.date = isoDate;

      var numberSpan = document.createElement("span");
      numberSpan.className = "calendar-picker__day-number";
      numberSpan.textContent = String(dayNumber);
      button.appendChild(numberSpan);

      if (self.hasPricing && !disabled && !isOutsideMonth) {
        var amount = self.effectivePriceAt(isoDate);
        if (amount !== null && !Number.isNaN(amount) && amount > 0) {
          var priceSpan = document.createElement("span");
          priceSpan.className = "calendar-picker__day-price";
          if (self.currencySymbol) {
            var currencySpan = document.createElement("span");
            currencySpan.className = "calendar-picker__day-currency";
            currencySpan.textContent = self.currencySymbol;
            priceSpan.appendChild(currencySpan);
          }
          priceSpan.appendChild(document.createTextNode(self.formatPriceLabel(amount)));
          button.appendChild(priceSpan);
          button.classList.add("calendar-picker__day--has-price");
        }
      }

      if (isOutsideMonth) {
        button.classList.add("calendar-picker__day--outside-month");
      }

      if (sameDay(currentDate, today)) {
        button.classList.add("calendar-picker__day--today");
      }

      if (isStart || isEnd) {
        button.classList.add("calendar-picker__day--selected");
      } else if (isBetween(currentDate, self.startDate, self.endDate)) {
        button.classList.add("calendar-picker__day--in-range");
      } else if (isBetween(currentDate, previewStart, previewEnd)) {
        button.classList.add("calendar-picker__day--in-range-preview");
      }

      if (isPreviewEnd) {
        button.classList.add("calendar-picker__day--hover-end");
      }

      if (isStart) {
        if (hasRangeSpan) {
          button.classList.add("calendar-picker__day--range-start");
        } else {
          button.classList.add("calendar-picker__day--range-single");
        }
      }

      if ((isEnd || isPreviewEnd) && hasRangeSpan) {
        button.classList.add("calendar-picker__day--range-end");
      }

      if (disabled) {
        button.disabled = true;
      }

      grid.appendChild(button);
    }

    for (var emptyIndex = 0; emptyIndex < leadingEmptyDays; emptyIndex += 1) {
      var emptyCell = document.createElement("span");
      emptyCell.className = "calendar-picker__day--empty";
      emptyCell.setAttribute("aria-hidden", "true");
      grid.appendChild(emptyCell);
    }

    for (var day = 1; day <= daysInMonth; day += 1) {
      var currentDate = new Date(monthDate.getFullYear(), monthDate.getMonth(), day);
      appendDayButton(currentDate, day, false);
    }
  };

  CalendarPicker.prototype.render = function () {
    this.yearLabel.textContent = String(this.viewDate.getFullYear());

    for (var monthIndex = 0; monthIndex < this.grids.length; monthIndex += 1) {
      var monthDate = new Date(this.viewDate.getFullYear(), this.viewDate.getMonth() + monthIndex, 1);
      this.renderMonthIntoGrid(monthDate, this.grids[monthIndex], this.monthLabels[monthIndex]);
    }
  };

  CalendarPicker.prototype.setDates = function (startIso, endIso) {
    this.startDate = parseIsoDate(startIso);
    this.endDate   = parseIsoDate(endIso);
    if (this.startDate && this.endDate && this.endDate.getTime() < this.startDate.getTime()) {
      this.endDate = null;
    }
    this.viewDate = normalizeDate(this.startDate || new Date());
    this.viewDate.setDate(1);
    this.hoverDate = null;
    this.updateFieldValues();
    this.render();
  };


  function initializeCalendarPickers() {
    var pickers = document.querySelectorAll("[data-calendar-picker]");
    pickers.forEach(function (picker) {
      if (!picker.dataset.calendarReady) {
        picker._calendarInstance = new CalendarPicker(picker);
        picker.dataset.calendarReady = "true";
      }
    });
  }

  window.initializeCalendarPickers = initializeCalendarPickers;

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initializeCalendarPickers);
  } else {
    initializeCalendarPickers();
  }
})();
</script>
