package raf.pp.codegen;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Jasmin tekst → .class (jasmin.jar) → pokretanje u posebnom JVM procesu. */
public final class JasminRunner {
    private JasminRunner() {}

    public static String run(String jasmin) {
        Path tools = Path.of("tools").toAbsolutePath();
        Path jasminJar = tools.resolve("jasmin-3.0.3.jar");
        Path cupJar = tools.resolve("java_cup-0.9.2.jar");
        if (!Files.isRegularFile(jasminJar) || !Files.isRegularFile(cupJar)) {
            throw new IllegalArgumentException("Nedostaju jasmin-3.0.3.jar i java_cup-0.9.2.jar u " + tools);
        }
        try {
            Path output = Path.of("target", "jasmin").toAbsolutePath();
            Files.createDirectories(output);
            Path source = output.resolve(JasminGenerator.CLASS_NAME + ".j");
            Files.writeString(source, jasmin, StandardCharsets.UTF_8);
            Files.deleteIfExists(output.resolve(JasminGenerator.CLASS_NAME + ".class"));

            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            command(output, java, "-cp", jasminJar + File.pathSeparator + cupJar,
                    "jasmin.Main", "-d", output.toString(), source.toString());
            if (!Files.exists(output.resolve(JasminGenerator.CLASS_NAME + ".class"))) {
                throw new IllegalArgumentException("Jasmin nije napravio .class fajl.");
            }
            // -verify: JVM proverava bytecode pre izvršavanja.
            return command(output, java, "-verify", "-cp", output.toString(), JasminGenerator.CLASS_NAME);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Ne mogu da pokrenem program: " + ex.getMessage(), ex);
        }
    }

    /** Izlaz ide u fajl, pa dug ispis ne može da zaglavi proces. */
    private static String command(Path directory, String... command) throws IOException {
        Path log = directory.resolve("output.txt");
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        try {
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IllegalArgumentException("Izvršavanje je prekinuto posle 5 sekundi (beskonačna petlja?).");
            }
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Izvršavanje je prekinuto.", ex);
        }
        String text = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
        if (process.exitValue() != 0) {
            throw new IllegalArgumentException("Greška (kod " + process.exitValue() + "):\n" + text);
        }
        return text;
    }
}