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

    @Test
    public void testSendRentRequestWhenAllParametersAreValidThenSendsEmail() {
        final MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        Mockito.when(mailSender.createMimeMessage()).thenReturn(message);

        emailService.sendRentRequest(
                "Juan", "Perez", "juan@example.com", "seller@example.com",
                "Casco", "08/04/2026", "10/04/2026", 2,
                "1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
        );

        Mockito.verify(mailSender).createMimeMessage();
        Mockito.verify(mailSender).send(message);
    }

	@Test
	public void testSendRentRequestWhenAnyRequiredParameterIsNullThenThrows() {
		final Map<String, Executable> cases = new LinkedHashMap<>();
		cases.put("renterName", () -> emailService.sendRentRequest(
				null, "Perez", "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("renterSurname", () -> emailService.sendRentRequest(
				"Juan", null, "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("renterEmail", () -> emailService.sendRentRequest(
				"Juan", "Perez", null, "seller@example.com",
				"Casco", "08/04/2026", "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("sellerEmail", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", null,
				"Casco", "08/04/2026", "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("productTitle", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				null, "08/04/2026", "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("dateFrom", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", null, "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("dateTo", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", null, 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("pricePerDay", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", "10/04/2026", 2,
				null, "2000", "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("totalPrice", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", "10/04/2026", 2,
				"1000", null, "http://localhost:8080/rent/manage?rentId=1"
		));
		cases.put("manageUrl", () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", "10/04/2026", 2,
				"1000", "2000", null
		));

		cases.forEach((field, executable) -> Assertions.assertThrows(
				InvalidEmailException.class,
				executable,
				"Expected InvalidEmailException when " + field + " is null"
		));

		Mockito.verifyNoInteractions(mailSender);
	}

	@Test
	public void testSendRentDecisionToRenterWhenAnyRequiredParameterIsNullThenThrows() {
		final Map<String, Executable> cases = new LinkedHashMap<>();
		cases.put("renterEmail", () -> emailService.sendRentDecisionToRenter(
				true, null, "Juan Perez", "Casco",
				"08/04/2026", "10/04/2026", 2,
				"1000", "2000"
		));
		cases.put("renterName", () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", null, "Casco",
				"08/04/2026", "10/04/2026", 2,
				"1000", "2000"
		));
		cases.put("productTitle", () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", null,
				"08/04/2026", "10/04/2026", 2,
				"1000", "2000"
		));
		cases.put("dateFrom", () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", "Casco",
				null, "10/04/2026", 2,
				"1000", "2000"
		));
		cases.put("dateTo", () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", "Casco",
				"08/04/2026", null, 2,
				"1000", "2000"
		));
		cases.put("pricePerDay", () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", "Casco",
				"08/04/2026", "10/04/2026", 2,
				null, "2000"
		));
		cases.put("totalPrice", () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", "Casco",
				"08/04/2026", "10/04/2026", 2,
				"1000", null
		));

		cases.forEach((field, executable) -> Assertions.assertThrows(
				InvalidEmailException.class,
				executable,
				"Expected InvalidEmailException when " + field + " is null"
		));

		Mockito.verifyNoInteractions(mailSender);
	}

	@Test
	public void testSendRentRequestWhenDateFormatIsInvalidThenThrows() {
		Assertions.assertThrows(InvalidEmailException.class, () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", "2026-04-08", "10/04/2026", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));

		Assertions.assertThrows(InvalidEmailException.class, () -> emailService.sendRentRequest(
				"Juan", "Perez", "juan@example.com", "seller@example.com",
				"Casco", "08/04/2026", "2026-04-10", 2,
				"1000", "2000", "http://localhost:8080/rent/manage?rentId=1"
		));

		Mockito.verifyNoInteractions(mailSender);
	}

	@Test
	public void testSendRentDecisionToRenterWhenDateFormatIsInvalidThenThrows() {
		Assertions.assertThrows(InvalidEmailException.class, () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", "Casco",
				"2026-04-08", "10/04/2026", 2,
				"1000", "2000"
		));

		Assertions.assertThrows(InvalidEmailException.class, () -> emailService.sendRentDecisionToRenter(
				true, "juan@example.com", "Juan Perez", "Casco",
				"08/04/2026", "2026-04-10", 2,
				"1000", "2000"
		));

		Mockito.verifyNoInteractions(mailSender);
	}
}
