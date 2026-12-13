package dev.aurora.launcher.core;

/** Receives status updates from long-running tasks. All methods may be called from any thread. */
public interface Progress {
    void status(String text);
    void progress(double fraction);
    void log(String line);

    Progress NONE = new Progress() {
        public void status(String t) {}
        public void progress(double f) {}
        public void log(String l) {}
    };
}
