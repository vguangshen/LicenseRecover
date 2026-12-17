public final class LicenseRecoverLicenseStateTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        LicenseRecoverLicenseState unknown = LicenseRecoverLicenseState.unverified("config exists");
        check(unknown.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED, "config is not activation");
        check(!unknown.selectedByDefault() && !LicenseRecoverLicenseState.selectedByDefault(unknown.display()),
                "unknown entry must require an explicit batch selection");
        check("未验证".equals(unknown.display()), "unknown label");
        check(unknown.acceptance == LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "missing evidence must not imply authorization-entry acceptance");
        LicenseRecoverLicenseState accepted = LicenseRecoverLicenseState.authorizationAcceptance(
                "audited current entry predicate; pinned code and observed inputs");
        check(accepted.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED,
                "entry acceptance does not prove native activation");
        check(accepted.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.UNKNOWN,
                "entry acceptance does not establish a reviewed original/Patch comparison");
        check(accepted.acceptance == LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "audited entry acceptance has an independent evidence channel");
        check(accepted.visualStatus() == LicenseRecoverLicenseState.VisualStatus.VERIFIED_USABLE,
                "accepted entry is usable");
        check("授权可用".equals(accepted.display()),
                "entry label must not claim native activation or Patch origin");
        check(LicenseRecoverLicenseState.visualStatus(accepted.display()) == accepted.visualStatus(),
                "typed and textual acceptance agree");
        check(!accepted.selectedByDefault() && !LicenseRecoverLicenseState.selectedByDefault(accepted.display()),
                "a current accepted entry is not selected for recovery");
        check(accepted.source.equals("audited-current-authorization-entry")
                        && accepted.evidence.contains("pinned code"),
                "acceptance provenance and evidence remain traceable");
        for (String missing : new String[]{null, "", " \t\n"}) {
            boolean rejected = false;
            try { LicenseRecoverLicenseState.authorizationAcceptance(missing); }
            catch (IllegalArgumentException expected) { rejected = true; }
            check(rejected, "entry acceptance requires nonblank audited evidence");
        }
        check(LicenseRecoverLicenseState.visualStatus("授权可用（仅配置存在）")
                        == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "an arbitrary acceptance prefix cannot turn green");
        check(LicenseRecoverLicenseState.unverified(accepted.display()).visualStatus()
                        == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "an acceptance-looking diagnostic is not a successful check");
        LicenseRecoverLicenseState valid = LicenseRecoverLicenseState.nativeVerification(true, "target native result");
        check(!valid.selectedByDefault(), "valid must be deselected");
        check(valid.acceptance == LicenseRecoverLicenseState.Acceptance.UNVERIFIED
                        && valid.visualStatus() == LicenseRecoverLicenseState.VisualStatus.NATIVE_VALID_ONLY
                        && valid.display().contains("入口待核"),
                "native validity alone cannot make the complete website entry green");
        LicenseRecoverLicenseState invalid = LicenseRecoverLicenseState.nativeVerification(false, "target native result");
        check(!invalid.selectedByDefault() && !LicenseRecoverLicenseState.selectedByDefault(invalid.display()),
                "native invalidity alone must not auto-select a site with other entry paths");
        check(invalid.visualStatus() == LicenseRecoverLicenseState.VisualStatus.NATIVE_INVALID
                        && invalid.display().contains("其他方式待核")
                        && !invalid.display().contains("未激活"),
                "native invalidity alone cannot assert that every entry path rejects");
        LicenseRecoverLicenseState patched = LicenseRecoverLicenseState.codeComparison(true, "versioned original comparison");
        check(!patched.selectedByDefault(), "patched must be deselected");
        check(patched.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED, "patch is not activation");
        check(patched.acceptance == LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "a Patch comparison alone does not prove the current authorization entry accepts");
        LicenseRecoverLicenseState acceptedOriginal = LicenseRecoverLicenseState.combineAcceptance(accepted,
                LicenseRecoverLicenseState.codeComparison(false, "reviewed original code set"));
        check(acceptedOriginal.acceptance == LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE
                        && acceptedOriginal.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL,
                "accepted original retains independent entry and original-code evidence");
        check(acceptedOriginal.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED,
                "accepted original must not be promoted to native activation");
        LicenseRecoverLicenseState acceptedPatched = LicenseRecoverLicenseState.combineAcceptance(accepted, patched);
        check(acceptedPatched.acceptance == LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE
                        && acceptedPatched.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                "accepted Patch retains independent entry and Patch evidence");
        check(patched.visualStatus() == LicenseRecoverLicenseState.VisualStatus.CODE_PATCHED_ONLY
                        && patched.display().contains("入口待核")
                        && LicenseRecoverLicenseState.visualStatus(patched.display()) == patched.visualStatus(),
                "confirmed Patch alone has its own non-green category");
        check(acceptedPatched.visualStatus() == LicenseRecoverLicenseState.VisualStatus.VERIFIED_USABLE
                        && acceptedPatched.display().equals(accepted.display())
                        && LicenseRecoverLicenseState.visualStatus(acceptedPatched.display()) == acceptedPatched.visualStatus(),
                "a separately audited current entry remains usable even when code is patched");
        LicenseRecoverLicenseState rejectedEntry = LicenseRecoverLicenseState.authorizationRejection(
                "audited complete current entry", LicenseRecoverLicenseState.LocalCondition.NO_RECORD);
        check(rejectedEntry.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED
                        && rejectedEntry.visualStatus() == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED,
                "entry rejection is not native invalid and must keep its separate visual status");
        check("当前入口条件拒绝（原生状态待核）".equals(rejectedEntry.display())
                        && !rejectedEntry.display().contains("未激活"),
                "entry rejection label must not imply native invalidity");
        check(rejectedEntry.selectedByDefault()
                        && LicenseRecoverLicenseState.selectedByDefault(rejectedEntry.display()),
                "only a complete reviewed current-entry rejection may be selected automatically");
        check(LicenseRecoverLicenseState.visualStatus(rejectedEntry.display())
                        == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED
                        && LicenseRecoverLicenseState.visualStatus("授权入口明确拒绝（未激活）")
                        == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED,
                "new and legacy entry rejection labels must remain amber, never native-invalid white");
        LicenseRecoverLicenseState rejectedPatched = LicenseRecoverLicenseState.combineAcceptance(rejectedEntry, patched);
        check(rejectedPatched.visualStatus() == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED
                        && rejectedPatched.display().equals("授权入口拒绝（代码已 Patch）")
                        && LicenseRecoverLicenseState.visualStatus("授权入口拒绝（代码已 Patch）")
                        == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED,
                "an explicit current entry rejection takes precedence over confirmed code modification");
        check(!rejectedPatched.selectedByDefault()
                        && !LicenseRecoverLicenseState.selectedByDefault(rejectedPatched.display()),
                "a patched rejected entry must avoid automatic recovery in typed and table forms");
        check(acceptedPatched.evidence.contains(accepted.evidence) && acceptedPatched.evidence.contains(patched.evidence),
                "both independent evidence descriptions survive the merge");
        check(LicenseRecoverLicenseState.combineAcceptance(accepted, unknown).acceptance
                        == LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "unknown code does not invalidate a separately established current entry result");
        check(LicenseRecoverLicenseState.combineAcceptance(accepted, LicenseRecoverLicenseState.scanError("read failure"))
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                "a code inspection error overrides a successful current entry result");
        check(LicenseRecoverLicenseState.combineAcceptance(LicenseRecoverLicenseState.scanError("predicate failure"), patched)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                "a predicate error overrides a known Patch");
        boolean unknownEntryRejected = false;
        try { LicenseRecoverLicenseState.combineAcceptance(unknown, patched); }
        catch (IllegalArgumentException expected) { unknownEntryRejected = true; }
        check(unknownEntryRejected, "unknown entry evidence cannot be promoted by a code comparison");
        boolean nativeAsCodeRejected = false;
        try { LicenseRecoverLicenseState.combineAcceptance(accepted, valid); }
        catch (IllegalArgumentException expected) { nativeAsCodeRejected = true; }
        check(nativeAsCodeRejected, "native evidence must not enter through the code-comparison channel");
        LicenseRecoverLicenseState both = LicenseRecoverLicenseState.combine(valid, patched);
        check(both.authorization == LicenseRecoverLicenseState.Authorization.VERIFIED_VALID,
                "native evidence must survive merge");
        check(both.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                "patch evidence must survive merge");
        check(both.acceptance == LicenseRecoverLicenseState.Acceptance.UNVERIFIED
                        && both.visualStatus() == LicenseRecoverLicenseState.VisualStatus.NATIVE_VALID_ONLY
                        && both.display().equals(valid.display()),
                "native validity plus Patch origin still does not prove the complete website entry");
        boolean badSource = false;
        try { LicenseRecoverLicenseState.combine(unknown, patched); }
        catch (IllegalArgumentException expected) { badSource = true; }
        check(badSource, "unverified state cannot masquerade as native evidence");
        boolean acceptedIsNotNative = false;
        try { LicenseRecoverLicenseState.combine(accepted, patched); }
        catch (IllegalArgumentException expected) { acceptedIsNotNative = true; }
        check(acceptedIsNotNative, "entry acceptance cannot masquerade as target-native license evidence");
        for (String legacy : new String[]{"授权检查通过（代码已 Patch）", "当前入口条件通过（来源未确认）",
                "授权检查通过（激活或 Patch）"}) {
            check(LicenseRecoverLicenseState.visualStatus(legacy) == LicenseRecoverLicenseState.VisualStatus.VERIFIED_USABLE
                            && !LicenseRecoverLicenseState.selectedByDefault(legacy),
                    "historical full-entry labels retain the usable category: " + legacy);
        }
        for (String legacy : new String[]{"已验证激活", "已验证激活（代码已 Patch）"})
            check(LicenseRecoverLicenseState.visualStatus(legacy) == LicenseRecoverLicenseState.VisualStatus.NATIVE_VALID_ONLY
                            && !LicenseRecoverLicenseState.selectedByDefault(legacy),
                    "historical native-only labels remain non-green: " + legacy);
        check(LicenseRecoverLicenseState.visualStatus("已确认 Patch（授权未验证）")
                        == LicenseRecoverLicenseState.VisualStatus.CODE_PATCHED_ONLY
                        && !LicenseRecoverLicenseState.selectedByDefault("已确认 Patch（授权未验证）"),
                "historical Patch-only label remains non-green");
        check(LicenseRecoverLicenseState.visualStatus("已验证未激活（代码已 Patch）")
                        == LicenseRecoverLicenseState.VisualStatus.NATIVE_INVALID
                        && !LicenseRecoverLicenseState.selectedByDefault("已验证未激活（代码已 Patch）"),
                "historical native-invalid Patch label remains white and deselected");
        check(!LicenseRecoverLicenseState.selectedByDefault("检测失败"),
                "failed inspection must be deselected");
        check(!LicenseRecoverLicenseState.selectedByDefault("未验证")
                        && !LicenseRecoverLicenseState.selectedByDefault("授权入口明确拒绝（未激活）"),
                "unknown and historical labels cannot auto-select a current target");
        LicenseRecoverLicenseState invalidAndPatched =
                LicenseRecoverLicenseState.combine(
                        LicenseRecoverLicenseState.nativeVerification(false, "native check returned invalid"),
                        LicenseRecoverLicenseState.codeComparison(true, "known-version bytecode diff"));
        check(invalidAndPatched.authorization == LicenseRecoverLicenseState.Authorization.VERIFIED_INVALID
                        && invalidAndPatched.display().contains("原生校验无效")
                        && !invalidAndPatched.display().contains("未激活"),
                "confirmed Patch preserves the negative native finding in its primary label");
        check(invalidAndPatched.visualStatus()
                == LicenseRecoverLicenseState.VisualStatus.NATIVE_INVALID,
                "native invalidity plus Patch origin cannot turn green");
        check(!invalidAndPatched.selectedByDefault()
                        && !LicenseRecoverLicenseState.selectedByDefault(invalidAndPatched.display()),
                "confirmed Patch with native invalidity must avoid automatic recovery");
        check(LicenseRecoverLicenseState.visualStatus(invalidAndPatched.display())
                == invalidAndPatched.visualStatus(), "typed and table status must agree");
        check(LicenseRecoverLicenseState.visualStatus("未知异常：代码已 Patch 字样")
                == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "arbitrary labels must never be promoted to confirmed patch");
        check(LicenseRecoverLicenseState.visualStatus("已验证激活（检测尚未执行）")
                == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "untrusted native-valid prefix must not turn green");
        check(LicenseRecoverLicenseState.visualStatus("已确认 Patch（仅根据历史日志）")
                == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "untrusted patch prefix must not turn green");
        check(LicenseRecoverLicenseState.visualStatus("检测失败后又发现状态")
                == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "diagnostics must not masquerade as a typed scan error");
        check(LicenseRecoverLicenseState.visualStatus("已验证未激活（不明附注）")
                == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "unknown invalid-status suffix must not be accepted");
        check(LicenseRecoverLicenseState.visualStatus(invalid.display())
                == LicenseRecoverLicenseState.VisualStatus.NATIVE_INVALID,
                "verified-invalid status must retain its white color category");
        check(LicenseRecoverLicenseState.visualStatus(unknown.display())
                == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                "unknown status must retain its gray color category");
        check(LicenseRecoverLicenseState.visualStatus(valid.display()) == valid.visualStatus(),
                "valid status label must agree with typed state");
        check(LicenseRecoverLicenseState.visualStatus(patched.display()) == patched.visualStatus(),
                "patch status label must agree with typed state");
        // Exact, reviewed binary fingerprints are required; history, missing
        // markers and unrelated versions must never turn a row light green.
        try {
            java.nio.file.Path artifact = java.nio.file.Files.createTempFile("lr-readonly-", ".bin");
            String originalHash = "bfc8234d0e0f6184640fec12438757ceac504df4ab8b232921b9bb506c981cb1";
            String patchedHash = "ba15b5958ced9058f5441c1b8929a72905e71c2898b82a9eab307b85f78cab07";
            try {
                java.nio.file.Files.write(artifact, "original-binary".getBytes("UTF-8"));
                LicenseRecoverLicenseState originalFingerprint = LicenseRecoverReadOnlyFingerprint.compare(
                        artifact.toFile(), "DS0101", "DS0101", originalHash, patchedHash);
                check(originalFingerprint.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL,
                        "exact audited original fingerprint");
                check(originalFingerprint.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED,
                        "original file is not proof of valid license");
                check(LicenseRecoverReadOnlyFingerprint.compare(
                        artifact.toFile(), "DS0107", "DS0101", originalHash, patchedHash)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "a different product version cannot inherit evidence");
                check(LicenseRecoverReadOnlyFingerprint.compare(
                        artifact.toFile(), "DS0101", "DS0101", originalHash, originalHash)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "ambiguous identical fingerprints must be rejected");
                check(LicenseRecoverReadOnlyFingerprint.compare(
                        artifact.toFile(), "DS0101", "DS0101", originalHash, "")
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "missing reviewed patch baseline cannot confirm original or patch");
                java.nio.file.Files.write(artifact, "unknown-build".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyFingerprint.compare(
                        artifact.toFile(), "DS0101", "DS0101", originalHash, patchedHash)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "unrecognized modified binary is not confirmed patch");
                java.nio.file.Files.write(artifact, "reviewed-patch".getBytes("UTF-8"));
                LicenseRecoverLicenseState patchFingerprint = LicenseRecoverReadOnlyFingerprint.compare(
                        artifact.toFile(), "DS0101", "DS0101", originalHash, patchedHash);
                check(patchFingerprint.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                        "exact reviewed patch fingerprint");
                check(patchFingerprint.authorization == LicenseRecoverLicenseState.Authorization.UNVERIFIED,
                        "confirmed patch must not imply native license verification");
                check(patchFingerprint.visualStatus() == LicenseRecoverLicenseState.VisualStatus.CODE_PATCHED_ONLY,
                        "reviewed Patch origin alone must not turn the entry green");
                check("reviewed-patch".equals(new String(java.nio.file.Files.readAllBytes(artifact), "UTF-8")),
                        "read-only comparison must never modify target bytes");
            } finally {
                java.nio.file.Files.deleteIfExists(artifact);
            }
        } catch (java.io.IOException ex) {
            throw new AssertionError("read-only fingerprint fixture failed", ex);
        }
        // Exercise the actual Java/.NET artifact resolver with independently
        // supplied fixture fingerprints. Production has no approved patch pair.
        try {
            java.nio.file.Path root = java.nio.file.Files.createTempDirectory("lr-scanner-");
            java.nio.file.Path bin = java.nio.file.Files.createDirectories(root.resolve("bin"));
            java.nio.file.Path artifact = bin.resolve("RegisterMain.bin");
            java.nio.file.Path companion = bin.resolve("Companion.bin");
            String originalHash = "bfc8234d0e0f6184640fec12438757ceac504df4ab8b232921b9bb506c981cb1";
            String patchedHash = "ba15b5958ced9058f5441c1b8929a72905e71c2898b82a9eab307b85f78cab07";
            LicenseRecoverReadOnlyPatchScanner.Reviewed fixture =
                    new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                            LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                            "bin/RegisterMain.bin", originalHash, patchedHash);
            try {
                java.nio.file.Files.write(artifact, "original-binary".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.scan(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101")
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "production registry without independently reviewed pairs must remain gray");
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", fixture)
                        .codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL,
                        "reviewed fixture resolves the exact original artifact");
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.DOTNET, "DS0101", fixture)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "Java fingerprint must not apply to .NET");
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0107", fixture)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "other version must not inherit Java fingerprint");
                java.nio.file.Files.write(artifact, "reviewed-patch".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", fixture)
                        .codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                        "reviewed fixture resolves the exact patched artifact");
                check("reviewed-patch".equals(new String(
                        java.nio.file.Files.readAllBytes(artifact), "UTF-8")),
                        "fixture scanner must not write the target");
                // Portable reviewed paths must be interpreted identically on
                // Windows and Unix. A Windows separator is not a literal
                // filename character when validating trusted artifacts.
                LicenseRecoverReadOnlyPatchScanner.Reviewed windowsSeparatorFixture =
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                "bin\\RegisterMain.bin", originalHash, patchedHash);
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA,
                        "DS0101", windowsSeparatorFixture).codeIntegrity
                        == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                        "portable Windows-style separator must resolve the same patched file");
                check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, windowsSeparatorFixture})
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "separator aliases must not count as independent patch artifacts");

                // A reviewed patch set is atomic: one matching file must not
                // turn the whole application light green when another differs.
                LicenseRecoverReadOnlyPatchScanner.Reviewed companionFixture =
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                "bin/Companion.bin", originalHash, patchedHash);
                LicenseRecoverReadOnlyPatchScanner.Reviewed[] reviewedPair =
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, companionFixture};
                java.nio.file.Files.write(companion, "original-binary".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", reviewedPair)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "one patched artifact and one original must not confirm the full patch");
                java.nio.file.Files.write(companion, "reviewed-patch".getBytes("UTF-8"));
                LicenseRecoverLicenseState stablePair = LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", reviewedPair);
                check(stablePair.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                        "all reviewed artifacts patched must confirm patch");
                check(stablePair.evidence.contains("两次只读指纹一致"),
                        "normal batch scanner must complete a final consistency pass");
                java.util.List<LicenseRecoverReadOnlyPatchScanner.Reviewed> firstPassPair =
                        java.util.Arrays.asList(fixture, companionFixture);
                check(LicenseRecoverReadOnlyPatchScanner.recheckReviewedSet(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        firstPassPair, true, 2, "first pass")
                        .codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED,
                        "unchanged patched files may pass the second read-only comparison");
                // Deterministically emulate a file changing *after* its first
                // hash: a stale first-pass match is not permission to turn
                // the full application's row light green.
                java.nio.file.Files.write(companion, "unknown-build".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.recheckReviewedSet(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        firstPassPair, true, 2, "first pass")
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "changing the reviewed patch bytes between passes must stay gray");
                java.nio.file.Files.write(companion, "original-binary".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.recheckReviewedSet(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        firstPassPair, true, 2, "first pass")
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "a reverted companion must not confirm the stale patch result");
                java.nio.file.Files.delete(companion);
                check(LicenseRecoverReadOnlyPatchScanner.recheckReviewedSet(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        firstPassPair, true, 2, "first pass")
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "a removed companion must not confirm the stale patch result");
                java.nio.file.Files.write(companion, "reviewed-patch".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.recheckReviewedSet(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        firstPassPair, true, 1, "first pass")
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "incomplete second-pass evidence list must never become green");
                java.nio.file.Files.write(artifact, "original-binary".getBytes("UTF-8"));
                java.nio.file.Files.write(companion, "original-binary".getBytes("UTF-8"));
                check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", reviewedPair)
                        .codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL,
                        "all reviewed artifacts original must confirm original code only");
                java.nio.file.Files.delete(companion);
                check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", reviewedPair)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "missing companion artifact must not confirm original or patch");
                check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, fixture})
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "duplicate audited paths must not count as independent evidence");
                // Two different relative paths can refer to the same inode
                // through a hard link. They are not independent Patch evidence.
                java.nio.file.Path hardlink = bin.resolve("RegisterMain-hardlink.bin");
                boolean hardlinksSupported = true;
                try {
                    java.nio.file.Files.createLink(hardlink, artifact);
                } catch (UnsupportedOperationException | SecurityException
                        | java.nio.file.FileSystemException unavailable) {
                    hardlinksSupported = false;
                }
                try {
                    if (hardlinksSupported) {
                        LicenseRecoverReadOnlyPatchScanner.Reviewed linkedFixture =
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                        "bin/RegisterMain-hardlink.bin", originalHash, patchedHash);
                        check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                                root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, linkedFixture})
                                .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                                "hard-linked paths must not count as two independent reviewed files");
                        java.nio.file.Files.write(artifact, "reviewed-patch".getBytes("UTF-8"));
                        try {
                            check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                                    root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                    new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, linkedFixture})
                                    .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                                    "hard-linked patched bytes must not produce light-green Patch status");
                        } finally {
                            java.nio.file.Files.write(artifact, "original-binary".getBytes("UTF-8"));
                        }
                    }
                } finally {
                    java.nio.file.Files.deleteIfExists(hardlink);
                }
                // Put the first reviewed file in the exact patched state:
                // skipping an invalid version key would otherwise turn the
                // entire mixed/incomplete evidence set light green.
                java.nio.file.Files.write(artifact, "reviewed-patch".getBytes("UTF-8"));
                // A corrupt reviewed registry must never silently drop a
                // required entry and confirm a partial artifact set.
                for (LicenseRecoverReadOnlyPatchScanner.Reviewed malformedEntry :
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{
                                null,
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, null,
                                        "bin/Companion.bin", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        null, "DS0101", "bin/Companion.bin", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, " ",
                                        "bin/Companion.bin", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101 ",
                                        "bin/Companion.bin", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, " DS0101",
                                        "bin/Companion.bin", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS 0101",
                                        "bin/Companion.bin", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101\\t",
                                        "bin/Companion.bin", originalHash, patchedHash)}) {
                    check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                            root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, malformedEntry})
                            .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "malformed reviewed registry entry must fail closed");
                }
                java.nio.file.Files.write(artifact, "reviewed-patch".getBytes("UTF-8"));
                // A malformed *matching* trusted baseline must report a
                // scan error (red), not silently become a gray unknown. None
                // of these records can establish original or Patch status.
                for (LicenseRecoverReadOnlyPatchScanner.Reviewed malformedFingerprint :
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                        null, originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                        " ", originalHash, patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                        "bin/Companion.bin", "invalid-hash", patchedHash),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                        "bin/Companion.bin", originalHash, "invalid-hash"),
                                new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                        LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                        "bin/Companion.bin", originalHash, originalHash)}) {
                    check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                            root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, malformedFingerprint})
                            .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "malformed reviewed fingerprint must be a scan error");
                }
                // Different spellings of the same file are not two independent
                // audited artifacts. An alias must never turn the row light green.
                for (String alias : new String[]{"./bin/RegisterMain.bin",
                        "bin/../bin/RegisterMain.bin", "bin/./RegisterMain.bin"}) {
                    LicenseRecoverReadOnlyPatchScanner.Reviewed aliasFixture =
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                    LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                    alias, originalHash, patchedHash);
                    check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                            root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, aliasFixture})
                            .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                            "alias must not count as a second independent patch artifact: " + alias);
                }
                LicenseRecoverReadOnlyPatchScanner.Reviewed traversal =
                        new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                "../escape.bin", originalHash, patchedHash);
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", traversal)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                        "reviewed path traversal must be rejected");
                // A trusted baseline cannot name a Windows drive-relative
                // target or an NTFS alternate data stream. Neither can count
                // as an independent, byte-perfect reviewed artifact.
                for (String invalidPath : new String[]{
                        "C:bin/RegisterMain.bin", "bin/RegisterMain.bin:payload",
                        "..\\escape.bin", "\\Windows\\system32\\other.bin",
                        "\\\\server\\share\\other.bin"}) {
                    LicenseRecoverReadOnlyPatchScanner.Reviewed unsafePath =
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                    LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                    invalidPath, originalHash, patchedHash);
                    check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                            root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA,
                            "DS0101", unsafePath).visualStatus()
                            == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "drive-relative or alternate-stream path must be rejected: " + invalidPath);
                    check(LicenseRecoverReadOnlyPatchScanner.scanReviewed(
                            root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA,
                            "DS0101", new LicenseRecoverReadOnlyPatchScanner.Reviewed[]{fixture, unsafePath})
                            .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "unsafe trusted path must not be silently skipped: " + invalidPath);
                }
                // On Unix a path nested beneath a regular file is an I/O
                // error, not a missing artifact. Never silently downgrade it
                // to gray or claim the reviewed patch is valid.
                if (!System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT)
                        .contains("win")) {
                    java.nio.file.Path impossible = artifact.resolve("nested.bin");
                    check(LicenseRecoverReadOnlyFingerprint.compare(
                            impossible.toFile(), "DS0101", "DS0101", originalHash, patchedHash)
                            .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "fingerprint attribute I/O error must be red");
                    LicenseRecoverReadOnlyPatchScanner.Reviewed invalidParent =
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                    LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                    "bin/RegisterMain.bin/nested.bin", originalHash, patchedHash);
                    check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                            root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA,
                            "DS0101", invalidParent)
                            .visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "reviewed target attribute I/O error must be red");
                }
                java.nio.file.Files.delete(artifact);
                check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                        root.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101", fixture)
                        .visualStatus() == LicenseRecoverLicenseState.VisualStatus.UNVERIFIED,
                        "missing target must not be marked as original or patched");
            } finally {
                java.nio.file.Files.deleteIfExists(artifact);
                java.nio.file.Files.deleteIfExists(companion);
                java.nio.file.Files.deleteIfExists(bin);
                java.nio.file.Files.deleteIfExists(root);
            }
        } catch (java.io.IOException ex) {
            throw new AssertionError("reviewed scanner fixture failed", ex);
        }
        // A symlinked ancestor is not caught by checking the runtime root
        // itself. Even a byte-perfect reviewed patch must not be confirmed
        // through an alias that escapes the expected physical directory.
        try {
            java.nio.file.Path sandbox = java.nio.file.Files.createTempDirectory("lr-parent-link-");
            java.nio.file.Path real = sandbox.resolve("real");
            java.nio.file.Path app = real.resolve("app");
            java.nio.file.Path bin = app.resolve("bin");
            java.nio.file.Path artifact = bin.resolve("RegisterMain.bin");
            java.nio.file.Path link = sandbox.resolve("linked-parent");
            try {
                java.nio.file.Files.createDirectories(bin);
                java.nio.file.Files.write(artifact, "reviewed-patch".getBytes("UTF-8"));
                boolean linkSupported = true;
                try {
                    java.nio.file.Files.createSymbolicLink(link, real);
                } catch (UnsupportedOperationException | SecurityException
                        | java.nio.file.FileSystemException unavailable) {
                    // Windows environments without symlink privileges can skip
                    // this OS-specific fixture; Linux CI exercises it.
                    linkSupported = false;
                }
                if (linkSupported) {
                    java.nio.file.Path aliasedRoot = link.resolve("app");
                    check(!java.nio.file.Files.isSymbolicLink(aliasedRoot),
                            "fixture must use a symlinked ancestor, not the root itself");
                    LicenseRecoverReadOnlyPatchScanner.Reviewed reviewed =
                            new LicenseRecoverReadOnlyPatchScanner.Reviewed(
                                    LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, "DS0101",
                                    "bin/RegisterMain.bin",
                                    "bfc8234d0e0f6184640fec12438757ceac504df4ab8b232921b9bb506c981cb1",
                                    "ba15b5958ced9058f5441c1b8929a72905e71c2898b82a9eab307b85f78cab07");
                    check(LicenseRecoverReadOnlyPatchScanner.compareReviewed(
                            aliasedRoot.toFile(), LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA,
                            "DS0101", reviewed).visualStatus()
                            == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                            "symlinked runtime-root ancestor must not confirm a patch");
                }
            } finally {
                java.nio.file.Files.deleteIfExists(link);
                java.nio.file.Files.deleteIfExists(artifact);
                java.nio.file.Files.deleteIfExists(bin);
                java.nio.file.Files.deleteIfExists(app);
                java.nio.file.Files.deleteIfExists(real);
                java.nio.file.Files.deleteIfExists(sandbox);
            }
        } catch (java.io.IOException ex) {
            throw new AssertionError("symlinked ancestor fixture failed", ex);
        }
        LicenseRecoverLicenseState scanFailure = LicenseRecoverLicenseState.scanError("I/O failure");
        check(scanFailure.isScanError(), "scan failures must be counted as inspection errors");
        check(!LicenseRecoverLicenseState.unverified("no reviewed baseline").isScanError(),
                "missing baseline is unverified, not a scan error");
        check(!LicenseRecoverLicenseState.nativeVerification(false, "native invalid").isScanError(),
                "verified invalid authorization is not a scanner failure");
        check(scanFailure.visualStatus() == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR,
                "inspection failure must be red, not invalid white");
        check(!scanFailure.selectedByDefault(), "scan error must not be auto-selected");
        boolean rejected = false;
        try { LicenseRecoverLicenseState.nativeVerification(true, ""); }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "missing evidence must be rejected");
    }
}
