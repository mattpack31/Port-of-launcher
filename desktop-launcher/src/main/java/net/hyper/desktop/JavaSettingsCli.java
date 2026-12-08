package net.hyper.desktop;

import java.io.File;
import java.util.Scanner;

public class JavaSettingsCli {

    public static void main(String[] args) {
        if (args == null || args.length == 0) {
            LauncherWindow.main(args);
            return;
        }
        File baseDir = new File(System.getProperty("user.home"), ".hyper-desktop-launcher");
        JavaRuntimeManager manager = new JavaRuntimeManager(baseDir);

        if (args.length > 0 && "launch".equalsIgnoreCase(args[0])) {
            if (args.length < 5) {
                System.out.println("Uso: launch <version.json> <gameDir> <librariesDir> <clientJar> [javaMajor] [username]");
                return;
            }
            GameLauncherService.LaunchRequest req = new GameLauncherService.LaunchRequest();
            req.launcherBaseDir = baseDir;
            req.versionJson = new File(args[1]);
            req.gameDir = new File(args[2]);
            req.librariesDir = new File(args[3]);
            req.clientJar = new File(args[4]);
            req.javaMajor = (args.length >= 6) ? Integer.parseInt(args[5]) : 21;
            req.username = (args.length >= 7) ? args[6] : "Player";
            runGameLaunch(req);
            return;
        }

        if (args.length > 0) {
            int major = Integer.parseInt(args[0]);
            installSelected(manager, JavaRuntimeManager.JavaMajorVersion.fromMajor(major));
            return;
        }

        printJavaMenu(manager);
        System.out.println("Lanzar instancia: escribe 'launch <ruta_json> <gameDir> <librariesDir> <clientJar> [java] [usuario]'");
        System.out.print("Elige version Java a instalar (8, 17, 21, 25), 'launch ...' o Enter para salir: ");

        try (Scanner scanner = new Scanner(System.in)) {
            if (!scanner.hasNextLine()) return;
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) return;

            if (line.toLowerCase().startsWith("launch ")) {
                String[] parts = line.split("\\s+");
                if (parts.length < 5) {
                    System.out.println("Faltan parametros. Uso: launch <version.json> <gameDir> <librariesDir> <clientJar> [javaMajor] [username]");
                    return;
                }
                GameLauncherService.LaunchRequest req = new GameLauncherService.LaunchRequest();
                req.launcherBaseDir = baseDir;
                req.versionJson = new File(parts[1]);
                req.gameDir = new File(parts[2]);
                req.librariesDir = new File(parts[3]);
                req.clientJar = new File(parts[4]);
                req.javaMajor = (parts.length >= 6) ? Integer.parseInt(parts[5]) : 21;
                req.username = (parts.length >= 7) ? parts[6] : "Player";
                runGameLaunch(req);
                return;
            }

            int major = Integer.parseInt(line);
            installSelected(manager, JavaRuntimeManager.JavaMajorVersion.fromMajor(major));
        } catch (Exception e) {
            System.out.println("Entrada no valida: " + e.getMessage());
        }
    }

    private static void printJavaMenu(JavaRuntimeManager manager) {
        System.out.println("=== Hyper Desktop Launcher - Runtimes Java ===");
        for (JavaRuntimeManager.JavaMajorVersion v : JavaRuntimeManager.JavaMajorVersion.values()) {
            boolean installed = manager.isInstalled(v);
            System.out.println("Java " + v.major + ": " + (installed ? "Instalado" : "No instalado"));
        }
    }

    private static void installSelected(JavaRuntimeManager manager, JavaRuntimeManager.JavaMajorVersion version) {
        try {
            File javaExe = manager.install(version, new JavaRuntimeManager.InstallListener() {
                @Override
                public void onStatus(String message) {
                    System.out.println(message);
                }

                @Override
                public void onProgress(long downloadedBytes, long totalBytes) {
                }
            });
            System.out.println("Ejecutable listo para DesktopGameLauncher: " + javaExe.getAbsolutePath());
        } catch (Exception e) {
            System.out.println("Fallo al instalar Java " + version.major + ": " + e.getMessage());
        }
    }

    private static void runGameLaunch(GameLauncherService.LaunchRequest req) {
        try {
            GameLauncherService service = new GameLauncherService();
            Process process = service.launch(req);
            System.out.println("Proceso iniciado con PID: " + process.pid());
            int exitCode = process.waitFor();
            System.out.println("Proceso finalizado con codigo: " + exitCode);
        } catch (Exception e) {
            System.out.println("Fallo al lanzar el juego: " + e.getMessage());
        }
    }
}
