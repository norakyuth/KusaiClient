package dev.aurora.launcher.content;

/** One search result from Modrinth or CurseForge. */
public record Project(String source, String id, String slug, String title, String description,
                      String author, String iconUrl, long downloads, ContentType type, String pageUrl) {}
