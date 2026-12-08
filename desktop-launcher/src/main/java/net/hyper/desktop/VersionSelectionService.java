package net.hyper.desktop;

import java.io.BufferedReader;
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
        List<VersionEntry> versions = fetchRemoteVersions();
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
}
