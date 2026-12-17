import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java authorization planning shared by recovery actions and read-only GUI discovery.
 *
 * Important: this class must remain independent from LicenseRecover.class because
 * inspectReadOnly() uses static files only and never loads the application's classes.
 * inspect() retains the legacy recovery-planning fallback, which may initialize
 * target classes and call getRegInfo(); it is not a read-only verification API.
 * Recovery actions continue to use the application's runtime and existing Virbox
 * compatibility path. Passive previews and batch scans must use inspectReadOnly().
 */
public final class LicenseRecoverModernGUIJavaPlan {
    private static final int MAX_CLASS_BYTES = 16 * 1024 * 1024;
    private static final Pattern XML_ELEMENT_TEMPLATE = Pattern.compile("a");
    private static final Pattern PT_MODULE_ID = Pattern.compile(
            "(?i)<System\\b[^>]*\\bid\\s*=\\s*(['\"])(PT\\d{4,6})\\1");
    // Comments and CDATA are documentation, not active System declarations.
    private static final Pattern XML_NON_MODULE_TEXT = Pattern.compile(
            "(?s)<!--.*?-->|<!\\[CDATA\\[.*?\\]\\]>");

    public final boolean detected;
    public final File appRoot;
    public final File libDir;
    public final File regJar;
    public final String softVersionId;
    public final String generation;
    /** Vendor local-registration family, e.g. DS501 / YX0305. */
    public final String authorizationFamily;
    /** Concrete id used by application startup RegisterMain.checkReInfo(). */
    public final String runtimeProductId;
    /** PT directory-name product candidate; explicit recovery retains native ABI and write-back verification. */
    public final String directoryFallbackId;
    /** Backward-compatible alias for direct-rebuild ProName. */
    public final String productName;
    public final String regStr;
    public final String configTargets;
    public final String verificationPlan;
    public final boolean rootConfigStyle;
    public final boolean packedRegistrationJar;
    /** True only when all identifiers needed for automatic write-back are confirmed. */
    public final boolean automaticRecoveryReady;
    /** True when the target's own newRegistry() request-code flow is proven safe/read-only. */
    public final boolean nativeRequestReady;
    /** Human-readable explanation shown by single-app and batch UI. */
    public final String recoveryReadiness;

    private LicenseRecoverModernGUIJavaPlan(boolean detected, File appRoot, File libDir, File regJar,
                                            String softVersionId, String generation, String authorizationFamily,
                                            String runtimeProductId, String directoryFallbackId, String regStr, String configTargets,
                                            String verificationPlan, boolean rootConfigStyle,
                                            boolean packedRegistrationJar, boolean automaticRecoveryReady,
                                            boolean nativeRequestReady, String recoveryReadiness) {
        this.detected = detected;
        this.appRoot = appRoot;
        this.libDir = libDir;
        this.regJar = regJar;
        this.softVersionId = softVersionId;
        this.generation = generation;
        this.authorizationFamily = authorizationFamily;
        this.runtimeProductId = runtimeProductId;
        this.directoryFallbackId = directoryFallbackId;
        this.productName = runtimeProductId;
        this.regStr = regStr;
        this.configTargets = configTargets;
        this.verificationPlan = verificationPlan;
        this.rootConfigStyle = rootConfigStyle;
        this.packedRegistrationJar = packedRegistrationJar;
        this.automaticRecoveryReady = automaticRecoveryReady;
        this.nativeRequestReady = nativeRequestReady;
        this.recoveryReadiness = recoveryReadiness;
    }

    /** Recovery-action compatibility path; may execute a target RegStr probe. */
    public static LicenseRecoverModernGUIJavaPlan inspect(File selected) {
        return inspect(selected, true);
    }

    /** Batch discovery: static evidence only; never initializes or invokes target code. */
    public static LicenseRecoverModernGUIJavaPlan inspectReadOnly(File selected) {
        return inspect(selected, false);
    }

