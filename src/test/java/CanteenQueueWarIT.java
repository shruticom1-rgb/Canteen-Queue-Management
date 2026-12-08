import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CanteenQueueWarIT {
    @TempDir
    Path temporaryDirectory;

    @Test
    void warServesPagesAndReturnsUnavailableWhenMySqlIsDown() throws Exception {
        String oldDbUrl = System.getProperty("canteen.db.url");
        System.setProperty(
                "canteen.db.url",
                "jdbc:mysql://127.0.0.1:1/canteen_queue"
                        + "?connectTimeout=1000&socketTimeout=1000"
        );

        Path tomcatBase = temporaryDirectory.resolve("tomcat");
        Files.createDirectories(tomcatBase.resolve("webapps"));
        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(tomcatBase.toString());
        tomcat.setPort(0);

        try {
            Path warFile = Path.of("target", "canteen-queue.war").toAbsolutePath();
            assertTrue(Files.isRegularFile(warFile), "WAR must be packaged before integration tests");
            Path warStagingDirectory = Files.createTempDirectory("canteen-queue-it-");
            Path stagedWar = warStagingDirectory.resolve("canteen-queue.war");
            Files.copy(warFile, stagedWar);
            stagedWar.toFile().deleteOnExit();
            warStagingDirectory.toFile().deleteOnExit();
            try (JarFile war = new JarFile(warFile.toFile())) {
                assertTrue(
                        war.stream().anyMatch(entry ->
                                entry.getName().startsWith("WEB-INF/lib/mysql-connector-j-")
                                        && entry.getName().endsWith(".jar")),
                        "Runtime WAR must include the MySQL JDBC driver"
                );
                assertFalse(
                        war.stream().anyMatch(entry ->
                                entry.getName().startsWith("WEB-INF/lib/jakarta.servlet-api-")),
                        "Servlet API must remain container-provided"
                );
                var descriptor = war.getJarEntry("WEB-INF/web.xml");
                assertTrue(descriptor != null, "WAR must include its deployment descriptor");
                String webXml = new String(
                        war.getInputStream(descriptor).readAllBytes(),
                        StandardCharsets.UTF_8
                );
                assertTrue(webXml.contains("version=\"6.1\""));
                assertTrue(webXml.contains("web-app_6_1.xsd"));
            }
            tomcat.addWebapp("/canteen-queue", stagedWar.toString());
            tomcat.start();

            int port = tomcat.getConnector().getLocalPort();
            HttpClient client = HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + port + "/canteen-queue";

            HttpResponse<String> home = send(client, base, "GET", "/", null);
            assertEquals(200, home.statusCode());
            assertTrue(home.body().contains("<title>Canteen Dashboard</title>"));

            for (String page : List.of(
                    "/login.html",
                    "/signup.html",
                    "/menu.html",
                    "/place-order.html",
                    "/my-orders.html",
                    "/queue-status.html"
            )) {
                assertEquals(200, send(client, base, "GET", page, null).statusCode(), page);
            }

            HttpResponse<String> staticStyle = send(client, base, "GET", "/styles.css", null);
            assertEquals(200, staticStyle.statusCode());
            assertTrue(staticStyle.body().contains(".dashboard-shell"));

            HttpResponse<String> login = send(
                    client,
                    base,
                    "POST",
                    "/api/auth/login",
                    "email=demo%40example.test&password=local-test-password"
            );
            assertEquals(503, login.statusCode());
            assertTrue(login.body().contains("Account service is unavailable"));

            HttpResponse<String> invalidLogin = send(
                    client,
                    base,
                    "POST",
                    "/api/auth/login",
                    "email=demo%40example.test&password=incorrect-password"
            );
            assertEquals(503, invalidLogin.statusCode());

            HttpResponse<String> loginMethod = send(
                    client,
                    base,
                    "GET",
                    "/api/auth/login",
                    null
            );
            assertEquals(405, loginMethod.statusCode());

            HttpResponse<String> signup = send(
                    client,
                    base,
                    "POST",
                    "/api/auth/signup",
                    "fullName=New+Fixture&email=new%40example.test"
                            + "&password=another-test-password"
                            + "&confirmPassword=another-test-password"
            );
            assertEquals(503, signup.statusCode());
            assertFalse(signup.body().contains("\"success\":true"));

            HttpResponse<String> mismatchedSignup = send(
                    client,
                    base,
                    "POST",
                    "/api/auth/signup",
                    "fullName=Mismatch&email=mismatch%40example.test"
                            + "&password=first-test-password"
                            + "&confirmPassword=second-test-password"
            );
            assertEquals(503, mismatchedSignup.statusCode());
            assertFalse(mismatchedSignup.body().contains("\"success\":true"));

            HttpResponse<String> ticket = send(
                    client,
                    base,
                    "POST",
                    "/api/queue/ticket",
                    "email=demo%40example.test"
            );
            assertEquals(503, ticket.statusCode());
            assertTrue(ticket.body().contains("\"persisted\":false"));
            assertFalse(ticket.body().contains("\"ticketNumber\""));

            HttpResponse<String> queue = send(client, base, "GET", "/api/queue/status", null);
            assertEquals(503, queue.statusCode());
            assertTrue(queue.body().contains("\"error\":\"Database unavailable\""));

            HttpResponse<String> queueList = send(client, base, "GET", "/api/queue", null);
            assertEquals(503, queueList.statusCode());
            assertTrue(queueList.body().contains("\"error\":\"Database unavailable\""));

            HttpResponse<String> nextTicket = send(
                    client,
                    base,
                    "POST",
                    "/api/queue/next",
                    ""
            );
            assertEquals(503, nextTicket.statusCode());
            assertTrue(nextTicket.body().contains("\"error\":\"Database unavailable\""));

            HttpResponse<String> resetQueue = send(
                    client,
                    base,
                    "POST",
                    "/api/queue/reset",
                    ""
            );
            assertEquals(503, resetQueue.statusCode());
            assertTrue(resetQueue.body().contains("\"error\":\"Database unavailable\""));

            HttpResponse<String> paymentMethod = send(
                    client,
                    base,
                    "GET",
                    "/api/payments/confirm",
                    null
            );
            assertEquals(405, paymentMethod.statusCode());
            assertEquals("POST", paymentMethod.headers().firstValue("Allow").orElse(""));

            HttpResponse<String> unavailablePayment = send(
                    client,
                    base,
                    "POST",
                    "/api/payments/confirm",
                    "email=demo%40example.test&token=1&method=Cash&amount=80.00"
            );
            assertEquals(503, unavailablePayment.statusCode());
            assertTrue(unavailablePayment.body().contains("\"success\":false"));
        } finally {
            try {
                tomcat.stop();
            } catch (Exception ignored) {
                // Tomcat may not have reached the started state.
            }
            try {
                tomcat.destroy();
            } catch (Exception ignored) {
                // Preserve the original test failure if shutdown is incomplete.
            }
            restoreProperty("canteen.db.url", oldDbUrl);
        }
    }

    private static HttpResponse<String> send(
            HttpClient client,
            String base,
            String method,
            String path,
            String body
    ) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/x-www-form-urlencoded")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void restoreProperty(String name, String previousValue) {
        if (previousValue == null) {
            System.clearProperty(name);
        } else {
            System.setProperty(name, previousValue);
        }
    }
}
