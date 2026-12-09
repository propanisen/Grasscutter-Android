import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Builds the patched game: the official Genshin Impact 7.2.0 XAPK with our launcher module and
 * AnimeGamesProxy embedded by LSPatch. Needs only Java 17 or newer, on Windows, Linux and macOS.
 *
 * <p>Run it from the repository folder, the same on every system: {@code java Build.java}, or
 * {@code java Build.java install} to install the result on the phone with adb right after.
 */
public final class Build {
    static final String XAPK_SHA256 =
            "c726da0ea269508e74f5a8d365533368c22e732d811f158561a090db9b8f3b0e";
    static final String AGP_NAME = "AnimeGamesProxy-release_4.6.apk";
    static final String AGP_URL =
            "https://github.com/Xuoos/AnimeGamesProxy/releases/download/4.6/" + AGP_NAME;
    static final String AGP_SHA256 =
            "7d275ba78ecbf1e0a3eac924407ae948e70e9bce93ea2d0df4a3719e4549d040";
    static final Path LSPATCH = Path.of("third_party", "lspatch", "lspatch-v1.2-492-release.jar");
    static final Path APKSIG = Path.of("third_party", "apksig", "apksig-8.13.2.jar");
    static final Path MODULE = Path.of("module", "grasscutter-launcher.apk");
    static final Path APK = Path.of("apk");
    static final Path XAPK_DIR = APK.resolve("xapk");
    static final Path BASE = XAPK_DIR.resolve("com.miHoYo.GenshinImpact.apk");
    static final Path KEYSTORE = Path.of("keystore", "grasscutter-android.jks");
    static final Path PASSWORD = Path.of("keystore", "password.txt");
    static final String ALIAS = "grasscutter";
    static final Path WORK = Path.of("work");
    static final Path OUT = Path.of("out");

    public static void main(String[] args) throws Exception {
        if (Runtime.version().feature() < 17) {
            System.err.println("ERROR: Java 17 or newer is needed, this is Java "
                    + Runtime.version().feature() + ". Get it e.g. from https://adoptium.net");
            System.exit(1);
        }
        if (!Files.isDirectory(Path.of("module"))) {
            System.err.println("ERROR: run this in the repository folder: java Build.java");
            System.exit(1);
        }
        try {
            run();
            if (List.of(args).contains("install")) install();
        } catch (Failure f) {
            System.err.println();
            System.err.println("ERROR: " + f.getMessage());
            System.exit(1);
        }
    }

    static void run() throws Exception {
        need(Files.isRegularFile(LSPATCH), "missing " + LSPATCH + "; is the repository complete?");
        need(Files.isRegularFile(MODULE), "missing " + MODULE + "; is the repository complete?");
        unpackXapk();
        Path agp = download(APK.resolve(AGP_NAME), AGP_URL, AGP_SHA256);
        String password = keystore();

        step("LSPatch: official APK + launcher module + AnimeGamesProxy");
        Path lspatchOut = WORK.resolve("lspatch");
        deleteTree(lspatchOut);
        Files.createDirectories(lspatchOut);
        exec(java(), "-jar", LSPATCH.toString(),
                "-m", MODULE.toString(), "-m", agp.toString(),
                "--cleartext", "-l", "2",
                "-k", KEYSTORE.toString(), password, ALIAS, password,
                "-o", lspatchOut.toString(), "-f", BASE.toString());
        Files.createDirectories(OUT);
        try (var old = Files.newDirectoryStream(OUT, "*.apk")) {
            for (Path p : old) Files.delete(p);
        }
        Path patched;
        try (var found = Files.newDirectoryStream(lspatchOut, "*.apk")) {
            patched = found.iterator().next();
        }
        Files.copy(patched, OUT.resolve("com.miHoYo.GenshinImpact.apk"),
                StandardCopyOption.REPLACE_EXISTING);

        step("Sign the other APKs of the XAPK with the same key");
        List<Path> splits = new ArrayList<>();
        try (var found = Files.newDirectoryStream(XAPK_DIR, "*.apk")) {
            for (Path p : found) if (!p.equals(BASE)) splits.add(p);
        }
        Signer signer = new Signer(password);
        for (Path split : splits) {
            System.out.println("  " + split.getFileName());
            signer.sign(split, OUT.resolve(split.getFileName()));
        }

        System.out.println();
        System.out.println("Done. The APKs are in " + OUT.toAbsolutePath() + ":");
        try (var found = Files.newDirectoryStream(OUT, "*.apk")) {
            for (Path p : found) System.out.println("  " + p.getFileName());
        }
        System.out.println();
        System.out.println("Install them together, with the phone connected by USB:");
        System.out.println("  java Build.java install");
        System.out.println("or");
        System.out.println("  adb install-multiple -r " + String.join(" ", outApks()));
    }

