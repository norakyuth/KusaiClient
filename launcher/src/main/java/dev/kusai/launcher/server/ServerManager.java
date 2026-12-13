package dev.kusai.launcher.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.core.*;
import dev.kusai.launcher.game.GameInstaller;
import dev.kusai.launcher.game.JavaRuntime;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Creates and runs Minecraft servers on this computer, for free. */
public final class ServerManager {
    private ServerManager() {}

    public static class ServerConfig {
        public String name;
        public String mcVersion;
        public String type = "vanilla"; // vanilla | fabric
        public int ramMb = 2048;
        public int port = 25565;
        public boolean onlineMode = true;  // false = cracked accounts can join
        public int maxPlayers = 10;
        public String motd = "An Kusai server";
        public String gamemode = "survival";
        public String difficulty = "normal";
        public boolean pvp = true;
        /** Only players using KusaiClient can join (needs Fabric + the client's Minecraft version). */
        public boolean kusaiOnly = false;

        public Path dir() { return Dirs.servers().resolve(Instance.safeName(name)); }
        @Override public String toString() { return name + "  •  " + mcVersion + " " + (type.equals("fabric") ? "Fabric" : "Vanilla"); }
    }

    private static final Map<String, Process> running = new HashMap<>();

    public static List<ServerConfig> list() {
        List<ServerConfig> out = new ArrayList<>();
        if (!Files.isDirectory(Dirs.servers())) return out;
        try (Stream<Path> s = Files.list(Dirs.servers())) {
            for (Path d : s.toList()) {
                Path cfg = d.resolve("kusai-server.json");
                if (Files.exists(cfg)) out.add(Json.GSON.fromJson(Files.readString(cfg), ServerConfig.class));
            }
        } catch (Exception ignored) {}
        out.sort(Comparator.comparing(c -> c.name.toLowerCase()));
        return out;
    }

    public static void save(ServerConfig c) throws IOException {
        Files.createDirectories(c.dir());
        Files.writeString(c.dir().resolve("kusai-server.json"), Json.GSON.toJson(c));
        writeProperties(c);
    }

    public static void delete(ServerConfig c) throws IOException {
        if (isRunning(c)) throw new IOException("Stop the server first.");
        try (Stream<Path> w = Files.walk(c.dir())) {
            w.sorted(Comparator.reverseOrder()).forEach(p -> { try { Files.delete(p); } catch (IOException ignored) {} });
        }
    }

    /** Updates server.properties with the settings chosen in the launcher, keeping everything else. */
    private static void writeProperties(ServerConfig c) throws IOException {
        Path file = c.dir().resolve("server.properties");
        Properties props = new Properties();
        if (Files.exists(file)) try (Reader r = Files.newBufferedReader(file)) { props.load(r); }
        props.setProperty("server-port", String.valueOf(c.port));
        props.setProperty("online-mode", String.valueOf(c.onlineMode));
        props.setProperty("max-players", String.valueOf(c.maxPlayers));
        props.setProperty("motd", c.motd);
        props.setProperty("gamemode", c.gamemode);
        props.setProperty("difficulty", c.difficulty);
        props.setProperty("pvp", String.valueOf(c.pvp));
        try (Writer w = Files.newBufferedWriter(file)) { props.store(w, "Managed by KusaiClient"); }
    }

    public static void acceptEula(ServerConfig c) throws IOException {
        Files.createDirectories(c.dir());
        Files.writeString(c.dir().resolve("eula.txt"), "# Accepted in KusaiClient (https://aka.ms/MinecraftEULA)\neula=true\n");
    }

    public static boolean eulaAccepted(ServerConfig c) {
        try { return Files.readString(c.dir().resolve("eula.txt")).contains("eula=true"); } catch (IOException e) { return false; }
    }

    public static boolean isRunning(ServerConfig c) {
        Process p = running.get(c.name);
        return p != null && p.isAlive();
    }

    private static Path install(ServerConfig c, Progress p) throws IOException {
        Path jar = c.dir().resolve("server.jar");
        Path marker = c.dir().resolve(".kusai-installed");
        String want = c.type + ":" + c.mcVersion;
        if (Files.exists(jar) && Files.exists(marker) && Files.readString(marker).equals(want)) return jar;
        p.status("Downloading server " + c.mcVersion + "…");
        if (c.type.equals("fabric")) {
            String loader = GameInstaller.latestFabricLoader(c.mcVersion);
            JsonArray installers = Http.getJson(GameInstaller.FABRIC_META + "/versions/installer").getAsJsonArray();
            String installer = null;
            for (JsonElement e : installers) {
                if (e.getAsJsonObject().get("stable").getAsBoolean()) { installer = Json.str(e.getAsJsonObject(), "version"); break; }
            }
            Files.deleteIfExists(jar);
            Http.download(new Http.Download(GameInstaller.FABRIC_META + "/versions/loader/" + c.mcVersion + "/" + loader + "/" + installer + "/server/jar", jar, null, -1));
            // Give Fabric the vanilla server ourselves (checked download from Mojang), instead of letting it fetch one.
            JsonObject v = GameInstaller.vanillaJson(c.mcVersion);
            JsonObject server = Json.obj(Json.obj(v, "downloads"), "server");
            if (server == null) throw new IOException("Mojang has no server download for " + c.mcVersion + ".");
            Http.download(new Http.Download(Json.str(server, "url"), c.dir().resolve("vanilla-server.jar"), Json.str(server, "sha1"), Json.num(server, "size", -1)));
            Files.writeString(c.dir().resolve("fabric-server-launcher.properties"), "serverJar=vanilla-server.jar\n");
        } else {
            JsonObject v = GameInstaller.vanillaJson(c.mcVersion);
            JsonObject server = Json.obj(Json.obj(v, "downloads"), "server");
            if (server == null) throw new IOException("Mojang has no server download for " + c.mcVersion + ".");
            Files.deleteIfExists(jar);
            Http.download(new Http.Download(Json.str(server, "url"), jar, Json.str(server, "sha1"), Json.num(server, "size", -1)));
        }
        Files.writeString(marker, want);
        return jar;
    }

