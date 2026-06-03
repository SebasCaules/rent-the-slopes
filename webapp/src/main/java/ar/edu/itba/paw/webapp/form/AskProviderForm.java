package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class AskProviderForm {

    @NotBlank
    @Size(min = 10, max = 2000)
    private String question;

    public String getQuestion() { return question; }

    // Browsers submit textarea line breaks as CRLF (\r\n), but the HTML maxlength attribute counts a
    // newline as a single char. Normalizing to LF on bind keeps the server-side @Size count aligned with
    // what the user actually typed, so a question filled to the visible limit isn't rejected for the extra
    // \r bytes the browser added.
    public void setQuestion(final String question) {
        this.question = question == null ? null : question.replace("\r\n", "\n");
    }
}
