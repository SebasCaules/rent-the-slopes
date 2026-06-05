
package ar.edu.itba.paw.models;

import java.util.Collections;
import java.util.List;

import java.time.LocalDateTime;

public final class ReviewView {

    private final User reviewer;
    private final int rating;
    private final String comment;
    private final LocalDateTime createdAt;
    private final String reply;
    private final LocalDateTime replyCreatedAt;
    private final List<Long> imageIds;

    public ReviewView(final User reviewer, final int rating, final String comment,
                      final LocalDateTime createdAt,
                      final String reply, final LocalDateTime replyCreatedAt,
                      final List<Long> imageIds) {
        this.reviewer = reviewer;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
        this.reply = reply;
        this.replyCreatedAt = replyCreatedAt;
        this.imageIds = imageIds == null ? Collections.emptyList() : List.copyOf(imageIds);
    }

    public User getReviewer()                { return reviewer; }
    public int getRating()                   { return rating; }
    public String getComment()               { return comment; }
    public LocalDateTime getCreatedAt()          { return createdAt; }
    public String getReply()                     { return reply; }
    public LocalDateTime getReplyCreatedAt()     { return replyCreatedAt; }
    public List<Long> getImageIds()              { return imageIds; }
    public String getCreatedAtDisplay()          { return DisplayFormat.fmtDate(createdAt); }
    public String getReplyCreatedAtDisplay()     { return DisplayFormat.fmtDate(replyCreatedAt); }
}
