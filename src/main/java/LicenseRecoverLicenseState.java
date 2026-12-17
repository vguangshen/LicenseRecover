/**
 * Read-only evidence model for batch authorization scans.
 *
 * An earlier LicenseRecover run, backup, config file or a network block is NOT
 * proof of either a valid license or a patched executable.
 */
public final class LicenseRecoverLicenseState {
    public enum Authorization { VERIFIED_VALID, VERIFIED_INVALID, UNVERIFIED, ERROR }
    public enum CodeIntegrity { CONFIRMED_PATCHED, CONFIRMED_ORIGINAL, UNKNOWN, ERROR }
    /** Current authorization-entry acceptance does not identify activation versus a Patch. */
    public enum Acceptance { VERIFIED_USABLE, VERIFIED_REJECTED, UNVERIFIED }
    /** Local evidence is not a verdict on network/HASP or the whole authorization chain. */
    public enum LocalCondition { NOT_CHECKED, SATISFIED, SATISFIED_EXCEPT_MACHINE, NO_RECORD, MACHINE_MISMATCH, EXPIRED,
        QUOTA_EXCEEDED, PRODUCT_MISMATCH, MALFORMED, UNSUPPORTED, IDENTITY_UNAVAILABLE }

    public final Authorization authorization;
    public final CodeIntegrity codeIntegrity;
    public final Acceptance acceptance;
    public final LocalCondition localCondition;
    public final String evidence;
    public final String source;

    private LicenseRecoverLicenseState(Authorization authorization,
                                       CodeIntegrity codeIntegrity, String evidence, String source) {
        this(authorization, codeIntegrity, Acceptance.UNVERIFIED, evidence, source);
    }

    private LicenseRecoverLicenseState(Authorization authorization, CodeIntegrity codeIntegrity,
                                       Acceptance acceptance, String evidence, String source) {
        this(authorization,codeIntegrity,acceptance,LocalCondition.NOT_CHECKED,evidence,source);
    }

    private LicenseRecoverLicenseState(Authorization authorization, CodeIntegrity codeIntegrity,
                                       Acceptance acceptance, LocalCondition localCondition, String evidence, String source) {
        if (authorization == null || codeIntegrity == null || acceptance == null)
            throw new IllegalArgumentException("missing state");
        this.authorization = authorization;
        this.codeIntegrity = codeIntegrity;
        this.acceptance = acceptance;
        if(localCondition==null)throw new IllegalArgumentException("missing local condition");
        this.localCondition=localCondition;
        this.evidence = evidence == null ? "" : evidence;
        this.source = source == null ? "" : source;
    }

