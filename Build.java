import java.io.BufferedOutputStream;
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
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Builds the patched game: the official 7.3.0 XAPK with our launcher module and
 * AnimeGamesProxy embedded by LSPatch. Needs only Java 17 or newer, on Windows, Linux and macOS.
 *
 * <p>The XAPK goes into apk/src/, the finished APKs land in apk/, everything in between in
 * apk/build/.
 *
 * <p>Run it from the repository folder, the same on every system: {@code java Build.java}, or
 * {@code java Build.java install} to install the result on the phone with adb right after.
 */
public final class Build {
    static final String XAPK_SHA256 =
            "fd0a96e226fb86fea562cd51de9d3daebeacb52eef9e2275e49837681b649b9b";
    static final String AGP_NAME = "AnimeGamesProxy-release_4.6.apk";
    static final String AGP_URL =
            "https://github.com/Xuoos/AnimeGamesProxy/releases/download/4.6/" + AGP_NAME;
    static final String AGP_SHA256 =
            "7d275ba78ecbf1e0a3eac924407ae948e70e9bce93ea2d0df4a3719e4549d040";
    /** The name under the app icon, so it is not mistaken for the official game. */
    static final String APP_NAME = "Grasscutter 7.3.0";
    static final String GAME_ID = "com.miHoYo.GenshinImpact";
    /**
     * Our own app id, so the app stands next to the official game and no update of that game can
     * replace it. As long as GAME_ID, so it can be swapped inside the binary manifest. The module
     * knows it too (Entry.OURS).
     */
    static final String APP_ID = "org.grasscutter.game_730";
    /** A provider name with the game's Facebook number. Android allows each name only once. */
    static final String PROVIDER = "FacebookContentProvider611106306401634";
    static final String OUR_PROVIDER = "FacebookContentProvider720720720720720";
    static final Path LSPATCH = Path.of("third_party", "lspatch", "lspatch-v1.2-492-release.jar");
    static final Path APKSIG = Path.of("third_party", "apksig", "apksig-8.13.2.jar");
    static final Path MODULE = Path.of("module", "grasscutter-launcher.apk");
    /** The finished APKs land here; inputs go to apk/src/, intermediate files to apk/build/. */
    static final Path APK = Path.of("apk");
    static final Path SRC = APK.resolve("src");
    static final Path WORK = APK.resolve("build");
    static final Path XAPK_DIR = WORK.resolve("xapk");
    /** Names the XAPK that XAPK_DIR was unpacked from, so a new XAPK is unpacked again. */
    static final Path XAPK_SOURCE = XAPK_DIR.resolve("unpacked-from.txt");
    static final Path BASE = XAPK_DIR.resolve("com.miHoYo.GenshinImpact.apk");
    static final Path KEYSTORE = Path.of("keystore", "grasscutter-android.jks");
    static final Path PASSWORD = Path.of("keystore", "password.txt");
    static final String ALIAS = "grasscutter";
    static final Path OUT = APK;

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
        moveOldInputs();
        unpackXapk();
        Path agp = download(SRC.resolve(AGP_NAME), AGP_URL, AGP_SHA256);
        String password = keystore();

        step("LSPatch: official APK + launcher module + AnimeGamesProxy");
        Path lspatchOut = WORK.resolve("lspatch");
        deleteTree(lspatchOut);
        Files.createDirectories(lspatchOut);
        exec(java(), "-jar", LSPATCH.toString(),
                "-m", MODULE.toString(), "-m", agp.toString(),
                "--cleartext", "-l", "2", "--name", APP_NAME,
                "-k", KEYSTORE.toString(), password, ALIAS, password,
                "-o", lspatchOut.toString(), "-f", BASE.toString());
        Files.createDirectories(OUT);
        for (String old : outApks()) Files.delete(Path.of(old));
        Path patched;
        try (var found = Files.newDirectoryStream(lspatchOut, "*.apk")) {
            patched = found.iterator().next();
        }

        // After LSPatch, because LSPatch reads the official signature from the untouched APK.
        step("Give the APKs the app id " + APP_ID + " and sign them");
        Path renamed = WORK.resolve("renamed.apk");
        Signer signer = new Signer(password);
        try (var found = Files.newDirectoryStream(XAPK_DIR, "*.apk")) {
            for (Path p : found) {
                boolean base = p.equals(BASE);
                String name = base ? APP_ID + ".apk" : p.getFileName().toString();
                System.out.println("  " + name);
                rename(base ? patched : p, renamed);
                signer.sign(renamed, OUT.resolve(name));
            }
        }
        Files.deleteIfExists(renamed);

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