    private static LicenseRecoverModernGUIJavaPlan inspect(File selected, boolean allowNativeProbe) {
        LicenseRecoverModernGUIAutoRecovery.Detection detection =
                LicenseRecoverModernGUIAutoRecovery.detect(selected);
        if (detection.kind != LicenseRecoverModernGUIAutoRecovery.Kind.JAVA
                || detection.appRoot == null || detection.runtimeDir == null) {
            return unknown();
        }

        File root = detection.appRoot.getAbsoluteFile();
        File lib = detection.runtimeDir.getAbsoluteFile();
        String soft = readSoftId(root);
        if (blank(soft)) soft = detection.versionId;

        File dataConfig = new File(root, "data" + File.separator + "config.xml");
        File classesConfig = new File(root, "WEB-INF" + File.separator + "classes" + File.separator + "config.xml");
        boolean newStyle = !blank(readElement(dataConfig, "regInfo"));
        boolean rootConfig = dataConfig.isFile() || classesConfig.isFile();

        String upper = soft == null ? "" : soft.toUpperCase(Locale.ROOT);
        LegacyJavaRegistrationMetadata.Mapping directoryMapping =
                LegacyJavaRegistrationMetadata.inspect(root, soft);
        boolean requiresDirectoryMapping =
                LegacyJavaRegistrationMetadata.requiresDirectoryMapping(root, soft);
        String confirmedClassesFamily = confirmedClassesAuthorizationFamily(root, soft);
        String generation;
        if (newStyle) {
            generation = upper.matches("PT\\d{4,6}")
                    ? "PT系列 / data-config" : "QT30xxx / data-config";
        } else if (classesConfig.isFile()) {
            if (upper.matches("PT\\d{4,6}")) generation = "PT系列 / classes-config";
            else if ("QT401".equals(confirmedClassesFamily)) generation = "QT401 / classes-config";
            else if (confirmedClassesFamily != null
                    && confirmedClassesFamily.matches("(?i)QT100\\d{3}")) generation = "QT1001系列 / classes-config";
            else if (upper.startsWith("XMT01")) generation = "XMT / classes-config";
            else if (upper.startsWith("DS501")) generation = "DS501 / classes-config";
            else if (upper.startsWith("YX0305")) generation = "YX0305 / classes-config";
            else generation = "通用 / classes-config";
        } else if (dataConfig.isFile()) {
            if ("DS2406".equals(upper)) generation = "DS24 / data-config";
            else if (upper.matches("PT\\d{4,6}")) generation = "PT系列 / data-config";
            else if (upper.matches("DS28\\d{2}")) generation = "DS28 / data-config";
            else generation = "YT/兼容根配置 / data-config";
        } else if (relative(root, lib).toLowerCase(Locale.ROOT)
                .contains("web-inf" + File.separator + "web-inf")) {
            generation = "经典 Java / nested WEB-INF";
        } else {
            generation = "经典 Java / WEB-INF/lib";
        }

        if (directoryMapping != null) generation = "经典 Java / 应用目录注册映射";
        String dataSoft = readElement(dataConfig, "SoftVersionID");
        String dataRegInfo = normalizeCsv(readElement(dataConfig, "regInfo"));
        String classesRegInfo = normalizeCsv(readElement(classesConfig, "regInfo"));
        boolean directDataIdentity = newStyle && !blank(soft) && !blank(dataSoft)
                && soft.trim().equalsIgnoreCase(dataSoft.trim()) && dataRegInfo != null;

        // No product-family/runtime-id guessing here. Executable identity must be
        // supported by target-directory configuration and/or target-owned bytecode evidence.
        String binaryFamily = confirmedBinaryAuthorizationFamily(
                root, lib, soft, newStyle, classesConfig.isFile());
        String family = directoryMapping != null ? directoryMapping.productMain
                : (!blank(confirmedClassesFamily) ? confirmedClassesFamily
                : (directDataIdentity ? soft.trim() : binaryFamily));
        String binaryRuntime = confirmedBinaryRuntimeProduct(
                root, lib, soft, binaryFamily, newStyle, classesConfig.isFile());
        String configDrivenRuntime = confirmedConfigDrivenRuntimeProduct(root, soft, family);
        if (blank(configDrivenRuntime) && !blank(soft)
                && soft.toUpperCase(Locale.ROOT).matches("QT30[0-9]{3}"))
            configDrivenRuntime = LicenseRecoverReadOnlyJavaAlternateVerifier.reviewedQt30RuntimeProduct(root, soft);
        boolean sharedPtProductCandidate = !blank(dataSoft) && !blank(soft)
                && soft.toUpperCase(Locale.ROOT).matches("PT[0-9]{4,6}")
                && dataSoft.toUpperCase(Locale.ROOT).matches("PT[0-9]{2,6}")
                && !soft.equalsIgnoreCase(dataSoft)
                && soft.toUpperCase(Locale.ROOT).startsWith(dataSoft.toUpperCase(Locale.ROOT));
        if (blank(configDrivenRuntime) && sharedPtProductCandidate)
            configDrivenRuntime = LicenseRecoverReadOnlyJavaAlternateVerifier.reviewedPtRuntimeProduct(root, soft);
        String startupRuntime = blank(binaryRuntime) && blank(configDrivenRuntime)
                ? confirmedStartupRuntimeProduct(root, lib, soft, family) : null;
        String confirmedClassesRuntime = ("QT401".equalsIgnoreCase(confirmedClassesFamily)
                || (confirmedClassesFamily != null
                    && confirmedClassesFamily.matches("(?i)QT100\\d{3}")))
                ? confirmedClassesFamily : null;
        String runtimeProduct = directoryMapping != null ? directoryMapping.productMain
                : (directDataIdentity ? soft.trim()
                : (!blank(configDrivenRuntime) ? configDrivenRuntime
                : (!blank(binaryRuntime) ? binaryRuntime
                : (!blank(startupRuntime) ? startupRuntime : confirmedClassesRuntime))));
        // Directory naming is a fallback for unresolved PT identities, not license proof.
        // It deliberately does not require or override SoftVersionID.
        // A shared constructor product cannot be replaced by the module's folder name.
        String directoryFallback = directoryMapping == null && blank(runtimeProduct)
                && !sharedPtProductCandidate
                ? ptDirectoryIdFallback(root) : null;
        File jar = findRegJar(lib);
        boolean packed = jar != null && isVirboxPackedJar(jar);
        String qt401PrimaryRegStr = confirmedQt401PrimaryRegStr(root, soft, family, runtimeProduct);
        String configDrivenPrimaryRegStr = confirmedConfigDrivenPrimaryRegStr(
                root, soft, family, configDrivenRuntime);
        String dataDrivenPrimaryRegStr = confirmedDataDrivenPrimaryRegStr(
                root, soft, family, runtimeProduct);
        // Diagnostic-only evidence for DS24-style parent-product configs. This proves
        // the current concrete mode belongs to the target family, but it must not be
        // promoted to RegStr unless an existing authorization actually exposes it.
        String ds24ConcreteModeEvidence = confirmedDs24ConcreteModeEvidence(
                root, soft, family, runtimeProduct);
        String recoveredLocalRegStr = null;
        String products;
        if (directoryMapping != null) {
            products = directoryMapping.productMainNum;
        } else if (dataRegInfo != null) {
            products = dataRegInfo;
        } else if (classesRegInfo != null) {
            products = classesRegInfo;
        } else if (!blank(qt401PrimaryRegStr)) {
            products = qt401PrimaryRegStr;
        } else if (!blank(configDrivenPrimaryRegStr)) {
            products = configDrivenPrimaryRegStr;
        } else if (!blank(dataDrivenPrimaryRegStr)) {
            products = dataDrivenPrimaryRegStr;
        } else {
            recoveredLocalRegStr = !allowNativeProbe || blank(runtimeProduct)
                    ? null : ExistingLocalRegStrProbe.recover(root, lib, runtimeProduct);
            products = recoveredLocalRegStr;
        }

        boolean binaryIdentity = !blank(binaryFamily)
                && (!blank(binaryRuntime) || !blank(configDrivenRuntime) || !blank(startupRuntime));
        boolean directoryIdentity = directoryMapping != null
                || directDataIdentity || !blank(confirmedClassesFamily) || binaryIdentity;
        boolean directoryRegStr = directoryMapping != null
                || dataRegInfo != null || classesRegInfo != null
                || !blank(qt401PrimaryRegStr) || !blank(configDrivenPrimaryRegStr) || !blank(dataDrivenPrimaryRegStr)
                || recoveredLocalRegStr != null;
        boolean runtimeRegStrProbe = !directoryRegStr && blank(ds24ConcreteModeEvidence) && jar != null
                && directoryIdentity && !blank(runtimeProduct);

        boolean ready = true;
        boolean requestReady = false;
        String readiness = "可安全自动恢复（注册ID/RegStr均来自目标目录）";
        if (blank(soft)) {
            ready = false;
            readiness = "目标软件目录未找到 SoftVersionID";
        } else if (requiresDirectoryMapping && directoryMapping == null) {
            ready = false;
            String ptEvidence = ptSeriesBlockedReason(
                    dataConfig.isFile() ? dataConfig : classesConfig, soft);
            readiness = ptEvidence == null
                    ? "目标软件自带注册分派类，但未解析出注册ID映射" : ptEvidence;
        } else if (!directoryIdentity) {
            ready = false;
            readiness = "注册ID仅能由旧兼容规则推测，缺少目标目录二进制/配置证据";
        } else if (blank(family) || "未确认".equals(family) || blank(runtimeProduct)) {
            ready = false;
            readiness = "目标软件目录未确认授权族/运行注册ID";
        } else if (!directoryRegStr || blank(products)) {
            if (!blank(ds24ConcreteModeEvidence)) {
                ready = false;
                File rootLocalConfig = new File(root, "config.xml");
                if (!rootLocalConfig.isFile()) {
                    requestReady = jar != null && directoryIdentity && !blank(runtimeProduct);
                    readiness = "目标目录已证明 " + family + " 子模式 " + ds24ConcreteModeEvidence
                            + "；根 config.xml 不存在，当前为未初始化本地授权状态。"
                            + (requestReady
                            ? "可调用目标 RegisterMain.newRegistry() 只读生成申请号；不会生成注册码或写入授权"
                            : "目标注册组件不足，无法生成申请号");
                } else {
                    readiness = "目标目录已证明 " + family + " 子模式 " + ds24ConcreteModeEvidence
                            + "；根 config.xml 已存在，但未读取到现有 RegStr。"
                            + "现有本地授权可能不完整或不可读";
                }
            } else if (runtimeRegStrProbe) {
                readiness = "可安全自动恢复（注册ID来自目标目录；RegStr执行时由目标RegisterMain.getRegInfo()读取）";
            } else {
                ready = false;
                readiness = "目标软件目录未声明 RegStr，且无法使用目标注册组件只读获取";
            }
        }
        if (!ready && directoryFallback != null) {
            readiness += "；备用目录候选注册ID=" + directoryFallback
                    + "（显式恢复优先读取 RegStr，读不到以 PT 目录名保底；仍校验原生构造器及写回结果）";
        }
        String libConfig = relative(root, new File(lib, "config.xml"));
        boolean projectClasspathBase = usesProjectClasspathRegistrationBase(root);
        String targets;
        String verify;
        if (projectClasspathBase) {
            targets = relative(root, classesConfig);
            verify = "RegisterMain.checkReInfo(): WEB-INF/classes (ProjectSourcesPath)";
        } else {
            targets = libConfig;
            if (rootConfig) targets += " + config.xml(webapp根)";
            verify = rootConfig
                    ? "RegisterMain.checkReInfo(): lib + webapp根"
                    : "RegisterMain.checkReInfo(): lib";
        }

        return new LicenseRecoverModernGUIJavaPlan(true, root, lib, jar,
                soft, generation, family, runtimeProduct, directoryFallback, products,
                targets, verify, rootConfig, packed,
                ready, requestReady, readiness);
    }

