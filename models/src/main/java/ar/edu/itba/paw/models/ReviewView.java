
package ar.edu.itba.paw.models;

import java.time.LocalDateTime;

public final class ReviewView {

    private final User reviewer;
    private final int rating;
    private final String comment;
    private final LocalDateTime createdAt;
    private final String reply;
    private final LocalDateTime replyCreatedAt;

    public ReviewView(final User reviewer, final int rating, final String comment,
                      final LocalDateTime createdAt,
                      final String reply, final LocalDateTime replyCreatedAt) {
        this.reviewer = reviewer;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
        this.reply = reply;
        this.replyCreatedAt = replyCreatedAt;
    }

    public User getReviewer()                { return reviewer; }
    public int getRating()                   { return rating; }
    public String getComment()               { return comment; }
    public LocalDateTime getCreatedAt()      { return createdAt; }
    public String getReply()                 { return reply; }
    public LocalDateTime getReplyCreatedAt() { return replyCreatedAt; }
}