    /** Moves inputs of the old layout (straight in apk/) into apk/src/. */
    static void moveOldInputs() throws IOException {
        if (!Files.isDirectory(APK)) return;
        List<Path> old = new ArrayList<>();
        try (var found = Files.newDirectoryStream(APK, "*.xapk")) {
            for (Path p : found) old.add(p);
        }
        if (Files.isRegularFile(APK.resolve(AGP_NAME))) old.add(APK.resolve(AGP_NAME));
        if (old.isEmpty()) return;
        step("Move the downloaded files into " + SRC);
        Files.createDirectories(SRC);
        for (Path p : old) {
            System.out.println("  " + p.getFileName());
            Files.move(p, SRC.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Unpacks the APKs from the XAPK into apk/build/xapk/, unless that XAPK was unpacked already. */
    static void unpackXapk() throws Exception {
        List<Path> xapks = new ArrayList<>();
        try (var found = Files.newDirectoryStream(SRC, "*.xapk")) {
            for (Path p : found) xapks.add(p);
        } catch (IOException e) {
            // apk/src/ is missing; reported below.
        }
        need(!xapks.isEmpty(), "put the official 7.3.0 XAPK of the game into the folder "
                + SRC.toAbsolutePath());
        need(xapks.size() == 1, "there are " + xapks.size() + " XAPKs in " + SRC.toAbsolutePath()
                + "; keep only the one to build");
        Path xapk = xapks.get(0);
        step("Check " + xapk.getFileName());
        String sum = sha256(xapk);
        if (!sum.equals(XAPK_SHA256)) {
            System.out.println("  WARNING: this is not the tested XAPK. The build goes on, but"
                    + " the game may not work.");
        }
        String source = xapk.getFileName() + " " + sum;
        if (Files.isRegularFile(BASE) && Files.isRegularFile(XAPK_SOURCE)
                && Files.readString(XAPK_SOURCE).trim().equals(source)) {
            return;
        }
        step("Unpack " + xapk.getFileName());
        deleteTree(XAPK_DIR);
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
        Files.writeString(XAPK_SOURCE, source + "\n");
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

    /** Copies an APK with our app id in its manifest and without its old signature. */
    static void rename(Path in, Path out) throws Exception {
        try (ZipFile zip = new ZipFile(in.toFile());
                ZipOutputStream to = new ZipOutputStream(
                        new BufferedOutputStream(Files.newOutputStream(out), 1 << 20))) {
            for (ZipEntry e : java.util.Collections.list(zip.entries())) {
                String name = e.getName();
                if (name.matches("META-INF/[^/]+\\.(SF|RSA|DSA|EC|MF)")) continue;
                ZipEntry copy = new ZipEntry(name);
                copy.setMethod(e.getMethod());
                copy.setTime(e.getTime());
                byte[] manifest = null;
                if (name.equals("AndroidManifest.xml")) {
                    try (InputStream from = zip.getInputStream(e)) {
                        manifest = from.readAllBytes();
                    }
                    need(replace(manifest, GAME_ID, APP_ID) > 0,
                            "no app id found in the manifest of " + in);
                    replace(manifest, PROVIDER, OUR_PROVIDER);
                }
                if (e.getMethod() == ZipEntry.STORED) {
                    long crc = e.getCrc();
                    if (manifest != null) {
                        CRC32 sum = new CRC32();
                        sum.update(manifest);
                        crc = sum.getValue();
                    }
                    copy.setSize(e.getSize());
                    copy.setCrc(crc);
                }
                to.putNextEntry(copy);
                if (manifest != null) {
                    to.write(manifest);
                } else {
                    try (InputStream from = zip.getInputStream(e)) {
                        from.transferTo(to);
                    }
                }
                to.closeEntry();
            }
        }
    }

    /** Swaps a text for one of the same length, as UTF-8 and UTF-16; returns how often. */
    static int replace(byte[] data, String from, String to) {
        need(from.length() == to.length(), from + " and " + to + " differ in length");
        int count = 0;
        for (var charset : List.of(StandardCharsets.UTF_8, StandardCharsets.UTF_16LE)) {
            byte[] a = from.getBytes(charset);
            byte[] b = to.getBytes(charset);
            for (int i = 0; i + a.length <= data.length; i++) {
                if (!Arrays.equals(data, i, i + a.length, a, 0, a.length)) continue;
                System.arraycopy(b, 0, data, i, b.length);
                count++;
            }
        }
        return count;
    }

    /** The finished APKs in apk/: ours plus the game's split APKs, nothing else of that folder. */
    static List<String> outApks() throws IOException {
        List<String> names = new ArrayList<>();
        try (var found = Files.newDirectoryStream(XAPK_DIR, "*.apk")) {
            for (Path p : found) {
                Path out = OUT.resolve(p.equals(BASE) ? APP_ID + ".apk" : p.getFileName().toString());
                if (Files.isRegularFile(out)) names.add(out.toString());
            }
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
