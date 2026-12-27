package dev.kusai.launcher;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import dev.kusai.launcher.core.Dirs;
import dev.kusai.launcher.server.ServerManager;
import dev.kusai.launcher.ui.MainFrame;
import dev.kusai.launcher.ui.Theme;

import javax.swing.*;
import java.util.Map;

public class Main {
    public static final String VERSION = "1.0.12";

    public static void main(String[] args) {
        dev.kusai.launcher.core.Http.allowOlderTls(); // before anything connects to the internet
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("flatlaf.menuBarEmbedded", "true");
        Dirs.ensure(Dirs.ROOT);
        dev.kusai.launcher.ui.Thunder.prepare();
        // Modrinth serves most icons as WebP; make sure the WebP reader is registered even inside the single jar.
        try {
            javax.imageio.spi.IIORegistry.getDefaultInstance().registerServiceProvider(
                    new com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi());
        } catch (Throwable ignored) {}
        dev.kusai.launcher.core.I18n.load(dev.kusai.launcher.core.Settings.get().language);
        UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource(dev.kusai.launcher.core.I18n.fontFamily(), java.awt.Font.PLAIN, 13));
        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", "#FFFFFF",
                "@background", "#000000",
                "@foreground", Theme.hex(Theme.TEXT),
                "@componentBackground", "#121212",
                "@buttonBackground", "#1A1A1A",
                "@selectionBackground", "#FFFFFF",
                "@selectionForeground", "#000000"));
        FlatDarkLaf.setup();
        UIManager.put("Button.arc", 12);
        UIManager.put("Component.arc", 12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("ProgressBar.arc", 12);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.focusColor", new java.awt.Color(255, 255, 255, 90));
        UIManager.put("Component.borderColor", new java.awt.Color(0x2A2A2A));
        UIManager.put("Button.borderColor", new java.awt.Color(0x2E2E2E));
        UIManager.put("Button.hoverBackground", new java.awt.Color(0x262626));
        UIManager.put("CheckBox.icon.selectedBackground", java.awt.Color.WHITE);
        UIManager.put("CheckBox.icon.checkmarkColor", java.awt.Color.BLACK);
        UIManager.put("CheckBox.icon.selectedBorderColor", java.awt.Color.WHITE);
        UIManager.put("ToggleButton.selectedBackground", new java.awt.Color(255, 255, 255, 34));
        UIManager.put("ToggleButton.selectedForeground", java.awt.Color.WHITE);
        UIManager.put("ProgressBar.foreground", java.awt.Color.WHITE);
        UIManager.put("ProgressBar.background", new java.awt.Color(0x1A1A1A));
        UIManager.put("Slider.thumbColor", java.awt.Color.WHITE);
        UIManager.put("Slider.trackValueColor", java.awt.Color.WHITE);
        UIManager.put("TabbedPane.underlineColor", java.awt.Color.WHITE);
        UIManager.put("TabbedPane.selectedBackground", new java.awt.Color(0x141414));
        UIManager.put("TabbedPane.background", java.awt.Color.BLACK);
        UIManager.put("ScrollBar.thumb", new java.awt.Color(0x3A3A3A));
        UIManager.put("ScrollBar.track", java.awt.Color.BLACK);
        Runtime.getRuntime().addShutdownHook(new Thread(ServerManager::stopAll));
        SwingUtilities.invokeLater(() -> { MainFrame f = new MainFrame(); f.setVisible(true); dev.kusai.launcher.ui.NewsDialog.checkLater(f); });
    }
}