    /** Display-only fallback for any detected Java application. Never used for execution. */
    public String directoryDiagnosticId() {
        if (!detected || !blank(runtimeProductId) || appRoot == null) return null;
        String name = appRoot.getName();
        if (blank(name)) return null;
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) return null;
        }
        return name;
    }

    /** Keep target-owned registration identities distinct from directory labels. */
    public String runtimeProductDisplay() {
        if (!blank(runtimeProductId)) return runtimeProductId;
        String candidate = directoryDiagnosticId();
        return candidate == null ? "—" : candidate + "（目录名候选，未验证）";
    }

    public String regStrSummary() {
        if (blank(regStr)) {
            String fallback = LicenseRecoverModernGUIAutoRecovery.ptDirectoryRegStrFallback(this);
            if (fallback != null) return "优先读取；读不到使用目录名 " + fallback;
            return automaticRecoveryReady ? "目标组件动态读取" : "未静态声明";
        }
        String[] parts = regStr.split(",");
        if (parts.length <= 4) return regStr;
        StringBuilder out = new StringBuilder();
        out.append(parts.length).append(" 项: ");
        for (int i = 0; i < 3 && i < parts.length; i++) {
            if (i > 0) out.append(',');
            out.append(parts[i].trim());
        }
        out.append(" …");
        return out.toString();
    }

    public String registrationJarSummary() {
        if (regJar == null) return "ITMCReg*.jar 未定位";
        return regJar.getName() + (packedRegistrationJar ? "（Virbox，执行时临时脱壳）" : "");
    }

    public String logSummary() {
        if (!detected) return "[java-plan] Java 授权计划未识别\n";
        StringBuilder out = new StringBuilder();
        out.append("[java-plan] generation=").append(generation).append('\n');
        out.append("[java-plan] SoftVersionID=").append(value(softVersionId))
                .append(" AuthorizationFamily=").append(value(authorizationFamily))
                .append(" RuntimeProductID/ProName=").append(value(runtimeProductId)).append('\n');
        if (directoryFallbackId != null) {
            out.append("[java-plan] PT directory fallback candidate=")
                    .append(directoryFallbackId).append(" (candidate; native preflight required)\n");
        }
        if (directoryDiagnosticId() != null) {
            out.append("[java-plan] directory diagnostic ID=")
                    .append(directoryDiagnosticId()).append(" (display only; unverified)\n");
        }
        out.append("[java-plan] RegStr=").append(value(regStr)).append('\n');
        out.append("[java-plan] config targets=").append(configTargets).append('\n');
        out.append("[java-plan] registration jar=").append(registrationJarSummary()).append('\n');
        out.append("[java-plan] verify=").append(verificationPlan).append('\n');
        out.append("[java-plan] automatic recovery=")
                .append(automaticRecoveryReady ? "READY"
                        : (LicenseRecoverModernGUIAutoRecovery.ptExplicitRecoveryCandidate(this)
                            ? "PT_FALLBACK" : "BLOCKED"))
                .append(" (").append(recoveryReadiness).append(")\n");
        out.append("[java-plan] native request=")
                .append(nativeRequestReady ? "READY" : "BLOCKED").append('\n');
        return out.toString();
    }

    /**
     * Read-only, version-agnostic PT-series diagnostics. A System id is only a
     * module declaration; it never proves the RegisterMain product or a RegStr.
     * Keep static identity evidence separate from the explicit PT recovery
     * action's directory fallback.
     */
    /**
     * Last-resort PT ID candidate when no registration ID was decoded.
     * A directory can be renamed, so this is never a verified mapping.
     * Intentionally does not compare the directory name with SoftVersionID.
     */
    static String ptDirectoryIdFallback(File appRoot) {
        if (appRoot == null) return null;
        String directory = appRoot.getName();
        if (blank(directory)) return null;
        String normalized = directory.trim().toUpperCase(Locale.ROOT);
        return normalized.matches("PT\\d{4,6}") ? normalized : null;
    }

    static String ptSeriesBlockedReason(File config, String softId) {
        if (blank(softId) || !softId.trim().toUpperCase(Locale.ROOT).matches("PT\\d{4,6}"))
            return null;
        String version = softId.trim().toUpperCase(Locale.ROOT);
        String prefix = "PT系列 " + version + "：目标注册分派类未提供可验证的注册ID映射";
        if (config == null || !config.isFile())
            return prefix + "；未找到可用的配置模块清单";
        try {
            String xml = readConfigText(config);
            Matcher match = PT_MODULE_ID.matcher(XML_NON_MODULE_TEXT.matcher(xml).replaceAll(""));
            LinkedHashSet<String> modules = new LinkedHashSet<String>();
            while (match.find()) {
                modules.add(match.group(2).toUpperCase(Locale.ROOT));
            }
            if (modules.isEmpty()) return prefix + "；配置中未列出 PT 系列模块";
            LinkedHashSet<String> preview = new LinkedHashSet<String>();
            for (String module : modules) {
                if (preview.size() >= 8) break;
                preview.add(module);
            }
            return prefix + "；配置模块=" + preview
                    + (modules.size() > preview.size() ? "（还有其他条目）" : "")
                    + (modules.contains(version) ? "（包含当前版本）" : "（不包含当前版本）")
                    + "。模块ID不是授权ID，已保持只读待核";
        } catch (Exception ex) {
            return prefix + "；配置无法完整读取，已保持只读待核";
        }
    }

    private static String readSoftId(File root) {
        if (root == null) return null;
        String configured = readSystemConfigVersionId(root);
        if (!blank(configured)) return configured;

        String data = readElement(new File(root, "data" + File.separator + "config.xml"), "SoftVersionID");
        if (!blank(data)) return data.trim();
        String classes = readElement(new File(root, "WEB-INF" + File.separator + "classes"
                + File.separator + "config.xml"), "SoftVersionID");
        return blank(classes) ? null : classes.trim();
    }

    private static String resolveRegStr(File root, String runtimeProduct, File lib) {
        String data = normalizeCsv(readElement(new File(root, "data" + File.separator + "config.xml"), "regInfo"));
        if (data != null) return data;
        String classes = normalizeCsv(readElement(new File(root, "WEB-INF" + File.separator
                + "classes" + File.separator + "config.xml"), "regInfo"));
        if (classes != null) return classes;
        return blank(runtimeProduct) ? null : ExistingLocalRegStrProbe.recover(root, lib, runtimeProduct);
    }

    static String confirmedClassesAuthorizationFamily(File root, String softId) {
        if (root == null || blank(softId)) return null;
        String id = softId.toUpperCase(Locale.ROOT);
        if (id.matches("QT401\\d{2}")) {
            File config1 = new File(root, "WEB-INF" + File.separator + "classes"
                    + File.separator + "config1.xml");
            String family = readElement(config1, "SoftVersionID");
            if ("QT401".equalsIgnoreCase(family)) return "QT401";
        }
        File config = new File(root, "WEB-INF" + File.separator + "classes"
                + File.separator + "config.xml");
        String concrete = readElement(config, "SoftVersionID");
        if ("QT100101".equals(id) && "QT100101".equalsIgnoreCase(concrete)) return "QT100101";
        // Other QT100 installations can share the same classes-config template.
        // Require independent agreement among YAML, XML, enumerated modules and
        // the actual startup registration bytecode: the folder name is not proof.
        if (id.matches("QT100\\d{3}") && !blank(concrete)
                && id.equalsIgnoreCase(concrete.trim())
                && hasEnumeratedClassesFamily(config, "QT100", id)
                && id.equalsIgnoreCase(confirmedConfigDrivenPrimaryRegStr(root, id, id, id)))
            return id;
        if (!blank(concrete) && id.equalsIgnoreCase(concrete.trim())) {
            if (id.startsWith("DS501") && hasEnumeratedClassesFamily(config, "DS501", id)) return "DS501";
            if (id.startsWith("YX0305") && hasEnumeratedClassesFamily(config, "YX0305", id)) return "YX0305";
        }
        return null;
    }

    static boolean hasEnumeratedClassesFamily(File config, String family, String concrete) {
        if (config == null || !config.isFile() || blank(family) || blank(concrete)) return false;
        try {
            String text = readConfigText(config);
            Pattern pattern = Pattern.compile(
                    "(?is)<System\\b[^>]*\\bid\\s*=\\s*([\"'])([^\"']+)\\1");
            Matcher matcher = pattern.matcher(text);
            String familyUpper = family.trim().toUpperCase(Locale.ROOT);
            String concreteUpper = concrete.trim().toUpperCase(Locale.ROOT);
            LinkedHashSet<String> siblingIds = new LinkedHashSet<String>();
            boolean containsConcrete = false;
            while (matcher.find()) {
                String value = matcher.group(2) == null ? "" : matcher.group(2).trim().toUpperCase(Locale.ROOT);
                if (value.isEmpty()) continue;
                if (value.equals(concreteUpper)) containsConcrete = true;
                if (value.startsWith(familyUpper)) siblingIds.add(value);
            }
            return containsConcrete && siblingIds.size() >= 2;
        } catch (Throwable ignore) {
            return false;
        }
    }

    static String authorizationFamilyFor(String softId, boolean newStyle, boolean classesStyle) {
        if (blank(softId)) return newStyle ? "QT30xxx" : (classesStyle ? "未确认" : "QT1001");
        String id = softId.toUpperCase(Locale.ROOT);
        if ("QT100101".equals(id)) return "QT100101";
        if ("DS2406".equals(id)) return "DS24";
        if (id.startsWith("DS501")) return "DS501";
        if (id.startsWith("YX0305")) return "YX0305";
        if (id.startsWith("XMT01")) return "XMT01";
        if (id.matches("DS28\\d{2}")) return "DS28";
        if (newStyle) return softId.trim();
        if ("YT00128".equals(id) || "YT00127".equals(id) || "YT00129".equals(id)
                || "YT00139".equals(id) || "YT00132".equals(id) || "YT00141".equals(id)
                || "YT00126".equals(id) || "YT00154".equals(id) || "BKSM4".equals(id)) return "QT04";
        if (classesStyle) return "未确认";
        return "QT1001";
    }

    static String runtimeProductFor(String softId) {
        if (blank(softId)) return "QT1001";
        String id = softId.toUpperCase(Locale.ROOT);
        if ("QT100101".equals(id)) return "QT100101";
        if ("DS2406".equals(id)) return "DS24";
        if (id.startsWith("DS501") || id.startsWith("YX0305")) return softId.trim();
        if (id.matches("DS28\\d{2}")) return "DS28";
        if (id.startsWith("XMT01")) return "XMT01";
        if ("YT00128".equals(id) || "YT00127".equals(id) || "YT00129".equals(id)
                || "YT00139".equals(id) || "YT00132".equals(id) || "YT00141".equals(id)
                || "YT00126".equals(id) || "YT00154".equals(id) || "BKSM4".equals(id)) return "QT04";
        return "QT1001";
    }

    static String confirmedBinaryAuthorizationFamily(File root, File lib, String softId,
                                                       boolean newStyle, boolean classesStyle) {
        if (blank(softId)) return null;
        String candidate = authorizationFamilyFor(softId, newStyle, classesStyle);
        if (blank(candidate) || "未确认".equals(candidate)) return null;
        String id = softId.trim().toUpperCase(Locale.ROOT);
        String c = candidate.trim().toUpperCase(Locale.ROOT);
        if (!id.equals(c) && !id.startsWith(c)) return null;
        if (newStyle && id.equals(c)) return candidate.trim();
        return hasDirectoryBinaryToken(root, lib, candidate) ? candidate.trim() : null;
    }

    static String confirmedBinaryRuntimeProduct(File root, File lib, String softId,
                                                String confirmedFamily,
                                                boolean newStyle, boolean classesStyle) {
        if (blank(softId) || blank(confirmedFamily)) return null;
        String candidate = runtimeProductFor(softId);
        if (blank(candidate)) return null;
        String id = softId.trim().toUpperCase(Locale.ROOT);
        String c = candidate.trim().toUpperCase(Locale.ROOT);
        if (!id.equals(c) && !id.startsWith(c)) return null;
        if (candidate.equalsIgnoreCase(confirmedFamily)) return confirmedFamily;
        return hasDirectoryBinaryToken(root, lib, candidate) ? candidate.trim() : null;
    }

    static String selectStartupConfirmedConcreteRuntime(String softId, String configuredSoftId,
                                                        String confirmedFamily,
                                                        boolean startupCheckReInfo) {
        if (blank(softId) || blank(configuredSoftId) || blank(confirmedFamily)
                || !startupCheckReInfo) return null;
        String concrete = softId.trim();
        String configured = configuredSoftId.trim();
        String family = confirmedFamily.trim();
        if (!concrete.equalsIgnoreCase(configured)) return null;
        String upper = concrete.toUpperCase(Locale.ROOT);
        boolean supported = (upper.startsWith("DS501") && "DS501".equalsIgnoreCase(family))
                || (upper.startsWith("YX0305") && "YX0305".equalsIgnoreCase(family));
        return supported ? concrete : null;
    }

    static String confirmedStartupRuntimeProduct(File root, File lib, String softId,
                                                 String confirmedFamily) {
        if (root == null || lib == null || blank(softId) || blank(confirmedFamily)) return null;
        File config = new File(root, "WEB-INF" + File.separator + "classes"
                + File.separator + "config.xml");
        String configured = readElement(config, "SoftVersionID");
        if (selectStartupConfirmedConcreteRuntime(softId, configured, confirmedFamily, true) == null)
            return null;
        JavaRegistrationRuntimeProfile profile = JavaRegistrationRuntimeProfile.inspect(root, lib);
        if (!profile.supported || profile.attempts == null || profile.attempts.isEmpty()) return null;
        boolean checkReInfo = false;
        for (JavaRegistrationRuntimeProfile.Attempt attempt : profile.attempts) {
            if (attempt != null && attempt.checkReInfo) {
                checkReInfo = true;
                break;
            }
        }
        return selectStartupConfirmedConcreteRuntime(
                softId, configured, confirmedFamily, checkReInfo);
    }

    static String confirmedQt401PrimaryRegStr(File root, String softId,
                                               String confirmedFamily, String runtimeProduct) {
        if (root == null || blank(softId) || blank(confirmedFamily) || blank(runtimeProduct)) return null;
        String concrete = softId.trim();
        if (!concrete.toUpperCase(Locale.ROOT).matches("QT401\\d{2}")) return null;
        if (!"QT401".equalsIgnoreCase(confirmedFamily.trim())
                || !"QT401".equalsIgnoreCase(runtimeProduct.trim())) return null;
        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File config = new File(classes, "config.xml");
        String configured = readElement(config, "SoftVersionID");
        if (blank(configured) || !concrete.equalsIgnoreCase(configured.trim())) return null;
        File config1 = new File(classes, "config1.xml");
        String family = readElement(config1, "SoftVersionID");
        if (blank(family) || !"QT401".equalsIgnoreCase(family.trim())) return null;
        try {
            String text = readConfigText(config1);
            if (!text.contains("id=\"" + concrete + "\"") && !text.contains("id='" + concrete + "'")) return null;
        } catch (Exception ex) { return null; }
        File systemInfo = new File(classes, "com" + File.separator + "ruoyi" + File.separator + "web"
                + File.separator + "register" + File.separator + "utils" + File.separator + "SystemInfo.class");
        File initService = new File(classes, "com" + File.separator + "ruoyi" + File.separator + "web"
                + File.separator + "controller" + File.separator + "listener" + File.separator + "service"
                + File.separator + "SystemInitService.class");
        File listener = new File(classes, "com" + File.separator + "ruoyi" + File.separator + "web"
                + File.separator + "register" + File.separator + "service" + File.separator + "RegisterListener.class");
        if (!classFileContainsAll(systemInfo, "config1.xml", "SystemSoft", "SoftVersionID", "registerId")) return null;
        if (!classFileContainsAll(initService, "getRegisterMain", "RegeditNew", "itmcsoft",
                "itmc/regedit/RegisterMain")) return null;
        if (!classFileContainsAll(listener, "org/springframework/util/ClassUtils", "getDefaultClassLoader",
                "java/lang/ClassLoader", "getResource", "java/net/URL", "getPath",
                "getRegisterMain", "getRegInfo", "getRegStr", "ClassPid", "contains")) return null;
        return concrete;
    }

    static String confirmedConfigDrivenRuntimeProduct(File root, String softId, String confirmedFamily) {
        if (root == null || blank(softId) || blank(confirmedFamily)) return null;
        String concrete = softId.trim();
        String family = confirmedFamily.trim();
        if (!concrete.toUpperCase(Locale.ROOT).startsWith(family.toUpperCase(Locale.ROOT))) return null;

        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File config = new File(classes, "config.xml");
        String configured = readElement(config, "SoftVersionID");

        String productAllPrimary = confirmedProductAllNumPrimaryRuntime(
                root, concrete, family, configured);
        if (!blank(productAllPrimary)) return productAllPrimary;

        String ds501Primary = confirmedDs501FamilyRuntime(root, concrete, family, configured);
        if (!blank(ds501Primary)) return ds501Primary;

        if (blank(configured) || !concrete.equalsIgnoreCase(configured.trim())) return null;

        File systemInfo = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "register" + File.separator + "utils" + File.separator + "SystemInfo.class");
        File listener = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "register" + File.separator + "service" + File.separator + "RegisterListener.class");
        if (classFileContainsAll(systemInfo, "config.xml", "SystemSoft", "registerId")) {
            boolean directGetter = classFileContainsAll(listener,
                    "com/itmc/register/utils/SystemInfo", "registerId",
                    "itmc/regedit/RegisterMain", "getRegStr", "versionID", "contains");
            boolean jsonGetter = classFileContainsAll(listener,
                    "com/itmc/register/utils/SystemInfo", "registerId",
                    "itmc/regedit/RegisterMain", "checkReInfo", "getRegInfo",
                    "com/alibaba/fastjson/JSONObject", "toJSONString", "parseObject",
                    "regStr", "versionID", "contains");
            if (directGetter || jsonGetter) return concrete;
        }

        if (confirmedProductAllNumRuntimeProduct(classes)) return concrete;
        return null;
    }

    static String confirmedConfigDrivenPrimaryRegStr(File root, String softId,
                                                      String confirmedFamily,
                                                      String confirmedRuntimeProduct) {
        if (root == null || blank(softId) || blank(confirmedFamily)
                || blank(confirmedRuntimeProduct)) return null;
        String concrete = softId.trim();
        String family = confirmedFamily.trim();
        String runtime = confirmedRuntimeProduct.trim();
        if ("DS501".equalsIgnoreCase(family) && family.equalsIgnoreCase(runtime)) {
            File config = new File(root, "WEB-INF" + File.separator + "classes"
                    + File.separator + "config.xml");
            String configured = readElement(config, "SoftVersionID");
            if (!blank(confirmedDs501FamilyRuntime(root, concrete, family, configured))) return concrete;
        }
        if (!concrete.equalsIgnoreCase(runtime)) return null;
        if (!concrete.toUpperCase(Locale.ROOT).startsWith(family.toUpperCase(Locale.ROOT))) return null;

        String ymlVersion = readSystemConfigVersionId(root);
        if (blank(ymlVersion) || !concrete.equalsIgnoreCase(ymlVersion.trim())) return null;

        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File config = new File(classes, "config.xml");
        String configured = readElement(config, "SoftVersionID");
        if (blank(configured) || !concrete.equalsIgnoreCase(configured.trim())) return null;

        File systemInfo = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "register" + File.separator + "utils" + File.separator + "SystemInfo.class");
        File registerContant = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "register" + File.separator + "utils" + File.separator + "RegisterContant.class");
        File listener = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "register" + File.separator + "service" + File.separator + "RegisterListener.class");

        if (!classFileContainsAll(systemInfo, "config.xml", "SystemSoft", "registerId")) return null;
        if (!classFileContainsAll(registerContant, "global.system.VersionID", "versionID",
                "java/util/Properties", "getProperty")) return null;
        if (!classFileContainsAll(listener, "com/itmc/register/utils/SystemInfo", "registerId",
                "itmc/regedit/RegisterMain", "getRegStr",
                "com/itmc/register/utils/RegisterContant", "versionID", "contains")) return null;
        return concrete;
    }

    static String confirmedDataDrivenPrimaryRegStr(File root, String softId,
                                                    String confirmedFamily,
                                                    String confirmedRuntimeProduct) {
        if (root == null || blank(softId) || blank(confirmedFamily)
                || blank(confirmedRuntimeProduct)) return null;
        String concrete = softId.trim();
        String family = confirmedFamily.trim();
        String runtime = confirmedRuntimeProduct.trim();
        if (!family.equalsIgnoreCase(runtime)) return null;
        if (!concrete.toUpperCase(Locale.ROOT).startsWith(family.toUpperCase(Locale.ROOT))) return null;

        String ymlVersion = readSystemConfigVersionId(root);
        if (blank(ymlVersion) || !concrete.equalsIgnoreCase(ymlVersion.trim())) return null;
        File dataConfig = new File(root, "data" + File.separator + "config.xml");
        String configured = readElement(dataConfig, "SoftVersionID");
        if (blank(configured) || !concrete.equalsIgnoreCase(configured.trim())) return null;

        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File xmlUtil = new File(classes, "util" + File.separator + "IXmlUtil.class");
        File iGlobal = new File(classes, "global" + File.separator + "IGlobal.class");
        File listener = new File(classes, "listener" + File.separator + "SystemSetListener.class");
        File softReg = new File(classes, "action" + File.separator + "SoftRegAction.class");

        if (!classFileContainsAll(xmlUtil, "systemConfig.yml", "global.system.VersionID",
                "/data/config.xml", "global/IStatic", "_SYS_CODE")) return null;
        if (!classFileContainsAll(iGlobal, "SYS_PRODUCT_CODE", family)) return null;
        if (!classFileContainsAll(softReg, family, "itmc/regedit/RegisterMain", "doRegistry")) return null;
        if (!classFileContainsAll(listener, family, "itmc/regedit/RegisterMain",
                "checkReInfo", "getRegInfo", "regStr", "global/IStatic", "_SYS_CODE", "contains")) return null;
        return concrete;
    }

    /**
     * Proves only the DS24-style parent-product / concrete-mode relationship.
     *
     * Example: data/config.xml declares SoftVersionID=DS24 and enumerates
     * <System id="DS2406">, while systemConfig.yml selects DS2406 and the target
     * startup bytecode consumes IStatic._SYS_CODE through RegStr.contains(...).
     *
     * This is intentionally diagnostic evidence, not a RegStr source: the
     * concrete mode is not promoted into a new authorization value.
     */
    static String confirmedDs24ConcreteModeEvidence(File root, String softId,
                                                     String confirmedFamily,
                                                     String runtimeProduct) {
        if (root == null || blank(softId) || blank(confirmedFamily) || blank(runtimeProduct)) return null;
        String concrete = softId.trim();
        String family = confirmedFamily.trim();
        String runtime = runtimeProduct.trim();
        if (!"DS24".equalsIgnoreCase(family) || !family.equalsIgnoreCase(runtime)) return null;
        if (!concrete.toUpperCase(Locale.ROOT).startsWith(family.toUpperCase(Locale.ROOT))) return null;

        String ymlVersion = readSystemConfigVersionId(root);
        if (blank(ymlVersion) || !concrete.equalsIgnoreCase(ymlVersion.trim())) return null;

        File dataConfig = new File(root, "data" + File.separator + "config.xml");
        String configuredFamily = readElement(dataConfig, "SoftVersionID");
        if (blank(configuredFamily) || !family.equalsIgnoreCase(configuredFamily.trim())) return null;
        if (!hasEnumeratedClassesFamily(dataConfig, family, concrete)) return null;

        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File xmlUtil = new File(classes, "util" + File.separator + "IXmlUtil.class");
        File iGlobal = new File(classes, "global" + File.separator + "IGlobal.class");
        File listener = new File(classes, "listener" + File.separator + "SystemSetListener.class");

        if (!classFileContainsAll(xmlUtil, "systemConfig.yml", "global.system.VersionID",
                "global/IStatic", "_SYS_CODE")) return null;
        if (!classFileContainsAll(iGlobal, "SYS_PRODUCT_CODE", family)) return null;
        if (!classFileContainsAll(listener, family, "itmc/regedit/RegisterMain",
                "checkReInfo", "getRegInfo", "regStr", "global/IStatic", "_SYS_CODE", "contains")) return null;
        return concrete;
    }

    private static String readSystemConfigVersionId(File root) {
        if (root == null) return null;
        File yml = new File(root, "systemConfig.yml");
        if (!yml.isFile()) return null;
        try (BufferedReader lines = new BufferedReader(new StringReader(readConfigText(yml)))) {
            String raw;
            while ((raw = lines.readLine()) != null) {
                String line = raw.trim();
                if (!line.toLowerCase(Locale.ROOT).contains("versionid")) continue;
                int split = line.indexOf(':');
                if (split < 0) split = line.indexOf('=');
                if (split > 0) {
                    String value = line.substring(split + 1).trim();
                    if (!value.isEmpty()) return value;
                }
            }
        } catch (Exception ignore) { }
        return null;
    }

