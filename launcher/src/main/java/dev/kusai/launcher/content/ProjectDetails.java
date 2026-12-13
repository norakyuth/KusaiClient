package dev.kusai.launcher.content;

import java.util.List;

/** Everything shown on a mod's own page: about text, versions, pictures, changelog and creators. */
public record ProjectDetails(String bodyHtml, long downloads, List<String> loaders, List<String> gameVersions,
                             List<Member> members, List<Picture> gallery, List<Version> versions, String license,
                             String sourceUrl, String issuesUrl, String updated) {

    public record Member(String name, String role, String avatarUrl) {}

    public record Picture(String url, String title) {}

    /** One release. {@code changelogHtml} may be empty. */
    public record Version(String name, String number, List<String> gameVersions, List<String> loaders,
                          String date, String type, long downloads, String changelogHtml) {}
}
