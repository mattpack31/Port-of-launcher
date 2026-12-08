package net.hyper.desktop;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ModStoreService {

    public static class ModResult {
        public final String source;
        public final String id;
        public final String name;
        public final String summary;

        public ModResult(String source, String id, String name, String summary) {
            this.source = source;
            this.id = id;
            this.name = name;
            this.summary = summary;
        }
    }

    public List<ModResult> searchModrinth(String query, String loader, String gameVersion) throws IOException {
        String q = URLEncoder.encode(query != null ? query.trim() : "", "UTF-8");
        String urlStr = "https://api.modrinth.com/v2/search?query=" + q + "&limit=15";
        List<String> facets = new ArrayList<>();
        facets.add("\"project_type:mod\"");
        if (loader != null && !loader.trim().isEmpty()) {
            facets.add("\"categories:" + loader.trim().toLowerCase() + "\"");
        }
        if (gameVersion != null && !gameVersion.trim().isEmpty()) {
            facets.add("\"versions:" + gameVersion.trim() + "\"");
        }
        String facetsParam = URLEncoder.encode("[" + String.join(",", facets) + "]", "UTF-8");
        urlStr += "&facets=" + facetsParam;

        String body = httpGet(urlStr, null);
        List<ModResult> results = new ArrayList<>();
        Pattern hitPattern = Pattern.compile("\\{[^{}]*\"project_id\"\\s*:\\s*\"([^\"]+)\"[^{}]*\"title\"\\s*:\\s*\"([^\"]+)\"[^{}]*\\}");
        Matcher m = hitPattern.matcher(body);
        while (m.find() && results.size() < 15) {
            String id = m.group(1);
            String title = unescapeJson(m.group(2));
            String desc = extractNearField(body, m.start(), "description");
            results.add(new ModResult("Modrinth", id, title, desc));
        }
        return results;
    }

    public List<ModResult> searchCurseForge(String query, String apiKey) throws IOException {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IOException("CurseForge requiere una API Key configurada (x-api-key).");
        }
        String q = URLEncoder.encode(query != null ? query.trim() : "", "UTF-8");
        // 432 = Minecraft gameId, 6 = Mods classId
        String urlStr = "https://api.curseforge.com/v1/mods/search?gameId=432&classId=6&searchFilter=" + q + "&pageSize=15";
        String body = httpGet(urlStr, apiKey.trim());
        List<ModResult> results = new ArrayList<>();
        Pattern itemPattern = Pattern.compile("\\\"id\\\"\\s*:\\s*(\\d+)\\s*,\\s*\\\"gameId\\\"\\s*:\\s*432[^\\{]*\\\"name\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
        Matcher m = itemPattern.matcher(body);
        while (m.find() && results.size() < 15) {
            String id = m.group(1);
            String name = unescapeJson(m.group(2));
            String summary = extractNearField(body, m.start(), "summary");
            results.add(new ModResult("CurseForge", id, name, summary));
        }
        return results;
    }

    public File downloadModFile(String downloadUrl, File modsDir, String fileName) throws IOException {
        if (!modsDir.exists()) {
            modsDir.mkdirs();
        }
        File outFile = new File(modsDir, fileName);
        HttpURLConnection conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
        conn.setRequestProperty("User-Agent", "HyperDesktopLauncher/1.0 (desktop)");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new IOException("Error descargando mod (HTTP " + code + ")");
        }
        try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(outFile)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
        }
        return outFile;
    }

    private String httpGet(String urlStr, String curseForgeKey) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "HyperDesktopLauncher/1.0 (desktop)");
        conn.setRequestProperty("Accept", "application/json");
        if (curseForgeKey != null) {
            conn.setRequestProperty("x-api-key", curseForgeKey);
        }
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new IOException("HTTP " + code + " desde " + urlStr);
        }
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    private String extractNearField(String json, int fromIndex, String field) {
        int idx = json.indexOf("\"" + field + "\"", fromIndex);
        if (idx == -1 || idx - fromIndex > 2000) return "";
        int colon = json.indexOf(':', idx + field.length() + 2);
        if (colon == -1) return "";
        int firstQuote = json.indexOf('"', colon + 1);
        if (firstQuote == -1) return "";
        StringBuilder sb = new StringBuilder();
        boolean escaped = false;
        for (int i = firstQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                sb.append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return unescapeJson(sb.toString());
    }

    private String unescapeJson(String s) {
        return s.replace("\\n", " ").replace("\\r", " ").replace("\\t", " ").replace("\\/", "/");
    }
}
