package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "reports")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_user_id", nullable = false)
    private User reporter;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", length = 40, nullable = false)
    private ReportReason reason;

    @Column(name = "comments", length = 1000)
    private String comments;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private ReportStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 40)
    private ReportResolution resolution;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_user_id")
    private User resolvedBy;

    // ============ Mejora 2: back-and-forth admin↔provider (1 round) ============

    @Column(name = "admin_question", length = 2000)
    private String adminQuestion;

    @Column(name = "admin_question_at")
    private LocalDateTime adminQuestionAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_question_by_user_id")
    private User adminQuestionBy;

    @Column(name = "provider_response", length = 2000)
    private String providerResponse;

    @Column(name = "provider_response_at")
    private LocalDateTime providerResponseAt;

    /* package */ Report() {
        // Para Hibernate
    }

    public Report(final Product product, final User reporter, final ReportReason reason, final String comments) {
        this.product = product;
        this.reporter = reporter;
        this.reason = reason;
        this.comments = comments;
        this.status = ReportStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public User getReporter() { return reporter; }
    public ReportReason getReason() { return reason; }
    public String getComments() { return comments; }
    public ReportStatus getStatus() { return status; }
    public ReportResolution getResolution() { return resolution; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public User getResolvedBy() { return resolvedBy; }

    public void setStatus(final ReportStatus status) { this.status = status; }
    public void setResolution(final ReportResolution resolution) { this.resolution = resolution; }
    public void setResolvedAt(final LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public void setResolvedBy(final User resolvedBy) { this.resolvedBy = resolvedBy; }

    public String getAdminQuestion() { return adminQuestion; }
    public LocalDateTime getAdminQuestionAt() { return adminQuestionAt; }
    public User getAdminQuestionBy() { return adminQuestionBy; }
    public String getProviderResponse() { return providerResponse; }
    public LocalDateTime getProviderResponseAt() { return providerResponseAt; }

    public void setAdminQuestion(final String adminQuestion) { this.adminQuestion = adminQuestion; }
    public void setAdminQuestionAt(final LocalDateTime adminQuestionAt) { this.adminQuestionAt = adminQuestionAt; }
    public void setAdminQuestionBy(final User adminQuestionBy) { this.adminQuestionBy = adminQuestionBy; }
    public void setProviderResponse(final String providerResponse) { this.providerResponse = providerResponse; }
    public void setProviderResponseAt(final LocalDateTime providerResponseAt) { this.providerResponseAt = providerResponseAt; }

    public boolean hasAdminQuestion() { return adminQuestion != null; }
    public boolean hasProviderResponse() { return providerResponse != null; }
    public boolean isAwaitingProviderResponse() {
        return hasAdminQuestion() && !hasProviderResponse();
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Report)) return false;
        final Report other = (Report) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Report{id=" + id + ", status=" + status + ", resolution=" + resolution
                + ", reason=" + reason + "}";
    }
}
