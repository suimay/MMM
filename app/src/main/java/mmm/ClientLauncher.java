package mmm;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.jar.*;
import javax.swing.JOptionPane;
import javax.tools.ToolProvider;

/** Launches source checkouts from a fresh build without replacing an archive in use. */
public final class ClientLauncher {
  private ClientLauncher() {}

  // Also runs directly with Java's source-file launcher, before a cached MMM.jar is loaded.
  public static void main(String[] args) {
    try {
      if (args.length == 0) throw new IOException("프로젝트 폴더를 지정해 주세요.");
      launch(Path.of(args[0]), Arrays.copyOfRange(args, 1, args.length));
    } catch (Exception error) {
      report(error);
      System.exit(1);
    }
  }

  static boolean relaunchIfNeeded(String[] args) throws Exception {
    Path location = Path.of(ClientLauncher.class.getProtectionDomain()
        .getCodeSource().getLocation().toURI());
    Path root = sourceRoot(location);
    if (root != null) { launch(root, args); return true; }
    Module desktop = ModuleLayer.boot().findModule("java.desktop").orElseThrow();
    if (!desktop.getPackages().contains("com.sun.media.sound")
        || desktop.isExported("com.sun.media.sound", ClientLauncher.class.getModule())) return false;
    // Packaged JARs and IDE launches need the same per-instance audio configuration.
    // Adding the export here preserves the existing Mac/Windows launch scripts.
    List<String> entry = Files.isRegularFile(location) ? List.of("-jar", location.toString())
        : List.of("-cp", System.getProperty("java.class.path"), "mmm.MMM");
    start(entry, Path.of(System.getProperty("user.home"), ".mmm", "logs", "client-startup"), args);
    return true;
  }

  static Path sourceRoot(Path jar) {
    jar = jar.toAbsolutePath().normalize();
    Path output = jar.getParent();
    if (output == null || !(output.endsWith("build") || output.endsWith("target"))) return null;
    Path app = output.getParent();
    if (app == null || !app.endsWith("app")) return null;
    String name = jar.getFileName().toString();
    if (!Set.of("MMM.jar", "MMM-client.jar", "client-latest.jar").contains(name)) return null;
    Path root = app.getParent();
    return isSourceRoot(root) ? root : null;
  }

  private static boolean isSourceRoot(Path root) {
    return root != null && Files.isRegularFile(root.resolve("pom.xml"))
        && Files.isDirectory(root.resolve("app/src/main/java"))
        && Files.isDirectory(root.resolve("shared/src/main/java"));
  }

  static Process launch(Path root, String[] args) throws Exception {
    root = root.toAbsolutePath().normalize();
    Path jar = snapshot(root, resolve(root));
    return start(List.of("-jar", jar.toString()), root.resolve("app/build/client-runtime/logs"), args);
  }

  private static Process start(List<String> entry, Path logs, String[] args) throws IOException {
    Path bin = Path.of(System.getProperty("java.home"), "bin");
    Path javaExecutable = bin.resolve(System.getProperty("os.name").startsWith("Windows") ? "javaw.exe" : "java");
    List<String> command = new ArrayList<>(List.of(javaExecutable.toString()));
    // Retain explicit data-location, font and audio properties when adding the module option.
    for (String option : java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments())
      if (option.startsWith("-D") && !option.startsWith("-Djdk.internal.")) command.add(option);
    if (ModuleLayer.boot().findModule("java.desktop").orElseThrow().getPackages().contains("com.sun.media.sound"))
      command.add("--add-exports=java.desktop/com.sun.media.sound=ALL-UNNAMED");
    command.addAll(entry);
    command.addAll(Arrays.asList(args));
    Files.createDirectories(logs);
    Path log = Files.createTempFile(logs, "client-", ".log");
    return new ProcessBuilder(command).redirectErrorStream(true)
        .redirectOutput(log.toFile()).start();
  }

  static Path resolve(Path root) throws Exception {
    if (!isSourceRoot(root)) throw new IOException("MMM 소스 프로젝트 폴더를 찾을 수 없습니다: " + root);
    Path newest = null;
    for (String relative : List.of("app/target/MMM-client.jar", "app/build/MMM.jar", "app/build/client-latest.jar")) {
      Path candidate = root.resolve(relative);
      if (isClientJar(candidate) && (newest == null
          || Files.getLastModifiedTime(candidate).compareTo(Files.getLastModifiedTime(newest)) > 0)) newest = candidate;
    }
    long sourceTime = 0;
    for (String relative : List.of("app/src/main/java", "shared/src/main/java", "app/resources")) {
      Path folder = root.resolve(relative);
      if (!Files.isDirectory(folder)) continue;
      try (var paths = Files.walk(folder)) {
        for (Path file : paths.filter(Files::isRegularFile).toList())
          sourceTime = Math.max(sourceTime, Files.getLastModifiedTime(file).toMillis());
      }
    }
    if (newest != null && Files.getLastModifiedTime(newest).toMillis() >= sourceTime) return newest;
    return build(root);
  }

