package ar.edu.itba.paw.webapp.util;

import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class RentProgressHelper {

    public ProgressData computeProgress(final RentStatus status) {
        String n1 = "future", n2 = "future", n3 = "future", n4 = "future", n5 = "future";
        String c1 = "",       c2 = "",       c3 = "",       c4 = "";

        switch (status) {
            case PENDING:
                n1 = "active";
                break;
            case APPROVED:
                n1 = "done"; c1 = "done";
                n2 = "active";
                break;
            case PAYMENT_PENDING:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "active";
                break;
            case PAYMENT_ACCEPTED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "active";
                break;
            case RETURN_PENDING:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "done"; c4 = "done";
                n5 = "active";
                break;
            case RETURNED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "done"; c4 = "done";
                n5 = "done";
                break;
            case REJECTED:
                n1 = "done"; c1 = "done";
                n2 = "error";
                break;
            case CANCELLED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "error";
                break;
            case PAYMENT_CANCELLED:
            case PAYMENT_EXPIRED:
            case PAYMENT_ACCEPTANCE_EXPIRED:
            case EXPIRED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "error";
                break;
            case RETURN_LATE:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "done"; c4 = "done";
                n5 = "error";
                break;
            default:
                break;
        }
        return new ProgressData(
                Arrays.asList(n1, n2, n3, n4, n5),
                Arrays.asList(c1, c2, c3, c4));
    }

    public static final class ProgressData {
        private final List<String> nodes;
        private final List<String> connectors;

        private ProgressData(final List<String> nodes, final List<String> connectors) {
            this.nodes = nodes;
            this.connectors = connectors;
        }

        public List<String> getNodes() { return nodes; }
        public List<String> getConnectors() { return connectors; }
    }
}
