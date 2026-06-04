<%@ tag language="java" pageEncoding="UTF-8" %>
<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%--
    Shared slot-machine time picker (3 drums: hour : minute, AM/PM).

    Visual + interaction logic live in css/time-wheel.css and
    /assets/js/time-wheel.js (both wired globally via head.jsp).

    This tag only renders the drums; the consuming page injects the
    hidden bound field(s) into the body slot:
      - profile  (mode="selects"):  3 <form:select> with data-wheel-field
      - product  (mode="time-input"): 1 <form:input type="time"> with data-wheel-time-input

    Attributes:
      wheelId  required  "from" | "to" (used for pairing + from<to constraint)
      mode     optional  "selects" (default) | "time-input"
      hasTime  optional  "true" | "false" — whether a value is already set
--%>
<%@ attribute name="wheelId" required="true" %>
<%@ attribute name="mode" required="false" %>
<%@ attribute name="hasTime" required="false" %>

<c:set var="twMode" value="${not empty mode ? mode : 'selects'}" />
<c:set var="twHasTime" value="${hasTime == 'true' or hasTime == true}" />

<spring:message code="timewheel.drag.hour"   var="twDragHour" />
<spring:message code="timewheel.drag.minute" var="twDragMinute" />
<spring:message code="timewheel.drag.period" var="twDragPeriod" />

<div class="profile-time-wheel" data-time-wheel data-wheel-id="${wheelId}"
     data-wheel-mode="${twMode}" data-has-time="${twHasTime}">

    <div class="profile-tw-drum" data-drum="hour">
        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
        <div class="profile-tw-drum__face" title="<c:out value='${twDragHour}'/>">
            <div class="profile-tw-drum__strip">
                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                <span class="profile-tw-drum__val"></span>
                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
            </div>
        </div>
        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
    </div>

    <span class="profile-time-wheel__separator">:</span>

    <div class="profile-tw-drum" data-drum="minute">
        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
        <div class="profile-tw-drum__face" title="<c:out value='${twDragMinute}'/>">
            <div class="profile-tw-drum__strip">
                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                <span class="profile-tw-drum__val"></span>
                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
            </div>
        </div>
        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
    </div>

    <div class="profile-tw-drum profile-tw-drum--period" data-drum="period">
        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--up" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-up"></i></button>
        <div class="profile-tw-drum__face" title="<c:out value='${twDragPeriod}'/>">
            <div class="profile-tw-drum__strip">
                <span class="profile-tw-drum__ghost" data-ghost="prev"></span>
                <span class="profile-tw-drum__val"></span>
                <span class="profile-tw-drum__ghost" data-ghost="next"></span>
            </div>
        </div>
        <button type="button" class="profile-tw-drum__btn profile-tw-drum__btn--down" tabindex="-1" aria-hidden="true"><i class="bi bi-chevron-down"></i></button>
    </div>

    <%-- Hidden bound field(s) supplied by the consuming page. --%>
    <jsp:doBody/>
</div>
