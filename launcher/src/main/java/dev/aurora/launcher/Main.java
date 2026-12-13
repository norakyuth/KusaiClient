package dev.aurora.launcher;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import dev.aurora.launcher.core.Dirs;
import dev.aurora.launcher.server.ServerManager;
import dev.aurora.launcher.ui.MainFrame;
import dev.aurora.launcher.ui.Theme;

import javax.swing.*;
import java.util.Map;

public class Main {
    public static final String VERSION = "1.0.0";

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("flatlaf.menuBarEmbedded", "true");
        Dirs.ensure(Dirs.ROOT);
        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", Theme.hex(Theme.ACCENT),
                "@background", Theme.hex(Theme.BG),
                "@foreground", Theme.hex(Theme.TEXT),
                "@componentBackground", "#1A1D27",
                "@buttonBackground", "#222634",
                "@selectionBackground", Theme.hex(Theme.ACCENT)));
        FlatDarkLaf.setup();
        UIManager.put("Button.arc", 12);
        UIManager.put("Component.arc", 12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("ProgressBar.arc", 12);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("Component.focusWidth", 1);
        Runtime.getRuntime().addShutdownHook(new Thread(ServerManager::stopAll));
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}
