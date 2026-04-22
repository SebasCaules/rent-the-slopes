<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>
<%@ taglib prefix="paw" tagdir="/WEB-INF/tags" %>

<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>

<c:url var="resendUrl" value="/verify-email/resend" />

<spring:message code="auth.verifySent.title" var="pageTitle" />
<spring:message code="auth.verifySent.resend" var="resendLabel" />
<spring:message code="auth.verifySent.resendSent" var="resendSentMsg" />
<spring:message code="auth.verifySent.desc" arguments="${email}" var="descMsg" />

<!DOCTYPE html>
<html>
<head>
    <title><c:out value="${pageTitle}" /> — Rent The Slopes</title>
    <%@ include file="/WEB-INF/views/layout/head.jsp" %>
</head>

<body class="page-bg">
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.8/dist/js/bootstrap.bundle.min.js" integrity="sha384-FKyoEForCGlyvwx9Hj09JcYn3nv7wiPVlz7YYwJrWVcXK/BmnVDxM+D2scQbITxI" crossorigin="anonymous"></script>

    <paw:auth-navbar />

    <div class="container d-flex align-items-center justify-content-center" style="min-height: calc(100vh - 65px);">
        <div class="surface-card" style="width: 100%; max-width: 440px;">
            <div class="p-4">

                <div class="text-center mb-4">
                    <div style="font-size: 2.5rem; color: var(--btn-cyan-500); margin-bottom: 0.5rem;">
                        <i class="bi bi-envelope-check"></i>
                    </div>
                    <paw:h2 text="${pageTitle}" cssClass="mb-2" />
                    <p style="color: var(--slate-600); font-size: 0.9rem; margin-bottom: 0;">
                        <c:out value="${descMsg}" />
                    </p>
                </div>

                <c:if test="${resendSent}">
                    <div class="alert alert-success border-0 mb-3" role="alert" style="border-radius: 1rem; font-size: 0.9rem;">
                        <c:out value="${resendSentMsg}" />
                    </div>
                </c:if>

                <form action="${resendUrl}" method="post">
                    <input type="hidden" name="email" value="<c:out value="${email}" />" />
                    <button type="submit"
                            class="btn w-100"
                            style="background: none; border: 1px solid var(--btn-cyan-600); color: var(--btn-cyan-600); font-weight: 600; font-size: 0.875rem; padding: 0.6rem 1rem; border-radius: 0.75rem;">
                        <c:out value="${resendLabel}" />
                    </button>
                </form>

            </div>
        </div>
    </div>

</body>
</html>