/**
 * Real deployed DS501xx layout: systemConfig.yml carries the concrete application
 * mode (for example DS50109), while WEB-INF/classes/config.xml supplies the
 * RegisterMain product DS501 and separately enumerates the concrete System ids.
 * Accept DS501 as the runtime product only when the target startup and local
 * registration code independently prove the same relationship.
 */
static String confirmedDs501FamilyRuntime(File root, String softId,
                                          String confirmedFamily,
                                          String configuredProduct) {
    if (root == null || blank(softId) || blank(confirmedFamily) || blank(configuredProduct)) return null;
    String concrete = softId.trim();
    String family = confirmedFamily.trim();
    if (!concrete.toUpperCase(Locale.ROOT).startsWith("DS501")
            || !"DS501".equalsIgnoreCase(family)
            || !family.equalsIgnoreCase(configuredProduct.trim())) return null;

    String ymlVersion = readSystemConfigVersionId(root);
    if (blank(ymlVersion) || !concrete.equalsIgnoreCase(ymlVersion.trim())) return null;

    File classes = new File(root, "WEB-INF" + File.separator + "classes");
    File config = new File(classes, "config.xml");
    if (!hasEnumeratedClassesFamily(config, family, concrete)) return null;

    File systemInfo = new File(classes, "com" + File.separator + "itmc" + File.separator
            + "register" + File.separator + "utils" + File.separator + "SystemInfo.class");
    File registerContant = new File(classes, "com" + File.separator + "itmc" + File.separator
            + "register" + File.separator + "utils" + File.separator + "RegisterContant.class");
    File listener = new File(classes, "com" + File.separator + "itmc" + File.separator
            + "register" + File.separator + "service" + File.separator + "RegisterListener.class");
    File service = new File(classes, "com" + File.separator + "itmc" + File.separator
            + "register" + File.separator + "service" + File.separator + "RegisterService.class");
    File controller = new File(classes, "com" + File.separator + "itmc" + File.separator
            + "register" + File.separator + "controller" + File.separator + "RegisterController.class");

    if (!classFileContainsAll(systemInfo, "config.xml", "SystemSoft", "registerId")) return null;
    if (!classFileContainsAll(registerContant, "global.system.VersionID", "versionID",
            "java/util/Properties", "getProperty")) return null;
    if (!classFileContainsAll(listener,
            "com/itmc/register/utils/SystemInfo", "registerId",
            "itmc/regedit/RegisterMain", "checkReInfo", "getRegInfo", "getRegStr",
            "com/itmc/register/utils/RegisterContant", "versionID", "contains")) return null;
    if (!classFileContainsAll(service, family, "itmc/regedit/RegisterMain", "doRegistry")) return null;
    if (!classFileContainsAll(controller, family, "itmc/regedit/RegisterMain", "newRegistry")) return null;
    return family;
}

    static boolean confirmedProductAllNumRuntimeProduct(File classes) {
        if (classes == null || !classes.isDirectory()) return false;
        File xmlUtil = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "utils" + File.separator + "IXmlUtil.class");
        File runner = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "utils" + File.separator + "ProjectApplicationRunner.class");
        return classFileContainsAll(xmlUtil, "global.system.VersionID", "/config.xml",
                        "SystemSoft", "SoftVersionID", "regInfo", "SYS_PRODUCT_NUM",
                        "PRODUCT_ALL_NUM", "PRODUCT_INFO")
                && classFileContainsAll(runner, "PRODUCT_ALL_NUM", "split",
                        "itmc/regedit/GetRegisterCode", "RegeditNew", "itmcsoft",
                        "itmc/regedit/RegisterMain", "writeRegisterUser", "checkReInfo");
    }

    /**
     * Real deployed YX030506 layout verified against the user's reduced production sample:
     * systemConfig.yml identifies concrete mode YX030506 while classes/config.xml lists
     * RegisterMain startup products YX0305,QT1001. The primary product is accepted only
     * when the target's PRODUCT_ALL_NUM runner and local registration servlet agree.
     */
    static String confirmedProductAllNumPrimaryRuntime(File root, String softId,
                                                       String confirmedFamily,
                                                       String configuredProducts) {
        if (root == null || blank(softId) || blank(confirmedFamily) || blank(configuredProducts)) return null;
        String concrete = softId.trim();
        String family = confirmedFamily.trim();
        if (!concrete.toUpperCase(Locale.ROOT).startsWith("YX0305")
                || !"YX0305".equalsIgnoreCase(family)) return null;

        String ymlVersion = readSystemConfigVersionId(root);
        if (blank(ymlVersion) || !concrete.equalsIgnoreCase(ymlVersion.trim())) return null;

        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File config = new File(classes, "config.xml");
        if (!csvContainsToken(configuredProducts, family)) return null;
        if (!hasEnumeratedClassesFamily(config, family, concrete)) return null;
        if (!confirmedProductAllNumRuntimeProduct(classes)) return null;

        File servlet = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "sys" + File.separator + "platformregister" + File.separator
                + "RegisterHttpServlet.class");
        if (!classFileContainsAll(servlet, family,
                "com/itmc/utils/ProjectSourcesPath", "projectPath",
                "itmc/regedit/RegisterMain", "newRegistry", "doRegistry")) return null;
        return family;
    }

    static boolean csvContainsToken(String csv, String token) {
        if (blank(csv) || blank(token)) return false;
        String wanted = token.trim();
        for (String part : csv.split(",")) {
            if (part != null && wanted.equalsIgnoreCase(part.trim())) return true;
        }
        return false;
    }

    static boolean usesProjectClasspathRegistrationBase(File root) {
        if (root == null) return false;
        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        File provider = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "utils" + File.separator + "ProjectSourcesPath.class");
        File runner = new File(classes, "com" + File.separator + "itmc" + File.separator
                + "utils" + File.separator + "ProjectApplicationRunner.class");
        return classFileContainsAll(provider, "classpath:", "org/springframework/util/ResourceUtils",
                        "getURL", "java/net/URL", "getPath", "java/io/File", "getAbsolutePath")
                && classFileContainsAll(runner, "com/itmc/utils/ProjectSourcesPath", "projectPath",
                        "itmc/regedit/RegisterMain", "checkReInfo");
    }

    private static String normalizeCsv(String value) {
        if (blank(value)) return null;
        String[] raw = value.split(",");
        LinkedHashSet<String> dedup = new LinkedHashSet<String>();
        for (String item : raw) {
            if (item == null) continue;
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) dedup.add(trimmed);
        }
        if (dedup.isEmpty()) return null;
        StringBuilder out = new StringBuilder();
        for (String item : dedup) {
            if (out.length() > 0) out.append(',');
            out.append(item);
        }
        return out.toString();
    }

    private static File findRegJar(File lib) {
        if (lib == null || !lib.isDirectory()) return null;
        File[] files = lib.listFiles();
        if (files == null) return null;
        File first = null;
        for (File f : files) {
            if (!f.isFile()) continue;
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (n.equals("itmcreg.jar")) return f;
            if (first == null && n.startsWith("itmcreg") && n.endsWith(".jar")) first = f;
        }
        return first;
    }

    static boolean isVirboxPackedJar(File jar) {
        if (jar == null || !jar.isFile()) return false;
        try (JarFile jf = new JarFile(jar)) {
            JarEntry entry = jf.getJarEntry("itmc/regedit/RegisterMain.class");
            if (entry == null) return false;
            byte[] bytes;
            bytes = readJarClass(jf, entry);
            if (containsAscii(bytes, "SenseShield") || containsAscii(bytes, "Virbox")) return true;
            if (bytes.length < 16) return false;
            int magic = ((bytes[0] & 0xff) << 24) | ((bytes[1] & 0xff) << 16)
                    | ((bytes[2] & 0xff) << 8) | (bytes[3] & 0xff);
            if (magic != 0xCAFEBABE) return true;
            try {
                constantPoolUtf8(bytes);
                return false;
            } catch (Throwable ex) {
                return true;
            }
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean hasDirectoryBinaryToken(File root, File lib, String token) {
        if (blank(token)) return false;
        byte[] needle = token.getBytes(StandardCharsets.ISO_8859_1);
        File classes = new File(root, "WEB-INF" + File.separator + "classes");
        if (scanFilesForToken(classes, needle, 0, 10)) return true;
        return scanJarsForToken(lib, needle);
    }

    private static boolean scanFilesForToken(File dir, byte[] needle, int depth, int maxDepth) {
        if (dir == null || !dir.isDirectory() || depth > maxDepth) return false;
        File[] files = dir.listFiles();
        if (files == null) return false;
        for (File f : files) {
            if (f.isDirectory()) {
                if (scanFilesForToken(f, needle, depth + 1, maxDepth)) return true;
            } else if (f.isFile()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if (!n.endsWith(".class")) continue;
                try {
                    byte[] bytes = AppDetector.readMetadataBytes(f, MAX_CLASS_BYTES);
                    if (containsAscii(bytes, needle)) return true;
                } catch (Exception ignore) { }
            }
        }
        return false;
    }

    private static boolean scanJarsForToken(File lib, byte[] needle) {
        if (lib == null || !lib.isDirectory()) return false;
        File[] files = lib.listFiles();
        if (files == null) return false;
        for (File f : files) {
            if (!f.isFile() || !f.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) continue;
            try (JarFile jf = new JarFile(f)) {
                boolean found = false;
                java.util.Enumeration<JarEntry> entries = jf.entries();
                while (entries.hasMoreElements()) {
                    JarEntry entry = entries.nextElement();
                    if (entry.isDirectory() || !entry.getName().endsWith(".class")) continue;
                    byte[] bytes = readJarClass(jf, entry);
                    if (containsAscii(bytes, needle)) found = true;
                }
                // A token from an earlier entry is only evidence after the entire
                // JAR candidate has passed its class-entry resource checks.
                if (found) return true;
            } catch (Exception ignore) { }
        }
        return false;
    }

    private static boolean classFileContainsAll(File file, String... tokens) {
        if (file == null || !file.isFile()) return false;
        try {
            byte[] bytes = AppDetector.readMetadataBytes(file, MAX_CLASS_BYTES);
            for (String token : tokens) {
                if (!containsAscii(bytes, token)) return false;
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean containsAscii(byte[] haystack, String needle) {
        return containsAscii(haystack, needle.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static boolean containsAscii(byte[] haystack, byte[] needle) {
        if (haystack == null || needle == null || needle.length == 0 || haystack.length < needle.length) return false;
        outer: for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) continue outer;
            }
            return true;
        }
        return false;
    }

    private static String readElement(File file, String tag) {
        if (file == null || !file.isFile()) return null;
        try {
            String text = readConfigText(file);
            Pattern p = Pattern.compile("(?is)<" + Pattern.quote(tag) + "\\b[^>]*>(.*?)</" + Pattern.quote(tag) + ">");
            Matcher m = p.matcher(text);
            if (!m.find()) return null;
            return m.group(1) == null ? null : m.group(1).trim();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String relative(File root, File child) {
        if (root == null || child == null) return "—";
        try {
            return root.toPath().toAbsolutePath().normalize().relativize(
                    child.toPath().toAbsolutePath().normalize()).toString();
        } catch (Exception ex) {
            return child.getAbsolutePath();
        }
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String value(String value) { return blank(value) ? "—" : value; }

    private static LicenseRecoverModernGUIJavaPlan unknown() {
        return new LicenseRecoverModernGUIJavaPlan(false, null, null, null,
                null, "—", null, null, null, null, "—", "—", false, false, false, false, "未识别");
    }

    private static String readConfigText(File file) throws IOException {
        return new String(AppDetector.readMetadataBytes(file, AppDetector.MAX_CONFIG_BYTES),
                StandardCharsets.UTF_8);
    }

    private static byte[] readJarClass(JarFile jar, JarEntry entry) throws IOException {
        long size = entry.getSize();
        if (size < 0 || size > MAX_CLASS_BYTES) throw new IOException("java-plan-class-input-limit");
        byte[] bytes = new byte[(int) size];
        try (InputStream input = jar.getInputStream(entry)) {
            int offset = 0;
            while (offset < bytes.length) {
                int count = input.read(bytes, offset, bytes.length - offset);
                if (count < 0) throw new IOException("java-plan-class-input-changed");
                offset += count;
            }
            // Check the actual stream too: a small advertised size must never
            // permit a truncated or over-limit candidate to supply a token.
            if (input.read() != -1) throw new IOException("java-plan-class-input-changed");
        }
        return bytes;
    }

    private static LinkedHashSet<String> constantPoolUtf8(byte[] bytes) throws Exception {
        DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(bytes));
        if (in.readInt() != 0xCAFEBABE) throw new IllegalArgumentException("not class");
        in.readUnsignedShort(); in.readUnsignedShort();
        int count = in.readUnsignedShort();
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        for (int i = 1; i < count; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1:
                    out.add(in.readUTF());
                    break;
                case 3: case 4: in.skipBytes(4); break;
                case 5: case 6: in.skipBytes(8); i++; break;
                case 7: case 8: case 16: case 19: case 20: in.skipBytes(2); break;
                case 9: case 10: case 11: case 12: case 17: case 18: in.skipBytes(4); break;
                case 15: in.skipBytes(3); break;
                default: throw new IllegalArgumentException("cp tag " + tag);
            }
        }
        return out;
    }
}
