package ar.edu.itba.paw.models;

public final class ReviewView {

    private final User reviewer;
    private final int rating;
    private final String comment;
    private final String createdAtFormatted;
    private final String reply;
    private final String replyCreatedAtFormatted;

    public ReviewView(final User reviewer, final int rating, final String comment,
                      final String createdAtFormatted,
                      final String reply, final String replyCreatedAtFormatted) {
        this.reviewer = reviewer;
        this.rating = rating;
        this.comment = comment;
        this.createdAtFormatted = createdAtFormatted;
        this.reply = reply;
        this.replyCreatedAtFormatted = replyCreatedAtFormatted;
    }

    public User getReviewer()                   { return reviewer; }
    public int getRating()                       { return rating; }
    public String getComment()                   { return comment; }
    public String getCreatedAtFormatted()        { return createdAtFormatted; }
    public String getReply()                     { return reply; }
    public String getReplyCreatedAtFormatted()   { return replyCreatedAtFormatted; }
}
