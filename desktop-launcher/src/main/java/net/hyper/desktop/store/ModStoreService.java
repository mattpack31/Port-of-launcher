package net.hyper.desktop.store;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

public class ModStoreService {

    public enum SourceProvider {
        MODRINTH,
        CURSEFORGE
    }

    public static class ModEntry {
        public final SourceProvider provider;
        public final String id;
        public final String title;
        public final String summary;
        public final String author;
        public final long downloads;
        public final String iconUrl;

        public ModEntry(SourceProvider provider, String id, String title, String summary,
                        String author, long downloads, String iconUrl) {
            this.provider = provider;
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.author = author;
            this.downloads = downloads;
            this.iconUrl = iconUrl;
        }
    }

    private final HttpClient httpClient;
    private final ExecutorService searchPool;
    private final AtomicInteger searchSeq = new AtomicInteger(0);
    private String curseForgeApiKey = "";

    public ModStoreService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.searchPool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "Hyper-ModStore-Search");
            t.setDaemon(true);
            return t;
        });
    }

    public void setCurseForgeApiKey(String apiKey) {
        this.curseForgeApiKey = apiKey != null ? apiKey.trim() : "";
    }

    public void searchModsAsync(String query,
                                String loader,
                                String gameVersion,
                                Consumer<List<ModEntry>> onResults,
                                Consumer<String> onError) {
        final int currentSeq = searchSeq.incrementAndGet();
        final String cleanQuery = query != null ? query.trim() : "";
        final String cleanLoader = (loader != null && !loader.isBlank()) ? loader.trim().toLowerCase() : "fabric";
        final String cleanVersion = (gameVersion != null && !gameVersion.isBlank()) ? gameVersion.trim() : "";

        CompletableFuture<List<ModEntry>> modrinthFuture = CompletableFuture.supplyAsync(
                () -> fetchModrinth(cleanQuery, cleanLoader, cleanVersion), searchPool);

        CompletableFuture<List<ModEntry>> curseForgeFuture = CompletableFuture.supplyAsync(
                () -> fetchCurseForge(cleanQuery, cleanLoader, cleanVersion), searchPool);

        modrinthFuture.thenCombine(curseForgeFuture, (mList, cList) -> {
            List<ModEntry> combined = new ArrayList<>();
            if (mList != null) combined.addAll(mList);
            if (cList != null) combined.addAll(cList);
            return combined;
        }).whenComplete((results, err) -> {
            if (currentSeq != searchSeq.get()) {
                return; // Descarta respuestas de busquedas anteriores
            }
            SwingUtilities.invokeLater(() -> {
                if (err != null && onError != null) {
                    onError.accept(err.getMessage());
                }
                if (onResults != null) {
                    onResults.accept(results != null ? results : Collections.emptyList());
                }
            });
        });
    }

    private List<ModEntry> fetchModrinth(String query, String loader, String gameVersion) {
        try {
            String encodedQ = URLEncoder.encode(query, StandardCharsets.UTF_8);
            StringBuilder facets = new StringBuilder("[[\"categories:" + loader + "\"]");
            if (!gameVersion.isEmpty()) {
                facets.append(",[\"versions:" + gameVersion + "\"]");
            }
            facets.append("]");
            String encodedFacets = URLEncoder.encode(facets.toString(), StandardCharsets.UTF_8);

            String url = "https://api.modrinth.com/v2/search?query=" + encodedQ
                    + "&facets=" + encodedFacets + "&limit=20";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "HyperLauncher/2.9.4 (contact@hyper.local)")
                    .timeout(Duration.ofSeconds(12))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return Collections.emptyList();
            }
            // Conecta aqui tu parser JSON (Gson/Jackson/org.json) sobre response.body()
            return new ArrayList<>();
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private List<ModEntry> fetchCurseForge(String query, String loader, String gameVersion) {
        if (curseForgeApiKey.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            String encodedQ = URLEncoder.encode(query, StandardCharsets.UTF_8);
            int loaderType = switch (loader) {
                case "forge" -> 1;
                case "fabric" -> 4;
                case "quilt" -> 5;
                case "neoforge" -> 6;
                default -> 0;
            };

            StringBuilder url = new StringBuilder(
                    "https://api.curseforge.com/v1/mods/search?gameId=432&searchFilter=" + encodedQ + "&pageSize=20");
            if (!gameVersion.isEmpty()) {
                url.append("&gameVersion=").append(URLEncoder.encode(gameVersion, StandardCharsets.UTF_8));
            }
            if (loaderType > 0) {
                url.append("&modLoaderType=").append(loaderType);
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url.toString()))
                    .header("Accept", "application/json")
                    .header("x-api-key", curseForgeApiKey)
                    .timeout(Duration.ofSeconds(12))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return Collections.emptyList();
            }
            // Conecta aqui tu parser JSON sobre response.body()
            return new ArrayList<>();
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    public void shutdown() {
        searchPool.shutdownNow();
    }
}
