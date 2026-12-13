package dev.aurora.launcher.content;

import dev.aurora.launcher.core.Instance;
import dev.aurora.launcher.core.Progress;

import java.io.IOException;
import java.util.List;

public interface ContentSource {
    String name();
    List<Project> search(ContentType type, String query, Instance target, int offset) throws IOException;
    /** Installs into the instance. For modpacks, creates and returns a new instance. */
    Instance install(Project project, Instance target, Progress p) throws IOException;
}