    /** Installs the three APKs on the phone connected by USB, with adb from the PATH. */
    static void install() throws Exception {
        step("Install on the phone (adb install-multiple)");
        List<String> command = new ArrayList<>(List.of("adb", "install-multiple", "-r"));
        command.addAll(outApks());
        try {
            exec(command.toArray(String[]::new));
        } catch (IOException e) {
            throw new Failure("adb was not found. Install the Android SDK Platform-Tools and add"
                    + " the folder to PATH, or install the APKs another way.");
        }
    }

    /** Unpacks the three APKs from the XAPK into apk/xapk/, unless that was done already. */
    static void unpackXapk() throws Exception {
        if (Files.isRegularFile(BASE)) return;
        Path xapk = null;
        try (var found = Files.newDirectoryStream(APK, "*.xapk")) {
            for (Path p : found) xapk = p;
        } catch (IOException e) {
            // apk/ is missing; reported below.
        }
        need(xapk != null, "put the official Genshin Impact 7.2.0 XAPK into the apk folder ("
                + APK.toAbsolutePath() + ")");
        step("Check " + xapk.getFileName());
        if (!sha256(xapk).equals(XAPK_SHA256)) {
            System.out.println("  WARNING: this is not the tested XAPK. The build goes on, but"
                    + " the game may not work.");
        }
        step("Unpack " + xapk.getFileName());
        Files.createDirectories(XAPK_DIR);
        try (ZipFile zip = new ZipFile(xapk.toFile())) {
            for (ZipEntry e : java.util.Collections.list(zip.entries())) {
                String name = e.getName();
                if (e.isDirectory() || name.contains("/") || name.contains("\\")
                        || !name.endsWith(".apk")) {
                    continue;
                }
                System.out.println("  " + name);
                try (InputStream in = zip.getInputStream(e)) {
                    Files.copy(in, XAPK_DIR.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        need(Files.isRegularFile(BASE), "the XAPK holds no com.miHoYo.GenshinImpact.apk");
    }

    /** Downloads url to file unless it is there, and checks its SHA-256. */
    static Path download(Path file, String url, String sha256) throws Exception {
        if (!Files.isRegularFile(file)) {
            step("Download " + file.getFileName());
            Files.createDirectories(file.getParent());
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpResponse<Path> res = client.send(HttpRequest.newBuilder(URI.create(url)).build(),
                    HttpResponse.BodyHandlers.ofFile(file));
            if (res.statusCode() != 200) {
                Files.deleteIfExists(file);
                throw new Failure("download failed with HTTP " + res.statusCode() + ": " + url);
            }
        }
        if (!sha256(file).equals(sha256)) {
            throw new Failure(file + " is not the tested file. Delete it and build again.");
        }
        return file;
    }

    /** Makes the signing key on the first build; returns its password. */
    static String keystore() throws Exception {
        if (!Files.isRegularFile(PASSWORD)) {
            need(!Files.exists(KEYSTORE), KEYSTORE + " exists, but " + PASSWORD + " is missing");
            byte[] random = new byte[18];
            new SecureRandom().nextBytes(random);
            Files.createDirectories(PASSWORD.getParent());
            Files.writeString(PASSWORD,
                    Base64.getUrlEncoder().withoutPadding().encodeToString(random));
        }
        String password = Files.readString(PASSWORD, StandardCharsets.UTF_8).trim();
        if (!Files.isRegularFile(KEYSTORE)) {
            step("Make a new signing key: " + KEYSTORE);
            exec(tool("keytool"), "-genkeypair", "-keystore", KEYSTORE.toString(),
                    "-storetype", "PKCS12", "-alias", ALIAS, "-keyalg", "RSA", "-keysize", "2048",
                    "-validity", "10000", "-dname", "CN=Grasscutter Android",
                    "-storepass", password, "-keypass", password);
        }
        return password;
    }

    /**
     * Signs APKs with apksig from third_party/. It is loaded at run time, so the build stays one
     * plain {@code java Build.java} without a class path.
     */
    static final class Signer {
        final ClassLoader loader;
        final Object config;

        Signer(String password) throws Exception {
            need(Files.isRegularFile(APKSIG), "missing " + APKSIG + "; is the repository complete?");
            loader = new URLClassLoader(new URL[] {APKSIG.toUri().toURL()});
            KeyStore ks = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(KEYSTORE)) {
                ks.load(in, password.toCharArray());
            }
            PrivateKey key = (PrivateKey) ks.getKey(ALIAS, password.toCharArray());
            X509Certificate cert = (X509Certificate) ks.getCertificate(ALIAS);
            Class<?> keyConfig = cls("com.android.apksig.KeyConfig");
            Object jca = cls("com.android.apksig.KeyConfig$Jca")
                    .getConstructor(PrivateKey.class).newInstance(key);
            Object builder = cls("com.android.apksig.ApkSigner$SignerConfig$Builder")
                    .getConstructor(String.class, keyConfig, List.class)
                    .newInstance(ALIAS, jca, List.of(cert));
            config = builder.getClass().getMethod("build").invoke(builder);
        }

        void sign(Path in, Path out) throws Exception {
            Object b = cls("com.android.apksig.ApkSigner$Builder")
                    .getConstructor(List.class).newInstance(List.of(config));
            b.getClass().getMethod("setInputApk", File.class).invoke(b, in.toFile());
            b.getClass().getMethod("setOutputApk", File.class).invoke(b, out.toFile());
            Object signer = b.getClass().getMethod("build").invoke(b);
            signer.getClass().getMethod("sign").invoke(signer);
        }

        Class<?> cls(String name) throws ClassNotFoundException {
            return Class.forName(name, true, loader);
        }
    }

    static List<String> outApks() throws IOException {
        List<String> names = new ArrayList<>();
        try (var found = Files.newDirectoryStream(OUT, "*.apk")) {
            for (Path p : found) names.add(OUT.resolve(p.getFileName()).toString());
        }
        return names;
    }

    static String sha256(Path file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buf = new byte[1 << 20];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    static String java() {
        return tool("java");
    }

    /** A tool from the JDK that runs this program, so PATH does not matter. */
    static String tool(String name) {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        Path p = Path.of(System.getProperty("java.home"), "bin", windows ? name + ".exe" : name);
        return Files.isRegularFile(p) ? p.toString() : name;
    }

    static void exec(String... command) throws Exception {
        Process p = new ProcessBuilder(command).inheritIO().start();
        int code = p.waitFor();
        if (code != 0) throw new Failure(new File(command[0]).getName() + " failed (exit " + code + ")");
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            for (Path p : walk.sorted((a, b) -> b.compareTo(a)).toList()) Files.delete(p);
        }
    }

    static void step(String text) {
        System.out.println("== " + text);
    }

    static void need(boolean ok, String message) {
        if (!ok) throw new Failure(message);
    }

    static final class Failure extends RuntimeException {
        Failure(String message) {
            super(message);
        }
    }
}
