package dev.kusai.launcher.ui;

import dev.kusai.launcher.core.Progress;
import dev.kusai.launcher.core.Settings;
import dev.kusai.launcher.game.VersionManifest;
import dev.kusai.launcher.server.ServerManager;
import dev.kusai.launcher.server.ServerManager.ServerConfig;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

/** Make your own Minecraft server, hosted free on this computer. */
public class ServersPanel extends JPanel {
    private final MainFrame frame;
    private final DefaultListModel<ServerConfig> model = new DefaultListModel<>();
    private final JList<ServerConfig> list = new JList<>(model);
    private final Map<String, JTextArea> consoles = new HashMap<>();
    private final JPanel consoleHolder = new JPanel(new BorderLayout());

    private final JTextField name = new JTextField();
    private final JComboBox<String> version = new JComboBox<>();
    private final JComboBox<String> type = new JComboBox<>(new String[]{Ui.tr("Vanilla"), Ui.tr("Fabric (server mods)")});
    private final JSpinner ram = new JSpinner(new SpinnerNumberModel(2048, 512, 65536, 512));
    private final JSpinner port = new JSpinner(new SpinnerNumberModel(25565, 1024, 65535, 1));
    private final JSpinner maxPlayers = new JSpinner(new SpinnerNumberModel(10, 1, 500, 1));
    private final JTextField motd = new JTextField();
    private final JComboBox<String> gamemode = new JComboBox<>(new String[]{"survival", "creative", "adventure", "spectator"});
    private final JComboBox<String> difficulty = new JComboBox<>(new String[]{"peaceful", "easy", "normal", "hard"});
    private final JCheckBox pvp = new JCheckBox(Ui.tr("PvP"));
    private final JCheckBox cracked = new JCheckBox(Ui.tr("Allow cracked accounts (online-mode off)"));
    private final JCheckBox kusaiOnly = new JCheckBox(Ui.tr("Only KusaiClient players can join"));
    private final JCheckBox eula = new JCheckBox(Ui.tr("I agree to the Minecraft EULA"));
    private final JButton startStop = Ui.primary("Start server", "play");
    private final JLabel status = new JLabel(Ui.tr(" "));
    private final JLabel joinInfo = new JLabel();
    private final JTextField commandField = new JTextField();
    private ServerConfig editing;

