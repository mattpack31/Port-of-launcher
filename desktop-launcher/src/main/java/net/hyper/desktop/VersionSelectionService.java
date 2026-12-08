package net.hyper.desktop;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VersionSelectionService {

    public enum SelectionMode {
        MOST_STABLE("Mas estable (ultima release)"),
        MOST_RECENT("Mas reciente (ultima disponible)"),
        SPECIFIC("Version especifica");

        private final String label;

        SelectionMode(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public static class VersionEntry {
        public final String id;
        public final String type;
        public final String releaseTime;

        public VersionEntry(String id, String type, String releaseTime) {
            this.id = id;
            this.type = type;
            this.releaseTime = releaseTime;
        }

        @Override
        public String toString() {
            return id + " [" + type + "]";
        }
    }

    private static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    public List<VersionEntry> loadVersions() {
        List<VersionEntry> versions = new ArrayList<>();
        versions.addAll(loadFabricVersionsFrom120("0.16.9"));
        versions.addAll(fetchRemoteVersions());
        if (!versions.isEmpty()) {
            return versions;
        }
        return Arrays.asList(
            new VersionEntry("1.21.11", "release", "2025-12-09T00:00:00+00:00"),
            new VersionEntry("1.21.4", "release", "2025-01-21T00:00:00+00:00"),
            new VersionEntry("1.20.4", "release", "2023-12-07T00:00:00+00:00")
        );
    }

    public VersionEntry resolveVersion(List<VersionEntry> catalog, SelectionMode mode, String chosenId) {
        if (catalog == null || catalog.isEmpty()) {
            return new VersionEntry("1.21.11", "release", "");
        }
        if (mode == SelectionMode.SPECIFIC && chosenId != null && !chosenId.trim().isEmpty()) {
            String target = chosenId.trim();
            for (VersionEntry v : catalog) {
                if (v.id.equalsIgnoreCase(target)) {
                    return v;
                }
            }
            return new VersionEntry(target, "custom", "");
        }
        if (mode == SelectionMode.MOST_STABLE) {
            for (VersionEntry v : catalog) {
                if ("release".equalsIgnoreCase(v.type)) {
                    return v;
                }
            }
        }
        return catalog.get(0);
    }

    private List<VersionEntry> fetchRemoteVersions() {
        List<VersionEntry> result = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(MANIFEST_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(7000);
            conn.setRequestMethod("GET");

            if (conn.getResponseCode() != 200) {
                return result;
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }

            Pattern itemPattern = Pattern.compile(
                "\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"type\"\\s*:\\s*\"([^\"]+)\"[^}]*\"releaseTime\"\\s*:\\s*\"([^\"]+)\""
            );
            Matcher matcher = itemPattern.matcher(sb.toString());
            while (matcher.find() && result.size() < 40) {
                result.add(new VersionEntry(matcher.group(1), matcher.group(2), matcher.group(3)));
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return result;
    }

    public List<VersionEntry> loadFabricVersionsFrom120(String loaderVersion) {
        List<VersionEntry> fabricVersions = new ArrayList<>();
        String effectiveLoader = (loaderVersion == null || loaderVersion.trim().isEmpty()) ? "0.16.9" : loaderVersion.trim();
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://meta.fabricmc.net/v2/versions/game");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(7000);
            conn.setRequestMethod("GET");

            if (conn.getResponseCode() != 200) {
                return fabricVersions;
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }

            Pattern entryPattern = Pattern.compile(
                "\\{\\s*\"version\"\\s*:\\s*\"([^\"]+)\"[^}]*\"stable\"\\s*:\\s*(true|false)[^}]*\\}"
            );
            Matcher matcher = entryPattern.matcher(sb.toString());
            while (matcher.find()) {
                String mcVer = matcher.group(1);
                boolean stable = Boolean.parseBoolean(matcher.group(2));
                if (stable && isVersionAtLeast120(mcVer)) {
                    String id = "fabric-loader-" + effectiveLoader + "-" + mcVer;
                    fabricVersions.add(new VersionEntry(id, "fabric-release", mcVer));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return fabricVersions;
    }

    private boolean isVersionAtLeast120(String version) {
        if (version == null || !version.matches("\\d+\\.\\d+(\\.\\d+)?")) {
            return false;
        }
        String[] parts = version.split("\\.");
        int major = Integer.parseInt(parts[0]);
        int minor = Integer.parseInt(parts[1]);
        if (major != 1) {
            return major > 1;
        }
        return minor >= 20;
    }


    public File ensureVersionFiles(File gameDir, VersionEntry resolved, Consumer<String> log) throws Exception {
        String mcVer = "fabric-release".equals(resolved.type) ? resolved.releaseTime : resolved.id;
        File versionsDir = new File(gameDir, "versions");
        File mcDir = new File(versionsDir, mcVer);
        if (!mcDir.exists()) {
            mcDir.mkdirs();
        }

        File mcJson = new File(mcDir, mcVer + ".json");
        File mcJar = new File(mcDir, mcVer + ".jar");

        if (!mcJson.exists() || !mcJar.exists()) {
            if (log != null) log.accept("Buscando metadatos de Minecraft " + mcVer + "...");
            String manifest = fetchText(MANIFEST_URL);
            Pattern p = Pattern.compile("\"id\"\\s*:\\s*\"" + Pattern.quote(mcVer) + "\"[^}]*\"url\"\\s*:\\s*\"([^\"]+)\"");
            Matcher m = p.matcher(manifest);
            if (!m.find()) {
                throw new IllegalStateException("No se encontro " + mcVer + " en el manifiesto de Mojang.");
            }
            String versionUrl = m.group(1);
            if (!mcJson.exists()) {
                if (log != null) log.accept("Descargando " + mcVer + ".json...");
                downloadFile(versionUrl, mcJson);
            }
            if (!mcJar.exists()) {
                String jsonText = new String(Files.readAllBytes(mcJson.toPath()), StandardCharsets.UTF_8);
                Pattern jarPat = Pattern.compile("\"client\"\\s*:\\s*\\{[^}]*\"url\"\\s*:\\s*\"([^\"]+)\"");
                Matcher jarMat = jarPat.matcher(jsonText);
                if (!jarMat.find()) {
                    throw new IllegalStateException("No se encontro URL de client.jar en " + mcJson.getName());
                }
                if (log != null) log.accept("Descargando " + mcVer + ".jar (puede tardar unos segundos)...");
                downloadFile(jarMat.group(1), mcJar);
            }
        }

        if ("fabric-release".equals(resolved.type)) {
            File fabricDir = new File(versionsDir, resolved.id);
            if (!fabricDir.exists()) {
                fabricDir.mkdirs();
            }
            File fabricJson = new File(fabricDir, resolved.id + ".json");
            if (!fabricJson.exists()) {
                String loaderVer = "0.16.9";
                if (resolved.id.startsWith("fabric-loader-")) {
                    String rest = resolved.id.substring("fabric-loader-".length());
                    int dash = rest.indexOf("-");
                    if (dash > 0) loaderVer = rest.substring(0, dash);
                }
                String fabricUrl = "https://meta.fabricmc.net/v2/versions/loader/" + mcVer + "/" + loaderVer + "/profile/json";
                if (log != null) log.accept("Descargando perfil Fabric " + resolved.id + "...");
                downloadFile(fabricUrl, fabricJson);
            }
            return fabricJson;
        }

        return mcJson;
    }

    private String fetchText(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(7000);
        conn.setReadTimeout(15000);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    private void downloadFile(String urlStr, File dest) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(30000);
        try (InputStream in = conn.getInputStream()) {
            Files.copy(in, dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            conn.disconnect();
        }
    }

}
