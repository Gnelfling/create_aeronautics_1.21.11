import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Build a fresh mods folder only. Never touch a running profile, save, or global cache. */
public final class Install {
    private static final String PIN = "69001da85abeeac0578fac78e55705f1ca7970e6";
    private static final String ASSETS = "dfdbf7f8961b9f68c9f0bc2bd83010daa491d5dbff89f49a6f0697584c122f88";
    private static final Properties urls = new Properties();

    private static void check(boolean ok, String why) throws IOException {
        if (!ok) throw new IOException(why);
    }

    private static byte[] download(String url, int limit) throws IOException {
        var conn = URI.create(url).toURL().openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(90000);
        conn.setRequestProperty("User-Agent","Aeronautics-Fabric-Installer/1.21.11");
        try (var in = conn.getInputStream()) {
            var data = in.readNBytes(limit + 1);
            check(data.length <= limit, "Download too large");
            return data;
        }
    }

    private static void verified(Path path, byte[] bytes, String hash) throws Exception {
        var md = MessageDigest.getInstance(hash.length() == 64 ? "SHA-256" : "SHA-512");
        check(HexFormat.of().formatHex(md.digest(bytes)).equals(hash), "Checksum mismatch for " + path.getFileName());
        Files.write(path, bytes, StandardOpenOption.CREATE_NEW);
    }

    private static void resources(byte[] zip, Path output) throws Exception {
        var originals = new TreeMap<String,byte[]>();
        int total = 0;
        try (var in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                String key = e.getName();
                if (e.isDirectory() || !key.startsWith("create-aeronautics-fly-" + PIN + "/")) continue;
                key = key.substring(key.indexOf('/') + 1);
                if (!key.matches("(aeronautics|simulated|sable|offroad)/src/(main|generated)/resources/assets/.+")) continue;
                byte[] bytes = in.readNBytes(16_000_001);
                total += bytes.length;
                check(bytes.length <= 16_000_000 && total <= 160_000_000 && originals.put(key,bytes) == null, "Invalid resource archive");
            }
        }
        var digest = MessageDigest.getInstance("SHA-256");
        var sha = MessageDigest.getInstance("SHA-256");
        var files = new TreeMap<String,byte[]>();
        for (var entry : originals.entrySet()) {
            var key = entry.getKey();
            var bytes = entry.getValue();
            digest.update(key.getBytes(UTF_8));
            digest.update((byte)0);
            digest.update(sha.digest(bytes));
            String name = key.substring(key.indexOf("/assets/") + 1);
            if (name.equals("assets/minecraft/atlases/blocks.json") && files.containsKey(name)) {
                String first = new String(files.get(name), UTF_8);
                String second = new String(bytes, UTF_8);
                bytes = (first.substring(0, first.lastIndexOf(']')) + "," + second.substring(second.indexOf('[')+1)).getBytes(UTF_8);
            }
            files.put(name,bytes);
        }
        check(HexFormat.of().formatHex(digest.digest()).equals(ASSETS), "Upstream assets differ from the pinned revision");
        for (String key : List.copyOf(files.keySet())) {
            String[] parts = key.split("/");
            if (parts.length != 5 || !key.contains("/models/item/") || !key.endsWith(".json")) continue;
            String item = parts[4].substring(0,parts[4].length()-5);
            String json = "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + parts[1] + ":item/" + item + "\"}}";
            files.putIfAbsent("assets/" + parts[1] + "/items/" + parts[4], json.getBytes(UTF_8));
        }
        files.put("fabric.mod.json", """
            {"schemaVersion":1,"id":"aeronautics_resources","version":"1.0.0","environment":"*",
             "name":"Local Aeronautics resources (do not distribute)","license":"All Rights Reserved",
             "depends":{"minecraft":"1.21.11","aeronautics":"*"}}
            """.getBytes(UTF_8));
        files.put("NOTICE.txt","Copyright (c) The Simulated Team / The Creators of Aeronautics. All rights reserved. Local use only.".getBytes(UTF_8));
        try (var out = new ZipOutputStream(Files.newOutputStream(output, StandardOpenOption.CREATE_NEW))) {
            for (var file : files.entrySet()) {
                var entry = new ZipEntry(file.getKey());
                entry.setTime(0);
                out.putNextEntry(entry);
                out.write(file.getValue());
                out.closeEntry();
            }
        }
        System.out.println("Verified " + originals.size() + " pinned resources.");
    }

    public static void main(String[] args) throws Exception {
        boolean assets = Arrays.equals(args, new String[]{"--authorized-assets"});
        check(assets || Arrays.equals(args,new String[]{"--server-only"}), "Use --authorized-assets only with permission, or --server-only for tests.");
        try (var config = Install.class.getResourceAsStream("/downloads.properties")) { urls.load(config); }
        var here = Path.of(Install.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        Path target = here.resolve("installed/mods");
        check(!Files.exists(target), "The installed/mods folder already exists. Move it aside before retrying.");
        Files.createDirectories(target.getParent());
        Path stage = Files.createTempDirectory(here, "staging-");
        try {
            var jar = here.resolve(urls.getProperty("bundle"));
            verified(stage.resolve(jar.getFileName()),Files.readAllBytes(jar),urls.getProperty("bundleHash"));
            for (String key : List.of("fabric-api","create-fly","forge")) {
                String url = urls.getProperty(key);
                System.out.println("Downloading and verifying " + key);
                verified(stage.resolve(Path.of(URI.create(url).getPath()).getFileName()),download(url,60_000_000),urls.getProperty(key+"Hash"));
            }
            if (assets) {
                System.out.println("Fetching authorized local resources...");
                resources(download("https://codeload.github.com/LyXith/create-aeronautics-fly/zip/" + PIN, 80_000_000),
                        stage.resolve("aeronautics-local-resources-1.21.11.jar"));
            }
            Files.move(stage,target);
            System.out.println("Ready. Copy these files into a fresh Fabric 1.21.11 test profile: " + target);
        } finally {
            if (Files.exists(stage)) {
                try (var stream = Files.list(stage)) {
                    for (var file : stream.toList()) Files.delete(file);
                }
                Files.delete(stage);
            }
        }
    }
}
