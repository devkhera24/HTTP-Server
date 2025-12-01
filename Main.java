import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class Main {

    static ConcurrentHashMap<Integer, String> STORE = new ConcurrentHashMap<>();
    static AtomicInteger ID_COUNTER = new AtomicInteger(1);

    public static void main(String[] args) throws Exception {
        int port = 8080;
        ServerSocket server = new ServerSocket(port);
        System.out.println("Server started on port " + port);

        while (true) {
            Socket client = server.accept();
            // Thread-per-connection (Bonus #1)
            new Thread(() -> {
                try {
                    handleClient(client);
                } catch (Exception e) {
                    System.err.println("Unhandled error in client thread: " + e.getMessage());
                } finally {
                    try { client.close(); } catch (Exception ex) { /* ignore */ }
                }
            }).start();
        }
    }

    static void handleClient(Socket sock) {
        String method = "";
        String path = "";
        int statusCode = 500;
        String statusText = "Internal Server Error";
        String responseBody = "500 Internal Server Error";
        String contentType = "text/plain; charset=utf-8";

        try (Socket s = sock) {
            InputStream in = s.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            OutputStream out = s.getOutputStream();

            String line = reader.readLine();
            if (line == null || line.isEmpty()) {
                return; // nothing to do
            }

            String[] parts = line.split(" ");
            if (parts.length < 3) {
                return;
            }
            method = parts[0];
            path = parts[1];
            String version = parts[2];

            // Read headers
            Map<String, String> headersMap = new HashMap<>();
            String header;
            while ((header = reader.readLine()) != null) {
                if (header.isEmpty()) break;
                int idx = header.indexOf(":");
                if (idx > -1) {
                    String name = header.substring(0, idx).trim();
                    String value = header.substring(idx + 1).trim();
                    headersMap.put(name, value);
                }
            }

            // Default response
            responseBody = "Hello World";
            statusCode = 200;
            statusText = "OK";
            contentType = "text/plain; charset=utf-8";

            // --- Routing & handlers ---
            // GET /
            if ("GET".equalsIgnoreCase(method) && "/".equals(path)) {
                responseBody = "Welcome to my HTTP server!";
                statusCode = 200;
                statusText = "OK";
                contentType = "text/plain; charset=utf-8";
            }
            // GET /echo?message=...
            else if ("GET".equalsIgnoreCase(method) && path.startsWith("/echo")) {
                String[] urlParts = path.split("\\?", 2);
                if (urlParts.length > 1) {
                    String query = urlParts[1];
                    String messageValue = null;
                    for (String pair : query.split("&")) {
                        String[] kv = pair.split("=", 2);
                        if (kv.length == 2 && "message".equals(kv[0])) {
                            messageValue = URLDecoder.decode(kv[1], StandardCharsets.UTF_8.name());
                            break;
                        }
                    }
                    if (messageValue != null) {
                        responseBody = messageValue;
                        statusCode = 200; statusText = "OK"; contentType = "text/plain; charset=utf-8";
                    } else {
                        statusCode = 400; statusText = "Bad Request";
                        responseBody = "400 Bad Request - missing message param";
                        contentType = "text/plain; charset=utf-8";
                    }
                } else {
                    statusCode = 400; statusText = "Bad Request";
                    responseBody = "400 Bad Request - expected ?message=...";
                    contentType = "text/plain; charset=utf-8";
                }
            }
            // POST /data
            else if ("POST".equalsIgnoreCase(method) && "/data".equals(path)) {
                String cl = headersMap.getOrDefault("Content-Length", headersMap.get("content-length"));
                if (cl == null) {
                    statusCode = 400; statusText = "Bad Request";
                    responseBody = "400 Bad Request - missing Content-Length";
                    contentType = "text/plain; charset=utf-8";
                } else {
                    try {
                        int contentLength = Integer.parseInt(cl.trim());
                        // Read body using the same BufferedReader (important — avoids lost bytes)
                        char[] cbuf = new char[contentLength];
                        int read = 0;
                        while (read < contentLength) {
                            int r = reader.read(cbuf, read, contentLength - read);
                            if (r == -1) break;
                            read += r;
                        }
                        String body = new String(cbuf, 0, read).trim();

                        if (!(body.startsWith("{") || body.startsWith("["))) {
                            statusCode = 400; statusText = "Bad Request";
                            responseBody = "400 Bad Request - expected JSON body";
                            contentType = "text/plain; charset=utf-8";
                        } else {
                            int id = ID_COUNTER.getAndIncrement();
                            STORE.put(id, body);
                            statusCode = 201; statusText = "Created";
                            responseBody = "{\"id\":" + id + "}";
                            contentType = "application/json; charset=utf-8";
                        }
                    } catch (NumberFormatException nfe) {
                        statusCode = 400; statusText = "Bad Request";
                        responseBody = "400 Bad Request - invalid Content-Length";
                        contentType = "text/plain; charset=utf-8";
                    }
                }
            }
            // GET /data
            else if ("GET".equalsIgnoreCase(method) && "/data".equals(path)) {
                Collection<String> items = STORE.values();
                String jsonArray = items.stream().collect(Collectors.joining(",\n", "[\n", "\n]"));
                responseBody = jsonArray;
                statusCode = 200; statusText = "OK";
                contentType = "application/json; charset=utf-8";
            }
            // GET /data/:id
            else if ("GET".equalsIgnoreCase(method) && path.startsWith("/data/")) {
                String[] p = path.split("/", 3);
                if (p.length >= 3) {
                    try {
                        int id = Integer.parseInt(p[2]);
                        String item = STORE.get(id);
                        if (item != null) {
                            responseBody = item;
                            statusCode = 200; statusText = "OK";
                            contentType = "application/json; charset=utf-8";
                        } else {
                            statusCode = 404; statusText = "Not Found";
                            responseBody = "404 Not Found";
                            contentType = "text/plain; charset=utf-8";
                        }
                    } catch (NumberFormatException e) {
                        statusCode = 400; statusText = "Bad Request";
                        responseBody = "400 Bad Request - invalid id";
                        contentType = "text/plain; charset=utf-8";
                    }
                } else {
                    statusCode = 400; statusText = "Bad Request";
                    responseBody = "400 Bad Request - invalid path";
                    contentType = "text/plain; charset=utf-8";
                }
            }
            // DELETE /data/:id
            else if ("DELETE".equalsIgnoreCase(method) && path.startsWith("/data/")) {
                String[] p = path.split("/", 3);
                if (p.length >= 3) {
                    try {
                        int id = Integer.parseInt(p[2]);
                        String removed = STORE.remove(id);
                        if (removed != null) {
                            responseBody = "{\"deleted\":true,\"id\":" + id + "}";
                            statusCode = 200; statusText = "OK";
                            contentType = "application/json; charset=utf-8";
                        } else {
                            statusCode = 404; statusText = "Not Found";
                            responseBody = "404 Not Found";
                            contentType = "text/plain; charset=utf-8";
                        }
                    } catch (NumberFormatException e) {
                        statusCode = 400; statusText = "Bad Request";
                        responseBody = "400 Bad Request - invalid id";
                        contentType = "text/plain; charset=utf-8";
                    }
                } else {
                    statusCode = 400; statusText = "Bad Request";
                    responseBody = "400 Bad Request - invalid path";
                    contentType = "text/plain; charset=utf-8";
                }
            } else {
                // Unmatched route → 404
                statusCode = 404; statusText = "Not Found";
                responseBody = "404 Not Found";
                contentType = "text/plain; charset=utf-8";
            }

            // Build headers
            byte[] outBody = responseBody.getBytes(StandardCharsets.UTF_8);
            StringBuilder hdrs = new StringBuilder();
            hdrs.append("HTTP/1.1 ").append(statusCode).append(" ").append(statusText).append("\r\n");
            hdrs.append("Content-Type: ").append(contentType).append("\r\n");
            hdrs.append("Content-Length: ").append(outBody.length).append("\r\n");
            // Date header RFC1123
            String date = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC));
            hdrs.append("Date: ").append(date).append("\r\n");
            hdrs.append("Connection: close\r\n");

            if (statusCode == 201) {
                int idx1 = responseBody.indexOf(":");
                int idx2 = responseBody.indexOf("}");
                if (idx1 > -1 && idx2 > idx1) {
                    String idStr = responseBody.substring(idx1 + 1, idx2).trim();
                    hdrs.append("Location: /data/").append(idStr).append("\r\n");
                }
            }
            hdrs.append("\r\n");

            // Write response
            out.write(hdrs.toString().getBytes(StandardCharsets.UTF_8));
            out.write(outBody);
            out.flush();

            // Logging middleware (Bonus #2)
            String logLine = String.format("%s - %s %s -> %d (%s)",
                    DateTimeFormatter.ISO_LOCAL_TIME.format(ZonedDateTime.now(ZoneOffset.UTC)),
                    method, path, statusCode, contentType);
            System.out.println(logLine);

        } catch (Exception e) {
            // fallback error handling: attempt to write a 500 response if possible
            try {
                OutputStream out = sock.getOutputStream();
                String body = "500 Internal Server Error";
                byte[] b = body.getBytes(StandardCharsets.UTF_8);
                StringBuilder hdrs = new StringBuilder();
                hdrs.append("HTTP/1.1 500 Internal Server Error\r\n");
                hdrs.append("Content-Type: text/plain; charset=utf-8\r\n");
                hdrs.append("Content-Length: ").append(b.length).append("\r\n");
                String date = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC));
                hdrs.append("Date: ").append(date).append("\r\n");
                hdrs.append("Connection: close\r\n\r\n");
                out.write(hdrs.toString().getBytes(StandardCharsets.UTF_8));
                out.write(b);
                out.flush();
            } catch (Exception ex) {
                // ignore
            }
            System.err.println("Error handling client: " + e.getMessage());
        }
    }
}
