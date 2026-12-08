package net.hyper.desktop;

import java.util.*;

public class I18nService {

    public static final List<String> SUPPORTED_LANGUAGES = Arrays.asList(
            "es", "en", "pt", "fr", "de", "it", "ja", "ko", "ru", "zh"
    );

    private static final Map<String, String> ES = new LinkedHashMap<>();
    private static final Map<String, String> EN = new LinkedHashMap<>();
    private static final Map<String, Map<String, String>> EXTRA = new HashMap<>();

    static {
        // 100% Espanol
        ES.put("app.title", "Hyper Desktop Launcher");
        ES.put("btn.launch", "Lanzar Minecraft");
        ES.put("btn.settings", "Configuracion");
        ES.put("btn.save", "Guardar");
        ES.put("btn.cancel", "Cancelar");
        ES.put("lbl.mode", "Modo de version:");
        ES.put("lbl.version", "Version:");
        ES.put("lbl.username", "Usuario offline:");
        ES.put("lbl.java_major", "Java major:");
        ES.put("lbl.game_dir", "Carpeta de juego:");
        ES.put("lbl.version_json", "Version JSON:");
        ES.put("lbl.ram_min", "RAM minima (MB):");
        ES.put("lbl.ram_max", "RAM maxima (MB):");
        ES.put("lbl.width", "Ancho de ventana (px):");
        ES.put("lbl.height", "Alto de ventana (px):");
        ES.put("lbl.fullscreen", "Iniciar a pantalla completa");
        ES.put("lbl.g1gc", "Activar optimizacion G1GC (JVM)");
        ES.put("lbl.extra_jvm", "Argumentos JVM extra:");
        ES.put("lbl.language", "Idioma:");
        ES.put("lbl.auto_lang", "Detectar idioma del sistema automaticamente");
        ES.put("note.ram", "Recomendado: 4 a 6 GB de RAM (4096 - 6144 MB). Asignar 8 GB, 16 GB o mas puede causar pausas mayores y mas tirones.");
        ES.put("status.launching", "Iniciando...");
        ES.put("status.done", "Finalizado con codigo ");

        // 100% Ingles
        EN.put("app.title", "Hyper Desktop Launcher");
        EN.put("btn.launch", "Launch Minecraft");
        EN.put("btn.settings", "Settings");
        EN.put("btn.save", "Save");
        EN.put("btn.cancel", "Cancel");
        EN.put("lbl.mode", "Version mode:");
        EN.put("lbl.version", "Version:");
        EN.put("lbl.username", "Offline username:");
        EN.put("lbl.java_major", "Java major:");
        EN.put("lbl.game_dir", "Game directory:");
        EN.put("lbl.version_json", "Version JSON:");
        EN.put("lbl.ram_min", "Min RAM (MB):");
        EN.put("lbl.ram_max", "Max RAM (MB):");
        EN.put("lbl.width", "Window width (px):");
        EN.put("lbl.height", "Window height (px):");
        EN.put("lbl.fullscreen", "Start in fullscreen");
        EN.put("lbl.g1gc", "Enable G1GC optimization (JVM)");
        EN.put("lbl.extra_jvm", "Extra JVM arguments:");
        EN.put("lbl.language", "Language:");
        EN.put("lbl.auto_lang", "Auto-detect system language");
        EN.put("note.ram", "Recommended: 4 to 6 GB RAM (4096 - 6144 MB). Allocating 8 GB, 16 GB or more can cause longer pauses and more stuttering.");
        EN.put("status.launching", "Launching...");
        EN.put("status.done", "Exited with code ");

        // Idiomas adicionales con respaldo completo a EN/ES
        Map<String, String> pt = new HashMap<>();
        pt.put("btn.launch", "Iniciar Minecraft");
        pt.put("btn.settings", "Configuracoes");
        pt.put("btn.save", "Salvar");
        pt.put("btn.cancel", "Cancelar");
        pt.put("lbl.username", "Usuario offline:");
        pt.put("lbl.ram_min", "RAM minima (MB):");
        pt.put("lbl.ram_max", "RAM maxima (MB):");
        EXTRA.put("pt", pt);

        Map<String, String> fr = new HashMap<>();
        fr.put("btn.launch", "Lancer Minecraft");
        fr.put("btn.settings", "Parametres");
        fr.put("btn.save", "Enregistrer");
        fr.put("btn.cancel", "Annuler");
        fr.put("lbl.username", "Utilisateur hors ligne:");
        fr.put("lbl.ram_min", "RAM min (Mo):");
        fr.put("lbl.ram_max", "RAM max (Mo):");
        EXTRA.put("fr", fr);

        Map<String, String> de = new HashMap<>();
        de.put("btn.launch", "Minecraft starten");
        de.put("btn.settings", "Einstellungen");
        de.put("btn.save", "Speichern");
        de.put("btn.cancel", "Abbrechen");
        de.put("lbl.username", "Offline-Benutzer:");
        de.put("lbl.ram_min", "Min. RAM (MB):");
        de.put("lbl.ram_max", "Max. RAM (MB):");
        EXTRA.put("de", de);

        Map<String, String> it = new HashMap<>();
        it.put("btn.launch", "Avvia Minecraft");
        it.put("btn.settings", "Impostazioni");
        it.put("btn.save", "Salva");
        it.put("btn.cancel", "Annulla");
        it.put("lbl.username", "Utente offline:");
        it.put("lbl.ram_min", "RAM min (MB):");
        it.put("lbl.ram_max", "RAM max (MB):");
        EXTRA.put("it", it);

        Map<String, String> ja = new HashMap<>();
        ja.put("btn.launch", "Minecraftを起動");
        ja.put("btn.settings", "設定");
        ja.put("btn.save", "保存");
        ja.put("btn.cancel", "キャンセル");
        EXTRA.put("ja", ja);

        Map<String, String> ko = new HashMap<>();
        ko.put("btn.launch", "Minecraft 실행");
        ko.put("btn.settings", "설정");
        ko.put("btn.save", "저장");
        ko.put("btn.cancel", "취소");
        EXTRA.put("ko", ko);

        Map<String, String> ru = new HashMap<>();
        ru.put("btn.launch", "Запустить Minecraft");
        ru.put("btn.settings", "Настройки");
        ru.put("btn.save", "Сохранить");
        ru.put("btn.cancel", "Отмена");
        EXTRA.put("ru", ru);

        Map<String, String> zh = new HashMap<>();
        zh.put("btn.launch", "启动 Minecraft");
        zh.put("btn.settings", "设置");
        zh.put("btn.save", "保存");
        zh.put("btn.cancel", "取消");
        EXTRA.put("zh", zh);
    }