  private static boolean isClientJar(Path path) {
    if (!Files.isRegularFile(path)) return false;
    try (JarFile jar = new JarFile(path.toFile())) {
      return jar.getManifest() != null && "mmm.MMM".equals(jar.getManifest()
          .getMainAttributes().getValue(Attributes.Name.MAIN_CLASS)) && jar.getEntry("mmm/MMM.class") != null;
    } catch (IOException error) { return false; }
  }

  private static Path build(Path root) throws Exception {
    var compiler = ToolProvider.getSystemJavaCompiler();
    if (compiler == null) throw new IOException("최신 소스를 실행하려면 JDK 21 이상이 필요합니다. JDK를 설치하거나 최신 실행 묶음을 받아주세요.");
    Path build = root.resolve("app/build");
    Files.createDirectories(build);
    Path staging = Files.createTempDirectory(build, "client-compile-");
    Path classes = Files.createDirectory(staging.resolve("classes"));
    List<Path> sources = new ArrayList<>();
    for (String relative : List.of("app/src/main/java", "shared/src/main/java")) {
      try (var files = Files.walk(root.resolve(relative))) {
        sources.addAll(files.filter(p -> p.toString().endsWith(".java")).sorted().toList());
      }
    }
    StringWriter diagnostics = new StringWriter();
    try (var manager = compiler.getStandardFileManager(null, Locale.ROOT, java.nio.charset.StandardCharsets.UTF_8)) {
      boolean ok = compiler.getTask(diagnostics, manager, null,
          List.of("--release", "21", "-encoding", "UTF-8", "-proc:none", "-d", classes.toString()),
          null, manager.getJavaFileObjectsFromPaths(sources)).call();
      if (!ok) throw new IOException("최신 앱 빌드에 실패했습니다.\n" + diagnostics);
    }
    Path resources = root.resolve("app/resources");
    if (Files.isDirectory(resources)) {
      try (var files = Files.walk(resources)) {
        for (Path file : files.filter(Files::isRegularFile).toList()) {
          Path destination = classes.resolve(resources.relativize(file));
          Files.createDirectories(destination.getParent());
          Files.copy(file, destination, StandardCopyOption.REPLACE_EXISTING);
        }
      }
    }
    Manifest manifest = new Manifest();
    manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "mmm.MMM");
    Path archive = staging.resolve("MMM.jar");
    try (var jar = new JarOutputStream(Files.newOutputStream(archive), manifest);
         var files = Files.walk(classes)) {
      for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
        String name = classes.relativize(file).toString().replace('\\', '/');
        if (name.equalsIgnoreCase("META-INF/MANIFEST.MF")) continue;
        jar.putNextEntry(new JarEntry(name));
        Files.copy(file, jar);
        jar.closeEntry();
      }
    }
    Path result = build.resolve("client-latest.jar");
    try { Files.move(archive, result, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
    catch (AtomicMoveNotSupportedException error) { Files.move(archive, result, StandardCopyOption.REPLACE_EXISTING); }
    return result;
  }

  static Path snapshot(Path root, Path source) throws Exception {
    // Hash the actual copy so a concurrent build cannot give a snapshot the wrong identity.
    Path runtime = root.resolve("app/build/client-runtime");
    Files.createDirectories(runtime);
    Path temporary = Files.createTempFile(runtime, "copy-", ".jar");
    try {
      Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (var stream = Files.newInputStream(temporary)) {
        byte[] buffer = new byte[65536];
        for (int size; (size = stream.read(buffer)) >= 0;) digest.update(buffer, 0, size);
      }
      String hash = HexFormat.of().formatHex(digest.digest());
      Path folder = runtime.resolve(hash);
      Files.createDirectories(folder);
      Path result = folder.resolve("MMM.jar");
      if (!Files.exists(result)) {
        try { Files.move(temporary, result); }
        catch (FileAlreadyExistsException ignored) { /* An identical concurrent launch won. */ }
      }
      return result;
    } finally { Files.deleteIfExists(temporary); }
  }

  static void report(Exception error) {
    error.printStackTrace();
    if (!GraphicsEnvironment.isHeadless()) JOptionPane.showMessageDialog(null,
        error.getMessage(), "MMM · 앱 실행 확인", JOptionPane.ERROR_MESSAGE);
  }
}
