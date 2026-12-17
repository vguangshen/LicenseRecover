import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

final class ApplicationFolderBackup {
    static Path destination(Path home) throws IOException {
        Path root = home.toRealPath().resolve("backups");
        if (Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            checkPlain(root);
            if (!Files.isDirectory(root)) throw new IOException("备份位置不是目录 " + root);
        }
        return root;
    }

    private static void checkPlain(Path path) throws IOException {
        BasicFileAttributes a = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (a.isSymbolicLink() || a.isOther() || !path.toRealPath().equals(path.toAbsolutePath().normalize()))
            throw new IOException("不支持链接或特殊文件 " + path);
    }

    static Path copy(Path selected, Path home) throws IOException {
        checkPlain(selected);
        Path source = selected.toRealPath();
        Path root = destination(home);
        if (!Files.isDirectory(source) || source.startsWith(root) || root.startsWith(source))
            throw new IOException("请选择独立的软件目录，不能与备份位置重叠");
        Files.createDirectories(root);
        checkPlain(root);
        Path stage = Files.createTempDirectory(root, ".partial-");
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        Path target = root.resolve(source.getFileName() + "_" + stamp + "_" +
                java.util.UUID.randomUUID().toString().substring(0, 8));
        try {
            Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) throws IOException {
                    checkPlain(dir);
                    if (!dir.equals(source)) Files.createDirectory(stage.resolve(source.relativize(dir)));
                    return FileVisitResult.CONTINUE;
                }
                public FileVisitResult visitFile(Path file, BasicFileAttributes a) throws IOException {
                    checkPlain(file);
                    if (!a.isRegularFile()) throw new IOException("不支持的文件 " + file);
                    Path dest = stage.resolve(source.relativize(file));
                    Files.copy(file, dest);
                    if (!MessageDigest.isEqual(hash(file), hash(dest)) ||
                            !a.lastModifiedTime().equals(Files.getLastModifiedTime(file)))
                        throw new IOException("文件变化或副本校验失败 " + file);
                    Files.setLastModifiedTime(dest, a.lastModifiedTime());
                    return FileVisitResult.CONTINUE;
                }
            });
            return Files.move(stage, target);
        } catch (IOException | RuntimeException failure) {
            try {
                Files.walkFileTree(stage, new SimpleFileVisitor<Path>() {
                    public FileVisitResult visitFile(Path path, BasicFileAttributes a) throws IOException {
                        Files.delete(path);
                        return FileVisitResult.CONTINUE;
                    }
                    public FileVisitResult postVisitDirectory(Path path, IOException error) throws IOException {
                        if (error != null) throw error;
                        Files.delete(path);
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException cleanup) {
                throw new IOException("备份失败，未完成的副本位于 " + stage, failure);
            }
            throw failure;
        }
    }

    private static byte[] hash(Path file) throws IOException {
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
        try (InputStream in = Files.newInputStream(file)) {
            byte[] bytes = new byte[65536];
            for (int count; (count = in.read(bytes)) != -1;) digest.update(bytes, 0, count);
        }
        return digest.digest();
    }
}