    private final String activeLang;

    public I18nService(boolean autoDetect, String preferredLang) {
        if (autoDetect) {
            this.activeLang = detectSystemLanguage();
        } else {
            this.activeLang = normalizeLang(preferredLang);
        }
    }

    public static String detectSystemLanguage() {
        String sysLang = Locale.getDefault().getLanguage();
        if (sysLang == null || sysLang.trim().isEmpty()) {
            return "en";
        }
        String lower = sysLang.toLowerCase(Locale.ROOT);
        if (SUPPORTED_LANGUAGES.contains(lower)) {
            return lower;
        }
        return "en";
    }

    public static String normalizeLang(String lang) {
        if (lang == null) return "es";
        String lower = lang.trim().toLowerCase(Locale.ROOT);
        return SUPPORTED_LANGUAGES.contains(lower) ? lower : "es";
    }

    public String getActiveLang() {
        return activeLang;
    }

    public String t(String key) {
        if ("es".equals(activeLang)) {
            return ES.getOrDefault(key, EN.getOrDefault(key, key));
        }
        if ("en".equals(activeLang)) {
            return EN.getOrDefault(key, ES.getOrDefault(key, key));
        }
        Map<String, String> extraMap = EXTRA.get(activeLang);
        if (extraMap != null && extraMap.containsKey(key)) {
            return extraMap.get(key);
        }
        return EN.getOrDefault(key, ES.getOrDefault(key, key));
    }
}
