package dev.kusai.launcher.content;

import dev.kusai.launcher.core.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

/** Mods the launcher manages itself: the Kusai client, Fabric API and the performance pack. */
public final class ClientContent {
    private ClientContent() {}

    /** Fast-rendering and optimization mods (all free, open source, on Modrinth). */
    public static final List<String> PERFORMANCE_PACK = List.of("sodium", "lithium", "ferrite-core", "entityculling", "immediatelyfast", "moreculling", "badoptimizations");
    private static final String KUSAI_JAR = "kusai-client.jar";

    public static void ensureClientMods(Instance inst, Progress p) throws IOException {
        Path mods = inst.dir().resolve("mods");
        Path kusaiJar = mods.resolve(KUSAI_JAR);
        if (!inst.fabric()) return;
        Files.createDirectories(mods);

        boolean clientVersion = Settings.CLIENT_MC_VERSION.equals(inst.mcVersion);
        if (clientVersion) {
            try (InputStream in = ClientContent.class.getResourceAsStream("/bundled/kusai-mod.jar")) {
                if (in != null) Files.copy(in, kusaiJar, StandardCopyOption.REPLACE_EXISTING);
            }
            ensure(inst, "fabric-api", p);
        } else {
            Files.deleteIfExists(kusaiJar); // the in-game features are built for one version only
        }

        if (inst.performancePack) {
            for (String slug : PERFORMANCE_PACK) ensure(inst, slug, p);
        } else {
            for (String slug : PERFORMANCE_PACK) {
                String f = inst.autoMods.remove(slug);
                if (f != null) Files.deleteIfExists(mods.resolve(f));
            }
        }
        if (hasShaders(inst)) ensureShaderSupport(inst, p);
        Settings.get().save();
    }

    public static void ensureShaderSupport(Instance inst, Progress p) {
        if (!inst.fabric()) {
            p.log("Shaders need a Fabric profile (Iris). Edit the profile and choose Fabric to use them.");
            return;
        }
        ensure(inst, "sodium", p);
        ensure(inst, "iris", p);
        Settings.get().save();
    }

    /** Fabric mod id of each Modrinth project the launcher adds, when it differs from the slug. */
    private static final java.util.Map<String, String> MOD_IDS = java.util.Map.of("ferrite-core", "ferritecore");

    /** Installs a Modrinth mod once; later launches reuse it. Network problems never block playing. */
    private static void ensure(Instance inst, String slug, Progress p) {
        Path mods = inst.dir().resolve("mods");
        String existing = inst.autoMods.get(slug);
        // The player added their own copy of this mod: use theirs, two copies can break the game.
        String own = ownCopy(mods, MOD_IDS.getOrDefault(slug, slug), existing);
        if (own != null) {
            if (existing != null) {
                try { Files.deleteIfExists(mods.resolve(existing)); } catch (IOException ignored) {}
                inst.autoMods.remove(slug);
                p.log("Using your own " + own + " instead of the launcher's copy.");
            }
            return;
        }
        if (existing != null && Files.exists(mods.resolve(existing))) return;
        try {
            p.status("Installing " + slug + "…");
            String file = Modrinth.INSTANCE.installProject(slug, ContentType.MOD, inst, p, new HashSet<>());
            if (file != null) inst.autoMods.put(slug, file);
        } catch (IOException e) {
            p.log("Skipped " + slug + ": " + e.getMessage());
        }
    }

    /** A jar in mods (not the launcher's own file) whose fabric.mod.json has this id or provides it. */
    private static String ownCopy(Path mods, String modId, String launcherFile) {
        if (!Files.isDirectory(mods)) return null;
        try (Stream<Path> s = Files.list(mods)) {
            for (Path f : (Iterable<Path>) s::iterator) {
                String name = f.getFileName().toString();
                if (!name.endsWith(".jar") || name.equals(launcherFile) || name.equals(KUSAI_JAR)) continue;
                if (modIds(f).contains(modId)) return name;
            }
        } catch (IOException ignored) {}
        return null;
    }

    /** The id and "provides" ids in a mod jar's fabric.mod.json (empty if it isn't a Fabric mod). */
    public static java.util.Set<String> modIds(Path jar) {
        java.util.Set<String> ids = new HashSet<>();
        try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(jar.toFile())) {
            java.util.zip.ZipEntry e = z.getEntry("fabric.mod.json");
            if (e == null) return ids;
            try (java.io.Reader r = new java.io.InputStreamReader(z.getInputStream(e), java.nio.charset.StandardCharsets.UTF_8)) {
                com.google.gson.JsonObject o = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
                if (o.has("id")) ids.add(o.get("id").getAsString());
                if (o.has("provides") && o.get("provides").isJsonArray())
                    for (var x : o.getAsJsonArray("provides")) ids.add(x.getAsString());
            }
        } catch (Exception ignored) {}
        return ids;
    }

    private static boolean hasShaders(Instance inst) {
        Path dir = inst.dir().resolve("shaderpacks");
        if (!Files.isDirectory(dir)) return false;
        try (Stream<Path> s = Files.list(dir)) {
            return s.anyMatch(f -> f.toString().endsWith(".zip") || Files.isDirectory(f));
        } catch (IOException e) {
            return false;
        }
    }
}
