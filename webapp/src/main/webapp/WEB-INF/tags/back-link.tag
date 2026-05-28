<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c"  uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<%@ attribute name="text"     required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="href"     required="true"  type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="id"       required="false" type="java.lang.String" rtexprvalue="true" %>
<%@ attribute name="cssClass" required="false" type="java.lang.String" rtexprvalue="true" %>

<c:set var="backClasses" value="btn btn-custom btn-outline-custom btn-sm-custom back-link"/>
<c:if test="${not empty cssClass}">
    <c:set var="backClasses" value="${backClasses} ${cssClass}"/>
</c:if>

<a href="${href}"
   class="${backClasses}"
   <c:if test="${not empty id}"> id="${fn:escapeXml(id)}"</c:if>>
    <i class="bi bi-arrow-left" aria-hidden="true"></i>
    <c:out value="${text}"/>
</a>
