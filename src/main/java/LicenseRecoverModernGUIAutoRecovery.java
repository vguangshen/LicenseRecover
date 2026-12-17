import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.net.InetAddress;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One-click recovery coordinator used by the modern GUI overlay. */
public final class LicenseRecoverModernGUIAutoRecovery {
    static final String USER_ID = "fwq";
    private static final String AUDITED_UPPERCASE_YX_REGEDIT_SHA256 =
            "222df2d024efb4b30510af9bf5f552646e4e2f75ea9b3795daa7a279d8a6f725";
    // Separately audited YX030101 uppercase registration DLL, not the YX0302 generation.
    private static final String AUDITED_YX030101_REGEDIT_SHA256 =
            "dad19a5a7227e2869e4b1c9afea31a203feec8199f5d2f570a9f97dafd0a8932";
    static final String BLOCK_ENDPOINT = "http://127.0.0.1:9/Service.asmx";
    private static final Random RNG = new Random();
    static final int MAX_METADATA_BINARY_BYTES = 64 * 1024 * 1024;
    static final int MAX_METADATA_DATABASE_BYTES = 16 * 1024 * 1024;
    private static final int MAX_METADATA_RUN_CHARS = 16 * 1024;
    private static final int MAX_METADATA_TEXT_CHARS = 8 * 1024 * 1024;
    private static final int MAX_METADATA_STRINGS = 100000;
    private static final Pattern SOFT_VERSION = Pattern.compile("(?is)<SoftVersionID\\b[^>]*>\\s*([^<]+?)\\s*</SoftVersionID\\s*>");
    private static final Pattern WEB_SOFT_NO = Pattern.compile("(?is)<WebSerSoftNo\\b[^>]*>\\s*([^<]*?)\\s*</WebSerSoftNo\\s*>");

    private LicenseRecoverModernGUIAutoRecovery() { }

    public enum Kind { JAVA, DOTNET_MODERN, DOTNET_LEGACY, UNKNOWN }

    public static final class Detection {
        public final Kind kind;
        public final File selected, appRoot, runtimeDir;
        public final String versionId, productName;
        Detection(Kind k, File s, File r, File d, String v, String p) {
            kind=k; selected=s; appRoot=r; runtimeDir=d; versionId=v; productName=p;
        }
        public boolean isDetected() { return kind != Kind.UNKNOWN; }
        public String summary() {
            if (!isDetected()) return "unknown ITMC application";
            String v = versionId == null ? ("itmcIEC".equals(productName) ? "DS01xx" : "version unknown") : versionId;
            return kind + " / " + v + " / " + (productName == null ? "product pending" : productName);
        }
    }

    public static final class Result {
        public final boolean success;
        public final String message;
        public final Detection detection;
        public final String machineId, requestCode, authorizationCode;
        Result(boolean ok, String msg, Detection d, String m, String req, String auth) {
            success=ok; message=msg==null?"":msg; detection=d; machineId=m; requestCode=req; authorizationCode=auth;
        }
        static Result fail(String msg, Detection d) { return new Result(false,msg,d,null,null,null); }
        public boolean isRequestOnly() {
            return success && requestCode != null && !requestCode.trim().isEmpty()
                    && authorizationCode == null
                    && message.startsWith("[JAVA_REQUEST_ONLY]");
        }
    }

    public static Detection detect(File selected) {
        if (selected == null) return unknownDetection(null);
        File s = selected.getAbsoluteFile();
        if (!s.isDirectory()) return unknownDetection(s);
        File bin = findDotNetBin(s);
        if (bin != null) {
            File root = "bin".equalsIgnoreCase(bin.getName()) && bin.getParentFile()!=null ? bin.getParentFile() : bin;
            String version = readVersion(root, bin);
            // DS01xx registration-page exchange/write-back compatibility has a
            // legacy format. This does not classify its runtime local records.
            // The dedicated old-code registration page can still inspect product
            // metadata separately when explicitly used.
            if (LegacyDotNetProtocol.isLegacyVersion(version)) {
                // Discover the real legacy ProName from the selected Web DLL,
                // not a product/version hardcoded in the recovery coordinator.
                String nativeProduct = detectProduct(new File(bin, "ITMC.Web.dll"), version);
                return new Detection(Kind.DOTNET_LEGACY, s, root, bin, version, nativeProduct);
            }
            File webDll = new File(bin, "ITMC.Web.dll");
            String configuredProduct = detectConfiguredDotNetProduct(root, bin, version);
            String assemblyProduct = detectProduct(webDll, version);
            String product = selectDotNetRegistrationProduct(version, configuredProduct, assemblyProduct);
            // DS01xx uses the legacy funpublic protocol. Some deployments also carry an
            // uppercase ITMC.Regedit.dll may also accept modern JSON local records.
            // Recovery compatibility is separate from the shared read-only state pipeline.
            File targetRegedit = selectDotNetRegeditAssembly(bin);
            Kind k = LegacyDotNetProtocol.isLegacyVersion(version)
                    ? Kind.DOTNET_LEGACY
                    : (targetRegedit != null ? Kind.DOTNET_MODERN : Kind.DOTNET_LEGACY);
            return new Detection(k,s,root,bin,version,product);
        }
        File lib = findJavaLib(s);
        if (lib != null) {
            File wi=lib.getParentFile(), root=wi==null?s:wi.getParentFile();
            if (root!=null && "WEB-INF".equalsIgnoreCase(root.getName()) && root.getParentFile()!=null) root=root.getParentFile();
            return new Detection(Kind.JAVA,s,root,lib,readJavaVersion(root),null);
        }
        return unknownDetection(s);
    }

    private static Detection unknownDetection(File s) { return new Detection(Kind.UNKNOWN,s,null,null,null,null); }

    /**
     * Select the product actually used by the target registration runtime.
     *
     * Some YX03xx sites keep a broad application-group value such as "YX03" in
     * Web.config while the protected ITMC.Web runtime constructs RegeditMain with
     * the concrete registration family (for example YX0303 for YX030308).  Using
     * the broad Web.config value makes the helper write regName with the wrong
     * *ITMC<ProName>OK* key: the helper can verify its own write, but the real web
     * startup later cannot decrypt it.  For the eight-character YX mode family,
     * prefer the family proven by this target ITMC.Web.dll; keep configured product
     * identity authoritative for older/direct products such as YX0102 -> YS01.
     */
    static String selectDotNetRegistrationProduct(String version, String configuredProduct,
                                                   String assemblyProduct) {
        String v = blank(version) ? null : version.trim();
        String configured = blank(configuredProduct) ? null : configuredProduct.trim();
        String assembly = blank(assemblyProduct) ? null : assemblyProduct.trim();
        if (v != null && v.matches("(?i)^YX\\d{6}$")
                && assembly != null && assembly.matches("(?i)^YX\\d{4}$")) {
            return assembly;
        }
        return configured != null ? configured : assembly;
    }

    /**
     * Cheap discovery of a DS01xx native registration candidate.
     *
     * This is a family *candidate*, NOT authorization or ABI evidence. Before
     * any backup/config writes, recoverDotNet runs the Windows reflection-only
     * legacy-probe against the selected DLLs; the original DoRegistry, local
     * record and website checks must subsequently all agree. This lets DS0107
     * and other members reuse the existing path without matching one DLL hash.
     */
    static boolean supportsLegacyFamilyRecovery(Detection d) {
        if (d == null || d.kind != Kind.DOTNET_LEGACY
                || !LegacyDotNetProtocol.isLegacyVersion(d.versionId)
                || d.appRoot == null || d.runtimeDir == null) return false;
        if (!"itmcIEC".equals(d.productName)) return false;
        // A site can use a compiled code-behind registration endpoint even
        // when Regester.aspx is not present in an extracted test package.
        // The native ABI probe, not a page filename, decides compatibility.
        if (!new File(d.runtimeDir, "ITMC.Regedit.dll").isFile()
                || !new File(d.runtimeDir, "ITMC.Web.dll").isFile()) return false;
        String actual = readVersion(d.appRoot, d.runtimeDir);
        return actual != null && actual.equalsIgnoreCase(d.versionId);
    }

    /** Kept for DS0101 exact-binary regression checks and diagnostics. */
    static boolean supportsDs0101NativeRecovery(Detection d) {
        return supportsLegacyFamilyRecovery(d)
                && "DS0101".equalsIgnoreCase(d.versionId)
                && isKnownDs0101RegistrationPair(d.runtimeDir);
    }

    public static Result recover(File selected, boolean backup, boolean blockNet, boolean dryRun, Consumer<String> logger) {
        Consumer<String> log = logger == null ? x -> { } : logger;
        Detection d = detect(selected);
        log.accept("[one-click] detect: " + d.summary() + "\n");
        if (!d.isDetected()) return Result.fail("No supported ITMC Java/.NET authorization structure was found.", d);
        try {
            if (d.kind == Kind.JAVA) return recoverJava(d,backup,blockNet,dryRun,log);
            if (d.kind == Kind.DOTNET_MODERN) return recoverDotNet(d,backup,blockNet,dryRun,log);
            if (d.kind == Kind.DOTNET_LEGACY) {
                if (supportsLegacyFamilyRecovery(d))
                    return recoverDotNet(d,backup,blockNet,dryRun,log);
                log.accept("[one-click] " + legacyChainReadOnlyEvidence(d) + "\n");
                return Result.fail(legacyWritebackUnavailable(d), d);
            }
            return Result.fail("[DETECTION] Unsupported authorization profile; no target files were changed.", d);
        } catch (Throwable ex) {
            log.accept("[error] " + safe(ex) + "\n");
            return Result.fail(safe(ex), d);
        }
    }

    /**
     * DS0101-specific SHA-256 evidence gate. Registration implementations
     * differ across deployments; do not infer check order from SoftVersionID
     * or assembly names alone. Only the two exact analyzed DLLs qualify.
     */
    static boolean isKnownDs0101RegistrationPair(File runtimeDir) {
        if (runtimeDir == null) return false;
        File upper = new File(runtimeDir, "ITMC.Regedit.dll");
        File lower = new File(runtimeDir, "itmcRegedit.dll");
        return upper.isFile() && upper.length() == 439296L
                && lower.isFile() && lower.length() == 408064L
                && fileSha256Equals(upper,
                   "735a7f868825111cd437cb5093eaa79f0a977330a79121fb2d18885290da743f")
                && fileSha256Equals(lower,
                   "6872470895de743974d5c565215d5b227678281fb9f863688d92b3f85856056d");
    }

