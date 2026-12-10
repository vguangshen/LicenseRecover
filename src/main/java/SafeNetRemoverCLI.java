/** Compatibility tombstone: the old Way 3 binary patch command has been removed. */
public final class SafeNetRemoverCLI {
    private SafeNetRemoverCLI() { }
    public static void main(String[] args) {
        System.err.println("[REMOVED] 方式三已经删除；不允许修改应用字节码或 DLL。请使用只读扫描。");
        System.exit(2);
    }
}
