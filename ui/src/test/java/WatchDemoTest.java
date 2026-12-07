import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class WatchDemoSystemTest {
    @TempDir
    Path directory;

    @Test
    void producesEmploymentFilesAndRejectsBadSalary() throws Exception {
        String executable = System.getProperty("os.name").startsWith("Windows")
                ? "java.exe" : "java";
        Path java = Path.of(System.getProperty("java.home"), "bin", executable);
        String classpath = System.getProperty(
                "surefire.test.class.path", System.getProperty("java.class.path"));
        Path log = directory.resolve("watch-demo.log");

        var process = new ProcessBuilder(java.toString(), "-Dfile.encoding=UTF-8",
                "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
                "-cp", classpath, "WatchDemo")
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();

        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS),
                    "WatchDemo не завершился за 20 секунд");
            String output = Files.readString(log);
            assertEquals(0, process.exitValue(), output);
            assertTrue(output.contains("Данные совпадают с исходными"), output);
            assertTrue(output.contains("Запись с нулевым окладом отклонена"), output);

            Path target = directory.resolve("target");
            assertTrue(Files.isRegularFile(target.resolve("employment.json")));
            assertTrue(Files.isRegularFile(target.resolve("employment-updated.xml")));
            Path report = target.resolve("employment-report.html");
            assertTrue(Files.readString(report).contains("1150.00"));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
}