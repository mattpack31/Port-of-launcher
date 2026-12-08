package net.hyper.desktop;

import java.io.File;
import java.util.Scanner;

public class JavaSettingsCli {

    public static void printJavaMenu(JavaRuntimeManager manager) {
        System.out.println("=== Configuracion -> Java ===");
        for (JavaRuntimeManager.JavaMajorVersion v : manager.getSupportedVersions()) {
            boolean installed = manager.isInstalled(v);
            String status = installed ? "[Instalado]" : "[No instalado]";
            System.out.println("  - Java " + v.major + " " + status + " : " + v.label);
        }
    }

    public static void main(String[] args) {
        File baseDir = new File(System.getProperty("user.home"), ".hyper-desktop-launcher");
        JavaRuntimeManager manager = new JavaRuntimeManager(baseDir);

        if (args.length > 0) {
            int major = Integer.parseInt(args[0]);
            installSelected(manager, JavaRuntimeManager.JavaMajorVersion.fromMajor(major));
            return;
        }

        printJavaMenu(manager);
        System.out.print("Elige version a instalar (8, 17, 21, 25) o Enter para salir: ");

        try (Scanner scanner = new Scanner(System.in)) {
            if (!scanner.hasNextLine()) return;
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) return;
            int major = Integer.parseInt(line);
            installSelected(manager, JavaRuntimeManager.JavaMajorVersion.fromMajor(major));
        } catch (Exception e) {
            System.out.println("Entrada no valida: " + e.getMessage());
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
                    // Progreso silencioso en consola para no saturar Termux
                }
            });
            System.out.println("Ejecutable listo para DesktopGameLauncher: " + javaExe.getAbsolutePath());
        } catch (Exception e) {
            System.out.println("Fallo al instalar Java " + version.major + ": " + e.getMessage());
        }
    }
}
