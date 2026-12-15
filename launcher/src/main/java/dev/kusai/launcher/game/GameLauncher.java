package dev.kusai.launcher.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kusai.launcher.auth.MicrosoftAuth;
import dev.kusai.launcher.content.ClientContent;
import dev.kusai.launcher.cosmetics.CosmeticsManager;
import dev.kusai.launcher.core.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/** Installs (if needed) and starts Minecraft for an instance and account. */
public final class GameLauncher {
    private GameLauncher() {}

    public static Process launch(Instance inst, Account acc, Progress p) throws IOException {
        Settings s = Settings.get();
        if (acc == null) throw new IOException("Add an account first (Accounts tab). Cracked accounts need only a username.");
        if (acc.premium()) {
            MicrosoftAuth.refresh(MicrosoftAuth.clientId(), acc, p::status);
            s.save();
        }

        Path gameDir = Dirs.ensure(inst.dir());
        GameInstaller.Prepared prep = GameInstaller.prepare(inst, p);

        // Kusai in-game features, performance mods and cosmetics
        ClientContent.ensureClientMods(inst, p);
        CosmeticsManager.applyTo(inst, acc);
        writeDefaultOptions(gameDir);

        Map<String, String> vars = new HashMap<>();
        String cp = prep.classpath.stream().map(Path::toString).distinct().collect(Collectors.joining(OS.pathSeparator()));
        String uuidNoDash = acc.uuid.replace("-", "");
        vars.put("auth_player_name", acc.username);
        vars.put("version_name", prep.versionId);
        vars.put("game_directory", gameDir.toString());
        vars.put("assets_root", prep.assetsRoot.toString());
        vars.put("game_assets", prep.gameAssets != null ? prep.gameAssets.toString() : prep.assetsRoot.toString());
        vars.put("assets_index_name", prep.assetIndex == null ? "legacy" : prep.assetIndex);
        vars.put("auth_uuid", uuidNoDash);
        vars.put("auth_access_token", acc.premium() ? acc.accessToken : "0");
        vars.put("auth_session", acc.premium() ? "token:" + acc.accessToken + ":" + uuidNoDash : "-");
        vars.put("clientid", "");
        vars.put("auth_xuid", "");
        vars.put("user_type", acc.premium() ? "msa" : "legacy");
        vars.put("user_properties", "{}");
        vars.put("version_type", prep.versionType);
        vars.put("natives_directory", prep.nativesDir.toString());
        vars.put("launcher_name", "KusaiClient");
        vars.put("launcher_version", "1.0");
        vars.put("classpath", cp);
        vars.put("classpath_separator", OS.pathSeparator());
        vars.put("library_directory", Dirs.libraries().toString());

        int ram = inst.ramMb > 0 ? inst.ramMb : s.ramMb;
        List<String> cmd = new ArrayList<>();
        cmd.add(prep.java.toString());
        cmd.add("-Xmx" + ram + "M");
        cmd.add("-Xms" + Math.min(ram, 1024) + "M");
        // Low-pause garbage collector settings: fewer stutters while playing.
        cmd.addAll(List.of("-XX:+UnlockExperimentalVMOptions", "-XX:+UseG1GC", "-XX:G1NewSizePercent=20",
                "-XX:G1ReservePercent=20", "-XX:MaxGCPauseMillis=50", "-XX:G1HeapRegionSize=32M",
                "-XX:+DisableExplicitGC", "-XX:+AlwaysPreTouch", "-XX:+ParallelRefProcEnabled"));
        cmd.add("-Dkusai.client=true");
        if (s.extraJvmArgs != null && !s.extraJvmArgs.isBlank()) cmd.addAll(Arrays.asList(s.extraJvmArgs.trim().split("\\s+")));

        JsonObject args = Json.obj(prep.version, "arguments");
        if (args != null) {
            cmd.addAll(resolve(Json.arr(args, "jvm"), vars));
        } else {
            cmd.add("-Djava.library.path=" + vars.get("natives_directory"));
            cmd.add("-cp");
            cmd.add(cp);
        }
        cmd.add(Json.str(prep.version, "mainClass"));
        if (args != null) {
            cmd.addAll(resolve(Json.arr(args, "game"), vars));
        } else {
            for (String a : Json.str(prep.version, "minecraftArguments", "").split(" ")) {
                if (!a.isBlank()) cmd.add(sub(a, vars));
            }
        }

        String devArgs = System.getProperty("kusai.dev.gameArgs");
        if (devArgs != null && !devArgs.isBlank()) cmd.addAll(Arrays.asList(devArgs.split("\\|")));
        p.status("Starting Minecraft " + inst.mcVersion + "…");
        p.log("Launching " + prep.versionId + " as " + acc.username + " with " + ram + " MB RAM");
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(gameDir.toFile()).redirectErrorStream(true);
        Process proc = pb.start();
        Thread t = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) p.log(line);
            } catch (IOException ignored) {}
        }, "game-log");
        t.setDaemon(true);
        t.start();
        return proc;
    }

    private static List<String> resolve(Iterable<JsonElement> list, Map<String, String> vars) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : list) {
            if (e.isJsonPrimitive()) {
                out.add(sub(e.getAsString(), vars));
            } else {
                JsonObject o = e.getAsJsonObject();
                if (!Rules.allowed(Json.arr(o, "rules"), Map.of())) continue;
                JsonElement v = o.get("value");
                if (v.isJsonArray()) v.getAsJsonArray().forEach(x -> out.add(sub(x.getAsString(), vars)));
                else out.add(sub(v.getAsString(), vars));
            }
        }
        return out;
    }

    private static String sub(String s, Map<String, String> vars) {
        StringBuilder b = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            int start = s.indexOf("${", i);
            if (start < 0) { b.append(s, i, s.length()); break; }
            int end = s.indexOf('}', start);
            if (end < 0) { b.append(s, i, s.length()); break; }
            b.append(s, i, start);
            String key = s.substring(start + 2, end);
            b.append(vars.getOrDefault(key, ""));
            i = end + 1;
        }
        return b.toString();
    }

    /** First launch: uncap FPS, turn off VSync and use GUI scale 3. Existing profiles get GUI scale 3 once. */
    private static void writeDefaultOptions(Path gameDir) throws IOException {
        Path opt = gameDir.resolve("options.txt");
        Path gui3 = gameDir.resolve(".kusai-gui3");
        if (!Files.exists(opt)) {
            Files.writeString(opt, "maxFps:260\nenableVsync:false\ngraphicsMode:0\nrenderDistance:12\nsimulationDistance:8\nentityShadows:false\nguiScale:3\n");
        } else if (!Files.exists(gui3)) {
            // once per profile: switch existing installs to GUI scale 3 (players can change it again in Options)
            java.util.List<String> lines = new java.util.ArrayList<>(Files.readAllLines(opt));
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) if (lines.get(i).startsWith("guiScale:")) { lines.set(i, "guiScale:3"); found = true; }
            if (!found) lines.add("guiScale:3");
            Files.write(opt, lines);
        }
        if (!Files.exists(gui3)) Files.writeString(gui3, "GUI scale 3 applied once by KusaiClient\n");
    }
}
