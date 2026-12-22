/*
 * Copyright (c) 2027 Mark S. Kolich
 * https://mark.koli.ch
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 */

package curacao.jetty12;

import com.google.common.collect.Maps;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * One keep-alive HTTP/1.1 connection, sending requests one after another and reading each response, so a test
 * controls which requests share a connection (and so the container's recycled request and response objects).
 */
/* package */ final class KeepAliveConnection implements AutoCloseable {

    private final Socket socket_;
    private final InputStream in_;
    private final OutputStream out_;

    /* package */ KeepAliveConnection(
            final int port) throws IOException {
        socket_ = new Socket("127.0.0.1", port);
        socket_.setSoTimeout(15_000);
        in_ = socket_.getInputStream();
        out_ = socket_.getOutputStream();
    }

    /**
     * Sends a GET with the given X-Probe header, without waiting for its response.
     */
    /* package */ void send(
            final String path,
            final String probe) throws IOException {
        send(path, "X-Probe", probe);
    }

    /**
     * Sends a GET with the given header, without waiting for its response.
     */
    /* package */ void send(
            final String path,
            final String headerName,
            final String headerValue) throws IOException {
        final String request = "GET " + path + " HTTP/1.1\r\n"
                + "Host: 127.0.0.1\r\n"
                + headerName + ": " + headerValue + "\r\n"
                + "\r\n";
        out_.write(request.getBytes(StandardCharsets.US_ASCII));
        out_.flush();
    }

    /**
     * Reads the next response on the connection.
     */
    /* package */ Response read() throws IOException {
        final String statusLine = readLine();
        final int status = Integer.parseInt(statusLine.split(" ")[1]);

        final Map<String, String> headers = Maps.newLinkedHashMap();
        for (String line = readLine(); !line.isEmpty(); line = readLine()) {
            final int colon = line.indexOf(':');
            headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT), line.substring(colon + 1).trim());
        }

        final String body;
        if ("chunked".equalsIgnoreCase(headers.get("transfer-encoding"))) {
            body = readChunked();
        } else {
            body = readBytes(Integer.parseInt(headers.getOrDefault("content-length", "0")));
        }

        return new Response(status, headers, body);
    }

    @Override
    public void close() throws IOException {
        socket_.close();
    }

    private String readChunked() throws IOException {
        final StringBuilder body = new StringBuilder();
        for (int size = Integer.parseInt(readLine().trim(), 16); size > 0;
                size = Integer.parseInt(readLine().trim(), 16)) {
            body.append(readBytes(size));
            readLine();
        }

        readLine();
        return body.toString();
    }

    private String readBytes(
            final int length) throws IOException {
        return new String(in_.readNBytes(length), StandardCharsets.UTF_8);
    }

    private String readLine() throws IOException {
        final ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int b = in_.read(); b != '\n'; b = in_.read()) {
            if (b == -1) {
                throw new IOException("Connection closed mid-response.");
            }

            if (b != '\r') {
                line.write(b);
            }
        }

        return line.toString(StandardCharsets.US_ASCII);
    }

    /**
     * A response's status, headers (by lower-case name) and body.
     */
    /* package */ record Response(int status, Map<String, String> headers, String body) {
    }

}
