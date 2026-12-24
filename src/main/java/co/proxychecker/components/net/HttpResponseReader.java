package co.proxychecker.components.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import co.proxychecker.components.net.ProxyHttpClient.Response;

/** Reads an HTTP response without closing the caller's stream. */
final class HttpResponseReader {

    static final int MAX_BODY_BYTES = 64 * 1024;
    private static final int MAX_LINE_BYTES = 8 * 1024;
    private static final int MAX_HEADERS = 100;

    private HttpResponseReader() {
    }

    static Response readResponse(InputStream in) throws IOException {
        String statusLine;
        int status;
        do {
            statusLine = readLine(in);
            if (statusLine == null || !statusLine.startsWith("HTTP/")) {
                throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Invalid HTTP response");
            }
            String[] parts = statusLine.split(" ", 3);
            try {
                status = Integer.parseInt(parts.length > 1 ? parts[1] : "");
            } catch (NumberFormatException e) {
                throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Invalid HTTP status line");
            }
            long contentLength = -1;
            boolean chunked = false;
            for (int i = 0; ; i++) {
                String line = readLine(in);
                if (line == null) {
                    throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Unexpected end of HTTP headers");
                }
                if (line.isEmpty()) {
                    break;
                }
                if (i >= MAX_HEADERS) {
                    throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Too many HTTP headers");
                }
                int colon = line.indexOf(':');
                if (colon <= 0) {
                    continue;
                }
                String name = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(colon + 1).trim();
                if (name.equals("content-length")) {
                    try {
                        contentLength = Long.parseLong(value);
                    } catch (NumberFormatException e) {
                        throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Invalid Content-Length");
                    }
                } else if (name.equals("transfer-encoding") && value.toLowerCase(Locale.ROOT).contains("chunked")) {
                    chunked = true;
                }
            }
            if (status >= 100 && status < 200) {
                continue; // informational response, the real one follows
            }
            byte[] body;
            if (chunked) {
                body = readChunked(in);
            } else if (contentLength >= 0) {
                if (contentLength > MAX_BODY_BYTES) {
                    throw new ProxyFailure("response too large", "HTTP response too large");
                }
                body = Socks.readFully(in, (int) contentLength);
            } else {
                body = readToEnd(in);
            }
            return new Response(status, new String(body, StandardCharsets.UTF_8));
        } while (true);
    }

    private static byte[] readChunked(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readLine(in);
            if (sizeLine == null) {
                throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Unexpected end of chunked body");
            }
            int semicolon = sizeLine.indexOf(';');
            String hex = (semicolon >= 0 ? sizeLine.substring(0, semicolon) : sizeLine).trim();
            int size;
            try {
                size = Integer.parseInt(hex, 16);
            } catch (NumberFormatException e) {
                throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "Invalid chunk size");
            }
            if (size == 0) {
                String trailer;
                while ((trailer = readLine(in)) != null && !trailer.isEmpty()) {
                    // ignore trailers
                }
                return out.toByteArray();
            }
            if (size < 0 || out.size() + size > MAX_BODY_BYTES) {
                throw new ProxyFailure("response too large", "HTTP response too large");
            }
            out.write(Socks.readFully(in, size));
            readLine(in); // CRLF after the chunk
        }
    }

    private static byte[] readToEnd(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (out.size() + read > MAX_BODY_BYTES) {
                throw new ProxyFailure("response too large", "HTTP response too large");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * Reads a CRLF (or LF) terminated line, or returns null at end of stream.
     */
    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                byte[] bytes = line.toByteArray();
                int length = bytes.length > 0 && bytes[bytes.length - 1] == '\r' ? bytes.length - 1 : bytes.length;
                return new String(bytes, 0, length, StandardCharsets.ISO_8859_1);
            }
            if (line.size() >= MAX_LINE_BYTES) {
                throw new ProxyFailure(ProxyFailure.BAD_HTTP_RESPONSE, "HTTP line too long");
            }
            line.write(b);
        }
        return line.size() == 0 ? null : line.toString("ISO-8859-1");
    }
}
