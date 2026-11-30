package mmm;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

/** Exercises real compilation, fresh archive selection and the spawned JVM, without opening a UI. */
public final class ClientLauncherTest {
  public static void main(String[] args) throws Exception {
    Path root = Files.createTempDirectory("mmm launcher 한글 ").toAbsolutePath();
    Files.writeString(root.resolve("pom.xml"), "<project/>");
    Path sources = Files.createDirectories(root.resolve("app/src/main/java/mmm"));
    Files.createDirectories(root.resolve("shared/src/main/java"));
    Path resources = Files.createDirectories(root.resolve("app/resources"));
    Files.writeString(resources.resolve("sample.txt"), "resources kept");
    Path source = sources.resolve("MMM.java");
    Files.writeString(source, """
        package mmm;
        public class MMM {
          public static void main(String[] args) throws Exception {
            java.nio.file.Files.write(java.nio.file.Path.of(args[0]),
                java.util.Arrays.asList(args), java.nio.charset.StandardCharsets.UTF_8);
            java.nio.file.Files.writeString(java.nio.file.Path.of(args[0] + ".cwd"),
                System.getProperty("user.dir"));
          }
        }
        """);
    Path cache = ClientLauncher.resolve(root);
    assert cache.equals(root.resolve("app/build/client-latest.jar"));
    try (JarFile jar = new JarFile(cache.toFile())) {
      assert jar.getEntry("mmm/MMM.class") != null;
      assert new String(jar.getInputStream(jar.getJarEntry("sample.txt")).readAllBytes(),
          StandardCharsets.UTF_8).equals("resources kept");
    }
    assert ClientLauncher.sourceRoot(cache).equals(root);
    assert ClientLauncher.sourceRoot(root.resolve("app/build/client-runtime/hash/MMM.jar")) == null;
    assert ClientLauncher.sourceRoot(root.resolve("downloads/client/build/MMM.jar")) == null;
    assert ClientLauncher.sourceRoot(root.resolve("build/MMM.jar")) == null;

    Path legacy = root.resolve("app/build/MMM.jar");
    Files.copy(cache, legacy);
    Files.setLastModifiedTime(legacy, FileTime.fromMillis(1000));
    Path maven = root.resolve("app/target/MMM-client.jar");
    Files.createDirectories(maven.getParent());
    Files.copy(cache, maven);
    long timestamp = System.currentTimeMillis() + 10000;
    Files.setLastModifiedTime(maven, FileTime.fromMillis(timestamp));
    assert ClientLauncher.resolve(root).equals(maven) : "new Maven build must beat legacy cache";
    Path snapshot = ClientLauncher.snapshot(root, maven);
    assert snapshot.equals(ClientLauncher.snapshot(root, maven)) : "identical launches reuse the snapshot";
    byte[] runningBytes = Files.readAllBytes(snapshot);
    Files.writeString(maven, "not an archive");
    assert java.util.Arrays.equals(runningBytes, Files.readAllBytes(snapshot));
    assert ClientLauncher.resolve(root).equals(cache) : "invalid candidate must be ignored";

    Files.setLastModifiedTime(cache, FileTime.fromMillis(1000));
    Files.writeString(resources.resolve("sample.txt"), "new resource");
    Path rebuilt = ClientLauncher.resolve(root);
    try (JarFile jar = new JarFile(rebuilt.toFile())) {
      assert new String(jar.getInputStream(jar.getJarEntry("sample.txt")).readAllBytes(),
          StandardCharsets.UTF_8).equals("new resource");
    }
    assert !snapshot.equals(ClientLauncher.snapshot(root, rebuilt)) : "new build gets a separate archive";

    Path report = root.resolve("forwarded arguments 한글.txt");
    String[] forwarded = {report.toString(), "--server=https://example.invalid", "--data=C:\\path with spaces\\", "--connect"};
    Process child = ClientLauncher.launch(root, forwarded);
    assert child.waitFor(30, TimeUnit.SECONDS) : "client child should finish";
    assert child.exitValue() == 0;
    assert Files.readAllLines(report).equals(java.util.Arrays.asList(forwarded)) : "all options must be forwarded exactly";
    assert Files.readString(Path.of(report + ".cwd")).equals(System.getProperty("user.dir"))
        : "relative --data paths must keep their original working directory";
    assert java.util.Arrays.equals(runningBytes, Files.readAllBytes(snapshot));

    Path checkout = Path.of(System.getProperty("user.dir")).toAbsolutePath();
    while (checkout != null && !Files.exists(checkout.resolve("app/src/main/java/mmm/ClientLauncher.java")))
      checkout = checkout.getParent();
    assert checkout != null : "source checkout needed for source-file launcher check";
    Path reportFromSource = root.resolve("source-mode report.txt");
    Path javaExecutable = Path.of(System.getProperty("java.home"), "bin",
        System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java");
    Process bootstrap = new ProcessBuilder(javaExecutable.toString(), "--source", "21",
        checkout.resolve("app/src/main/java/mmm/ClientLauncher.java").toString(), root.toString(),
        reportFromSource.toString(), "--server=https://example.invalid").redirectErrorStream(true)
        .redirectOutput(root.resolve("source-mode.log").toFile()).start();
    assert bootstrap.waitFor(30, TimeUnit.SECONDS) && bootstrap.exitValue() == 0
        : Files.readString(root.resolve("source-mode.log"));
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
    while (!Files.exists(reportFromSource) && System.nanoTime() < deadline) Thread.sleep(50);
    assert Files.readAllLines(reportFromSource).equals(java.util.List.of(
        reportFromSource.toString(), "--server=https://example.invalid"));
    System.out.println("ClientLauncherTest: fresh source/build selection, immutable archives and child arguments passed");
  }
}
