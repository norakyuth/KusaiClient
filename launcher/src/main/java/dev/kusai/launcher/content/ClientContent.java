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

    /** Installs a Modrinth mod once; later launches reuse it. Network problems never block playing. */
    private static void ensure(Instance inst, String slug, Progress p) {
        Path mods = inst.dir().resolve("mods");
        String existing = inst.autoMods.get(slug);
        if (existing != null && Files.exists(mods.resolve(existing))) return;
        try {
            p.status("Installing " + slug + "…");
            String file = Modrinth.INSTANCE.installProject(slug, ContentType.MOD, inst, p, new HashSet<>());
            if (file != null) inst.autoMods.put(slug, file);
        } catch (IOException e) {
            p.log("Skipped " + slug + ": " + e.getMessage());
        }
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
