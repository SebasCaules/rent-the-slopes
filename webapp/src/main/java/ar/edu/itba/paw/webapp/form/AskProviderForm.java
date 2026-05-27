package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class AskProviderForm {

    @NotBlank
    @Size(min = 10, max = 2000)
    private String question;

    public String getQuestion() { return question; }
    public void setQuestion(final String question) { this.question = question; }
}
