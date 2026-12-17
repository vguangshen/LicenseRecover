import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.stream.Stream;

public class ApplicationFolderBackupTest {
    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("backup-test-");
        try {
            Path home = Files.createDirectory(base.resolve("LicenseRecover"));
            Path source = Files.createDirectory(base.resolve("测试软件 01"));
            Files.createDirectories(source.resolve("data/empty"));
            Path file = source.resolve("data/test.bin");
            Files.write(file, new byte[]{1,2,3});
            Path first = ApplicationFolderBackup.copy(source, home);
            Files.write(file, new byte[]{4});
            Path second = ApplicationFolderBackup.copy(source, home);
            if (!first.getParent().equals(home.resolve("backups").toRealPath())
                    || !first.getFileName().toString().startsWith("测试软件 01_")
                    || !Files.isDirectory(first.resolve("data/empty"))
                    || Files.size(first.resolve("data/test.bin")) != 3
                    || Files.size(second.resolve("data/test.bin")) != 1)
                throw new AssertionError("Independent copies failed");
            for (Path overlap : new Path[]{base,home,first}) {
                try {
                    ApplicationFolderBackup.copy(overlap, home);
                    throw new AssertionError("Allowed overlap " + overlap);
                } catch (IOException expected) { }
            }
            System.out.println("PASS: independent copies, nested files, empty directories and overlap protection");
        } finally {
            try (Stream<Path> paths = Files.walk(base)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))
                    Files.delete(path);
            }
        }
    }
}