    public ServersPanel(MainFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JPanel page = Ui.page("My Servers", "Make your own Minecraft server for free. It runs on this computer while the launcher is open.");
        add(page);

        javax.swing.ListCellRenderer<Object> trRenderer = new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                String t = v == null ? "" : v.toString();
                t = t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
                return super.getListCellRendererComponent(l, Ui.tr(t), i, s, f);
            }
        };
        gamemode.setRenderer(trRenderer);
        difficulty.setRenderer(trRenderer);
        kusaiOnly.setToolTipText(Ui.tr("Players must use KusaiClient (its 1.21.11 profile) to join. Uses Fabric 1.21.11."));
        kusaiOnly.addActionListener(e -> lockForKusai());
        list.setCellRenderer((l, v, i, sel, f) -> {
            JLabel lab = new JLabel(Ui.tr("<html><b>") + v.name + "</b><br><span style='color:#8A90A2'>" + v.mcVersion + " • "
                    + (v.type.equals("fabric") ? "Fabric" : "Vanilla") + (ServerManager.isRunning(v) ? " • <span style='color:#FFFFFF'>\u25CF online</span>" : "") + "</span></html>");
            lab.setBorder(new EmptyBorder(10, 14, 10, 14));
            lab.setOpaque(true);
            lab.setBackground(sel ? Theme.SELECT_SOLID : Theme.CARD_SOLID);
            lab.setForeground(Theme.TEXT);
            return lab;
        });
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) edit(list.getSelectedValue()); });
        JPanel left = new JPanel(new BorderLayout(0, 10));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(250, 0));
        left.add(Ui.scroll(list), BorderLayout.CENTER);
        JButton create = Ui.primary("Create server", "plus");
        create.addActionListener(e -> create());
        left.add(create, BorderLayout.SOUTH);

        // Settings tab
        JPanel eulaRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        eulaRow.setOpaque(false);
        eulaRow.add(eula);
        JButton readEula = new JButton(Ui.tr("read it"));
        readEula.putClientProperty("JButton.buttonType", "borderless");
        readEula.setForeground(Color.WHITE);
        readEula.addActionListener(e -> Ui.browse("https://aka.ms/MinecraftEULA"));
        eulaRow.add(readEula);
        Ui.Form form = new Ui.Form();
        form.add("Server name", name)
            .add("Minecraft version", version)
            .add("Type", type)
            .add("RAM (MB)", ram)
            .add("Port", port)
            .add("Max players", maxPlayers)
            .add("Message (MOTD)", motd)
            .add("Game mode", gamemode)
            .add("Difficulty", difficulty)
            .full(pvp)
            .full(cracked)
            .full(kusaiOnly)
            .full(eulaRow)
            .filler();
        JPanel settingsTab = new JPanel(new BorderLayout());
        settingsTab.setOpaque(false);
        settingsTab.setBorder(new EmptyBorder(10, 4, 4, 4));
        settingsTab.add(Ui.scroll(form));

        // Console tab
        consoleHolder.setOpaque(false);
        commandField.putClientProperty("JTextField.placeholderText", Ui.tr("Type a server command, e.g. op YourName, then press Enter"));
        commandField.addActionListener(e -> sendCommand());
        JPanel consoleTab = new JPanel(new BorderLayout(0, 8));
        consoleTab.setOpaque(false);
        consoleTab.setBorder(new EmptyBorder(10, 4, 4, 4));
        consoleTab.add(consoleHolder, BorderLayout.CENTER);
        consoleTab.add(commandField, BorderLayout.SOUTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab(Ui.tr("Settings"), settingsTab);
        tabs.addTab(Ui.tr("Console"), consoleTab);

        startStop.addActionListener(e -> {
            if (editing == null) return;
            if (ServerManager.isRunning(editing)) {
                ServerManager.stop(editing);
                status.setText(Ui.tr("Stopping…"));
            } else {
                start(tabs);
            }
        });
        JButton save = Ui.button("Save", null);
        save.addActionListener(e -> save(true));
        JButton folder = Ui.button("Open folder", "folder");
        folder.setToolTipText(Ui.tr("Put plugins/mods, worlds and server files here"));
        folder.addActionListener(e -> { if (editing != null) Ui.open(editing.dir().toFile()); });
        JButton del = Ui.button("Delete", "trash");
        del.addActionListener(e -> delete());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(del);
        actions.add(folder);
        actions.add(save);
        actions.add(startStop);

        joinInfo.setForeground(Theme.MUTED);
        status.setForeground(Theme.MUTED);
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(joinInfo, BorderLayout.NORTH);
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.add(status, BorderLayout.CENTER);
        row.add(actions, BorderLayout.EAST);
        south.add(row, BorderLayout.SOUTH);

        JPanel right = Ui.card();
        right.setLayout(new BorderLayout(0, 10));
        right.add(tabs, BorderLayout.CENTER);
        right.add(south, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(16, 0));
        body.setOpaque(false);
        body.add(left, BorderLayout.WEST);
        body.add(right, BorderLayout.CENTER);
        page.add(body, BorderLayout.CENTER);

        new Timer(1500, e -> updateRunning()).start();
        Ui.async(this, VersionManifest::all, all -> {
            for (VersionManifest.Entry en : all) if (en.type().equals("release")) version.addItem(en.id());
            if (editing != null) version.setSelectedItem(editing.mcVersion);
        });
    }

    public void refresh() {
        String keep = editing == null ? null : editing.name;
        model.clear();
        for (ServerConfig c : ServerManager.list()) model.addElement(c);
        for (int i = 0; i < model.size(); i++) if (model.get(i).name.equals(keep)) { list.setSelectedIndex(i); return; }
        if (!model.isEmpty()) list.setSelectedIndex(0);
        else edit(null);
    }

    private void edit(ServerConfig c) {
        editing = c;
        boolean on = c != null;
        for (JComponent comp : new JComponent[]{name, version, type, ram, port, maxPlayers, motd, gamemode, difficulty, pvp, cracked, kusaiOnly, eula, startStop, commandField})
            comp.setEnabled(on);
        lockForKusai();
        consoleHolder.removeAll();
        if (!on) {
            joinInfo.setText(Ui.tr("Click \"Create server\" to make your first server."));
            consoleHolder.revalidate();
            consoleHolder.repaint();
            return;
        }
        name.setText(c.name);
        version.setSelectedItem(c.mcVersion);
        type.setSelectedIndex(c.type.equals("fabric") ? 1 : 0);
        ram.setValue(c.ramMb);
        port.setValue(c.port);
        maxPlayers.setValue(c.maxPlayers);
        motd.setText(c.motd);
        gamemode.setSelectedItem(c.gamemode);
        difficulty.setSelectedItem(c.difficulty);
        pvp.setSelected(c.pvp);
        cracked.setSelected(!c.onlineMode);
        kusaiOnly.setSelected(c.kusaiOnly);
        lockForKusai();
        eula.setSelected(ServerManager.eulaAccepted(c));
        consoleHolder.add(new JScrollPane(console(c)));
        consoleHolder.revalidate();
        consoleHolder.repaint();
        updateRunning();
    }

    /** Kusai-only servers must run Fabric on the client's Minecraft version, so lock those two fields. */
    private void lockForKusai() {
        boolean k = editing != null && kusaiOnly.isSelected();
        if (k) {
            version.setSelectedItem(Settings.CLIENT_MC_VERSION);
            type.setSelectedIndex(1);
        }
        version.setEnabled(editing != null && !k);
        type.setEnabled(editing != null && !k);
    }

    private JTextArea console(ServerConfig c) {
        return consoles.computeIfAbsent(c.name, k -> {
            JTextArea a = new JTextArea();
            a.setEditable(false);
            a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            a.setBackground(Theme.LOG_BG);
            a.setForeground(Theme.LOG_TEXT);
            a.setBorder(new EmptyBorder(8, 10, 8, 10));
            return a;
        });
    }

    private void updateRunning() {
        if (editing == null) return;
        boolean running = ServerManager.isRunning(editing);
        startStop.setText(Ui.tr(running ? "Stop server" : "Start server"));
        startStop.setIcon(Icons.of(running ? "stop" : "play", 16, running ? Color.WHITE : Color.BLACK));
        startStop.putClientProperty("FlatLaf.style", running
                ? "background: #FF5C5C; foreground: #FFFFFF; hoverBackground: #FF7A7A; borderColor: #FF5C5C"
                : "background: #FFFFFF; foreground: #000000; hoverBackground: #DDDDDD; borderColor: #FFFFFF");
        int p = editing.port;
        String addr = p == 25565 ? "" : ":" + p;
        joinInfo.setText(Ui.tr("<html><div style='width:600px'><b style='color:#FFFFFF'>How to join:</b> on this computer use <b>localhost") + addr
                + "</b> • friends on the same Wi-Fi use <b>" + ServerManager.lanAddress() + addr + "</b> • "
                + "friends anywhere else: use a free tunnel such as <b>playit.gg</b>, or port-forward " + p + " on your router.</div></html>");
        list.repaint();
    }

    private void create() {
        String n = JOptionPane.showInputDialog(this, Ui.tr("Server name:"), "Create server", JOptionPane.PLAIN_MESSAGE);
        if (n == null || n.isBlank()) return;
        for (ServerConfig c : ServerManager.list()) if (c.name.equalsIgnoreCase(n.trim())) { Ui.info(this, "A server with that name already exists."); return; }
        ServerConfig c = new ServerConfig();
        c.name = n.trim();
        c.mcVersion = version.getItemCount() > 0 ? (String) version.getItemAt(0) : Settings.CLIENT_MC_VERSION;
        c.motd = c.name + " • Kusai server";
        try {
            ServerManager.save(c);
        } catch (Exception e) {
            Ui.error(this, e);
            return;
        }
        editing = c;
        refresh();
    }

    private boolean save(boolean notify) {
        if (editing == null) return false;
        if (ServerManager.isRunning(editing)) { Ui.info(this, "Stop the server before changing its settings."); return false; }
        String newName = name.getText().trim();
        if (!newName.equals(editing.name)) {
            Ui.info(this, "To rename, create a new server; the name is also its folder name.");
            name.setText(editing.name);
        }
        editing.mcVersion = (String) version.getSelectedItem();
        editing.type = type.getSelectedIndex() == 1 ? "fabric" : "vanilla";
        editing.ramMb = (Integer) ram.getValue();
        editing.port = (Integer) port.getValue();
        editing.maxPlayers = (Integer) maxPlayers.getValue();
        editing.motd = motd.getText();
        editing.gamemode = (String) gamemode.getSelectedItem();
        editing.difficulty = (String) difficulty.getSelectedItem();
        editing.pvp = pvp.isSelected();
        editing.onlineMode = !cracked.isSelected();
        editing.kusaiOnly = kusaiOnly.isSelected();
        try {
            ServerManager.save(editing);
            if (eula.isSelected()) ServerManager.acceptEula(editing);
            if (notify) status.setText(Ui.tr("Saved."));
            updateRunning();
            return true;
        } catch (Exception e) {
            Ui.error(this, e);
            return false;
        }
    }

    private void start(JTabbedPane tabs) {
        if (!eula.isSelected()) { Ui.info(this, "Tick \"I agree to the Minecraft EULA\" first. Mojang requires it for every server."); return; }
        if (!save(false)) return;
        ServerConfig c = editing;
        JTextArea out = console(c);
        out.setText(Ui.tr(""));
        tabs.setSelectedIndex(1);
        Progress p = new Progress() {
            public void status(String s) { SwingUtilities.invokeLater(() -> { if (editing == c) status.setText(s); }); }
            public void progress(double f) {}
            public void log(String line) {
                SwingUtilities.invokeLater(() -> {
                    out.append(line + "\n");
                    if (out.getLineCount() > 5000) {
                        try { out.replaceRange("", 0, out.getLineEndOffset(1000)); } catch (Exception ignored) {}
                    }
                    out.setCaretPosition(out.getDocument().getLength());
                    if (line.contains("Done (") && editing == c) status.setText(Ui.tr("✔ Server is online!"));
                });
            }
        };
        status.setText(Ui.tr("Preparing…"));
        Ui.async(this, () -> ServerManager.start(c, p), proc -> updateRunning(), () -> status.setText(Ui.tr("Could not start.")));
    }

    private void sendCommand() {
        if (editing == null) return;
        String cmd = commandField.getText().trim();
        if (cmd.isEmpty()) return;
        try {
            ServerManager.command(editing, cmd.startsWith("/") ? cmd.substring(1) : cmd);
            console(editing).append("> " + cmd + "\n");
            commandField.setText(Ui.tr(""));
        } catch (Exception e) {
            Ui.error(this, e);
        }
    }

    private void delete() {
        if (editing == null) return;
        int r = JOptionPane.showConfirmDialog(this, Ui.tr("Delete the server \"") + editing.name + "\" and ALL its worlds and files?\nThis cannot be undone.",
                "Delete server", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return;
        try {
            ServerManager.delete(editing);
            consoles.remove(editing.name);
            editing = null;
            refresh();
        } catch (Exception e) {
            Ui.error(this, e);
        }
    }
}
