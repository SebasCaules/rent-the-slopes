package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.exception.InvalidEmailException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.mail.Session;
import javax.mail.internet.MimeMessage;
import java.util.Properties;

import java.util.LinkedHashMap;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
public class EmailServiceImplTest {

	@InjectMocks
	private EmailServiceImpl emailService;

	@Mock
	private org.springframework.mail.javamail.JavaMailSender mailSender;

	@BeforeEach
	public void setUp() {
		emailService.setBaseUrl("http://localhost:8080");
        emailService.setMailFrom("Rent The Slopes Notifications <smtppaw2026a10@gmail.com>");
	}

}
