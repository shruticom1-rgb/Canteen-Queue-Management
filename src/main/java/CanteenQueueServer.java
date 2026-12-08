import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(urlPatterns = "/api/*", loadOnStartup = 1)
public class CanteenQueueServer extends HttpServlet {
    private static final Logger DATABASE_LOGGER =
            Logger.getLogger(CanteenQueueServer.class.getName());

    // ================= QUEUE DATA =================

    static final Queue<Integer> queue = new ConcurrentLinkedQueue<>();

    static final AtomicInteger next = new AtomicInteger(1);

    static final AtomicInteger serving = new AtomicInteger(0);


    // ================= USER DATA =================

    static final Map<String, String> users =
            new ConcurrentHashMap<>();

    static final Map<String, String> names =
            new ConcurrentHashMap<>();


    static final String DB_URL = System.getProperty(
            "canteen.db.url",
            System.getenv().getOrDefault(
                    "CANTEEN_DB_URL",
                    "jdbc:mysql://localhost:3306/canteen_queue"
                            + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
            )
    );

    static final String DB_USER = System.getProperty(
            "canteen.db.user",
            System.getenv().getOrDefault("CANTEEN_DB_USER", "canteen_user")
    );

    static Connection getConnection()
            throws SQLException, ClassNotFoundException {

        String password = getDatabasePassword();
        if (password == null || password.isBlank()) {
            throw new SQLException(
                    "CANTEEN_DB_PASSWORD is not set in the server process environment"
            );
        }

        Class.forName("com.mysql.cj.jdbc.Driver");

        return DriverManager.getConnection(
                DB_URL,
                DB_USER,
                password
        );
    }

    static String getDatabasePassword() {
        return System.getenv("CANTEEN_DB_PASSWORD");
    }

    private static void logDatabaseFailure(String operation, Exception error) {
        String details;
        if (error instanceof SQLException sqlError) {
            details = String.format(
                    "%s (SQLState=%s, vendorCode=%d): %s",
                    sqlError.getClass().getName(),
                    sqlError.getSQLState(),
                    sqlError.getErrorCode(),
                    redactDatabaseMessage(sqlError.getMessage())
            );
        } else {
            details = error.getClass().getName()
                    + ": "
                    + redactDatabaseMessage(error.getMessage());
        }
        DATABASE_LOGGER.log(Level.SEVERE, "MySQL {0} failed: {1}", new Object[]{operation, details});
    }

    static String redactDatabaseMessage(String message) {
        if (message == null) {
            return "";
        }
        return message
                .replaceAll("(?i)(password\\s*[=:]\\s*)[^\\s,;]+", "$1[REDACTED]")
                .replaceAll("(?i)(://[^:/\\s]+:)[^@/\\s]+@", "$1[REDACTED]@");
    }

    // =========================================================
    // LOAD USERS
    // =========================================================

    static void loadUsers() throws SQLException, ClassNotFoundException {

        users.clear();
        names.clear();

        try (
                Connection con = getConnection();
                PreparedStatement ps = con.prepareStatement(
                        "SELECT email, password_hash, full_name FROM users"
                );
                ResultSet rs = ps.executeQuery()
        ) {

            while (rs.next()) {

                String email = rs.getString("email").toLowerCase(Locale.ROOT);
                users.put(email, rs.getString("password_hash"));
                names.put(email, rs.getString("full_name"));
            }
        }
    }

    private static void createUserInDatabase(
            String email,
            String password,
            String fullName
    ) throws SQLException, ClassNotFoundException {
        try (Connection con = getConnection()) {
            try (PreparedStatement insert = con.prepareStatement(
                    "INSERT INTO users (email, password_hash, full_name) VALUES (?, ?, ?)"
            )) {
                insert.setString(1, email);
                insert.setString(2, password);
                insert.setString(3, fullName);
                insert.executeUpdate();
            }
        }
    }


    @Override
    public void init() throws ServletException {
        try {
            loadUsers();
        } catch (SQLException | ClassNotFoundException e) {
            logDatabaseFailure("initial user lookup; database-backed authentication will return unavailable", e);
        }
    }