    static boolean fileSha256Equals(File file, String expectedHex) {
        if (file == null || expectedHex == null || expectedHex.length() != 64) return false;
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) >= 0) if (n > 0) digest.update(buffer, 0, n);
            byte[] actual = digest.digest();
            for (int i = 0; i < actual.length; i++) {
                int value = actual[i] & 0xFF;
                if (Character.digit(expectedHex.charAt(i * 2), 16) != (value >>> 4)
                        || Character.digit(expectedHex.charAt(i * 2 + 1), 16) != (value & 15))
                    return false;
            }
            return true;
        } catch (Exception ignore) {
            return false;
        }
    }

    static String knownDs0101ModePriority(String regType) {
        if ("1".equals(regType))
            return "大写DLL: 本地→联网→加密狗；小写DLL: 本地→加密狗→联网";
        if ("2".equals(regType))
            return "大写DLL: 加密狗→本地→联网；小写DLL: 加密狗→本地→联网";
        if ("3".equals(regType))
            return "大写DLL: 联网→本地→加密狗；小写DLL: 联网→本地→加密狗";
        return null;
    }

    /**
     * Lightweight, read-only legacy profile. Never inspect or log regName,
     * stored authorization strings, host identifiers, or customer details.
     * This is deliberately inexpensive enough for the Swing preflight.
     */
    static String legacyChainReadOnlyEvidence(Detection d) {
        if (d == null || d.appRoot == null || d.runtimeDir == null)
            return "只读组件检查：未取得完整网站目录";
        boolean web = new File(d.runtimeDir, "ITMC.Web.dll").isFile();
        boolean upper = new File(d.runtimeDir, "ITMC.Regedit.dll").isFile();
        boolean lower = new File(d.runtimeDir, "itmcRegedit.dll").isFile();
        boolean page = new File(d.appRoot, "Regester.aspx").isFile();
        boolean register = new File(d.appRoot, "Register.xml").isFile();
        boolean notRegFile = new File(d.appRoot, "notRegFile.xml").isFile();
        String regType = "未确认";
        File rootConfig = new File(d.appRoot, "config.xml");
        try {
            if (rootConfig.isFile() && Files.size(rootConfig.toPath()) <= 1024 * 1024) {
                String xml = new String(Files.readAllBytes(rootConfig.toPath()), StandardCharsets.UTF_8);
                Matcher m = Pattern.compile("(?is)<regType\\b[^>]*>\\s*([123])\\s*</regType\\s*>").matcher(xml);
                if (m.find()) regType = m.group(1);
            }
        } catch (Exception ignore) { /* unreadable config must never imply valid registration */ }
        String modeEvidence = null;
        if ("DS0101".equalsIgnoreCase(d.versionId) && isKnownDs0101RegistrationPair(d.runtimeDir))
            modeEvidence = knownDs0101ModePriority(regType);
        return "只读注册链：ITMC.Web.dll=" + (web ? "有" : "无")
                + "、ITMC.Regedit.dll=" + (upper ? "有" : "无")
                + "、itmcRegedit.dll=" + (lower ? "有" : "无")
                + "、Regester.aspx=" + (page ? "有" : "无")
                + "、Register.xml=" + (register ? "有" : "无")
                + "、notRegFile.xml=" + (notRegFile ? "有" : "无")
                + "、站点根目录regType=" + regType
                + (modeEvidence == null ? "" : "；精确 SHA-256 匹配的 DS0101 注册 DLL 静态调用优先顺序："
                        + modeEvidence + "（提前返回分支，非三项必须全部通过）")
                + "；以上仅为文件/配置结构证据，不代表授权有效。";
    }

    /** DS01xx may contain both an uppercase native page registration chain
     * and a lowercase runtime compatibility check. Neither is proof of
     * a modern JSON authorization format or safe unattended write-back. */
    static String legacyWritebackUnavailable(Detection detection) {
        String version = detection == null || blank(detection.versionId)
                ? "DS01xx" : detection.versionId.trim();
        return "[DOTNET_LEGACY] " + version
                + " 尚未实现经目标站点原生校验的一键授权写回。"
                + " 目标目录未满足 DS01xx 同族候选条件（网站版本/ProName/注册页或原生 DLL）。"
                + " 即使候选结构存在，也必须先通过只读 ABI 检查和原生网站最终校验。"
                + " " + legacyChainReadOnlyEvidence(detection)
                + " 本次未生成注册码、未执行写回、未修改任何目标文件。"
                + " 仅阻断授权服务器不代表授权成功；请通过目标程序原有的注册流程提交合法授权并验证。";
    }

    /**
     * DS01xx one-click GUI safety diagnostic, intentionally NOT a registration
     * or a success path. The host dispatches legacy-probe before its hosted
     * bridge setup; ReflectionOnlyLoadFrom must never execute vendor code.
     */
    static String probeLegacySignatures(Detection d, Consumer<String> logger) {
        Consumer<String> log = logger == null ? x -> { } : logger;
        if (d == null || d.kind != Kind.DOTNET_LEGACY || d.runtimeDir == null)
            return "[LEGACY_PROBE] 未识别 DS01xx .NET 旧协议目录，未执行检查。";
        if (!isWindows())
            return "[LEGACY_PROBE] 仅支持 Windows .NET Framework；当前环境无法执行原生元数据探针。";
        File helper = findDotNetAspNetHostHelper();
        if (helper == null)
            return "[LEGACY_PROBE] 未找到 LicenseRecover.NET.AspNetHost.exe，无法确认原生接口。";
        try {
            log.accept("[LEGACY_PROBE] 开始仅检查目标 DLL 元数据，不执行注册和授权校验。\n");
            NativeProcessResult result = runNativeCapture(Arrays.asList(
                    helper.getAbsolutePath(), "legacy-probe",
                    d.runtimeDir.getAbsolutePath()), d.appRoot, log, 30L);
            if (result.exitCode == 0
                    && result.output.contains("RESULT: LEGACY_SIGNATURES_VERIFIED_ONLY"))
                return "[LEGACY_PROBE] PASS: 原生方法签名匹配 DS01xx 旧协议接口；"
                        + "仅证实接口兼容，未注册、未改动软件、未验证许可证。";
            return "[LEGACY_PROBE] 未能证实原生接口兼容（exit="
                    + result.exitCode + "）。请查看运行日志；未执行注册写回。";
        } catch (Exception ex) {
            return "[LEGACY_PROBE] 元数据检查未完成：" + safe(ex)
                    + "；未执行注册写回。";
        }
    }

    private static Result recoverJava(Detection d, boolean backup, boolean blockNet, boolean dryRun, Consumer<String> log) throws Exception {
        LicenseRecoverModernGUIJavaPlan plan = LicenseRecoverModernGUIJavaPlan.inspect(d.appRoot);
        if (plan.detected) log.accept(plan.logSummary());
        if (!plan.detected)
            return Result.fail("[JAVA_PLAN] 自动恢复已阻止：未识别 Java 注册结构。未修改任何文件。", d);
        // Explicit PT recovery prefers target-owned product/RegStr values. The
        // installation directory supplies the product when unresolved and, only
        // after RegStr reads fail, the requested last-resort RegStr value.
        boolean ptFallback = ptExplicitRecoveryCandidate(plan);
        if (!javaOneClickEligible(plan))
            return Result.fail("[JAVA_PLAN] 自动恢复已阻止：" + plan.recoveryReadiness + "。未修改任何文件。", d);
        String product = javaRecoveryProductId(plan);
        if (blank(product))
            return Result.fail("[JAVA_CHAIN] 目标目录未确认运行注册ID，且无可用的 PT 目录备用ID。", d);

        JavaRegistrationRuntimeProfile runtimeProfile = JavaRegistrationRuntimeProfile.inspect(d.appRoot, d.runtimeDir);
        log.accept(runtimeProfile.logSummary());
        if (!runtimeProfile.supported)
            return Result.fail("[JAVA_RUNTIME_ABI] " + runtimeProfile.failureReason + "。未修改任何文件。", d);
        List<JavaRegistrationRuntimeProfile.Attempt> attempts = runtimeProfile.attempts;

        String version = blank(plan.softVersionId) ? d.versionId : plan.softVersionId.trim();
        if (ptFallback) {
            log.accept("[java-chain] PT 显式恢复候选: "
                    + (blank(plan.runtimeProductId) ? "目录名备用注册ID=" : "目标配置注册ID=")
                    + product + "；优先读取目标 RegStr，读不到时使用 PT 目录名保底；"
                    + "不与 SoftVersionID 交叉校验。\n");
        }
        log.accept("[java-chain] target-native isolated helper; product=" + product
                + " version=" + valueOrPending(version) + " runtime=" + runtimeProfile.evidence + "\n");
        log.accept("[java-chain] helper system classpath=tool-only; target WEB-INF/classes/lib are child-first isolated\n");

        if (!plan.automaticRecoveryReady && plan.nativeRequestReady) {
            NativeProcessResult last = null;
            for (JavaRegistrationRuntimeProfile.Attempt attempt : attempts) {
                log.accept("[java-stage] REQUEST_ONLY: start ctor=" + attempt.summary() + "\n");
                NativeProcessResult requested = runJavaHost(d, "request", attempt, product, version,
                        null, null, null, log);
                last = requested;
                if (requested.exitCode != 0) {
                    log.accept("[java-stage] REQUEST_ONLY: rejected ctor=" + attempt.summary()
                            + " output=" + compactNativeOutput(requested.output) + "\n");
                    continue;
                }
                String request = findLabeledHex(requested.output, "注册申请号", "申请号");
                if (blank(request)) {
                    log.accept("[java-stage] REQUEST_ONLY: helper returned no request code at ctor="
                            + attempt.summary() + "\n");
                    continue;
                }
                log.accept("[java-stage] REQUEST_ONLY: OK request=" + request + "\n");
                return new Result(true,
                        "[JAVA_REQUEST_ONLY] 已通过目标 RegisterMain.newRegistry() 生成本机申请号；"
                                + "未生成注册码、未写入授权文件。此目标无法通过一键恢复自动写回。",
                        d, null, request, null);
            }
            return Result.fail("[JAVA_REQUEST] 目标 RegisterMain.newRegistry() 未能生成申请号"
                    + (last == null ? "" : "; output=" + compactNativeOutput(last.output)), d);
        }

        String regStr = normalizeProductCsv(plan.regStr);
        boolean regStrFromPlan = !blank(regStr);
        String regStrSource = regStrFromPlan ? "target-plan" : null;
        if (blank(regStr)) {
            for (JavaRegistrationRuntimeProfile.Attempt attempt : attempts) {
                log.accept("[java-stage] PROBE: start ctor=" + attempt.summary() + "\n");
                NativeProcessResult probed = runJavaHost(d, "probe", attempt, product, version,
                        null, null, null, log);
                if (probed.exitCode != 0) {
                    log.accept("[java-stage] PROBE: rejected ctor=" + attempt.summary()
                            + " output=" + compactNativeOutput(probed.output) + "\n");
                    continue;
                }
                String candidate = normalizeProductCsv(firstValue(probed.output, "TARGET_REGSTR="));
                if (blank(candidate)) {
                    log.accept("[java-stage] PROBE: no RegStr at ctor=" + attempt.summary() + "\n");
                    continue;
                }
                if (!acceptsProbedJavaRegStr(candidate, version, ptFallback)) {
                    log.accept("[java-stage] PROBE: RegStr missing current SoftVersionID at ctor="
                            + attempt.summary() + ": " + candidate + "\n");
                    continue;
                }
                regStr = candidate;
                regStrSource = "target-native";
                log.accept("[java-stage] PROBE: OK RegStr=" + regStr + "\n");
                break;
            }
        }
        if (blank(regStr)) {
            regStr = ptDirectoryRegStrFallback(plan);
            if (!blank(regStr)) {
                regStrSource = "pt-directory-fallback";
                log.accept("[java-stage] REGSTR_FALLBACK: 目标配置和注册组件未读出 RegStr；"
                        + "使用 PT 目录名=" + regStr + "，继续原生恢复流程。\n");
            }
        }
        if (blank(regStr))
            return Result.fail("[JAVA_MODE] 目标目录及目标 RegisterMain 均未证明可用 RegStr。", d);
        // Preserve proven startup aliases (for example YT00129 -> QT0420).
        // For PT modules, the target's own RegStr need not contain the overall
        // SoftVersionID; for other Java generations retain the old version gate.
        if (!regStrFromPlan && !acceptsProbedJavaRegStr(regStr, version, ptFallback))
            return Result.fail("[JAVA_MODE] 动态 RegStr 未包含当前 SoftVersionID: " + version + "; RegStr=" + regStr, d);
        if (ptFallback)
            log.accept("[java-mode] PT RegStr=" + regStr + " source=" + regStrSource
                    + " (not compared to SoftVersionID=" + valueOrPending(version) + ")\n");
        else if (regStrFromPlan && !blank(version) && !containsRegStrToken(regStr, version))
            log.accept("[java-mode] current SoftVersionID=" + version + " startup-mapped RegStr=" + regStr + "\n");
        else
            log.accept("[java-mode] current SoftVersionID=" + valueOrPending(version) + " RegStr=" + regStr + "\n");

        JavaRegistrationRuntimeProfile.Attempt primary = attempts.get(0);
        log.accept("[java-stage] GENCODE: start\n");
        NativeProcessResult generated = runJavaHost(d, "gencode", primary, product, version,
                regStr, null, null, log);
        if (generated.exitCode != 0)
            throw nativeFailure("JAVA_GENCODE", "target-native request/auth generation failed", generated);
        String request = findLabeledHex(generated.output, "注册申请号", "申请号");
        String auth = findLabeledHex(generated.output, "离线授权码", "授权码");
        if (blank(request) || blank(auth))
            throw new IOException("[JAVA_GENCODE_PARSE] helper returned success but request/auth fields were not parsed; output="
                    + compactNativeOutput(generated.output));
        String machine = firstValue(generated.output, "TARGET_MACHINE=");
        log.accept("[java-stage] GENCODE_PARSE: OK\n");

        if (dryRun) {
            log.accept("[dry-run] Java target-native codes generated under process isolation; no target file was changed.\n");
            return new Result(true, "Java target-native preview completed; no file was changed.",
                    d, machine, request, auth);
        }

        LinkedHashMap<File, byte[]> originals = snapshotJavaRegistrationFiles(d);
        // A PT candidate is weaker than a runtime-proven registration mapping:
        // always keep recoverable prepatch copies even if optional backup is off.
        if (backup || ptFallback) backupJavaRegistrationFiles(originals, log);
        IOException lastFailure = null;
        for (int i = 0; i < attempts.size(); i++) {
            JavaRegistrationRuntimeProfile.Attempt writeAttempt = attempts.get(i);
            if (i > 0) restoreJavaRegistrationFiles(originals, log);
            try {
                log.accept("[java-stage] DOREG: start ctor=" + writeAttempt.summary() + "\n");
                NativeProcessResult applied = runJavaHost(d, "doreg", writeAttempt, product, version,
                        regStr, request, auth, log);
                if (applied.exitCode != 0)
                    throw nativeFailure("JAVA_DOREG", "target RegisterMain.doRegistry() failed for ctor="
                            + writeAttempt.summary(), applied);
                log.accept("[java-stage] DOREG: OK ctor=" + writeAttempt.summary() + "\n");

                if (blockNet) blockJavaAuthorizationConfigs(d, log);

                // Re-run the exact startup constructor sequence in fresh JVMs. For
                // generations such as DS28, Tomcat itself tries explicit-root first and
                // target-default-path second; only those proven call-site modes are allowed.
                NativeProcessResult checked = null;
                JavaRegistrationRuntimeProfile.Attempt verifiedAttempt = null;
                for (JavaRegistrationRuntimeProfile.Attempt verifyAttempt : attempts) {
                    log.accept("[java-stage] VERIFY_FRESH: start ctor=" + verifyAttempt.summary() + "\n");
                    checked = runJavaHost(d, "verify", verifyAttempt, product, version,
                            regStr, null, null, log);
                    if (checked.exitCode == 0) {
                        verifiedAttempt = verifyAttempt;
                        break;
                    }
                    log.accept("[java-stage] VERIFY_FRESH: rejected ctor=" + verifyAttempt.summary()
                            + " output=" + compactNativeOutput(checked.output) + "\n");
                }
                if (verifiedAttempt == null)
                    throw nativeFailure("JAVA_VERIFY", "fresh target startup constructor sequence rejected write-back", checked);
                String persisted = normalizeProductCsv(firstValue(checked.output, "TARGET_REGSTR="));
                if (blank(persisted) || !containsAllRegStrTokens(persisted, regStr))
                    throw new IOException("[JAVA_MODE_VERIFY] fresh verifier did not preserve target startup RegStr="
                            + regStr + "; persisted=" + valueOrPending(persisted));
                log.accept("[java-stage] VERIFY_FRESH: OK ctor=" + verifiedAttempt.summary()
                        + " persisted RegStr=" + persisted + "\n");
                return new Result(true,
                        "Java local authorization was applied through the target-native registration chain and passed the target startup constructor sequence in a fresh JVM. Restart Tomcat.",
                        d, machine, request, auth);
            } catch (IOException ex) {
                lastFailure = ex;
                log.accept("[java-candidate-failed] " + ex.getMessage() + "\n");
            }
        }

        restoreJavaRegistrationFiles(originals, log);
        if (lastFailure != null) throw lastFailure;
        throw new IOException("[JAVA_CHAIN] no runtime-derived registration constructor completed write-back + fresh verification");
    }

    /**
     * PT deployments may authorize their selected module IDs independently of
     * the application SoftVersionID. Reuse the target's actual RegStr without
     * inventing a PT module token. Existing non-PT checks are unchanged.
     */
    static boolean acceptsProbedJavaRegStr(String regStr, String version, boolean ptRecovery) {
        return !blank(regStr) && (ptRecovery || blank(version) || containsRegStrToken(regStr, version));
    }

    /**
     * Java-only ID selection. Normal target-owned registration identity always
     * wins; the PT directory name is consulted only when it is unavailable.
     * This does not claim that the directory proves a valid authorization.
     */
    /** Shared non-writing eligibility rule for single and batch one-click entrypoints. */
    static boolean javaOneClickEligible(LicenseRecoverModernGUIJavaPlan plan) {
        return plan != null && plan.detected
                && (plan.automaticRecoveryReady || plan.nativeRequestReady
                    || ptExplicitRecoveryCandidate(plan));
    }

    static String javaRecoveryProductId(LicenseRecoverModernGUIJavaPlan plan) {
        if (plan == null || !plan.detected) return null;
        if (!blank(plan.runtimeProductId)) return plan.runtimeProductId.trim();
        return blank(plan.directoryFallbackId) ? null : plan.directoryFallbackId.trim();
    }

    /**
     * Explicit PT recovery's last resort after configuration and native RegStr
     * reads have failed. Keep this out of passive planning: it is a requested
     * compatibility value, not evidence of an existing registration record.
     */
    static String ptDirectoryRegStrFallback(LicenseRecoverModernGUIJavaPlan plan) {
        if (!ptExplicitRecoveryCandidate(plan)) return null;
        return LicenseRecoverModernGUIJavaPlan.ptDirectoryIdFallback(plan.appRoot);
    }

    /**
     * Allow an explicitly requested PT action to reach the existing Java ABI
     * and native RegStr reads. An empty/unreadable RegStr can then use the PT
     * directory fallback; the ABI and fresh write-back verification still apply.
     * Normal/backup IDs are intentionally not compared to SoftVersionID.
     */
    static boolean ptExplicitRecoveryCandidate(LicenseRecoverModernGUIJavaPlan plan) {
        if (plan == null || !plan.detected || plan.appRoot == null
                || plan.regJar == null || !plan.regJar.isFile()) return false;
        String id = javaRecoveryProductId(plan);
        // PT04 is the constructor product of the reviewed shared PT build;
        // directory-name fallbacks still require a concrete four-digit module ID.
        if (blank(id) || !id.matches("(?i)PT\\d{2,6}")) return false;
        File data = new File(plan.appRoot, "data" + File.separator + "config.xml");
        File classes = new File(plan.appRoot, "WEB-INF" + File.separator + "classes"
                + File.separator + "config.xml");
        return data.isFile() || classes.isFile();
    }

    static String buildJavaRecoveryClasspath(File toolDir, File runtimeDir) {
        if (runtimeDir == null) throw new IllegalArgumentException("runtimeDir is required");
        // The helper itself runs only from tool jars. Target libraries are loaded by
        // LicenseRecoverJavaHost through its isolated child-first class loader.
        return LicenseRecover.toolRuntimeClasspath(toolDir);
    }

    private static NativeProcessResult runJavaHost(Detection d, String mode,
                                                    JavaRegistrationRuntimeProfile.Attempt attempt,
                                                    String product, String version, String regStr,
                                                    String request, String auth, Consumer<String> log) throws Exception {
        ArrayList<String> cmd = new ArrayList<String>();
        cmd.add(javaExe());
        cmd.add("-Dfile.encoding=UTF-8");
        cmd.add("-cp");
        cmd.add(buildJavaRecoveryClasspath(toolDir(), d.runtimeDir));
        cmd.add("LicenseRecoverJavaHost");
        cmd.add(mode);
        cmd.add(d.appRoot.getAbsolutePath());
        cmd.add(d.runtimeDir.getAbsolutePath());
        if (attempt != null && attempt.baseDir != null) {
            cmd.add("--base"); cmd.add(attempt.baseDir.getAbsolutePath());
        }
        if (attempt == null) throw new IllegalArgumentException("Java runtime constructor attempt is required");
        cmd.add("--ctor"); cmd.add(attempt.mode.cliName);
        if (!attempt.checkReInfo) cmd.add("--reginfo-only");
        cmd.add("--product"); cmd.add(product);
        if (!blank(version)) { cmd.add("--version"); cmd.add(version); }
        if (!blank(regStr)) { cmd.add("--regstr"); cmd.add(regStr); }
        if (!blank(request)) { cmd.add("--seq"); cmd.add(request); }
        if (!blank(auth)) { cmd.add("--code"); cmd.add(auth); }
        return runNativeCapture(cmd, d.appRoot, log);
    }

    static List<File> javaRegistrationBases(Detection d, LicenseRecoverModernGUIJavaPlan plan) {
        ArrayList<File> out = new ArrayList<File>();
        File root = d.appRoot;
        File lib = d.runtimeDir;
        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File data = new File(root, "data");
        String generation = plan == null || plan.generation == null ? "" : plan.generation.toLowerCase(Locale.ROOT);
        if (generation.contains("data-config")) addJavaBase(out, data);
        else if (generation.contains("classes-config")) addJavaBase(out, classes);
        else addJavaBase(out, lib);
        if (plan != null && plan.rootConfigStyle) addJavaBase(out, root);
        addJavaBase(out, lib);
        addJavaBase(out, root);
        addJavaBase(out, classes);
        addJavaBase(out, data);
        return out;
    }

    private static void addJavaBase(List<File> out, File base) {
        if (base == null || !base.isDirectory()) return;
        try {
            String key = base.getCanonicalPath();
            for (File existing : out) if (existing.getCanonicalPath().equalsIgnoreCase(key)) return;
        } catch (IOException ignore) {
            for (File existing : out) if (existing.getAbsolutePath().equalsIgnoreCase(base.getAbsolutePath())) return;
        }
        out.add(base);
    }

    private static String javaBaseSummary(List<File> bases) {
        StringBuilder b = new StringBuilder();
        for (File base : bases) { if (b.length() > 0) b.append(" | "); b.append(base.getAbsolutePath()); }
        return b.toString();
    }

    private static LinkedHashMap<File, byte[]> snapshotJavaRegistrationFiles(Detection d) throws IOException {
        LinkedHashMap<File, byte[]> out = new LinkedHashMap<File, byte[]>();
        ArrayList<File> candidates = new ArrayList<File>();
        File classes = new File(d.appRoot, "WEB-INF" + File.separator + "classes");
        File data = new File(d.appRoot, "data");
        Collections.addAll(candidates,
                new File(d.appRoot, "config.xml"), new File(d.runtimeDir, "config.xml"),
                new File(classes, "config.xml"), new File(data, "config.xml"),
                new File(d.appRoot, "Register.xml"), new File(d.runtimeDir, "Register.xml"),
                new File(classes, "Register.xml"), new File(data, "Register.xml"));
        HashSet<String> seen = new HashSet<String>();
        for (File f : candidates) {
            String key;
            try { key = f.getCanonicalPath().toLowerCase(Locale.ROOT); }
            catch (IOException ex) { key = f.getAbsolutePath().toLowerCase(Locale.ROOT); }
            if (!seen.add(key)) continue;
            out.put(f, f.isFile() ? Files.readAllBytes(f.toPath()) : null);
        }
        return out;
    }

    private static void backupJavaRegistrationFiles(LinkedHashMap<File, byte[]> originals, Consumer<String> log) throws IOException {
        for (Map.Entry<File, byte[]> e : originals.entrySet()) {
            if (e.getValue() == null) continue;
            File bak = uniqueBackup(e.getKey());
            Files.write(bak.toPath(), e.getValue());
            if (log != null) log.accept("[backup-java] " + bak.getAbsolutePath() + "\n");
        }
    }

    static void restoreJavaRegistrationFiles(LinkedHashMap<File, byte[]> originals, Consumer<String> log) {
        for (Map.Entry<File, byte[]> e : originals.entrySet()) {
            try {
                File f = e.getKey();
                if (e.getValue() == null) Files.deleteIfExists(f.toPath());
                else Files.write(f.toPath(), e.getValue());
                if (log != null) log.accept("[rollback-java] restored " + f.getAbsolutePath() + "\n");
            } catch (Throwable ex) {
                if (log != null) log.accept("[rollback-java-warning] " + e.getKey().getAbsolutePath()
                        + ": " + safe(ex) + "\n");
            }
        }
    }

    static void blockJavaAuthorizationConfigs(Detection d, Consumer<String> log) throws Exception {
        File classes = new File(d.appRoot, "WEB-INF" + File.separator + "classes");
        File data = new File(d.appRoot, "data");
        File[] files = new File[]{ new File(d.appRoot, "config.xml"), new File(d.runtimeDir, "config.xml"),
                new File(classes, "config.xml"), new File(data, "config.xml") };
        HashSet<String> seen = new HashSet<String>();
        Pattern regBlock = Pattern.compile("(?is)<reg\\b[^>]*>.*?</reg\\s*>");
        Pattern service = Pattern.compile("(?is)(<Service\\b[^>]*>)(.*?)(</Service\\s*>)");
        for (File f : files) {
            if (!f.isFile()) continue;
            String key = f.getCanonicalPath().toLowerCase(Locale.ROOT);
            if (!seen.add(key)) continue;
            String xml = readUtf8(f);
            Matcher regMatcher = regBlock.matcher(xml);
            StringBuffer all = new StringBuffer();
            boolean changed = false;
            while (regMatcher.find()) {
                String block = regMatcher.group();
                Matcher sm = service.matcher(block);
                String updated = sm.find()
                        ? sm.replaceFirst("$1" + Matcher.quoteReplacement(BLOCK_ENDPOINT) + "$3")
                        : block;
                if (!block.equals(updated)) changed = true;
                regMatcher.appendReplacement(all, Matcher.quoteReplacement(updated));
            }
            regMatcher.appendTail(all);
            if (!changed) continue;
            validateXml(all.toString());
            Files.write(f.toPath(), all.toString().getBytes(StandardCharsets.UTF_8));
            if (log != null) log.accept("[block-net-java] " + f.getAbsolutePath() + "\n");
        }
    }

    private static Result recoverDotNet(Detection d, boolean backup, boolean blockNet, boolean dryRun, Consumer<String> log) throws Exception {
        if (!isWindows()) return Result.fail(".NET native registration runs only on Windows.", d);
        final boolean legacyDs01xx = supportsLegacyFamilyRecovery(d);

        File targetRegedit = selectDotNetRegeditAssembly(d.runtimeDir);
        if (targetRegedit == null)
            return Result.fail("[CHAIN] no target itmcRegedit.dll / ITMC.Regedit.dll registration assembly was found.", d);
        boolean lowercaseChain = "itmcRegedit.dll".equals(targetRegedit.getName());
        // Limited to the exact user-supplied, statically audited uppercase assembly.
        // No format assumption is carried over to unrelated .NET registration DLLs.
        boolean nativeRegInfoIdentityRepair = !legacyDs01xx && !lowercaseChain
                && (fileSha256Equals(targetRegedit, AUDITED_UPPERCASE_YX_REGEDIT_SHA256)
                    || ("YX0301".equals(d.productName) && "YX030101".equals(d.versionId)
                        && fileSha256Equals(targetRegedit, AUDITED_YX030101_REGEDIT_SHA256)));
        log.accept("[dotnet-reginfo] identity repair eligibility="
                + (nativeRegInfoIdentityRepair ? "hash-pinned" : "not-audited") + "\n");
        // Both lowercase and uppercase registration components must execute inside the
        // target web application's hosted AppDomain.  The two generations resolve
        // paths differently (lowercase uses HttpContext.MapPath, uppercase uses
        // AppDomain.BaseDirectory), but both expect the site root rather than the
        // LicenseRecover tool directory or target bin as their application base.
        File helper = findDotNetAspNetHostHelper();
        if (helper == null) {
            return Result.fail("[HELPER] LicenseRecover.NET.AspNetHost.exe was not found; selected target registration chain cannot run.", d);
        }
        if (legacyDs01xx) {
            // Reflection-only metadata preflight: no target method execution,
            // no file/config mutation and no need to assume DS0101's DLL hash.
            log.accept("[dotnet-stage] LEGACY_ABI: read-only native compatibility check\n");
            NativeProcessResult abi = runNativeCapture(Arrays.asList(
                    helper.getAbsolutePath(), "legacy-probe", d.runtimeDir.getAbsolutePath()),
                    d.appRoot, null, 30L);
            if (abi.exitCode != 0 || !abi.output.contains("LEGACY_SIGNATURES_VERIFIED_ONLY"))
                return Result.fail("[LEGACY_ABI] DS01xx native signature mismatch; no write attempted.", d);
            log.accept("[dotnet-stage] LEGACY_ABI: OK\n");
        }

        String appProduct = d.productName;
        if (blank(appProduct))
            return Result.fail("Target ITMC.Web.dll did not prove a ProName; default product fallback is disabled.", d);

        String registrationProduct = appProduct;
        if (lowercaseChain) {
            registrationProduct = detectLowercaseDotNetRegistrationProduct(targetRegedit);
            if (blank(registrationProduct))
                return Result.fail("[CHAIN] lowercase itmcRegedit.dll is authoritative, but its registration crypto family "
                        + "could not be proven from matching itmc<family> + *<family>OK* constants.", d);
            log.accept("[dotnet-chain] uppercase ITMC.Regedit.dll absent; lowercase itmcRegedit.dll compatibility fallback via ASP.NET host; appProduct=" + appProduct
                    + " registrationProduct=" + registrationProduct + "\n");
        } else {
            log.accept("[dotnet-chain] uppercase ITMC.Regedit.dll preferred via hosted AppDomain; product="
                    + appProduct + "\n");
        }

        String regStr = legacyDs01xx ? d.versionId : detectDotNetRegStr(d);
        if (blank(regStr))
            return Result.fail("Target application directory did not prove a usable current SoftVersionID/RegStr.", d);
        if (!blank(d.versionId) && !containsRegStrToken(regStr, d.versionId))
            return Result.fail("[MODE] current SoftVersionID is missing from RegStr: " + d.versionId, d);
        if (!blank(d.versionId))
            log.accept("[dotnet-mode] current SoftVersionID=" + d.versionId + " merged RegStr=" + regStr + "\n");

        RegisterVersionEvidence compatibility = readRegisterVersionEvidence(d);
        if (compatibility != null && compatibility.relationCount > 0)
            log.accept("[one-click] target RegisterVersion.db compatibility: " + compatibility.summary() + "\n");

        // Even a preview invokes native vendor code (gencode/getRegNo), which
        // may lazily create XML state. Snapshot so preview is reversible too.
        log.accept("[dotnet-stage] SNAPSHOT: start\n");
        LinkedHashMap<File, byte[]> originals = snapshotDotNetRegistrationFiles(d);
        log.accept("[dotnet-stage] SNAPSHOT: OK\n");
        String firewallRule = null;
        try {
            // Network isolation is established BEFORE any vendor registration code is invoked.
            // The selected helper loads the selected target registration assembly; an
            // application-specific Windows Firewall rule blocks even hard-coded outbound URLs.
            log.accept("[dotnet-stage] PRE_BLOCK: start\n");
            firewallRule = installTemporaryDotNetNetworkGuard(helper, log);
            if (blank(firewallRule))
                throw new IOException("[PRE_BLOCK] 无法建立 .NET 临时出站防火墙隔离。请从 LicenseRecoverGUI.exe 启动并通过管理员权限(UAC)，"
                        + "同时确认 Windows Firewall 服务可用；为避免联网校验，已拒绝调用目标注册组件。");
            log.accept("[dotnet-stage] PRE_BLOCK: OK (" + helper.getName() + ")\n");

            if (!dryRun) {
                if (backup || legacyDs01xx || nativeRegInfoIdentityRepair)
                    backupDotNetRegistrationFiles(originals, log);
                blockPrimaryDotNetConfigs(d, log);
                blockSidecars(d, false, false, log);
                log.accept("[pre-block] authorization network isolation is active before gencode / DoRegistry / CheckReInfo.\n");
            } else {
                log.accept("[dry-run] temporary process-level outbound guard is active; configuration files remain unchanged.\n");
            }

            List<String> generate = new ArrayList<String>();
            generate.add(helper.getAbsolutePath());
            if (legacyDs01xx) generate.add("legacy-gencode"); else generate.add("gencode");
            generate.add(d.runtimeDir.getAbsolutePath());
            generate.add("--product"); generate.add(registrationProduct);
            if (legacyDs01xx) { generate.add("--version"); generate.add(d.versionId); }
            if (!legacyDs01xx) { generate.add("--regstr"); generate.add(regStr); }
            log.accept("[dotnet-stage] GENCODE: start\n");
            NativeProcessResult generated = runNativeCapture(generate, d.appRoot, log);
            if (generated.exitCode != 0)
                throw nativeFailure("GENCODE", "target-native request-code generation failed", generated);
            log.accept("[dotnet-stage] GENCODE: OK\n");

            String request = findLabeledHex(generated.output, "注册申请号", "申请号");
            String auth = legacyDs01xx
                    ? (blank(request) ? null : LegacyDotNetProtocol.generateAuthorizationCode(
                            request, d.versionId, registrationProduct).code)
                    : findLabeledHex(generated.output, "离线授权码", "授权码");
            if (blank(request) || blank(auth))
                throw new IOException("[GENCODE_PARSE] helper returned success but request/auth fields were not parsed; output="
                        + compactNativeOutput(generated.output));
            log.accept("[dotnet-stage] GENCODE_PARSE: OK\n");

            String machine = null;
            try {
                String plain = desDecryptHex(request, "itmcsoft");
                if (!legacyDs01xx && plain != null && plain.length() >= 20) machine = plain.substring(4, 20);
            } catch (Throwable ignore) { }

            log.accept("[one-click] .NET native registration flow: PRE-BLOCK -> gencode -> DoRegistry -> CheckReInfo\n");
            log.accept("[one-click] appProduct=" + valueOrPending(appProduct)
                    + " registrationProduct=" + valueOrPending(registrationProduct)
                    + " products=" + valueOrPending(regStr) + " RegID=" + valueOrPending(machine) + "\n");
            if (dryRun) {
                log.accept("[dry-run] native request/auth codes generated under outbound isolation; registered files will be restored to the initial snapshot before exit.\n");
                return new Result(true, "Preview completed under temporary outbound isolation; no file was changed.",
                        d, machine, legacyDs01xx ? null : request, legacyDs01xx ? null : auth);
            }

            List<String> apply = new ArrayList<String>();
            apply.add(helper.getAbsolutePath());
            if (legacyDs01xx) apply.add("legacy-doreg"); else apply.add("doreg");
            apply.add(d.runtimeDir.getAbsolutePath());
            apply.add("--seq"); apply.add(request);
            apply.add("--code"); apply.add(auth);
            apply.add("--product"); apply.add(registrationProduct);
            if (legacyDs01xx) { apply.add("--version"); apply.add(d.versionId); }
            // Keep the helper from changing network settings itself; the outer coordinator
            // already established isolation before the first vendor-code call.
            if (!legacyDs01xx) {
                apply.add("--no-block-net");
                if (!backup) apply.add("--no-backup");
            }
            log.accept("[dotnet-stage] DOREG: start\n");
            NativeProcessResult applied = runNativeCapture(apply, d.appRoot, log);
            if (applied.exitCode != 0)
                throw nativeFailure("DOREG", "target RegeditMain.DoRegistry() rejected the generated code", applied);
            log.accept("[dotnet-stage] DOREG: OK\n");
            if (nativeRegInfoIdentityRepair) {
                File siteConfig = new File(d.appRoot, "config.xml");
                String before = readUtf8(siteConfig);
                String after = normalizeNativeRegInfoUserId(before, registrationProduct, d.versionId);
                if (!after.equals(before)) {
                    Files.write(siteConfig.toPath(), after.getBytes(StandardCharsets.UTF_8));
                    if (!after.equals(readUtf8(siteConfig)))
                        throw new IOException("[REGINFO_USERID] persisted regName changed unexpectedly");
                    log.accept("[dotnet-reginfo] native RegeditInfo.UserID restored to expected local identity; original other fields retained.\n");
                } else {
                    log.accept("[dotnet-reginfo] native RegeditInfo.UserID already matches.\n");
                }
            }

            List<String> verify = new ArrayList<String>();
            verify.add(helper.getAbsolutePath());
            if (legacyDs01xx) verify.add("legacy-verify"); else verify.add("verify");
            verify.add(d.runtimeDir.getAbsolutePath());
            verify.add("--product"); verify.add(registrationProduct);
            if (legacyDs01xx) { verify.add("--version"); verify.add(d.versionId); }
            log.accept("[dotnet-stage] VERIFY: start\n");
            NativeProcessResult checked = runNativeCapture(verify, d.appRoot, log);
            if (checked.exitCode != 0
                    || (legacyDs01xx && !checked.output.contains("LEGACY_NATIVE_CHECKREG_OK")))
                throw nativeFailure("VERIFY", "target-native registration validation did not confirm the write-back", checked);
            log.accept("[dotnet-stage] VERIFY: OK\n");

            // Check the exact site-root record consumed by the modern Web runtime.
            if (!lowercaseChain && !legacyDs01xx) {
                File siteConfig = new File(d.appRoot, "config.xml");
                String persistedRegStr = recoverDotNetLocalRegStrFromConfig(siteConfig, appProduct);
                if (blank(persistedRegStr))
                    throw new IOException("[MODE_VERIFY] uppercase CheckReInfo passed, but site-root config.xml has no readable modern RegStr for ProName=" + appProduct);
                if (!blank(d.versionId) && !containsRegStrToken(persistedRegStr, d.versionId))
                    throw new IOException("[MODE_VERIFY] site-root persisted RegStr does not contain current SoftVersionID=" + d.versionId + "; RegStr=" + persistedRegStr);
                log.accept("[dotnet-mode-verify] persisted root RegStr=" + persistedRegStr + "\n");
            }

            if (blockNet) {
                // Re-assert in case the native writer rewrote config.xml while registering.
                blockPrimaryDotNetConfigs(d, log);
                blockSidecars(d, false, false, log);
            } else {
                restoreDotNetAuthorizationNetworkSettings(originals, d, log);
            }
            if (legacyDs01xx) {
                NativeProcessResult finalCheck = runNativeCapture(Arrays.asList(
                        helper.getAbsolutePath(), "legacy-verify", d.runtimeDir.getAbsolutePath(),
                        "--product", registrationProduct, "--version", d.versionId), d.appRoot, null);
                if (finalCheck.exitCode != 0 || !finalCheck.output.contains("LEGACY_NATIVE_CHECKREG_OK"))
                    throw new IOException("[VERIFY] DS0101 final configuration did not pass the native website check.");
            }
            // Final read-only assertion: native or web verification may lazily
            // rewrite config.xml. Never report success if the identity was cleared.
            if (nativeRegInfoIdentityRepair) {
                File persistedConfig = new File(d.appRoot, "config.xml");
                String persisted = readUtf8(persistedConfig);
                if (!persisted.equals(normalizeNativeRegInfoUserId(
                        persisted, registrationProduct, d.versionId))) {
                    throw new IOException("[REGINFO_USERID] native verification changed persisted identity");
                }
                log.accept("[dotnet-reginfo] final persisted RegeditInfo.UserID verified.\n");
            }
            log.accept("[verify] selected native registration and website validation passed while outbound traffic was isolated.\n");
            return new Result(true,
                    legacyDs01xx ? "DS01xx original native registration and website checks passed for " + d.versionId + ". Restart IIS to confirm persistence."
                    : ".NET local authorization was applied and verified through the target-preferred registration chain while outbound traffic was isolated. Restart the IIS app pool/site.",
                    d, machine, legacyDs01xx ? null : request, legacyDs01xx ? null : auth);
        } catch (Throwable ex) {
            boolean rollbackOk = originals == null || restoreDotNetRegistrationFiles(originals, log);
            if (!rollbackOk)
                throw new IOException("[ROLLBACK] Original .NET files could not all be restored; "
                        + "use the saved preoneclick backups before restarting IIS.", ex);
            if (ex instanceof Exception) throw (Exception) ex;
            throw new Exception(ex);
        } finally {
            try {
                // A successful preview also needs to remove files created by
                // native request generation and restore changed config values.
                if (dryRun && originals != null
                        && !restoreDotNetRegistrationFiles(originals, log))
                    throw new IOException("[PREVIEW_ROLLBACK] Preview did not restore all original files.");
            } finally {
                removeTemporaryDotNetNetworkGuard(firewallRule, log);
            }
        }
    }

    static final class NativeProcessResult {
        final int exitCode;
        final String output;
        NativeProcessResult(int exitCode, String output) { this.exitCode=exitCode; this.output=output==null?"":output; }
    }

    private static final long NATIVE_PROCESS_TIMEOUT_SECONDS = 180L;

    static NativeProcessResult runNativeCapture(List<String> cmd, File workDir, Consumer<String> log) throws Exception {
        return runNativeCapture(cmd, workDir, log, NATIVE_PROCESS_TIMEOUT_SECONDS);
    }

    /**
     * Bounded helper-process execution with concurrent output draining.
     * Keeps unresponsive native code from blocking the GUI indefinitely.
     */
    static NativeProcessResult runNativeCapture(List<String> cmd, File workDir, Consumer<String> log,
                                                long timeoutSeconds) throws Exception {
        if (timeoutSeconds <= 0) throw new IllegalArgumentException("timeoutSeconds must be positive");
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        if (workDir != null && workDir.isDirectory()) pb.directory(workDir);
        Map<String,String> env = pb.environment();
        env.put("HTTP_PROXY", "http://127.0.0.1:9");
        env.put("HTTPS_PROXY", "http://127.0.0.1:9");
        env.put("ALL_PROXY", "http://127.0.0.1:9");
        env.put("NO_PROXY", "localhost,127.0.0.1,::1");
        Process p = pb.start();
        StringBuffer output = new StringBuffer();
        Thread drainer = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() < 1024 * 1024) output.append(line).append('\n');
                    if (log != null) {
                        try { log.accept(line + "\n"); }
                        catch (RuntimeException ignored) { }
                    }
                }
            } catch (IOException ex) {
                output.append("[native-output-warning] ").append(ex.toString()).append('\n');
            }
        }, "LicenseRecover-native-output");
        drainer.setDaemon(true);
        drainer.start();
        boolean done;
        try {
            done = p.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            p.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("[NATIVE_INTERRUPTED] Native operation interrupted; child terminated.", ex);
        }
        if (!done) {
            p.destroyForcibly();
            try { p.waitFor(3L, TimeUnit.SECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        }
        try { drainer.join(1500L); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        if (!done) {
            String message = "[NATIVE_TIMEOUT] Native helper exceeded " + timeoutSeconds
                    + " seconds and was terminated; inspect the operation log.";
            output.append(message).append('\n');
            if (log != null) {
                try { log.accept(message + "\n"); } catch (RuntimeException ignored) { }
            }
            return new NativeProcessResult(124, output.toString());
        }
        if (drainer.isAlive()) output.append("[native-output-warning] Output stream did not close in time.\n");
        return new NativeProcessResult(p.exitValue(), output.toString());
    }

    static String findLabeledHex(String output, String... labels) {
        if (output == null) return null;
        for (String label : labels) {
            Matcher m = Pattern.compile("(?im)" + Pattern.quote(label) + "\\s*[:：]\\s*([0-9a-f]+)").matcher(output);
            if (m.find()) return m.group(1).trim();
        }
        return null;
    }

    private static IOException nativeFailure(String stage, String action, NativeProcessResult result) {
        return new IOException("[" + stage + "] " + action + "; exit=" + result.exitCode
                + "; output=" + compactNativeOutput(result.output));
    }

    static String compactNativeOutput(String output) {
        if (output == null) return "<empty>";
        String s = output.replace('\r', ' ').replace('\n', ' ');
        s = s.replaceAll("(?i)(注册申请号|申请号|离线授权码|授权码)\\s*[:：]\\s*[0-9a-f]{32,}", "$1:<redacted>");
        s = s.replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) return "<empty>";
        return s.length() <= 600 ? s : "..." + s.substring(s.length() - 600);
    }

    private static File findDotNetNativeHelper() {
        File dir = toolDir();
        File nested = new File(dir, "LicenseRecover.NET" + File.separator + "LicenseRecover.NET.exe");
        if (nested.isFile()) return nested;
        File flat = new File(dir, "LicenseRecover.NET.exe");
        return flat.isFile() ? flat : null;
    }

    private static File findDotNetAspNetHostHelper() {
        File dir = toolDir();
        File nested = new File(dir, "LicenseRecover.NET" + File.separator + "LicenseRecover.NET.AspNetHost.exe");
        if (nested.isFile()) return nested;
        File flat = new File(dir, "LicenseRecover.NET.AspNetHost.exe");
        return flat.isFile() ? flat : null;
    }

    private static File findDotNetModernNativeHelper() {
        File dir = toolDir();
        File nested = new File(dir, "LicenseRecover.NET" + File.separator + "LicenseRecover.NET.Modern.exe");
        if (nested.isFile()) return nested;
        File flat = new File(dir, "LicenseRecover.NET.Modern.exe");
        return flat.isFile() ? flat : null;
    }

    static File findExactChild(File dir, String exactName) {
        if (dir == null || !dir.isDirectory() || exactName == null) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File file : files) {
            if (file.isFile() && exactName.equals(file.getName())) return file;
        }
        return null;
    }

    static File selectDotNetRegeditAssembly(File runtimeDir) {
    // Match the target Web runtime: modern uppercase first, legacy lowercase fallback.
    File upper = findExactChild(runtimeDir, "ITMC.Regedit.dll");
    if (upper != null) return upper;
    return findExactChild(runtimeDir, "itmcRegedit.dll");
}

    static String detectLowercaseDotNetRegistrationProduct(File lowerDll) {
        return detectLowercaseDotNetRegistrationProduct(extractUtf16Ascii(lowerDll));
    }

    static String detectLowercaseDotNetRegistrationProduct(Set<String> strings) {
        if (strings == null || strings.isEmpty()) return null;
        LinkedHashSet<String> candidates = new LinkedHashSet<String>();
        for (String raw : strings) {
            if (raw == null) continue;
            String key = raw.trim();
            if (key.length() <= 4 || !key.regionMatches(true, 0, "itmc", 0, 4)) continue;
            String family = key.substring(4).trim();
            if (!validRegistrationToken(family) || "soft".equalsIgnoreCase(family)) continue;
            String familyUpper = family.toUpperCase(Locale.ROOT);
            boolean paired = false;
            for (String markerRaw : strings) {
                if (markerRaw == null) continue;
                String marker = markerRaw.replaceAll("[^A-Za-z0-9._-]", "").toUpperCase(Locale.ROOT);
                if (marker.endsWith(familyUpper + "OK")) {
                    paired = true;
                    break;
                }
            }
            if (paired) candidates.add(family);
        }
        return candidates.size() == 1 ? candidates.iterator().next() : null;
    }

    /**
     * Snapshot every known native registration output, including paths that do
     * NOT exist yet. A null entry is a deletion tombstone on rollback.
     *
     * DS01xx CheckServerID creates/updates notRegFile.xml and CheckLocalReg
     * can update config.xml even during a verification attempt. Filtering
     * candidates with addIfFile silently loses those creation tombstones.
     */
    static LinkedHashMap<File, byte[]> snapshotDotNetRegistrationFiles(Detection d) throws IOException {
        if (d == null || d.appRoot == null || d.runtimeDir == null)
            throw new IOException("[SNAPSHOT] Invalid .NET site root/bin directory");
        LinkedHashMap<File, byte[]> out = new LinkedHashMap<File, byte[]>();
        List<File> candidates = new ArrayList<File>();
        // Keep fixed output paths even if absent at the beginning of a run.
        for (File directory : new File[]{d.appRoot, d.runtimeDir}) {
            candidates.add(new File(directory, "config.xml"));
            candidates.add(new File(directory, "Register.xml"));
            candidates.add(new File(directory, "notRegFile.xml"));
        }
        candidates.add(new File(d.appRoot, "Web.config"));
        // Sidecar configs are only included if they already exist.
        addConfigs(candidates, d.appRoot);
        addConfigs(candidates, d.runtimeDir);
        HashSet<String> seen = new HashSet<String>();
        for (File f : candidates) {
            String key;
            try { key = f.getCanonicalPath().toLowerCase(Locale.ROOT); }
            catch (IOException ex) { key = f.getAbsolutePath().toLowerCase(Locale.ROOT); }
            if (!seen.add(key)) continue;
            out.put(f, f.isFile() ? Files.readAllBytes(f.toPath()) : null);
        }
        return out;
    }

    private static void backupDotNetRegistrationFiles(LinkedHashMap<File, byte[]> originals, Consumer<String> log) throws IOException {
        if (originals == null) throw new IOException("[BACKUP] missing registration snapshot");
        for (Map.Entry<File, byte[]> e : originals.entrySet()) {
            if (e.getValue() == null) continue;
            File f = e.getKey();
            // Reject concurrent changes between the memory snapshot and disk
            // backup; a stale backup cannot be relied on for safe rollback.
            if (!f.isFile() || !Arrays.equals(e.getValue(), Files.readAllBytes(f.toPath())))
                throw new IOException("[BACKUP] target changed since snapshot: " + f.getAbsolutePath());
            File bak = uniqueBackup(f);
            try {
                SafetyBackup.requireCopy(f.toPath(), bak.toPath(), log);
            } catch (Exception ex) {
                throw new IOException("[BACKUP] verified backup failed for " + f.getName(), ex);
            }
        }
    }

    static boolean restoreDotNetRegistrationFiles(LinkedHashMap<File, byte[]> originals, Consumer<String> log) {
        if (originals == null) return false;
        boolean restoredAll = true;
        for (Map.Entry<File, byte[]> e : originals.entrySet()) {
            try {
                File f = e.getKey();
                byte[] original = e.getValue();
                if (original == null) {
                    if (Files.deleteIfExists(f.toPath()) && log != null)
                        log.accept("[rollback] removed newly-created " + f.getAbsolutePath() + "\n");
                } else if (!f.isFile() || !Arrays.equals(original, Files.readAllBytes(f.toPath()))) {
                    Files.write(f.toPath(), original);
                    if (log != null) log.accept("[rollback] restored " + f.getAbsolutePath() + "\n");
                }
                // If the contents match, do not unnecessarily rewrite files.
            } catch (Throwable r) {
                restoredAll = false;
                if (log != null) log.accept("[rollback-warning] " + e.getKey().getAbsolutePath() + ": " + safe(r) + "\n");
            }
        }
        return restoredAll;
    }

    private static void blockPrimaryDotNetConfigs(Detection d, Consumer<String> log) throws Exception {
        File[] files = new File[]{ new File(d.appRoot, "config.xml"), new File(d.runtimeDir, "config.xml") };
        HashSet<String> seen = new HashSet<String>();
        for (File f : files) {
            if (!f.isFile()) continue;
            String key = f.getCanonicalPath().toLowerCase(Locale.ROOT);
            if (!seen.add(key)) continue;
            String original = readUtf8(f);
            if (!hasDotNetAuthorizationConfigStructure(original)) {
                validateXml(original);
                if (log != null) log.accept("[pre-block-skip] " + f.getAbsolutePath()
                        + " has no authorization <reg>/Service node; process firewall guard remains active.\n");
                continue;
            }
            String updated = putElement(original, "Service", BLOCK_ENDPOINT);
            validateXml(updated);
            if (!original.equals(updated)) {
                Files.write(f.toPath(), updated.getBytes(StandardCharsets.UTF_8));
                if (log != null) log.accept("[block-net] " + f.getAbsolutePath() + "\n");
            }
        }
    }

    static boolean hasDotNetAuthorizationConfigStructure(String xml) {
        if (xml == null) return false;
        if (Pattern.compile("(?is)<Service\\b[^>]*>.*?</Service\\s*>").matcher(xml).find()) return true;
        if (Pattern.compile("(?is)<reg\\b[^>]*>.*?</reg\\s*>").matcher(xml).find()) return true;
        return Pattern.compile("(?is)<reg\\b[^>]*/\\s*>").matcher(xml).find();
    }

    static String installTemporaryDotNetNetworkGuard(File helper, Consumer<String> log) throws Exception {
        if (!isWindows() || helper == null || !helper.isFile()) return null;
        String rule = "LicenseRecover-Temp-" + Long.toHexString(System.nanoTime());
        List<String> cmd = Arrays.asList("netsh", "advfirewall", "firewall", "add", "rule",
                "name=" + rule, "dir=out", "action=block", "enable=yes", "profile=any",
                "program=" + helper.getAbsolutePath());
        NativeProcessResult r = runSystemCommand(cmd);
        if (r.exitCode != 0) {
            if (log != null) log.accept("[pre-block-error] Windows Firewall guard failed: " + r.output + "\n");
            return null;
        }
        if (log != null) log.accept("[pre-block] Windows Firewall outbound guard installed for "
                + helper.getName() + " (" + rule + ")\n");
        return rule;
    }

    static void removeTemporaryDotNetNetworkGuard(String rule, Consumer<String> log) {
        if (blank(rule) || !isWindows()) return;
        try {
            NativeProcessResult r = runSystemCommand(Arrays.asList("netsh", "advfirewall", "firewall",
                    "delete", "rule", "name=" + rule));
            if (log != null) log.accept(r.exitCode == 0
                    ? "[pre-block] temporary Windows Firewall guard removed.\n"
                    : "[pre-block-warning] failed to remove temporary firewall guard: " + r.output + "\n");
        } catch (Throwable ex) {
            if (log != null) log.accept("[pre-block-warning] failed to remove temporary firewall guard: " + safe(ex) + "\n");
        }
    }

    // netsh and other OS commands must never wait forever. The native
    // registration helper already has a bounded runner; reuse it for firewall
    // setup/cleanup so a stalled Windows service cannot freeze one-click UI.
    static NativeProcessResult runSystemCommand(List<String> cmd) throws Exception {
        return runNativeCapture(cmd, null, null, 20L);
    }

    private static void restoreDotNetAuthorizationNetworkSettings(LinkedHashMap<File, byte[]> originals,
                                                                   Detection d, Consumer<String> log) {
        if (originals == null) return;
        HashSet<String> primary = new HashSet<String>();
        try { primary.add(new File(d.appRoot, "config.xml").getCanonicalPath().toLowerCase(Locale.ROOT)); } catch (Throwable ignore) { }
        try { primary.add(new File(d.runtimeDir, "config.xml").getCanonicalPath().toLowerCase(Locale.ROOT)); } catch (Throwable ignore) { }
        Pattern service = Pattern.compile("(?is)<Service\\b[^>]*>.*?</Service\\s*>");
        for (Map.Entry<File, byte[]> e : originals.entrySet()) {
            File f = e.getKey();
            byte[] originalBytes = e.getValue();
            if (originalBytes == null || f == null || !f.isFile()) continue;
            try {
                String key = f.getCanonicalPath().toLowerCase(Locale.ROOT);
                if (!primary.contains(key)) {
                    // Sidecar/Web.config files are not registration write targets; restore exactly.
                    Files.write(f.toPath(), originalBytes);
                    continue;
                }
                String before = new String(originalBytes, StandardCharsets.UTF_8);
                String current = readUtf8(f);
                Matcher om = service.matcher(before);
                Matcher cm = service.matcher(current);
                String restored;
                if (om.find()) {
                    String originalService = om.group();
                    restored = cm.find()
                            ? current.substring(0, cm.start()) + originalService + current.substring(cm.end())
                            : current;
                } else {
                    restored = cm.replaceFirst("");
                }
                validateXml(restored);
                Files.write(f.toPath(), restored.getBytes(StandardCharsets.UTF_8));
            } catch (Throwable ex) {
                if (log != null) log.accept("[pre-block-warning] could not restore original network setting for "
                        + f.getAbsolutePath() + ": " + safe(ex) + "\n");
            }
        }
        if (log != null) log.accept("[pre-block] temporary authorization network settings restored (--no-block-net).\n");
    }

    private static String valueOrPending(String value) { return blank(value) ? "<auto>" : value; }


    /**
     * Narrow, post-native-write reconciliation for the hash-pinned uppercase
     * registration DLL. DoRegistry generates a fresh RegeditInfo but leaves its
     * UserID unset; the GUI-supplied RegeditMain.UserID writes WebSerUserID
     * instead. Change ONLY an absent/empty native JSON UserID; do not override
     * another nonempty identity, fabricate a registration, or alter other fields.
     *
     * Call ONLY after native DoRegistry returns success and the coordinator
     * snapshots/backs up the original site files. The subsequent native
     * CheckReInfo + website validation must still accept the result.
     */
    static String normalizeNativeRegInfoUserId(String xml, String product, String version)
            throws Exception {
        if (blank(xml) || blank(product) || blank(version))
            throw new IOException("[REGINFO_USERID] site/product/version unavailable");
        String encoded = firstElement(xml, "regName");
        if (blank(encoded)) throw new IOException("[REGINFO_USERID] native regName unavailable");
        String key = "*ITMC" + product + "OK*";
        String clear = desDecryptHex(encoded.trim(), key);
        if (clear.length() < 14 || clear.length() > MAX_METADATA_TEXT_CHARS
                || !clear.substring(0, 6).matches("[0-9]{6}")
                || !clear.substring(clear.length() - 6).matches("[0-9]{6}"))
            throw new IOException("[REGINFO_USERID] native envelope shape not verified");
        String json = clear.substring(6, clear.length() - 6);
        if (!json.startsWith("{") || !json.endsWith("}")
                || !product.equals(nativeRegInfoJsonString(json, "ProName"))
                || !containsRegStrToken(nativeRegInfoJsonString(json, "RegStr"), version)
                || blank(nativeRegInfoJsonString(json, "RegID")))
            throw new IOException("[REGINFO_USERID] original native record is not the selected product/version");
        Pattern pattern = Pattern.compile("\"UserID\"\\s*:\\s*(null|\"(?:\\\\.|[^\"\\\\])*\")");
        Matcher match = pattern.matcher(json);
        if (!match.find()) throw new IOException("[REGINFO_USERID] native record has no UserID field");
        int start = match.start(1), end = match.end(1);
        String oldValue = match.group(1);
        if (match.find()) throw new IOException("[REGINFO_USERID] duplicate UserID field");
        if (("\"" + USER_ID + "\"").equalsIgnoreCase(oldValue)) return xml;
        if (!"null".equals(oldValue) && !"\"\"".equals(oldValue))
            throw new IOException("[REGINFO_USERID] existing nonempty identity is different; refusing overwrite");
        String fixedJson = json.substring(0, start) + "\"" + USER_ID + "\""
                + json.substring(end);
        String fixedClear = clear.substring(0, 6) + fixedJson
                + clear.substring(clear.length() - 6);
        String fixedEncoded = desEncryptHex(fixedClear, key);
        if (!fixedClear.equals(desDecryptHex(fixedEncoded, key)))
            throw new IOException("[REGINFO_USERID] local ciphertext round-trip failed");
        String updated = putElement(xml, "regName", fixedEncoded);
        validateXml(updated);
        return updated;
    }

    private static String nativeRegInfoJsonString(String json, String field)
            throws IOException {
        Pattern p = Pattern.compile("\"" + Pattern.quote(field)
                + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher m = p.matcher(json);
        if (!m.find()) throw new IOException("[REGINFO_USERID] missing required native field");
        String value = m.group(1);
        if (m.find() || value.indexOf('\\') >= 0)
            throw new IOException("[REGINFO_USERID] ambiguous native JSON field");
        return value;
    }

    private static void verifyPersisted(File cfg,String product,String machine) throws Exception {
        String xml=readUtf8(cfg), enc=firstElement(xml,"regName");
        if (blank(enc)) throw new IOException("regName missing after write");
        String plain=desDecryptHex(enc.trim(),"*ITMC"+product+"OK*");
        if (plain.length()<12) throw new IOException("regName round-trip failed");
        String j=plain.substring(6,plain.length()-6);
        if (!j.contains("\"UserID\":\""+USER_ID+"\"") || !j.contains("\"RegID\":\""+machine+"\"") || !j.contains("\"ProName\":\""+product+"\""))
            throw new IOException("persisted RegInfo identity fields do not match");
        validateXml(xml);
    }

    static String getRegNo(String configXml, boolean useSoftNo, Consumer<String> log) throws Exception {
        String soft=match(WEB_SOFT_NO,configXml);
        if (useSoftNo && !blank(soft)) {
            try {
                String cpu=wmic("cpu","ProcessorId");
                String decoded=desDecryptHex(soft.trim(),cpu);
                if (!blank(decoded)) { if (log!=null) log.accept("[machine-id] reused RegNo decoded from WebSerSoftNo.\n"); return decoded.trim(); }
            } catch (Throwable ignore) { if (log!=null) log.accept("[machine-id] WebSerSoftNo unavailable; falling back to vendor WMI rule.\n"); }
        }
        String cpu=unknown(wmic("cpu","ProcessorId"));
        String disk=unknown(wmic("diskdrive","Signature"));
        String board=unknown(wmic("baseboard","SerialNumber"));
        if (eqUnknown(disk) && eqUnknown(cpu)) {
            String host;
            try { host=InetAddress.getLocalHost().getHostName(); } catch(Exception e){ host=System.getenv("COMPUTERNAME"); }
            if (host==null) host=""; while(host.length()<17) host="0"+host;
            return host.substring(host.length()-17,host.length()-1);
        }
        while(cpu.length()<9) cpu="0"+cpu; while(disk.length()<9) disk="0"+disk;
        if (eqUnknown(board) || "None".equals(board)) board=cpu; else while(board.length()<9) board="0"+board;
        return board.substring(board.length()-9,board.length()-1)+disk.substring(disk.length()-9,disk.length()-1);
    }

    static String buildRegInfoJson(String machine,String product,String regStr) {
        Calendar b=Calendar.getInstance(); b.set(Calendar.HOUR_OF_DAY,0);b.set(Calendar.MINUTE,0);b.set(Calendar.SECOND,0);b.set(Calendar.MILLISECOND,0);
        Calendar e=Calendar.getInstance(); e.clear();e.set(2099,Calendar.DECEMBER,31,0,0,0);
        return "{"+
                "\"RegStr\":\""+json(regStr)+"\","+
                "\"ClassNum\":-1,"+
                "\"RegID\":\""+json(machine)+"\","+
                "\"UserID\":\""+USER_ID+"\","+
                "\"ProName\":\""+json(product)+"\","+
                "\"BeginDate\":\""+dotNetDate(b.getTimeInMillis())+"\","+
                "\"beginDate\":0,\"endDate\":0,"+
                "\"EndDate\":\""+dotNetDate(e.getTimeInMillis())+"\","+
                "\"TotalTimes\":-1,\"UserTimes\":1,\"Net\":true,\"MaxCon\":-1,\"CountDay\":10}";
    }

    private static String dotNetDate(long ms) {
        int off=TimeZone.getDefault().getOffset(ms), mins=Math.abs(off)/60000;
        return "/Date("+ms+(off>=0?"+":"-")+String.format(Locale.ROOT,"%02d%02d",mins/60,mins%60)+")/";
    }

    static String desEncryptHex(String text,String password) throws Exception {
        byte[] k=desKey(password); Cipher c=Cipher.getInstance("DES/CBC/PKCS5Padding");
        c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(k,"DES"),new IvParameterSpec(k)); return hex(c.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }
    static String desDecryptHex(String text,String password) throws Exception {
        byte[] k=desKey(password); Cipher c=Cipher.getInstance("DES/CBC/PKCS5Padding");
        c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(k,"DES"),new IvParameterSpec(k)); return new String(c.doFinal(unhex(text)),StandardCharsets.UTF_8);
    }
    private static byte[] desKey(String p) throws Exception {
        byte[] md5=MessageDigest.getInstance("MD5").digest((p==null?"":p).getBytes(StandardCharsets.UTF_8));
        return hex(md5).substring(0,8).getBytes(StandardCharsets.US_ASCII);
    }

    static String updateLocalLicenseXml(String original,String regName,boolean blockNet) throws Exception {
        String x=putElement(original,"regName",regName); x=putElement(x,"regType","1");
        if (blockNet) x=putElement(x,"Service",BLOCK_ENDPOINT); return x;
    }
    private static String putElement(String xml,String name,String value) throws Exception {
        Pattern p=Pattern.compile("(?is)<"+Pattern.quote(name)+"\\b[^>]*>.*?</"+Pattern.quote(name)+"\\s*>");
        Matcher m=p.matcher(xml);
        if (m.find()) {
            String old=m.group(); int gt=old.indexOf('>'), lt=old.toLowerCase(Locale.ROOT).lastIndexOf("</"+name.toLowerCase(Locale.ROOT));
            String rep=old.substring(0,gt+1)+xmlEscape(value)+old.substring(lt);
            return xml.substring(0,m.start())+rep+xml.substring(m.end());
        }
        Pattern reg=Pattern.compile("(?is)<reg\\b[^>]*>.*?</reg\\s*>"); Matcher r=reg.matcher(xml);
        if (r.find()) {
            String b=r.group(), sep=xml.contains("\r\n")?"\r\n":"\n"; int close=b.toLowerCase(Locale.ROOT).lastIndexOf("</reg");
            String rep=b.substring(0,close)+sep+"    <"+name+">"+xmlEscape(value)+"</"+name+">"+sep+b.substring(close);
            return xml.substring(0,r.start())+rep+xml.substring(r.end());
        }
        Pattern selfReg=Pattern.compile("(?is)<reg\\b([^>]*)/\\s*>"); Matcher sr=selfReg.matcher(xml);
        if (sr.find()) {
            String attrs=sr.group(1), sep=xml.contains("\r\n")?"\r\n":"\n";
            String rep="<reg"+attrs+">"+sep+"    <"+name+">"+xmlEscape(value)+"</"+name+">"+sep+"</reg>";
            return xml.substring(0,sr.start())+rep+xml.substring(sr.end());
        }
        throw new IOException("config.xml has no <reg> node");
    }

    private static File findDotNetConfig(Detection d) {
        File root=new File(d.appRoot,"config.xml"); if(root.isFile()) return root;
        File bin=new File(d.runtimeDir,"config.xml"); return bin.isFile()?bin:null;
    }

    /** Reuse AppDetector's strict, local-only recognition while walking structural ancestors. */
    private static File findDotNetBin(File start) {
        File cur = start;
        while (cur != null) {
            File found = AppDetector.findDotNetBinLocal(cur);
            if (found != null) return found;
            if (!structural(cur.getName())) break;
            cur = cur.getParentFile();
        }
        return null;
    }

    private static File findJavaLib(File start) {
        File cur = start;
        while (cur != null) {
            File found = AppDetector.findJavaLibLocal(cur);
            if (found != null) return found;
            if (!structural(cur.getName())) break;
            cur = cur.getParentFile();
        }
        return null;
    }

    private static boolean structural(String n) {
        return "bin".equalsIgnoreCase(n) || "lib".equalsIgnoreCase(n)
                || "WEB-INF".equalsIgnoreCase(n) || "classes".equalsIgnoreCase(n)
                || "data".equalsIgnoreCase(n);
    }

    private static String readVersion(File root,File bin) { String x=readVersionFile(new File(root,"config.xml")); return x!=null?x:readVersionFile(new File(bin,"config.xml")); }
    private static String readJavaVersion(File root) {
        if(root==null)return null; File y=new File(root,"systemConfig.yml");
        try{if(y.isFile())try(BufferedReader lines=new BufferedReader(new StringReader(StandardCharsets.UTF_8.newDecoder().decode(
                java.nio.ByteBuffer.wrap(AppDetector.readMetadataBytes(y,AppDetector.MAX_PROPERTIES_BYTES))).toString()))){
            String s;while((s=lines.readLine())!=null){String t=s.trim();if(t.toLowerCase(Locale.ROOT).contains("versionid")){int i=t.indexOf(':');if(i<0)i=t.indexOf('=');if(i>=0&&!blank(t.substring(i+1)))return t.substring(i+1).trim();}}}}catch(Exception ignore){}
        String dataVersion=readVersionFile(new File(root,"data"+File.separator+"config.xml"));
        if(dataVersion!=null)return dataVersion;
        // XMT classes/config.xml fallback
        return readVersionFile(new File(root,"WEB-INF"+File.separator+"classes"+File.separator+"config.xml"));
    }
    private static String readVersionFile(File f) { try{if(!f.isFile())return null;return match(SOFT_VERSION,readUtf8(f));}catch(Exception e){return null;} }

    /**
     * Resolve the direct .NET registration ProName from this application's own
     * Web.config.  The configuration value is executable evidence only when the
     * same target ITMC.Web.dll also contains that product token and the native
     * local-registration/check flow.  Folder names and VersionID prefixes are
     * deliberately not used as proof here.
     */
    static String detectConfiguredDotNetProduct(File root, File bin, String version) {
        if (root == null || bin == null || blank(version)) return null;
        File webDll = new File(bin, "ITMC.Web.dll");
        File webConfig = new File(root, "Web.config");
        String product = readAppSetting(webConfig, "productName");
        if (blank(product) || !product.matches("(?i)[A-Z0-9][A-Z0-9._-]{1,63}")) return null;
        if (!targetContainsAll(webDll, product, "RegeditNew", "NewRegistry", "DoRegistry",
                "ProName", "SoftVersionID", "GetProVersion", "CheckSoftVersionID")) return null;
        return product.trim();
    }

    private static String readAppSetting(File webConfig, String wantedKey) {
        if (webConfig == null || !webConfig.isFile() || blank(wantedKey)) return null;
        try {
            String xml = readUtf8(webConfig);
            Matcher add = Pattern.compile("(?is)<add\\b([^>]*)>").matcher(xml);
            while (add.find()) {
                String attrs = add.group(1);
                String key = xmlAttribute(attrs, "key");
                if (!wantedKey.equalsIgnoreCase(key)) continue;
                String value = xmlAttribute(attrs, "value");
                return blank(value) ? null : unxml(value.trim());
            }
        } catch (Throwable ignore) { }
        return null;
    }

    private static String xmlAttribute(String attrs, String name) {
        if (attrs == null || name == null) return null;
        Matcher m = Pattern.compile("(?is)\\b" + Pattern.quote(name)
                + "\\s*=\\s*([\\\"'])(.*?)\\1").matcher(attrs);
        return m.find() ? m.group(2) : null;
    }

    /**
     * Direct local-registration identity used by Regester.Page_Load/Button1_Click:
     * configured ProName + current config.xml SoftVersionID.  This is kept separate
     * from RegisterVersion.db, whose parent product/version rows are compatibility
     * aliases consumed by GetProVersion()/CheckReg rather than the direct page identity.
     */
    static String detectDirectDotNetRegStr(Detection d) {
        if (d == null || d.appRoot == null || d.runtimeDir == null
                || blank(d.productName) || blank(d.versionId)) return null;
        String configured = detectConfiguredDotNetProduct(d.appRoot, d.runtimeDir, d.versionId);
        if (blank(configured) || !configured.equalsIgnoreCase(d.productName.trim())) return null;
        String current = readVersion(d.appRoot, d.runtimeDir);
        if (blank(current) || !current.trim().equalsIgnoreCase(d.versionId.trim())) return null;
        String token = d.versionId.trim();
        return token.matches("(?i)[A-Z0-9][A-Z0-9._-]{1,63}") ? token.toUpperCase(Locale.ROOT) : null;
    }

    static final class RegisterVersionEvidence {
        final String versionId;
        final LinkedHashMap<String, List<String>> compatibility;
        final int relationCount;

        RegisterVersionEvidence(String versionId, LinkedHashMap<String, LinkedHashSet<String>> rows) {
            this.versionId = versionId;
            this.compatibility = new LinkedHashMap<String, List<String>>();
            int count = 0;
            for (Map.Entry<String, LinkedHashSet<String>> e : rows.entrySet()) {
                ArrayList<String> values = new ArrayList<String>(e.getValue());
                this.compatibility.put(e.getKey(), Collections.unmodifiableList(values));
                count += values.size();
            }
            this.relationCount = count;
        }

        String summary() {
            StringBuilder b = new StringBuilder();
            for (Map.Entry<String, List<String>> e : compatibility.entrySet()) {
                if (b.length() > 0) b.append("; ");
                b.append(e.getKey()).append(" -> ");
                for (int i = 0; i < e.getValue().size(); i++) {
                    if (i > 0) b.append(',');
                    b.append(e.getValue().get(i));
                }
            }
            return b.toString();
        }
    }

    private static final class EncryptedRegisterVersionRow {
        final String versionId, parentProductId, parentVersionId;
        EncryptedRegisterVersionRow(String v, String p, String pv) {
            versionId = v; parentProductId = p; parentVersionId = pv;
        }
    }

    /**
     * Parse target RegisterVersion.db read-only.  The TripleDES key is never fixed in
     * LicenseRecover: 24-byte candidates are collected from this target ITMC.Web.dll
     * and accepted only when exactly one candidate decrypts rows whose versionID is
     * the current target SoftVersionID and whose parent fields are valid product tokens.
     */
    static RegisterVersionEvidence readRegisterVersionEvidence(Detection d) {
        if (d == null || d.appRoot == null || d.runtimeDir == null || blank(d.versionId)) return null;
        File db = new File(d.appRoot, "RegisterVersion.db");
        File webDll = new File(d.runtimeDir, "ITMC.Web.dll");
        if (!db.isFile() || !webDll.isFile()) return null;
        if (!targetContainsAll(webDll, "Encrypt3Des", "Decrypt3Des", "GetRegisterVersionList",
                "GetProVersion", "CheckSoftVersionID")) return null;
        try {
            List<EncryptedRegisterVersionRow> encryptedRows = scanRegisterVersionRows(
                    AppDetector.readMetadataBytes(db, MAX_METADATA_DATABASE_BYTES));
            if (encryptedRows.isEmpty()) return null;

            LinkedHashSet<String> keyCandidates = new LinkedHashSet<String>();
            for (String text : extractUtf16Ascii(webDll)) {
                if (text == null || text.length() != 24) continue;
                byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
                if (bytes.length != 24) continue;
                boolean printable = true;
                for (byte value : bytes) {
                    int c = value & 255;
                    if (c < 32 || c > 126) { printable = false; break; }
                }
                if (printable) keyCandidates.add(text);
            }

            RegisterVersionEvidence winner = null;
            int winnerCount = 0;
            for (String key : keyCandidates) {
                LinkedHashMap<String, LinkedHashSet<String>> matches =
                        new LinkedHashMap<String, LinkedHashSet<String>>();
                for (EncryptedRegisterVersionRow row : encryptedRows) {
                    String version = decryptRegisterVersionToken(row.versionId, key);
                    if (version == null || !version.equalsIgnoreCase(d.versionId.trim())) continue;
                    String parentProduct = decryptRegisterVersionToken(row.parentProductId, key);
                    String parentVersion = decryptRegisterVersionToken(row.parentVersionId, key);
                    if (!validRegistrationToken(parentProduct) || !validRegistrationToken(parentVersion)) continue;
                    LinkedHashSet<String> versions = matches.get(parentProduct);
                    if (versions == null) {
                        versions = new LinkedHashSet<String>();
                        matches.put(parentProduct, versions);
                    }
                    versions.add(parentVersion);
                }
                if (!matches.isEmpty()) {
                    winner = new RegisterVersionEvidence(d.versionId.trim(), matches);
                    winnerCount++;
                    if (winnerCount > 1) return null; // ambiguous target-owned key evidence
                }
            }
            return winnerCount == 1 ? winner : null;
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static boolean validRegistrationToken(String value) {
        return value != null && value.matches("(?i)[A-Z0-9][A-Z0-9._-]{1,63}");
    }

    private static String decryptRegisterVersionToken(String encrypted, String key) {
        try {
            if (blank(encrypted) || key == null || key.getBytes(StandardCharsets.UTF_8).length != 24) return null;
            Cipher cipher = Cipher.getInstance("DESede/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE,
                    new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "DESede"));
            byte[] plain = cipher.doFinal(Base64.getDecoder().decode(encrypted.trim()));
            String value = new String(plain, StandardCharsets.UTF_8).trim();
            return validRegistrationToken(value) ? value : null;
        } catch (Throwable ignore) {
            return null;
        }
    }

    /**
     * LiteDB stores these relation documents as BSON-style string fields.  We scan
     * only the three named fields and require their BSON string type/length framing;
     * crypto + current VersionID validation below prevents unrelated byte matches
     * from becoming executable evidence.
     */
    private static List<EncryptedRegisterVersionRow> scanRegisterVersionRows(byte[] data) {
        ArrayList<EncryptedRegisterVersionRow> out = new ArrayList<EncryptedRegisterVersionRow>();
        if (data == null || data.length < 32) return out;
        byte[] versionField = "versionID\0".getBytes(StandardCharsets.US_ASCII);
        byte[] productField = "parentProID\0".getBytes(StandardCharsets.US_ASCII);
        byte[] parentVersionField = "parentVersionID\0".getBytes(StandardCharsets.US_ASCII);
        HashSet<String> seen = new HashSet<String>();
        int from = 0;
        while (from < data.length) {
            int versionPos = indexOfBytes(data, versionField, from, data.length);
            if (versionPos < 0) break;
            int nextVersion = indexOfBytes(data, versionField, versionPos + versionField.length, data.length);
            int limit = Math.min(data.length, versionPos + 768);
            if (nextVersion >= 0) limit = Math.min(limit, nextVersion);
            String version = readBsonStringField(data, versionPos, versionField.length, limit);
            int productPos = indexOfBytes(data, productField, versionPos + versionField.length, limit);
            int parentVersionPos = indexOfBytes(data, parentVersionField,
                    productPos < 0 ? versionPos + versionField.length : productPos + productField.length, limit);
            String product = productPos < 0 ? null
                    : readBsonStringField(data, productPos, productField.length, limit);
            String parentVersion = parentVersionPos < 0 ? null
                    : readBsonStringField(data, parentVersionPos, parentVersionField.length, limit);
            if (!blank(version) && !blank(product) && !blank(parentVersion)) {
                String identity = version + "\u0000" + product + "\u0000" + parentVersion;
                if (seen.add(identity)) out.add(new EncryptedRegisterVersionRow(version, product, parentVersion));
            }
            from = versionPos + versionField.length;
        }
        return out;
    }

    private static String readBsonStringField(byte[] data, int namePos, int nameLength, int limit) {
        try {
            if (namePos <= 0 || (data[namePos - 1] & 255) != 0x02) return null;
            int lengthPos = namePos + nameLength;
            if (lengthPos + 4 > limit) return null;
            int length = le32(data, lengthPos);
            if (length < 2 || length > 1024) return null;
            int valuePos = lengthPos + 4;
            if (valuePos + length > limit || data[valuePos + length - 1] != 0) return null;
            return new String(data, valuePos, length - 1, StandardCharsets.UTF_8).trim();
        } catch (Throwable ignore) {
            return null;
        }
    }

    private static int le32(byte[] data, int offset) {
        if (offset < 0 || offset + 4 > data.length) return -1;
        return (data[offset] & 255) | ((data[offset + 1] & 255) << 8)
                | ((data[offset + 2] & 255) << 16) | ((data[offset + 3] & 255) << 24);
    }

    private static int indexOfBytes(byte[] data, byte[] needle, int start, int limit) {
        if (data == null || needle == null || needle.length == 0) return -1;
        int last = Math.min(data.length, limit) - needle.length;
        outer: for (int i = Math.max(0, start); i <= last; i++) {
            for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }

    private static boolean targetContainsAll(File file, String... tokens) {
        if (file == null || !file.isFile() || tokens == null) return false;
        try {
            byte[] data = AppDetector.readMetadataBytes(file, MAX_METADATA_BINARY_BYTES);
            for (String token : tokens) {
                if (blank(token)) return false;
                byte[] ascii = token.getBytes(StandardCharsets.US_ASCII);
                byte[] utf16 = token.getBytes(StandardCharsets.UTF_16LE);
                if (indexOfBytes(data, ascii, 0, data.length) < 0
                        && indexOfBytes(data, utf16, 0, data.length) < 0) return false;
            }
            return true;
        } catch (Throwable ignore) {
            return false;
        }
    }

    static String detectProduct(File webDll,String version) {
        Set<String> s=extractUtf16Ascii(webDll);
        if(s.contains("itmcIEC"))return "itmcIEC";
        // GM00401: require evidence from the target assembly itself.
        if(version!=null && version.matches("GM\\d{5}")) {
            String family=version.substring(0,5);
            if(s.contains(version) && s.contains(family)) return family;
        }
        if(version!=null && version.matches("YX\\d{6}")) {
            String derived=version.substring(0,6);
            // Do not trust folder/version prefix alone. YX030107 is a real YX0302-family
            // sample; its protected ITMC.Web code sets ProName=YX0302. Require the
            // derived family to exist in this target DLL, otherwise use assembly evidence.
            if(s.contains(derived))return derived;
        }
        for(String x:s)if(x.matches("YX\\d{4}"))return x;
        TreeSet<String> gmFamilies=new TreeSet<String>();
        for(String x:s)if(x.matches("GM\\d{5}")) {
            String family=x.substring(0,5);
            if(s.contains(family)) gmFamilies.add(family);
        }
        if(gmFamilies.size()==1)return gmFamilies.first();
        TreeSet<String> derived=new TreeSet<String>(); for(String x:s)if(x.matches("YX\\d{6}"))derived.add(x.substring(0,6));
        return derived.size()==1?derived.first():null;
    }
    static String detectProductList(File webDll,String product) {
        Set<String>s=extractUtf16Ascii(webDll);TreeSet<String> out=new TreeSet<String>();
        if("itmcIEC".equals(product)){for(String x:s)if(x.matches("DS\\d{4}"))out.add(x);}
        else if(product!=null&&product.matches("YX\\d{4}")){for(String x:s)if(x.matches(Pattern.quote(product)+"\\d{2}"))out.add(x);}
        else if(product!=null&&product.matches("GM\\d{3}")){for(String x:s)if(x.matches(Pattern.quote(product)+"\\d{2}"))out.add(x);}
        StringBuilder b=new StringBuilder();for(String x:out){if(b.length()>0)b.append(',');b.append(x);}return b.toString();
    }

    /**
     * Resolve .NET RegStr only from the selected application directory.
     *
     * The current target config.xml SoftVersionID is the site's primary mode
     * identity and must be present in the generated RegStr. Existing local
     * regName values and product IDs proven from this target ITMC.Web.dll are
     * compatibility additions; they are merged without replacing the current
     * system version. Folder names and global/default product lists are never
     * used as executable evidence.
     */
    static String detectDotNetRegStr(Detection d) {
        if (d == null || blank(d.productName) || d.runtimeDir == null) return null;
        LinkedHashSet<String> out = new LinkedHashSet<String>();

        String current = readVersion(d.appRoot, d.runtimeDir);
        if (!blank(current) && !blank(d.versionId)
                && current.trim().equalsIgnoreCase(d.versionId.trim())
                && validRegistrationToken(current.trim())) {
            out.add(current.trim().toUpperCase(Locale.ROOT));
        }

        addRegStrTokens(out, detectDirectDotNetRegStr(d));
        addRegStrTokens(out, recoverDotNetLocalRegStr(d.appRoot, d.runtimeDir, d.productName));
        addRegStrTokens(out, detectProductList(new File(d.runtimeDir, "ITMC.Web.dll"), d.productName));
        return joinRegStrTokens(out);
    }

    static void addRegStrTokens(LinkedHashSet<String> out, String raw) {
        if (out == null || blank(raw)) return;
        String normalized = normalizeProductCsv(raw);
        if (blank(normalized)) return;
        for (String token : normalized.split(",")) out.add(token);
    }

    static String joinRegStrTokens(LinkedHashSet<String> tokens) {
        if (tokens == null || tokens.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (String token : tokens) {
            if (b.length() > 0) b.append(',');
            b.append(token);
        }
        return b.toString();
    }

    static boolean containsAllRegStrTokens(String actual, String expected) {
        if (blank(expected)) return true;
        if (blank(actual)) return false;
        String normalized = normalizeProductCsv(expected);
        if (blank(normalized)) return true;
        for (String token : normalized.split(","))
            if (!containsRegStrToken(actual, token)) return false;
        return true;
    }

    static boolean containsRegStrToken(String raw, String wanted) {
        if (blank(raw) || blank(wanted)) return false;
        for (String token : raw.split(",")) {
            if (wanted.trim().equalsIgnoreCase(token.trim())) return true;
        }
        return false;
    }
    static String recoverDotNetLocalRegStrFromConfig(File cfg, String product) {
    if (blank(product) || cfg == null || !cfg.isFile()) return null;
    try {
        String encrypted = firstElement(readUtf8(cfg), "regName");
        if (blank(encrypted)) return null;
        String plain = desDecryptHex(encrypted.trim(), "*ITMC" + product.trim() + "OK*");
        int begin = plain.indexOf('{'), end = plain.lastIndexOf('}');
        if (begin < 0 || end <= begin) return null;
        String json = plain.substring(begin, end + 1);
        String embeddedProduct = jsonStringField(json, "ProName");
        String regStr = normalizeProductCsv(jsonStringField(json, "RegStr"));
        return product.trim().equalsIgnoreCase(embeddedProduct) && !blank(regStr) ? regStr : null;
    } catch (Throwable ignore) {
        return null;
    }
}

    static String recoverDotNetLocalRegStr(File root, File runtimeDir, String product) {
        if (blank(product)) return null;
        File[] candidates = new File[]{
                root == null ? null : new File(root, "config.xml"),
                runtimeDir == null ? null : new File(runtimeDir, "config.xml")
        };
        HashSet<String> seen = new HashSet<String>();
        for (File cfg : candidates) {
            if (cfg == null || !cfg.isFile()) continue;
            try {
                String key = cfg.getCanonicalPath().toLowerCase(Locale.ROOT);
                if (!seen.add(key)) continue;
                String encrypted = firstElement(readUtf8(cfg), "regName");
                if (blank(encrypted)) continue;
                String plain = desDecryptHex(encrypted.trim(), "*ITMC" + product.trim() + "OK*");
                int begin = plain.indexOf('{'), end = plain.lastIndexOf('}');
                if (begin < 0 || end <= begin) continue;
                String json = plain.substring(begin, end + 1);
                String embeddedProduct = jsonStringField(json, "ProName");
                String regStr = normalizeProductCsv(jsonStringField(json, "RegStr"));
                if (product.trim().equalsIgnoreCase(embeddedProduct) && !blank(regStr)) return regStr;
            } catch (Throwable ignore) { }
        }
        return null;
    }

    private static String jsonStringField(String json, String name) {
        if (json == null || name == null) return null;
        String marker = "\"" + name + "\"";
        int key = json.indexOf(marker);
        if (key < 0) return null;
        int colon = json.indexOf(':', key + marker.length());
        if (colon < 0) return null;
        int begin = json.indexOf('\"', colon + 1);
        if (begin < 0) return null;
        int end = json.indexOf('\"', begin + 1);
        if (end < 0) return null;
        return json.substring(begin + 1, end).trim();
    }

    private static String normalizeProductCsv(String raw) {
        if (blank(raw)) return null;
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        for (String part : raw.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) continue;
            if (!token.matches("(?i)[A-Z0-9][A-Z0-9._-]{1,63}")) return null;
            out.add(token.toUpperCase(Locale.ROOT));
        }
        if (out.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (String token : out) { if (b.length() > 0) b.append(','); b.append(token); }
        return b.toString();
    }
    static Set<String> extractUtf16Ascii(File f) {
        LinkedHashSet<String> raw = new LinkedHashSet<String>();
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (f == null || !f.isFile()) return out;
        try {
            byte[] b = AppDetector.readMetadataBytes(f, MAX_METADATA_BINARY_BYTES);
            int[] textChars = {0};
            // .NET #US strings are commonly UTF-16LE.
            for (int parity = 0; parity < 2; parity++) {
                StringBuilder s = new StringBuilder();
                for (int i = parity; i + 1 < b.length; i += 2) {
                    int c = b[i] & 255, z = b[i + 1] & 255;
                    if (z == 0 && c >= 32 && c <= 126) appendMetadataChar(s, c);
                    else { collectMetadataString(raw, s, textChars); s.setLength(0); }
                }
                collectMetadataString(raw, s, textChars);
            }
            // Metadata/string heaps can also expose plain ASCII/UTF-8 runs.
            StringBuilder ascii = new StringBuilder();
            for (byte value : b) {
                int c = value & 255;
                if (c >= 32 && c <= 126) appendMetadataChar(ascii, c);
                else { collectMetadataString(raw, ascii, textChars); ascii.setLength(0); }
            }
            collectMetadataString(raw, ascii, textChars);
        } catch (Exception ignore) { return out; }

        Pattern token = Pattern.compile("(?i)(?<![A-Z0-9])(itmcIEC|DS\\d{4}|YX\\d{4}(?:\\d{2})?|GM\\d{3}(?:\\d{2})?)(?![A-Z0-9])");
        for (String text : raw) {
            out.add(text);
            if (out.size() > MAX_METADATA_STRINGS) return Collections.emptySet();
            Matcher m = token.matcher(text);
            while (m.find()) {
                String x = m.group(1);
                out.add("itmcIEC".equalsIgnoreCase(x) ? "itmcIEC" : x.toUpperCase(Locale.ROOT));
                if (out.size() > MAX_METADATA_STRINGS) return Collections.emptySet();
            }
        }
        return out;
    }
    private static void appendMetadataChar(StringBuilder text, int value) throws IOException {
        if (text.length() >= MAX_METADATA_RUN_CHARS) throw new IOException("metadata-text-limit");
        text.append((char)value);
    }
    private static void collectMetadataString(Set<String> strings, StringBuilder text, int[] total) throws IOException {
        if (text.length() < 4) return;
        String value = text.toString();
        if (strings.add(value)) {
            total[0] += value.length();
            if (strings.size() > MAX_METADATA_STRINGS || total[0] > MAX_METADATA_TEXT_CHARS)
                throw new IOException("metadata-text-limit");
        }
    }
    private static boolean containsAscii(File f,String text) {
        try{byte[]b=AppDetector.readMetadataBytes(f,MAX_METADATA_BINARY_BYTES),n=text.getBytes(StandardCharsets.US_ASCII);outer:for(int i=0;i+n.length<=b.length;i++){for(int j=0;j<n.length;j++)if(b[i+j]!=n[j])continue outer;return true;}}catch(Exception ignore){}return false;
    }

    private static void blockSidecars(Detection d,boolean backup,boolean dryRun,Consumer<String>log)throws Exception{
        Pattern p=Pattern.compile("(?i)https?://regservice\\.itmc\\.cn(?::\\d+)?(?:/[^\\s<>\\\"']*)?");
        List<File>fs=new ArrayList<File>();addIfFile(fs,new File(d.appRoot,"Web.config"));addConfigs(fs,d.appRoot);addConfigs(fs,d.runtimeDir);
        List<File>changed=new ArrayList<File>();List<String>orig=new ArrayList<String>(),upd=new ArrayList<String>();
        for(File f:fs){String a=readUtf8(f),b=p.matcher(a).replaceAll(BLOCK_ENDPOINT);if(!a.equals(b)){validateXml(b);changed.add(f);orig.add(a);upd.add(b);}}
        if(dryRun){for(File f:changed)log.accept("[dry-run] would block authorization URL in "+f.getAbsolutePath()+"\n");return;}
        try{for(int i=0;i<changed.size();i++){File f=changed.get(i);if(backup){File bk=uniqueBackup(f);SafetyBackup.requireCopy(f.toPath(),bk.toPath(),log);log.accept("[backup] "+bk.getAbsolutePath()+"\n");}Files.write(f.toPath(),upd.get(i).getBytes(StandardCharsets.UTF_8));validateXml(readUtf8(f));}}
        catch(Throwable ex){for(int i=0;i<changed.size();i++)try{Files.write(changed.get(i).toPath(),orig.get(i).getBytes(StandardCharsets.UTF_8));}catch(Throwable r){ex.addSuppressed(r);}if(ex instanceof Exception)throw(Exception)ex;throw new Exception(ex);}
    }
    private static void addIfFile(List<File>x,File f){if(f!=null&&f.isFile()&&!x.contains(f))x.add(f);} private static void addConfigs(List<File>x,File d){if(d==null||!d.isDirectory())return;File[]fs=d.listFiles();if(fs==null)return;for(File f:fs){String n=f.getName().toLowerCase(Locale.ROOT);if(n.endsWith(".dll.config")||n.endsWith(".exe.config"))addIfFile(x,f);}}

    private static String wmic(String alias,String property) {
        String v=firstValue(runCapture(new String[]{"wmic",alias,"get",property,"/value"}),property+"=");if(v!=null)return v;
        String cls="cpu".equals(alias)?"Win32_Processor":"diskdrive".equals(alias)?"Win32_DiskDrive":"Win32_BaseBoard";
        String ps="(Get-CimInstance "+cls+" | Select-Object -First 1 -ExpandProperty "+property+")";
        String raw=runCapture(new String[]{"powershell.exe","-NoProfile","-NonInteractive","-Command",ps});if(raw==null)return null;String[]ls=raw.trim().split("\\r?\\n");return ls.length==0?null:ls[0].trim();
    }
    private static String firstValue(String raw,String prefix){if(raw==null)return null;for(String l:raw.split("\\r?\\n")){String s=l.trim();if(s.regionMatches(true,0,prefix,0,prefix.length())){String v=s.substring(prefix.length()).trim();if(!v.isEmpty())return v;}}return null;}
    private static String runCapture(String[]cmd){try{Process p=new ProcessBuilder(cmd).redirectErrorStream(true).start();ByteArrayOutputStream o=new ByteArrayOutputStream();InputStream in=p.getInputStream();byte[]b=new byte[4096];int n;while((n=in.read(b))>=0)o.write(b,0,n);p.waitFor();if(p.exitValue()!=0)return null;Charset c;try{c=Charset.forName("GBK");}catch(Exception e){c=StandardCharsets.UTF_8;}return new String(o.toByteArray(),c);}catch(Throwable e){return null;}}

    private static int run(List<String>cmd,Consumer<String>log)throws Exception{
        final Process p=new ProcessBuilder(cmd).redirectErrorStream(true).start();
        final BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8));
        Thread pump=new Thread(new Runnable(){
            public void run(){
                try{
                    String s;while((s=r.readLine())!=null)log.accept(s+"\n");
                }catch(IOException ignore){}
            }
        },"LicenseRecover-OneClick-Output");
        pump.setDaemon(true);
        pump.start();
        try{
            while(true){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException("cancelled");
                if(p.waitFor(200L,java.util.concurrent.TimeUnit.MILLISECONDS)){
                    try{pump.join(1000L);}catch(InterruptedException ex){throw ex;}
                    return p.exitValue();
                }
            }
        }catch(InterruptedException ex){
            p.destroy();
            try{
                if(!p.waitFor(1000L,java.util.concurrent.TimeUnit.MILLISECONDS))p.destroyForcibly();
            }catch(InterruptedException again){
                p.destroyForcibly();
            }
            Thread.currentThread().interrupt();
            throw ex;
        }finally{
            try{r.close();}catch(IOException ignore){}
        }
    }
    private static String firstElement(String xml,String name){Matcher m=Pattern.compile("(?is)<"+Pattern.quote(name)+"\\b[^>]*>\\s*([^<]*?)\\s*</"+Pattern.quote(name)+"\\s*>").matcher(xml);return m.find()?unxml(m.group(1).trim()):null;}
    private static void validateXml(String xml)throws Exception{DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();try{f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(Exception ignore){}f.setExpandEntityReferences(false);f.setXIncludeAware(false);f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));}
    private static String readUtf8(File f)throws IOException{return new String(AppDetector.readMetadataBytes(f,AppDetector.MAX_CONFIG_BYTES),StandardCharsets.UTF_8);} private static String match(Pattern p,String s){Matcher m=p.matcher(s==null?"":s);return m.find()?m.group(1).trim():null;}
    private static File uniqueBackup(File f){String t=new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());File b=new File(f.getParentFile(),f.getName()+"."+t+".preoneclick.bak");int i=1;while(b.exists())b=new File(f.getParentFile(),f.getName()+"."+t+"-"+(i++)+".preoneclick.bak");return b;}
    private static String randomDigits(int n){int min=1;for(int i=1;i<n;i++)min*=10;return String.valueOf(min+RNG.nextInt(min*9));}
    private static byte[] unhex(String s){s=s.trim();if((s.length()&1)!=0)throw new IllegalArgumentException("odd hex length");byte[]b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
    private static String hex(byte[]b){StringBuilder s=new StringBuilder(b.length*2);for(byte x:b)s.append(String.format(Locale.ROOT,"%02X",x&255));return s.toString();}
    private static String json(String s){return s==null?"":s.replace("\\","\\\\").replace("\"","\\\"");} private static String xmlEscape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");} private static String unxml(String s){return s.replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&apos;","'").replace("&amp;","&");}
    private static boolean blank(String s){return s==null||s.trim().isEmpty();} private static String unknown(String s){return blank(s)?"unknow":s.trim();} private static boolean eqUnknown(String s){return "unknow".equalsIgnoreCase(s);}
    private static boolean isWindows(){return System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win");} private static String javaExe(){return new File(System.getProperty("java.home"),"bin"+File.separator+(isWindows()?"java.exe":"java")).getAbsolutePath();}
    private static File toolDir(){try{File f=new File(LicenseRecoverModernGUIAutoRecovery.class.getProtectionDomain().getCodeSource().getLocation().toURI());return f.isFile()?f.getParentFile():f;}catch(Exception e){return new File(".").getAbsoluteFile();}}
    private static String safe(Throwable e){String s=e==null?"unknown error":e.getMessage();return blank(s)?String.valueOf(e):s;}
}
