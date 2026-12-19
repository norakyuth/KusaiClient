package dev.kusai.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class Http {
    private Http() {}

    public static final String USER_AGENT = "KusaiClient/1.0";
    static { allowOlderTls(); }
    public static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    /** Second try when a secure connection fails: plain HTTP/1.1 over TLS 1.2, which old routers, antivirus and proxies understand. */
    private static final HttpClient FALLBACK = fallbackClient();

    /**
     * Java 21 refuses some older ways to make a secure connection (RSA key exchange, static ECDH, SHA-1 signatures).
     * Some home routers, internet providers and antivirus "web shields" still only offer those, which makes every
     * download fail with "handshake_failure". Browsers still accept them, so the launcher does too.
     * Must run before the first secure connection is made.
     */
    public static void allowOlderTls() {
        try {
            java.security.Security.setProperty("jdk.tls.disabledAlgorithms",
                    "SSLv3, TLSv1, TLSv1.1, DTLSv1.0, RC4, DES, MD5withRSA, DH keySize < 1024, EC keySize < 224, 3DES_EDE_CBC, anon, NULL");
        } catch (Throwable ignored) {}
    }

    private static HttpClient fallbackClient() {
        HttpClient.Builder b = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20));
        try {
            javax.net.ssl.SSLParameters p = javax.net.ssl.SSLContext.getDefault().getDefaultSSLParameters();
            p.setProtocols(new String[]{"TLSv1.2"});
            b.sslParameters(p);
        } catch (Exception ignored) {}
        return b.build();
    }

    private static boolean tlsProblem(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof javax.net.ssl.SSLException) return true;
        return false;
    }

    /** Send a request; if the secure connection fails, try once more the simpler way, and name the server if that fails too. */
    public static <T> HttpResponse<T> exec(HttpRequest r, HttpResponse.BodyHandler<T> h) throws IOException, InterruptedException {
        try {
            return CLIENT.send(r, h);
        } catch (IOException e) {
            if (!tlsProblem(e)) throw e;
            try {
                return FALLBACK.send(r, h);
            } catch (IOException e2) {
                if (!tlsProblem(e2)) throw e2;
                throw new IOException("Could not make a secure connection to " + r.uri().getHost() + " (" + e2.getMessage() + ").\n"
                        + "Your internet, router or antivirus blocked it. Try another Wi-Fi or mobile hotspot, "
                        + "or turn off the antivirus \"web shield / HTTPS scanning\" for a moment.", e2);
            }
        }
    }

    public record Response(int status, String body) {
        public JsonObject json() {
            JsonElement e = JsonParser.parseString(body.isBlank() ? "{}" : body);
            return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
        }
        public boolean ok() { return status >= 200 && status < 300; }
    }

    private static HttpRequest.Builder req(String url, String... headers) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).header("User-Agent", USER_AGENT);
        for (int i = 0; i + 1 < headers.length; i += 2) b.header(headers[i], headers[i + 1]);
        return b;
    }

    public static Response get(String url, String... headers) throws IOException {
        return send(req(url, headers).GET().build());
    }

    public static JsonElement getJson(String url, String... headers) throws IOException {
        Response r = get(url, headers);
        if (!r.ok()) throw new IOException("HTTP " + r.status + " from " + url);
        return JsonParser.parseString(r.body);
    }

    public static Response postJson(String url, String json, String... headers) throws IOException {
        return send(req(url, headers).header("Content-Type", "application/json").header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build());
    }

    public static Response postForm(String url, Map<String, String> form) throws IOException {
        StringJoiner j = new StringJoiner("&");
        form.forEach((k, v) -> j.add(enc(k) + "=" + enc(v)));
        return send(req(url).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(j.toString())).build());
    }

    /** Multipart upload: fields first, then a single file part. */
    public static Response postMultipart(String url, Map<String, String> fields, String fileField, String fileName, byte[] file, String... headers) throws IOException {
        String boundary = "----Kusai" + UUID.randomUUID();
        var out = new java.io.ByteArrayOutputStream();
        try {
            for (var e : fields.entrySet()) {
                out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + e.getKey() + "\"\r\n\r\n" + e.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + fileField + "\"; filename=\"" + fileName + "\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(file);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
        return send(req(url, headers).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray())).build());
    }

    public static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static Response send(HttpRequest r) throws IOException {
        try {
            HttpResponse<String> resp = exec(r, HttpResponse.BodyHandlers.ofString());
            return new Response(resp.statusCode(), resp.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        }
    }

    public static byte[] getBytes(String url) throws IOException {
        try {
            HttpResponse<byte[]> resp = exec(req(url).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() / 100 != 2) throw new IOException("HTTP " + resp.statusCode() + " from " + url);
            return resp.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        }
    }

    /** A file to download: skipped when it already exists with the right size (and hash, when cheap). */
    public record Download(String url, Path target, String sha1, long size) {}

    public static boolean isPresent(Download d) {
        try {
            if (!Files.isRegularFile(d.target)) return false;
            if (d.size > 0) return Files.size(d.target) == d.size;
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static void download(Download d) throws IOException {
        if (isPresent(d)) return;
        Files.createDirectories(d.target.getParent());
        Path tmp = d.target.resolveSibling(d.target.getFileName() + ".part");
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                HttpResponse<InputStream> resp = exec(req(d.url).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() / 100 != 2) throw new IOException("HTTP " + resp.statusCode() + " downloading " + d.url);
                try (InputStream in = resp.body()) {
                    Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                }
                if (d.sha1 != null && !d.sha1.isBlank()) {
                    String got = sha1(tmp);
                    if (!got.equalsIgnoreCase(d.sha1)) throw new IOException("Checksum mismatch for " + d.url);
                }
                Files.move(tmp, d.target, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted", e);
            } catch (IOException e) {
                last = e;
            }
        }
        Files.deleteIfExists(tmp);
        throw last;
    }

    /** Download many files in parallel, reporting progress. */
    public static void downloadAll(List<Download> list, Progress p, String label) throws IOException {
        List<Download> todo = list.stream().filter(d -> !isPresent(d)).toList();
        if (todo.isEmpty()) return;
        ExecutorService pool = Executors.newFixedThreadPool(12);
        AtomicInteger done = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (Download d : todo) {
            futures.add(pool.submit(() -> {
                download(d);
                int n = done.incrementAndGet();
                p.progress((double) n / todo.size());
                p.status(label + " (" + n + "/" + todo.size() + ")");
                return null;
            }));
        }
        pool.shutdown();
        try {
            for (Future<?> f : futures) f.get();
        } catch (ExecutionException e) {
            pool.shutdownNow();
            throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted", e);
        }
    }

    public static String sha1(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) md.update(buf, 0, r);
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
