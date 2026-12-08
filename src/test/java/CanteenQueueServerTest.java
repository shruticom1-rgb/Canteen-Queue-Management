import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class CanteenQueueServerTest {
    @Test
    void formParserDecodesUrlEncodedFieldsAsUtf8() {
        Map<String, String> values =
                CanteenQueueServer.form("email=ada%40example.test&fullName=Ada+L%C3%B3pez");

        assertEquals("ada@example.test", values.get("email"));
        assertEquals("Ada López", values.get("fullName"));
    }

    @Test
    void databasePasswordComesFromTheProcessEnvironment() {
        assertEquals(
                System.getenv("CANTEEN_DB_PASSWORD"),
                CanteenQueueServer.getDatabasePassword()
        );
    }

    @Test
    void jsonEscaperProtectsQuotesAndBackslashes() {
        assertEquals("name\\\"\\\\path", CanteenQueueServer.esc("name\"\\path"));
    }

    @Test
    void databaseErrorRedactionHidesPasswords() {
        assertEquals(
                "password=[REDACTED] jdbc:mysql://user:[REDACTED]@localhost/db",
                CanteenQueueServer.redactDatabaseMessage(
                        "password=secret jdbc:mysql://user:secret@localhost/db"
                )
        );
    }
}
