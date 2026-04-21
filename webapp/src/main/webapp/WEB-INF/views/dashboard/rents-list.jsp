<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<!DOCTYPE html>
<html>
<head>
    <title>Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

<paw:navbar></paw:navbar>
<section class="container mt-4">
    <paw:h1 cssClass="mb-2"><c:out value="${pageTitle}"/></paw:h1>
    <div class="row mt-3">
        <c:forEach var="rentInfo" items="${rents}">
            <div class="col-12 col-md-6 col-xl-3 mb-4">
                <paw:rent-card rentData="${rentInfo}" role="${role}" />
            </div>
        </c:forEach>
        <c:if test="${empty rents}">
            <p><c:out value="${emptyMessage}" /></p>
        </c:if>
    </div>
</section>

</body>
</html>