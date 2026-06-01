package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class ReviewReplyForm {

    public static final int REPLY_MAX_LENGTH = 500;

    @NotBlank
    @Size(max = REPLY_MAX_LENGTH)
    private String reply;

    public String getReply() { return reply; }
    public void setReply(final String reply) { this.reply = reply; }
}