    public static Process start(ServerConfig c, Progress p) throws IOException {
        if (isRunning(c)) throw new IOException("This server is already running.");
        if (!eulaAccepted(c)) throw new IOException("You need to accept the Minecraft EULA first.");
        save(c);
        if (c.kusaiOnly) {
            c.type = "fabric";
            c.mcVersion = Settings.CLIENT_MC_VERSION;
            save(c);
        }
        Path jar = install(c, p);
        setupKusaiOnly(c, p);
        JsonObject v = GameInstaller.vanillaJson(c.mcVersion);
        JsonObject jv = Json.obj(v, "javaVersion");
        String component = jv == null ? "jre-legacy" : Json.str(jv, "component", "jre-legacy");
        String custom = Settings.get().javaPath;
        Path java = custom != null && !custom.isBlank() ? Paths.get(custom) : JavaRuntime.ensure(component, jv == null ? 8 : (int) Json.num(jv, "majorVersion", 0), p);
        if (OS.windows()) {
            // javaw has no console; use java.exe for the server so its output can be read.
            Path console = java.resolveSibling("java.exe");
            if (Files.exists(console)) java = console;
        }
        List<String> cmd = List.of(java.toString(), "-Xmx" + c.ramMb + "M", "-Xms" + Math.min(c.ramMb, 1024) + "M",
                "-XX:+UseG1GC", "-XX:+ParallelRefProcEnabled", "-XX:MaxGCPauseMillis=200", "-jar", jar.toString(), "nogui");
        p.status("Starting server " + c.name + "…");
        Process proc = new ProcessBuilder(cmd).directory(c.dir().toFile()).redirectErrorStream(true).start();
        running.put(c.name, proc);
        Thread t = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) p.log(line);
            } catch (IOException ignored) {}
            int code;
            try { code = proc.waitFor(); } catch (InterruptedException e) { code = -1; }
            p.log("[Kusai] Server stopped (exit code " + code + ")");
            p.status("Stopped");
        }, "server-log");
        t.setDaemon(true);
        t.start();
        return proc;
    }

    /** Puts the Kusai check (the client mod, which also runs on servers) and Fabric API in the server's mods, or takes it out. */
    private static void setupKusaiOnly(ServerConfig c, Progress p) throws IOException {
        Path mods = c.dir().resolve("mods");
        Path guard = mods.resolve("kusai-client.jar");
        if (!c.kusaiOnly) {
            Files.deleteIfExists(guard);
            return;
        }
        Files.createDirectories(mods);
        p.status("Setting up \"Only KusaiClient players\"…");
        try (InputStream in = ServerManager.class.getResourceAsStream("/bundled/kusai-mod.jar")) {
            if (in == null) throw new IOException("This build of the launcher has no Kusai mod inside.");
            Files.copy(in, guard, StandardCopyOption.REPLACE_EXISTING);
        }
        boolean hasApi;
        try (Stream<Path> s = Files.list(mods)) {
            hasApi = s.anyMatch(f -> f.getFileName().toString().startsWith("fabric-api-"));
        }
        if (!hasApi) {
            Instance target = new Instance();
            target.mcVersion = c.mcVersion;
            JsonObject v = dev.kusai.launcher.content.Modrinth.INSTANCE.bestVersion("fabric-api", target, dev.kusai.launcher.content.ContentType.MOD);
            JsonObject file = v == null ? null : dev.kusai.launcher.content.Modrinth.primaryFile(v);
            if (file == null) throw new IOException("Could not find Fabric API for " + c.mcVersion + ".");
            String sha1 = Json.obj(file, "hashes") == null ? null : Json.str(Json.obj(file, "hashes"), "sha1");
            Http.download(new Http.Download(Json.str(file, "url"), mods.resolve(Json.str(file, "filename")), sha1, Json.num(file, "size", -1)));
        }
    }

    public static void command(ServerConfig c, String cmd) throws IOException {
        Process p = running.get(c.name);
        if (p == null || !p.isAlive()) throw new IOException("The server is not running.");
        OutputStream out = p.getOutputStream();
        out.write((cmd + "\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    public static void stop(ServerConfig c) {
        Process p = running.get(c.name);
        if (p == null || !p.isAlive()) return;
        try { command(c, "stop"); } catch (IOException e) { p.destroy(); }
    }

    public static boolean anyRunning() {
        return running.values().stream().anyMatch(Process::isAlive);
    }

    public static void stopAll() {
        for (Process p : running.values()) {
            if (!p.isAlive()) continue;
            try {
                p.getOutputStream().write("stop\n".getBytes(StandardCharsets.UTF_8));
                p.getOutputStream().flush();
            } catch (IOException e) { p.destroy(); }
        }
    }

    /** The address friends on the same Wi-Fi/network use to join. */
    public static String lanAddress() {
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByName("8.8.8.8"), 53);
            String ip = s.getLocalAddress().getHostAddress();
            if (!ip.startsWith("0.")) return ip;
        } catch (Exception ignored) {}
        try { return InetAddress.getLocalHost().getHostAddress(); } catch (Exception e) { return "127.0.0.1"; }
    }
}