    @Override
    public void destroy() {
        ClassLoader applicationLoader = getClass().getClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == applicationLoader) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException e) {
                    log("Could not deregister the MySQL JDBC driver", e);
                }
            }
        }

        try {
            Class<?> cleanupThread = Class.forName(
                    "com.mysql.cj.jdbc.AbandonedConnectionCleanupThread",
                    false,
                    getClass().getClassLoader()
            );
            cleanupThread.getMethod("checkedShutdown").invoke(null);
        } catch (ClassNotFoundException ignored) {
            // MySQL may not have been loaded in this application instance.
        } catch (ReflectiveOperationException e) {
            log("Could not stop the MySQL connection cleanup thread", e);
        } finally {
            super.destroy();
        }
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getServletPath()
                + Optional.ofNullable(request.getPathInfo()).orElse("");
        ApiExchange exchange = new ApiExchange(request, response, path);

        if (path.startsWith("/api/queue")) {
            queueApi(exchange);
        } else if (path.startsWith("/api/auth")) {
            authApi(exchange);
        } else if (path.startsWith("/api/payments")) {
            paymentApi(exchange);
        } else {
            json(exchange, 404, "{\"error\":\"Not found\"}");
        }
    }


    // =========================================================
    // QUEUE API
    // =========================================================

    static int getDbNextTicketNumber()
            throws SQLException, ClassNotFoundException {

        try (
                Connection con = getConnection();
                PreparedStatement ps = con.prepareStatement(
                        "SELECT COALESCE(MAX(ticket_number), 0) + 1 AS next_ticket FROM queue_ticket"
                );
                ResultSet rs = ps.executeQuery()
        ) {

            if (rs.next()) {
                return rs.getInt("next_ticket");
            }
        }

        return 1;
    }

    static List<Integer> getDbWaitingQueue()
            throws SQLException, ClassNotFoundException {

        List<Integer> ids = new ArrayList<>();

        try (
                Connection con = getConnection();
                PreparedStatement ps = con.prepareStatement(
                        "SELECT ticket_number FROM queue_ticket WHERE status = 'waiting' ORDER BY ticket_number ASC"
                );
                ResultSet rs = ps.executeQuery()
        ) {

            while (rs.next()) {
                ids.add(rs.getInt("ticket_number"));
            }
        }

        return ids;
    }

    static int getDbCurrentServing()
            throws SQLException, ClassNotFoundException {

        try (
                Connection con = getConnection();
                PreparedStatement ps = con.prepareStatement(
                        "SELECT ticket_number FROM queue_ticket WHERE status = 'serving' ORDER BY ticket_number ASC LIMIT 1"
                );
                ResultSet rs = ps.executeQuery()
        ) {

            if (rs.next()) {
                return rs.getInt("ticket_number");
            }
        }

        return 0;
    }

    static void queueApi(ApiExchange e)
            throws IOException {

        String p =
                e.getRequestURI().getPath();


        // ---------------- GET QUEUE STATUS ----------------

        if (
                e.getRequestMethod().equals("GET")
                &&
                p.endsWith("/status")
        ) {

            try {
                List<Integer> waiting = getDbWaitingQueue();
                int currentServing = getDbCurrentServing();
                int nextTicket = getDbNextTicketNumber();

                serving.set(currentServing);
                next.set(nextTicket);

                StringBuilder q = new StringBuilder("[");
                for (int i = 0; i < waiting.size(); i++) {
                    if (i > 0) q.append(',');
                    q.append(waiting.get(i));
                }
                q.append(']');

                json(
                        e,
                        200,
                        "{\"currentServing\":"
                                + currentServing
                                + ",\"nextTicket\":"
                                + nextTicket
                                + ",\"waitingCount\":"
                                + waiting.size()
                                + ",\"waitingQueue\":"
                                + q
                                + "}"
                );
                return;

            } catch (SQLException | ClassNotFoundException ex) {
                logDatabaseFailure("queue status lookup", ex);
                json(
                        e,
                        503,
                        "{\"error\":\"Database unavailable\","
                                + "\"message\":\"Queue status could not be loaded from MySQL. Check the server connection settings.\"}"
                );
                return;
            }
        }


        // ---------------- CREATE TICKET ----------------

        if (
                e.getRequestMethod().equals("POST")
                &&
                p.endsWith("/ticket")
        ) {

            try {
                String email = "";
                String body = new String(
                        e.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8
                );
                Map<String, String> form = form(body);
                if (form.containsKey("email")) {
                    email = form.get("email").trim().toLowerCase(Locale.ROOT);
                }

                int n = getDbNextTicketNumber();
                next.set(n);

                try (
                        Connection con = getConnection();
                        PreparedStatement ps = con.prepareStatement(
                                "INSERT INTO queue_ticket (ticket_number, user_email, status) VALUES (?, ?, 'waiting')"
                        )
                ) {
                    ps.setInt(1, n);
                    if (email == null || email.isEmpty()) {
                        ps.setNull(2, Types.VARCHAR);
                    } else {
                        ps.setString(2, email);
                    }
                    ps.executeUpdate();
                }

                queue.add(n);
                json(e, 200, "{\"ticketNumber\":" + n + ",\"persisted\":true}");
                return;

            } catch (SQLException | ClassNotFoundException ex) {
                logDatabaseFailure("queue ticket insert", ex);
                json(
                        e,
                        503,
                        "{\"persisted\":false,"
                                + "\"message\":\"Queue ticket was not saved to MySQL. Check the database connection and retry.\"}"
                );
                return;
            }
        }


        // ---------------- SERVE NEXT ----------------

        if (
                e.getRequestMethod().equals("POST")
                &&
                p.endsWith("/next")
        ) {

            Integer ticketNumber = null;
            try {
                try (Connection con = getConnection()) {
                    try (PreparedStatement upPrev = con.prepareStatement(
                            "UPDATE queue_ticket SET status = 'completed', served_at = CURRENT_TIMESTAMP WHERE status = 'serving'"
                    )) {
                        upPrev.executeUpdate();
                    }

                    try (PreparedStatement sel = con.prepareStatement(
                            "SELECT ticket_number FROM queue_ticket WHERE status = 'waiting' ORDER BY ticket_number ASC LIMIT 1"
                    );
                         ResultSet rs = sel.executeQuery()) {
                        if (rs.next()) {
                            ticketNumber = rs.getInt("ticket_number");
                        }
                    }

                    if (ticketNumber != null) {
                        try (PreparedStatement up = con.prepareStatement(
                                "UPDATE queue_ticket SET status = 'serving', served_at = CURRENT_TIMESTAMP WHERE ticket_number = ?"
                        )) {
                            up.setInt(1, ticketNumber);
                            up.executeUpdate();
                        }
                    }
                }
            } catch (SQLException | ClassNotFoundException ex) {
                logDatabaseFailure("advance queue", ex);
                json(e, 503, "{\"error\":\"Database unavailable\",\"message\":\"Could not serve the next ticket from MySQL.\"}");
                return;
            }

            if (ticketNumber != null) {
                serving.set(ticketNumber);
                json(
                        e,
                        200,
                        "{\"ticketNumber\":" + ticketNumber
                                + ",\"currentServing\":" + ticketNumber + "}"
                );
                return;
            }

            serving.set(0);
            json(e, 200, "{\"ticketNumber\":null,\"currentServing\":0}");
            return;
        }


        // ---------------- RESET QUEUE ----------------

        if (
                e.getRequestMethod().equals("POST")
                &&
                p.endsWith("/reset")
        ) {

            try {
                try (
                        Connection con = getConnection();
                        PreparedStatement ps = con.prepareStatement(
                                "DELETE FROM queue_ticket"
                        )
                ) {
                    ps.executeUpdate();
                }

            } catch (SQLException | ClassNotFoundException ex) {
                logDatabaseFailure("queue reset", ex);
                json(e, 503, "{\"error\":\"Database unavailable\",\"message\":\"Could not reset the MySQL queue.\"}");
                return;
            }

            queue.clear();
            serving.set(0);
            next.set(1);

            json(e, 200, "{\"status\":\"reset\"}");
            return;
        }

        if (
                e.getRequestMethod().equals("GET")
                &&
                p.equals("/api/queue")
        ) {
            try {
                List<Integer> waiting = getDbWaitingQueue();
                StringBuilder q = new StringBuilder("[");
                for (int i = 0; i < waiting.size(); i++) {
                    if (i > 0) q.append(',');
                    q.append(waiting.get(i));
                }
                q.append(']');
                json(e, 200, q.toString());
                return;
            } catch (SQLException | ClassNotFoundException ex) {
                logDatabaseFailure("waiting queue lookup", ex);
                json(e, 503, "{\"error\":\"Database unavailable\",\"message\":\"Queue could not be loaded from MySQL.\"}");
                return;
            }
        }


        // ---------------- NOT FOUND ----------------

        json(
                e,
                404,
                "{\"error\":\"Not found\"}"
        );
    }

    // =========================================================
    // SIMULATED PAYMENT API
    // =========================================================

    static void paymentApi(ApiExchange e)
            throws IOException {

        if (!e.getRequestURI().getPath().equals("/api/payments/confirm")) {
            json(e, 404, "{\"success\":false,\"message\":\"Not found\"}");
            return;
        }

        if (!e.getRequestMethod().equals("POST")) {
            e.setResponseHeader("Allow", "POST");
            json(e, 405, "{\"success\":false,\"message\":\"Method not allowed\"}");
            return;
        }

        String body = new String(
                e.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8
        );
        Map<String, String> fields = form(body);
        String email = fields.getOrDefault("email", "").trim().toLowerCase(Locale.ROOT);
        String method = fields.getOrDefault("method", "").trim();

        int token;
        BigDecimal amount;
        try {
            token = Integer.parseInt(fields.getOrDefault("token", ""));
            amount = new BigDecimal(fields.getOrDefault("amount", ""))
                    .setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException ex) {
            json(e, 400, "{\"success\":false,\"message\":\"Invalid token or amount\"}");
            return;
        }

        if (email.isEmpty()
                || token <= 0
                || amount.signum() <= 0
                || amount.precision() > 10
                || !Set.of("Cash", "UPI", "Card").contains(method)) {
            json(e, 400, "{\"success\":false,\"message\":\"Invalid payment details\"}");
            return;
        }

        try (Connection con = getConnection()) {
            try (PreparedStatement ticket = con.prepareStatement(
                    "SELECT 1 FROM queue_ticket "
                            + "WHERE ticket_number = ? AND user_email = ?"
            )) {
                ticket.setInt(1, token);
                ticket.setString(2, email);
                try (ResultSet result = ticket.executeQuery()) {
                    if (!result.next()) {
                        json(
                                e,
                                404,
                                "{\"success\":false,\"message\":\"No matching queue ticket was found for this account. If this booking was made while the database was unavailable, cancel it and place the order again.\"}"
                        );
                        return;
                    }
                }
            }

            String insertSql = """
                    INSERT INTO payments
                        (user_email, queue_token, payment_method, amount, payment_status, is_simulated)
                    VALUES (?, ?, ?, ?, 'simulated_paid', TRUE)
                    ON DUPLICATE KEY UPDATE
                        payment_method = VALUES(payment_method),
                        amount = VALUES(amount),
                        payment_status = 'simulated_paid',
                        is_simulated = TRUE,
                        updated_at = CURRENT_TIMESTAMP
                    """;
            try (PreparedStatement payment = con.prepareStatement(insertSql)) {
                payment.setString(1, email);
                payment.setInt(2, token);
                payment.setString(3, method);
                payment.setBigDecimal(4, amount);
                payment.executeUpdate();
            }

            json(e, 200, "{\"success\":true,\"status\":\"Paid\",\"simulated\":true}");
        } catch (SQLException ex) {
            logDatabaseFailure("save simulated payment", ex);
            json(e, 503, "{\"success\":false,\"message\":\"Payment could not be saved to MySQL. Check the database connection and credentials.\"}");
        } catch (ClassNotFoundException ex) {
            logDatabaseFailure("save simulated payment; Connector/J driver unavailable", ex);
            json(e, 503, "{\"success\":false,\"message\":\"Payment could not be saved to MySQL. Check the database connection and credentials.\"}");
        }
    }


    // =========================================================
    // LOGIN + SIGNUP API
    // =========================================================

    static void authApi(ApiExchange e)
            throws IOException {

        // Only POST requests allowed
        if (
                !e.getRequestMethod()
                        .equals("POST")
        ) {

            json(
                    e,
                    405,
                    "{\"error\":\"Method not allowed\"}"
            );

            return;
        }


        try {
            loadUsers();
        } catch (SQLException | ClassNotFoundException ex) {
            logDatabaseFailure("load account for authentication", ex);
            json(
                    e,
                    503,
                    "{\"success\":false,\"message\":\"Account service is unavailable because MySQL could not be reached. Check the database settings and retry.\"}"
            );
            return;
        }


        // Read form data
        String body =
                new String(
                        e.getRequestBody()
                                .readAllBytes(),
                        StandardCharsets.UTF_8
                );


        Map<String, String> m =
                form(body);


        // Get email
        String email =
                m.getOrDefault(
                        "email",
                        ""
                )
                .toLowerCase(Locale.ROOT)
                .trim();


        // Get password
        String pass =
                m.getOrDefault(
                        "password",
                        ""
                );


        // =====================================================
        // SIGN UP
        // =====================================================

        if (
                e.getRequestURI()
                        .getPath()
                        .endsWith("/signup")
        ) {

            String name =
                    m.getOrDefault(
                            "fullName",
                            ""
                    )
                    .trim();


            String confirmPassword =
                    m.getOrDefault(
                            "confirmPassword",
                            ""
                    );


            // Check fields
            if (
                    name.isEmpty()
                    ||
                    email.isEmpty()
                    ||
                    pass.length() < 6
                    ||
                    !pass.equals(confirmPassword)
            ) {

                json(
                        e,
                        400,
                        "{\"success\":false,"
                                + "\"message\":"
                                + "\"Complete fields and use matching passwords of 6+ characters\"}"
                );

                return;
            }


            if (users.containsKey(email)) {
                json(
                        e,
                        409,
                        "{\"success\":false,"
                                + "\"message\":"
                                + "\"Email already registered\"}"
                );

                return;
            }

            try {
                createUserInDatabase(email, pass, name);
            } catch (SQLIntegrityConstraintViolationException ex) {
                if (ex.getErrorCode() != 1062) {
                    logDatabaseFailure("create account", ex);
                    json(
                            e,
                            503,
                            "{\"success\":false,\"message\":\"Account could not be saved to MySQL. Check the database connection and retry.\"}"
                    );
                    return;
                }
                json(
                        e,
                        409,
                        "{\"success\":false,\"message\":\"Email already registered\"}"
                );
                return;
            } catch (SQLException | ClassNotFoundException ex) {
                logDatabaseFailure("create account", ex);
                json(
                        e,
                        503,
                        "{\"success\":false,\"message\":\"Account could not be saved to MySQL. Check the database connection and retry.\"}"
                );
                return;
            }

            users.put(email, pass);
            names.put(email, name);


            // Send user to login page
            json(
                    e,
                    200,
                    "{\"success\":true,"
                            + "\"redirect\":\""
                            + esc(e.getContextPath() + "/login.html")
                            + "\"}"
            );

            return;
        }


        // =====================================================
        // LOGIN
        // =====================================================

        String savedPassword =
                users.get(email);


        /*
         * Check:
         * 1. User exists
         * 2. Password matches
         */

        if (
                savedPassword != null
                &&
                savedPassword.equals(pass)
        ) {

            String username =
                    names.getOrDefault(
                            email,
                            email
                    );

            json(
                    e,
                    200,
                    "{\"success\":true,"
                            + "\"username\":\""
                            + esc(username)
                            + "\","
                            + "\"redirect\":\""
                            + esc(e.getContextPath() + "/index.html")
                            + "\"}"
            );

            return;
        }


        // =====================================================
        // INVALID LOGIN
        // =====================================================

        json(
                e,
                401,
                "{\"success\":false,"
                        + "\"message\":"
                        + "\"Invalid email or password\"}"
        );
    }


    // =========================================================
    // FORM DATA PARSER
    // =========================================================

    static Map<String, String> form(String s) {

        Map<String, String> m =
                new HashMap<>();


        if (s == null || s.isEmpty()) {

            return m;
        }


        for (String x : s.split("&")) {

            String[] a =
                    x.split("=", 2);


            if (a.length == 2) {

                String key =
                        URLDecoder.decode(
                                a[0],
                                StandardCharsets.UTF_8
                        );


                String value =
                        URLDecoder.decode(
                                a[1],
                                StandardCharsets.UTF_8
                        );


                m.put(
                        key,
                        value
                );
            }
        }


        return m;
    }


    // =========================================================
    // JSON STRING ESCAPE
    // =========================================================

    static String esc(String s) {

        if (s == null) {

            return "";
        }


        return s
                .replace(
                        "\\",
                        "\\\\"
                )
                .replace(
                        "\"",
                        "\\\""
                );
    }


    // =========================================================
    // FILE CONTENT TYPE
    // =========================================================

    // =========================================================
    // SEND JSON RESPONSE
    // =========================================================

    static void json(
            ApiExchange e,
            int code,
            String s
    ) throws IOException {

        byte[] b =
                s.getBytes(
                        StandardCharsets.UTF_8
                );


        e.sendResponseHeaders(
                code,
                b.length
        );


        try (
                OutputStream o =
                        e.getResponseBody()
        ) {

            o.write(b);
        }
    }

    private static final class ApiExchange {
        private final HttpServletRequest request;
        private final HttpServletResponse response;
        private final URI requestUri;
        private final String contextPath;

        private ApiExchange(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
        ) {
            this.request = request;
            this.response = response;
            this.requestUri = URI.create(path);
            this.contextPath = request.getContextPath();
        }

        private URI getRequestURI() {
            return requestUri;
        }

        private String getRequestMethod() {
            return request.getMethod();
        }

        private InputStream getRequestBody() throws IOException {
            return request.getInputStream();
        }

        private String getContextPath() {
            return contextPath;
        }

        private void setResponseHeader(String name, String value) {
            response.setHeader(name, value);
        }

        private void sendResponseHeaders(int status, long length) {
            response.setStatus(status);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentLengthLong(length);
        }

        private OutputStream getResponseBody() throws IOException {
            return response.getOutputStream();
        }
    }
}