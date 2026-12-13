package dev.kusai.launcher.content;

public enum ContentType {
    MOD("Mods", "mod", "mods", 6),
    RESOURCEPACK("Resource Packs", "resourcepack", "resourcepacks", 12),
    SHADER("Shaders", "shader", "shaderpacks", 6552),
    MODPACK("Modpacks", "modpack", null, 4471);

    public final String label, modrinthType, folder;
    public final int curseforgeClass;

    ContentType(String label, String modrinthType, String folder, int curseforgeClass) {
        this.label = label;
        this.modrinthType = modrinthType;
        this.folder = folder;
        this.curseforgeClass = curseforgeClass;
    }

    @Override public String toString() { return dev.kusai.launcher.core.I18n.tr(label); }
}