    public static LicenseRecoverLicenseState unverified(String reason) {
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED, CodeIntegrity.UNKNOWN, reason, "none");
    }

    /** Read-only inspection failed; a failure is not proof of invalid authorization. */
    public static LicenseRecoverLicenseState scanError(String reason) {
        return new LicenseRecoverLicenseState(Authorization.ERROR, CodeIntegrity.ERROR,
                reason == null ? "" : reason, "read-only-scan");
    }

    /**
     * Only a separately audited, current, target-native verification may call
     * this factory. No record of previous actions is accepted as evidence.
     */
    public static LicenseRecoverLicenseState nativeVerification(boolean valid, String evidence) {
        if (evidence == null || evidence.trim().isEmpty())
            throw new IllegalArgumentException("native verification requires evidence");
        return new LicenseRecoverLicenseState(valid ? Authorization.VERIFIED_VALID : Authorization.VERIFIED_INVALID,
                CodeIntegrity.UNKNOWN, evidence, "target-native");
    }

    /**
     * A separately audited predicate proves the current authorization entry accepts
     * the observed application state. It may accept a native activation or a Patch;
     * neither origin nor the usability of every business function is established.
     * Existence of configuration, a key, a backup or a previous action is insufficient.
     * The caller must bind its evidence to current files and all audited dependencies.
     */
    public static LicenseRecoverLicenseState authorizationAcceptance(String auditedEvidence) {
        return authorizationAcceptance(auditedEvidence,LocalCondition.NOT_CHECKED);
    }

    public static LicenseRecoverLicenseState authorizationAcceptance(String auditedEvidence,LocalCondition localCondition) {
        if (auditedEvidence == null || auditedEvidence.trim().isEmpty())
            throw new IllegalArgumentException("current authorization-entry acceptance requires audited evidence");
        if(localCondition!=LocalCondition.NOT_CHECKED&&localCondition!=LocalCondition.SATISFIED)
            throw new IllegalArgumentException("accepted local condition must be satisfied or not independently split");
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED, CodeIntegrity.UNKNOWN,
                Acceptance.VERIFIED_USABLE,localCondition,auditedEvidence, "audited-current-authorization-entry");
    }

    /** A proven local finding never asserts that all fallback authorization methods reject. */
    public static LicenseRecoverLicenseState localObservation(LocalCondition condition,String auditedEvidence) {
        if(condition==null||condition==LocalCondition.NOT_CHECKED||auditedEvidence==null||auditedEvidence.trim().isEmpty())
            throw new IllegalArgumentException("local observations require a condition and audited evidence");
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED,CodeIntegrity.UNKNOWN,Acceptance.UNVERIFIED,
                condition,auditedEvidence,"audited-local-authorization-observation");
    }

    /** Only a complete, current, audited entry rejection with no accepting fallback may call this. */
    public static LicenseRecoverLicenseState authorizationRejection(String auditedEvidence,LocalCondition condition) {
        if(auditedEvidence==null||auditedEvidence.trim().isEmpty()||condition==null
                ||condition==LocalCondition.NOT_CHECKED||condition==LocalCondition.SATISFIED
                ||condition==LocalCondition.SATISFIED_EXCEPT_MACHINE
                ||condition==LocalCondition.UNSUPPORTED||condition==LocalCondition.IDENTITY_UNAVAILABLE)
            throw new IllegalArgumentException("complete audited rejection evidence required");
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED,CodeIntegrity.UNKNOWN,
                Acceptance.VERIFIED_REJECTED,condition,auditedEvidence,"audited-current-authorization-entry");
    }

    public static LicenseRecoverLicenseState combineLocalObservation(LicenseRecoverLicenseState localState,
                                                                    LicenseRecoverLicenseState codeState) {
        if(localState==null||codeState==null)throw new IllegalArgumentException("both evidence channels required");
        if(localState.isScanError()||codeState.isScanError())return scanError(localState.evidence+"; "+codeState.evidence);
        if(!"audited-local-authorization-observation".equals(localState.source)
                ||localState.localCondition==LocalCondition.NOT_CHECKED
                ||localState.acceptance!=Acceptance.UNVERIFIED)
            throw new IllegalArgumentException("local evidence source invalid");
        if(!"none".equals(codeState.source)&&!"versioned-code-comparison".equals(codeState.source))
            throw new IllegalArgumentException("invalid code channel");
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED,codeState.codeIntegrity,Acceptance.UNVERIFIED,
                localState.localCondition,localState.evidence+"; code: "+codeState.evidence,localState.source+"+"+codeState.source);
    }

    /** Patch status requires a known original version and verified bytecode evidence. */
    public static LicenseRecoverLicenseState codeComparison(boolean patched, String evidence) {
        if (evidence == null || evidence.trim().isEmpty())
            throw new IllegalArgumentException("code comparison requires evidence");
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED,
                patched ? CodeIntegrity.CONFIRMED_PATCHED : CodeIntegrity.CONFIRMED_ORIGINAL,
                evidence, "versioned-code-comparison");
    }

    /**
     * Merge two independently established facts without promoting a patch to
     * a valid license. Evidence must remain traceable to its verifier.
     */
    public static LicenseRecoverLicenseState combine(LicenseRecoverLicenseState nativeState,
                                                      LicenseRecoverLicenseState codeState) {
        if (nativeState == null || codeState == null)
            throw new IllegalArgumentException("both evidence channels are required");
        if (!"target-native".equals(nativeState.source))
            throw new IllegalArgumentException("native evidence must come from target verifier");
        if (!"versioned-code-comparison".equals(codeState.source))
            throw new IllegalArgumentException("patch evidence must come from versioned comparison");
        return new LicenseRecoverLicenseState(nativeState.authorization, codeState.codeIntegrity,
                "native: " + nativeState.evidence + "; code: " + codeState.evidence,
                "target-native+versioned-code-comparison");
    }

    /** Merge an independently proven current entry result with code evidence, never native activation. */
    public static LicenseRecoverLicenseState combineAcceptance(LicenseRecoverLicenseState acceptedState,
                                                                LicenseRecoverLicenseState codeState) {
        if (acceptedState == null || codeState == null)
            throw new IllegalArgumentException("both evidence channels are required");
        String evidence = "acceptance: " + acceptedState.evidence + "; code: " + codeState.evidence;
        if (acceptedState.isScanError() || codeState.isScanError()) return scanError(evidence);
        if (acceptedState.acceptance == Acceptance.UNVERIFIED
                || !"audited-current-authorization-entry".equals(acceptedState.source))
            throw new IllegalArgumentException("acceptance must come from the audited current-entry predicate");
        if (!"versioned-code-comparison".equals(codeState.source) && !"none".equals(codeState.source))
            throw new IllegalArgumentException("code evidence must come from versioned comparison or remain unknown");
        return new LicenseRecoverLicenseState(Authorization.UNVERIFIED, codeState.codeIntegrity,
                acceptedState.acceptance,acceptedState.localCondition,evidence,acceptedState.source + "+" + codeState.source);
    }

    public enum VisualStatus {
        VERIFIED_USABLE, NATIVE_VALID_ONLY, LOCAL_EVIDENCE_ONLY, CODE_PATCHED_ONLY, NO_LOCAL_RECORD, NATIVE_INVALID,
        SCAN_ERROR, UNVERIFIED, AUTHORIZATION_REJECTED
    }

    private static final String USABLE_LABEL = "授权可用";
    private static final String NATIVE_VALID_ONLY_LABEL = "原生校验通过（入口待核）";
    private static final String LOCAL_SATISFIED_LABEL = "本地条件满足（入口待核）";
    private static final String LOCAL_MACHINE_MISMATCH_LABEL = "本地条件部分满足（机器标识未匹配，入口待核）";
    private static final String PATCH_ONLY_LABEL = "代码已确认 Patch（入口待核）";
    private static final String NATIVE_INVALID_LABEL = "原生校验无效（其他方式待核）";
    private static final String PATCHED_NATIVE_INVALID_LABEL = "原生校验无效（代码已 Patch，入口待核）";
    private static final String PATCHED_ENTRY_REJECTED_LABEL = "授权入口拒绝（代码已 Patch）";
    private static final String HISTORICAL_MACHINE_MISMATCH_LABEL = "授权可用（机器标识未匹配）";
    private static final String NO_LOCAL_RECORD_LABEL = "无本地授权（其他方式待核）";

    /** A failed evidence channel is an inspection error, not a license verdict. */
    public boolean isScanError() {
        return authorization == Authorization.ERROR || codeIntegrity == CodeIntegrity.ERROR;
    }

    /** A typed state is authoritative; the label is only for display. */
    public VisualStatus visualStatus() {
        if (isScanError()) return VisualStatus.SCAN_ERROR;
        if (acceptance == Acceptance.VERIFIED_REJECTED) return VisualStatus.AUTHORIZATION_REJECTED;
        if (acceptance == Acceptance.VERIFIED_USABLE) return VisualStatus.VERIFIED_USABLE;
        if (authorization == Authorization.VERIFIED_INVALID) return VisualStatus.NATIVE_INVALID;
        if (authorization == Authorization.VERIFIED_VALID) return VisualStatus.NATIVE_VALID_ONLY;
        if (codeIntegrity == CodeIntegrity.CONFIRMED_PATCHED) return VisualStatus.CODE_PATCHED_ONLY;
        if (localCondition == LocalCondition.SATISFIED || localCondition == LocalCondition.SATISFIED_EXCEPT_MACHINE)
            return VisualStatus.LOCAL_EVIDENCE_ONLY;
        if (localCondition == LocalCondition.NO_RECORD) return VisualStatus.NO_LOCAL_RECORD;
        return VisualStatus.UNVERIFIED;
    }

    /**
     * Match current and historical table labels exactly. Diagnostic text and
     * arbitrary label suffixes do not carry the status of a verified result.
     */
    public static VisualStatus visualStatus(String label) {
        if (label == null) return VisualStatus.UNVERIFIED;
        if ("检测失败".equals(label)) return VisualStatus.SCAN_ERROR;
        if (NATIVE_VALID_ONLY_LABEL.equals(label)||"已验证激活".equals(label)
                || "已验证激活（代码已 Patch）".equals(label)) return VisualStatus.NATIVE_VALID_ONLY;
        if (LOCAL_SATISFIED_LABEL.equals(label)||LOCAL_MACHINE_MISMATCH_LABEL.equals(label)
                || HISTORICAL_MACHINE_MISMATCH_LABEL.equals(label)) return VisualStatus.LOCAL_EVIDENCE_ONLY;
        if (PATCH_ONLY_LABEL.equals(label)||"已确认 Patch（授权未验证）".equals(label))
            return VisualStatus.CODE_PATCHED_ONLY;
        if (USABLE_LABEL.equals(label)
                || "授权检查通过（代码已 Patch）".equals(label)
                || "当前入口条件通过（来源未确认）".equals(label)
                || "授权检查通过（激活或 Patch）".equals(label)) return VisualStatus.VERIFIED_USABLE;
        if (NATIVE_INVALID_LABEL.equals(label)||"已验证未激活".equals(label)
                ||"已验证未激活（代码已 Patch）".equals(label)
                || PATCHED_NATIVE_INVALID_LABEL.equals(label))
            return VisualStatus.NATIVE_INVALID;
        if (NO_LOCAL_RECORD_LABEL.equals(label)) return VisualStatus.NO_LOCAL_RECORD;
        if ("当前入口条件拒绝（原生状态待核）".equals(label)
                || PATCHED_ENTRY_REJECTED_LABEL.equals(label)
                || "授权入口明确拒绝（未激活）".equals(label)) return VisualStatus.AUTHORIZATION_REJECTED;
        return VisualStatus.UNVERIFIED;
    }

    public static boolean selectedByDefault(String label) {
        // Batch rows use the exact current display label. Historical labels
        // cannot establish a complete current-entry rejection on their own.
        return "当前入口条件拒绝（原生状态待核）".equals(label);
    }

    public boolean selectedByDefault() {
        return !isScanError() && acceptance == Acceptance.VERIFIED_REJECTED
                && codeIntegrity != CodeIntegrity.CONFIRMED_PATCHED;
    }

    public String display() {
        switch (visualStatus()) {
            case SCAN_ERROR: return "检测失败";
            case VERIFIED_USABLE: return USABLE_LABEL;
            case NATIVE_VALID_ONLY: return NATIVE_VALID_ONLY_LABEL;
            case LOCAL_EVIDENCE_ONLY: return localCondition == LocalCondition.SATISFIED_EXCEPT_MACHINE
                    ? LOCAL_MACHINE_MISMATCH_LABEL : LOCAL_SATISFIED_LABEL;
            case CODE_PATCHED_ONLY: return PATCH_ONLY_LABEL;
            case NO_LOCAL_RECORD: return NO_LOCAL_RECORD_LABEL;
            case AUTHORIZATION_REJECTED: return codeIntegrity == CodeIntegrity.CONFIRMED_PATCHED
                    ? PATCHED_ENTRY_REJECTED_LABEL : "当前入口条件拒绝（原生状态待核）";
            case NATIVE_INVALID: return codeIntegrity == CodeIntegrity.CONFIRMED_PATCHED
                    ? PATCHED_NATIVE_INVALID_LABEL : NATIVE_INVALID_LABEL;
            default: break;
        }
        switch(localCondition) {
            case MACHINE_MISMATCH: return "本地记录标识未匹配（站点待核）";
            case EXPIRED: return "本地已过期（其他方式待核）";
            case QUOTA_EXCEEDED: return "本地次数不足（其他方式待核）";
            case PRODUCT_MISMATCH: return "本地产品不符（其他方式待核）";
            case MALFORMED: return "本地格式未通过（其余待核）";
            case UNSUPPORTED: return "本地验证未覆盖（其他方式待核）";
            case IDENTITY_UNAVAILABLE: return "本机标识未确认（整体待核）";
            default: break;
        }
        if (codeIntegrity == CodeIntegrity.CONFIRMED_ORIGINAL) return "原始代码（授权未验证）";
        return "未验证";
    }
}
