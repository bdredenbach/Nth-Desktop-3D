import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.jar.JarFile;

/** Offline check after signing. Takes only public data and two local bundles. JDK 17+. */
class VerifyUpload {
    private static void require(boolean ok, String message) {
        if (!ok) throw new SecurityException(message);
    }

    private static String sha256(InputStream in) throws Exception {
        try (in) {
            var hash = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) != -1;) hash.update(buffer, 0, n);
            return HexFormat.of().formatHex(hash.digest());
        }
    }

    private static Map<String, String> payload(Path file, String certificate) throws Exception {
        var hashes = new TreeMap<String, String>();
        var seen = new HashSet<String>();
        String sf = null, block = null;
        try (var jar = new JarFile(file.toFile(), true)) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                String name = entry.getName();
                require(seen.add(name), "Duplicate entry: " + name);
                if (entry.isDirectory()) continue;
                if (name.toUpperCase(Locale.ROOT).startsWith("META-INF/")) {
                    require(certificate != null, "Unexpected unsigned bundle metadata");
                    if (name.equals("META-INF/MANIFEST.MF")) continue;
                    if (name.matches("META-INF/[A-Z0-9_-]{1,8}\\.SF")) {
                        require(sf == null, "Multiple signature files");
                        sf = name.substring(0, name.lastIndexOf('.'));
                    } else {
                        require(block == null && name.matches("META-INF/[A-Z0-9_-]{1,8}\\.(RSA|DSA|EC)"),
                                "Unexpected signature block or metadata: " + name);
                        block = name.substring(0, name.lastIndexOf('.'));
                    }
                    continue;
                }
                // Reading to EOF triggers JAR signature verification for this entry.
                hashes.put(name, sha256(jar.getInputStream(entry)));
                if (certificate == null) continue;
                var signers = entry.getCodeSigners();
                require(signers != null && signers.length == 1, "Expected one signer: " + name);
                var cert = (X509Certificate) signers[0].getSignerCertPath().getCertificates().get(0);
                cert.checkValidity();
                var digest = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
                require(certificate.equals(HexFormat.of().formatHex(digest)), "Unexpected upload certificate");
            }
        }
        if (certificate != null) {
            require(seen.contains("META-INF/MANIFEST.MF") && sf != null && sf.equals(block),
                    "Missing or mismatched signature metadata");
        }
        require(hashes.containsKey("base/manifest/AndroidManifest.xml") && hashes.containsKey("BundleConfig.pb"),
                "Expected Android App Bundle");
        return hashes;
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 4) throw new IllegalArgumentException(
                "Usage: java tools/VerifyUpload.java unsigned.aab signed.aab reviewed-sha256 certificate-sha256");
        var original = Path.of(args[0]);
        var signed = Path.of(args[1]);
        String cert = args[3].replace(":", "").toLowerCase(Locale.ROOT);
        require(cert.matches("[0-9a-f]{64}"), "Invalid certificate fingerprint");
        require(sha256(Files.newInputStream(original)).equalsIgnoreCase(args[2]), "Wrong reviewed input");
        var expected = payload(original, null);
        require(expected.equals(payload(signed, cert)), "Signed contents differ from reviewed input");
        System.out.println("Verified " + expected.size() + " signed payload entries");
        System.out.println("Upload certificate SHA-256 " + cert);
        System.out.println("Signed bundle SHA-256 " + sha256(Files.newInputStream(signed)));
    }
}
