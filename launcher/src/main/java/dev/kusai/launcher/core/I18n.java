package dev.kusai.launcher.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.awt.*;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

/**
 * Launcher languages. Each language is a JSON file in /lang mapping English text to the translation.
 * Anything not translated falls back to English.
 */
public final class I18n {
    private I18n() {}

    public record Language(String code, String nativeName, String englishName, boolean rtl, String sample) {
        @Override public String toString() {
            return code.equals("en") ? nativeName : nativeName + "  (" + englishName + ")";
        }
    }

    /** All supported languages. (Thai is intentionally not included.) */
    public static final List<Language> LANGUAGES = List.of(
            new Language("en", "English", "English", false, "Settings"),
            new Language("km", "ខ្មែរ", "Khmer", false, "ការកំណត់"),
            new Language("vi", "Tiếng Việt", "Vietnamese", false, "Cài đặt"),
            new Language("lo", "ລາວ", "Lao", false, "ການຕັ້ງຄ່າ"),
            new Language("my", "မြန်မာ", "Burmese", false, "ဆက်တင်များ"),
            new Language("id", "Bahasa Indonesia", "Indonesian", false, "Pengaturan"),
            new Language("ms", "Bahasa Melayu", "Malay", false, "Tetapan"),
            new Language("fil", "Filipino", "Filipino", false, "Mga Setting"),
            new Language("zh_CN", "简体中文", "Chinese (Simplified)", false, "设置"),
            new Language("zh_TW", "繁體中文", "Chinese (Traditional)", false, "設定"),
            new Language("ja", "日本語", "Japanese", false, "設定"),
            new Language("ko", "한국어", "Korean", false, "설정"),
            new Language("hi", "हिन्दी", "Hindi", false, "सेटिंग्स"),
            new Language("ar", "العربية", "Arabic", true, "الإعدادات"),
            new Language("tr", "Türkçe", "Turkish", false, "Ayarlar"),
            new Language("ru", "Русский", "Russian", false, "Настройки"),
            new Language("uk", "Українська", "Ukrainian", false, "Налаштування"),
            new Language("pl", "Polski", "Polish", false, "Ustawienia"),
            new Language("de", "Deutsch", "German", false, "Einstellungen"),
            new Language("fr", "Français", "French", false, "Paramètres"),
            new Language("es", "Español", "Spanish", false, "Configuración"),
            new Language("pt_BR", "Português (Brasil)", "Portuguese (Brazil)", false, "Configurações"),
            new Language("it", "Italiano", "Italian", false, "Impostazioni"),
            new Language("nl", "Nederlands", "Dutch", false, "Instellingen"));

    private static Map<String, String> strings = Map.of();
    private static Language current = LANGUAGES.get(0);
    private static String fontFamily;

    public static Language current() { return current; }

    public static Language find(String code) {
        for (Language l : LANGUAGES) if (l.code().equals(code)) return l;
        return LANGUAGES.get(0);
    }

    public static void load(String code) {
        current = find(code);
        Map<String, String> map = new HashMap<>();
        if (!current.code().equals("en")) {
            try (InputStream in = I18n.class.getResourceAsStream("/lang/" + current.code() + ".json")) {
                if (in != null) {
                    JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                    for (var e : o.entrySet()) map.put(e.getKey(), e.getValue().getAsString());
                }
            } catch (Exception e) {
                System.err.println("Could not load language " + code + ": " + e);
            }
        }
        strings = map;
        fontFamily = pickFont(current);
    }

    /** Translate English UI text. */
    public static String tr(String english) {
        if (english == null) return null;
        String t = strings.get(english);
        return t == null ? english : t;
    }

    public static ComponentOrientation orientation() {
        return current.rtl() ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT;
    }

    /** A font family that can draw the current language (and Latin text such as usernames). */
    public static String fontFamily() {
        return fontFamily == null ? Font.SANS_SERIF : fontFamily;
    }

    private static boolean khmerRegistered;

    private static void registerBundledFonts() {
        if (khmerRegistered) return;
        khmerRegistered = true;
        try (InputStream in = I18n.class.getResourceAsStream("/fonts/NotoSansKhmer.ttf")) {
            if (in != null) GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Font.createFont(Font.TRUETYPE_FONT, in));
        } catch (Exception e) {
            System.err.println("Could not load the Khmer font: " + e);
        }
    }

    private static final Map<String, List<String>> PREFERRED = Map.ofEntries(
            Map.entry("km", List.of("Noto Sans Khmer", "Khmer UI", "Khmer Sangam MN", "Khmer OS System")),
            Map.entry("lo", List.of("Leelawadee UI", "Noto Sans Lao", "Lao Sangam MN", "Lao UI")),
            Map.entry("my", List.of("Myanmar Text", "Noto Sans Myanmar", "Myanmar Sangam MN", "Padauk")),
            Map.entry("zh_CN", List.of("Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", "Noto Sans SC")),
            Map.entry("zh_TW", List.of("Microsoft JhengHei UI", "Microsoft JhengHei", "PingFang TC", "Noto Sans CJK TC", "Noto Sans TC")),
            Map.entry("ja", List.of("Yu Gothic UI", "Meiryo UI", "Hiragino Sans", "Noto Sans CJK JP", "Noto Sans JP")),
            Map.entry("ko", List.of("Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR", "Noto Sans KR")),
            Map.entry("hi", List.of("Nirmala UI", "Kohinoor Devanagari", "Noto Sans Devanagari", "Mangal")),
            Map.entry("ar", List.of("Segoe UI", "Geeza Pro", "Noto Sans Arabic", "Tahoma")));

    private static final Map<String, String> fontCache = new HashMap<>();

    private static String pickFont(Language lang) {
        return fontCache.computeIfAbsent(lang.code(), k -> pickFontUncached(lang));
    }

    private static String pickFontUncached(Language lang) {
        String test = lang.sample() + " Kusai 1.21";
        if (lang.code().equals("km")) registerBundledFonts();
        // Logical font first: it works for Latin/Cyrillic and, where the OS supports it, more.
        if (new Font(Font.SANS_SERIF, Font.PLAIN, 12).canDisplayUpTo(test) == -1 && !PREFERRED.containsKey(lang.code()))
            return Font.SANS_SERIF;
        Set<String> installed = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String name : PREFERRED.getOrDefault(lang.code(), List.of())) {
            if (installed.contains(name) && new Font(name, Font.PLAIN, 12).canDisplayUpTo(test) == -1) return name;
        }
        if (new Font(Font.SANS_SERIF, Font.PLAIN, 12).canDisplayUpTo(test) == -1) return Font.SANS_SERIF;
        for (String name : installed) {
            if (new Font(name, Font.PLAIN, 12).canDisplayUpTo(test) == -1) return name;
        }
        return Font.SANS_SERIF;
    }

    /** Font for showing a language's own name in the language list. */
    public static Font fontFor(Language lang, float size) {
        return new Font(pickFont(lang), Font.PLAIN, 12).deriveFont(size);
    }
}
