<%@ tag language="java" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>

<%@ taglib prefix="c"      uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn"     uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="spring" uri="http://www.springframework.org/tags" %>

<%@ attribute name="currentPage" required="true"  type="java.lang.Integer" %>
<%@ attribute name="totalPages"  required="true"  type="java.lang.Integer" %>
<%@ attribute name="baseUrl"     required="true"  type="java.lang.String"  %>

<c:if test="${totalPages gt 1}">

    <%-- Sliding-window bounds (always inside [2, totalPages-1]) --%>
    <c:set var="winStart" value="${currentPage - 1 lt 2            ? 2            : currentPage - 1}" />
    <c:set var="winEnd"   value="${currentPage + 1 gt totalPages-1 ? totalPages-1 : currentPage + 1}" />
    <c:set var="pageSep"  value="${fn:contains(baseUrl, '?') ? '&amp;' : '?'}" />

    <spring:message code="pagination.nav.aria"  var="paginationNavAria"/>
    <spring:message code="pagination.prev.aria" var="paginationPrevAria"/>
    <spring:message code="pagination.next.aria" var="paginationNextAria"/>

    <nav class="app-pagination d-flex justify-content-center my-4" aria-label="${paginationNavAria}">
        <ul class="pagination">

            <%-- Previous --%>
            <c:choose>
                <c:when test="${currentPage eq 1}">
                    <li class="page-item disabled">
                        <span class="page-link" aria-hidden="true">&laquo;</span>
                    </li>
                </c:when>
                <c:otherwise>
                    <li class="page-item">
                        <a class="page-link" href="${fn:escapeXml(baseUrl)}${pageSep}page=${currentPage - 1}" aria-label="${paginationPrevAria}">&laquo;</a>
                    </li>
                </c:otherwise>
            </c:choose>

            <c:choose>

                <%-- Show all pages when total is small enough --%>
                <c:when test="${totalPages le 7}">
                    <c:forEach var="i" begin="1" end="${totalPages}">
                        <li class="page-item${i eq currentPage ? ' active' : ''}">
                            <c:choose>
                                <c:when test="${i eq currentPage}">
                                    <span class="page-link" aria-current="page"><c:out value="${i}" /></span>
                                </c:when>
                                <c:otherwise>
                                    <a class="page-link" href="${fn:escapeXml(baseUrl)}${pageSep}page=${i}"><c:out value="${i}" /></a>
                                </c:otherwise>
                            </c:choose>
                        </li>
                    </c:forEach>
                </c:when>

                <%-- Truncated: 1 … [window] … totalPages --%>
                <c:otherwise>

                    <%-- First page --%>
                    <li class="page-item${currentPage eq 1 ? ' active' : ''}">
                        <c:choose>
                            <c:when test="${currentPage eq 1}">
                                <span class="page-link" aria-current="page">1</span>
                            </c:when>
                            <c:otherwise>
                                <a class="page-link" href="${fn:escapeXml(baseUrl)}${pageSep}page=1">1</a>
                            </c:otherwise>
                        </c:choose>
                    </li>

                    <%-- Left ellipsis --%>
                    <c:if test="${winStart gt 2}">
                        <li class="page-item disabled" aria-hidden="true">
                            <span class="page-link">&hellip;</span>
                        </li>
                    </c:if>

                    <%-- Sliding window --%>
                    <c:forEach var="i" begin="${winStart}" end="${winEnd}">
                        <li class="page-item${i eq currentPage ? ' active' : ''}">
                            <c:choose>
                                <c:when test="${i eq currentPage}">
                                    <span class="page-link" aria-current="page"><c:out value="${i}" /></span>
                                </c:when>
                                <c:otherwise>
                                    <a class="page-link" href="${fn:escapeXml(baseUrl)}${pageSep}page=${i}"><c:out value="${i}" /></a>
                                </c:otherwise>
                            </c:choose>
                        </li>
                    </c:forEach>

                    <%-- Right ellipsis --%>
                    <c:if test="${winEnd lt totalPages - 1}">
                        <li class="page-item disabled" aria-hidden="true">
                            <span class="page-link">&hellip;</span>
                        </li>
                    </c:if>

                    <%-- Last page --%>
                    <li class="page-item${currentPage eq totalPages ? ' active' : ''}">
                        <c:choose>
                            <c:when test="${currentPage eq totalPages}">
                                <span class="page-link" aria-current="page"><c:out value="${totalPages}" /></span>
                            </c:when>
                            <c:otherwise>
                                <a class="page-link" href="${fn:escapeXml(baseUrl)}${pageSep}page=${totalPages}"><c:out value="${totalPages}" /></a>
                            </c:otherwise>
                        </c:choose>
                    </li>

                </c:otherwise>
            </c:choose>

            <%-- Next --%>
            <c:choose>
                <c:when test="${currentPage eq totalPages}">
                    <li class="page-item disabled">
                        <span class="page-link" aria-hidden="true">&raquo;</span>
                    </li>
                </c:when>
                <c:otherwise>
                    <li class="page-item">
                        <a class="page-link" href="${fn:escapeXml(baseUrl)}${pageSep}page=${currentPage + 1}" aria-label="${paginationNextAria}">&raquo;</a>
                    </li>
                </c:otherwise>
            </c:choose>

        </ul>
    </nav>

</c:if>
