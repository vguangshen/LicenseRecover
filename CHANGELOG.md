## 1.2.91 - 2026-12-18

- 修复 QT30103 已审核启动布局的注册产品规划，按实际首个构造产品 `QT301` 执行一键恢复。
- 只读扫描对该布局明确报告本地记录结果；本机带备份写回和独立新 JVM 校验通过。
- YT00127–29 的本地条件通过，仍需先行云端映射与运行态结果才能确认完整入口。

## 1.2.90 - 2026-12-17

- 审核 PT04 当前 533-class 构建，识别 `PT04` 共享构造产品和新增的严格到期时刻门槛。
- PT0401 当前磁盘入口通过；PT0402、PT0403、PT0405 现有载荷按实际构造产品无法解密，明确保留待核。
- 一键恢复规划对已审核共享构建选用目标配置产品 ID；未知共享构建不再用模块目录名代替构造产品。
- 增加严格期限和未知构建的回归检查，保留跨机器独立读取本地身份与文件的规则。

## 1.2.89 - 2026-12-17

- Java 只读扫描分别保留静态入口、本地记录和启动入口的证据，提前结束的通道显示未执行。
- CLI 与批量扫描详情显示各通道原因，避免把局部观察或本次操作结果当作完整入口结论。
- 增加合成证据测试，确认分层结果不会提升未验证状态。

## 1.2.88 - 2026-12-17

- 批量表将当前网站入口状态与本次操作复核明确分列，避免把写回成功与静态入口结论混为一谈。
- PT 系列未匹配已审核入口锚点时显示“构建变化（入口待核）”，保留实际写回校验结果。
- 更新批量表列名回归测试；当前构建未验证时不会根据共享模板或历史操作自动标记授权可用。

## 1.2.87 - 2026-12-17

- 将 Swing 主窗口改为侧栏导航，保留单个应用、批量管理、备份中心与操作日志。
- 备份中心读取 LicenseRecover/backups 目录中的完整软件副本，可排序、刷新并打开副本。
- 启动后静默检查 GitHub 正式版，在右下角展示版本检查状态和失败重试。
- 发现新版后可从右下角进入现有的更新流程，下载和安装由用户确认。

## 1.2.86 - 2026-12-17

- 主窗口新增整目录备份和打开备份目录入口。可以一次选择多个软件目录，分别保存到 LicenseRecover/backups 下，名称包含原目录名和时间。
- 目录副本逐文件做 SHA-256 校验，失败副本保留为未完成状态或清理，避免误报完成。
- 写前配置备份在界面中明确标注，旧版只读扫描日志不再称为方式三。
- CI 新增完整目录副本的隔离测试。

## 1.2.85 - 2026-12-17

- 批量扫描新增同系列识别列：按注册 JAR/DLL 精确内容分组，并在受限条件下比较 Java class 集，显示匹配站点及依据。
- 加强 Java 与 .NET 授权状态的只读证据边界；批量默认选择仍只针对明确拒绝且无扫描错误的站点。
- 一键恢复及批量恢复完成后重新扫描授权状态，保留原生校验、备份和失败回滚。
- 延续 v1.2.84 的方式三写入入口禁用；`--remove-net` 不执行修改。

## 1.2.84 - 2026-12-10

- 移除新版及旧版 GUI 的独立方式三代码修改入口及批量 Patch 选项；保留只读扫描与备份管理。
- 拒绝过时的 `--remove-net` 写入命令，并停用独立 SafeNetRemoverCLI 入口。
- YX030101 / YX0301 的已审计大写 ITMC.Regedit.dll 启用原有的 `RegeditInfo.UserID = fwq` 持久化修复，限定精确 DLL SHA-256，保留严格授权记录结构验证及失败回滚。
- 新增 YX030101 合成记录回归测试和可诊断的身份修复资格日志。
- CI 固定使用 Ubuntu 24.04，以恢复 MinGW / Mono 构建依赖。

## 1.2.81 - 2026-11-30

- Add a local offline login dialog shown before the GUI starts (`LicenseRecoverLocalLogin`). User name and password are compared case-insensitively; only SHA-256 digests are stored. Cancelling or five failed attempts exits the program. The `--update-only` mode and the CLI entry points are unaffected.

## 1.2.78 - 2026-11-25

- Repair PT0402–PT0405 Java one-click and batch execution when the application's RegisterMain.getRegInfo().getRegStr() is empty or fails: prefer target-plan RegStr, then native RegStr, then the exact PT directory name as a single-token last resort.
- Preserve the proven three-argument target RegisterMain constructor/path, verified prewrite backups, native doRegistry, fresh-JVM checkReInfo/RegStr verification and rollback. Never report a successful Patch from static discovery alone.
- Add synthetic end-to-end PT0402/PT0403/PT0404/PT0405 write-back and fresh verification cases, plus existing-scope precedence, failed-native-read fallback, rollback and preview-only tests. Real installations still require verification.
- Preserve the v1.2.77 behavior of Java Way 3 rather than importing the unrelated removal-of-Way-3 branch.

## 1.2.77 - 2026-11-25

- Restore legacy Java Way 3 target resolution and normal patch behavior from before PR #71, while retaining the essential --dry-run no-write guard. The QT100 one-click repair is independent from Way 3.
- For other QT1001xx applications, use target-owned matching YAML/XML IDs, enumerated module entries and three relevant startup class references to confirm their concrete runtime identity. Preserve native runtime, RegStr and write-back verification gates.
- Share the Java one-click eligibility check across single recovery and batch preflight; test QT100111 positive and missing/mismatched evidence with synthetic files only.

## 1.2.76 - 2026-11-25

- Normalize Java CLI scan/Patch target directories using the common detector (including QT100 standard and nested selections); do not infer executable registration IDs from folder names.
- Fix a critical --remove-net --dry-run preview bug: preview now performs a read-only scan and cannot invoke the write path. Require prepatch backups on direct CLI execution.
- Reject a malformed registration JAR without RegisterMain.class, and clearly label protected bytecode as not yet proven patch-compatible. Add synthetic QT100 routing/no-write regressions.

- Display the application root directory name as an unverified diagnostic fallback for any detected Java application without a confirmed runtime product ID. Single and batch previews use the same formatter; executable registration identities and authorization checks are unchanged.
- Prevent incomplete or changed read-only artifact observations from being promoted to an accepted state by subsequent predicates.
- Add synthetic regression coverage for fallback display, internal-ID precedence, read-only behavior and incomplete artifact evidence.

## 1.2.75 - 2026-11-17

- Extend the existing Java registration recovery pipeline to PT-series applications. Prefer the target-derived product ID; when missing, use a PT[0-9]{4,6} application directory name only as an explicit-recovery fallback, without cross-checking SoftVersionID.
- Reuse target-owned RegisterMain startup ABI and native RegStr preflights. Accept PT module entitlement lists even when they omit the overall SoftVersionID; do not relax the existing non-PT Java RegStr rule or fabricate a missing RegStr.
- Force prepatch backups for PT fallback, retain fresh-JVM post-write verification and rollback, and keep passive/batch scanning read-only.
- Allow an optional local Virbox keystream next to the executable/JAR without adding third-party binary data in this change. Cover PT fallback, missing ABI and non-PT behavior with regression tests.
- CI compilation and Windows integration suites passed; actual PT0405 authorization write-back and service startup require user-server testing.

## 1.2.74 - 2026-11-08

- Use one green status, `VERIFIED_USABLE` (授权可用), for audited entry acceptance, verified native activation, confirmed Patch and passing audited local checks. Historical positive labels map to this status. Show an audited absence of a local record in white. A machine mismatch can accompany a green result only when all other applicable local checks pass. The underlying evidence records the mismatch and the scope of each finding.
- Bind .NET parent-product/mode evidence to exact reviewed consumer/dependency/database/current-mode tuples. Track database and companion presence, hashes and identities through the final recheck; unknown data never implies an empty parent chain. Relation evidence cannot change authorization acceptance or Patch provenance.
- Validate all fourteen canonical modern .NET record properties before evaluating local conditions. Reject malformed unused properties and unreviewed names; retain zero lowercase date defaults but withhold acceptance for nonzero lazy-getter overrides until their legacy local-epoch conversion is proved.
- Correct the v1.2.73 YS01 audit scope: lazy construction in a business fallback does not exclude the compatibility module's native initialization/JIT lookup. Retain satisfied modern local conditions, withdraw whole-entry acceptance, and keep native/Patch provenance unverified.

- Include the website-referenced compatibility DLL in complete YS01 audit bindings. Missing or replaced dependencies revoke the positive binding; shared predicate success cannot substitute for the reviewed website dependency set.
- Reuse the modern local engine for the reviewed YX0301 build, with exact product and seven-component evidence. Its network-first dispatch and database-backed mode/parent-product mapping remain local-only diagnostics, never whole-entry acceptance.
- Expose concrete gaps for every exact local-only fingerprint match, including protected native initialization and database mappings, even when the current local record does not pass.
- Continue static reconstruction of both protected native images and bridge context. Reading the decrypted constructor or a default callback is insufficient to prove the actual native callback path; preserve the existing scoped YX0302 result.
- Add exact current Java resource/build variants and code-derived constructor/scope selection for all nine previously unassessed samples. Prove local-first registration/product gates with the shared local predicate instead of requiring whole-site startup health only for these builds. Retain first-constructor uncertainty, mapped YT product rules, strict instant expiry and the generic YT branch's required absence of earlier PaaS configuration; other paths remain scoped diagnostics.
- Validate the complete canonical Java registration bean before local acceptance, including unused quota/date/boolean properties. Reject unreviewed fields, aliases and type coercions so malformed records cannot pass merely because the unlimited-counter branch skips a getter.
- Resolve the conditional x64 JIT function-pointer installation and its FOAP filter statically; independently match all 323 outer FOAP record plaintexts against the existing reconstruction. Inner VM callbacks, runtime layout/method transformations and other architectures/payloads remain unaudited; no target code was executed and no global authorization verdict was inferred.
- Evaluate modern local record facts independently of dispatch priority, retaining global uncertainty for network/HASP-first modes. Recover reviewed fixed-record field diagnostics for the compatibility builds, with explicit native/JIT and writeback gaps, and distinguish record absence, machine mismatch and malformed conversion data.

## 1.2.73 - 2026-11-07

- Evaluate audited modern local records in dual-registration builds before compatibility diagnostics. Reuse the shared product/machine/date/unlimited-counter/current-mode predicate for the reviewed YS01 website; preserve both scoped findings when no path proves acceptance.
- Bind YX0302 modern local diagnostics to exact reviewed components. Downgrade positive local conditions to scoped evidence while its website's protected result constructor remains unaudited; do not infer whole-entry acceptance or native/Patch provenance.
- Report immutable fingerprint coverage, exact audit scope, required absence, missing and changed components in JSON and GUI reasons. Recheck all protocol dependencies and the root record after the final artifact pass.
- Recognize a modern YS01 record candidate in legacy-only diagnostics without mislabelling it as a damaged legacy record. Format recognition alone never establishes activation.

## 1.2.72 - 2026-11-03

- Restore the user's shared green presentation for audited entry acceptance, retaining distinct native/Patch facts and explicit labels. Add a visible code-evidence column beside license status.
- Scan reviewed code profiles from application roots, including Java class files, JARs, .NET DLLs and fixed startup bindings. Group alternatives by build and patch recipe instead of conflating every product-mode record into one required set; retain two-pass identity and complete-set checks.
- Report component reference matches, audited static gate bypass and exact CIL replacement candidates independently. Preserve missing Patch-baseline reasons even when the authorization entry passes; bind component receipts back to the final artifact observation.
- The real original/Patch pair catalog remains empty. The user confirmed DS0101/DS0105 have not used method three; their successful local authorization checks do not establish code Patch provenance.

## 1.2.71 - 2026-11-03

- Preserve evidence categories: native-valid dark green, confirmed Patch light green, scoped entry acceptance blue, native-invalid white, entry rejection amber, unverified gray and scan error red. Keep the remote WMIC process-failure guard and its regression coverage.

### Two shared read-only runtime pipelines
- Route discovery through one Java scanner and one .NET scanner. Centralize .NET protocol families and audited component/parameter bindings; do not select authorization by directory names or product prefixes.
- Reuse the same modern local JSON/DES predicate for DS0101 and DS0105. Unknown CLI interfaces can identify family candidates without certifying method bodies, license acceptance or Patch provenance.
- Revoke local observations and protocol audit flags when current configuration/components change; recheck Java expiry after final hashing and select all complete builds sharing an entry anchor.
- Bound PE metadata signature expansion and pre-scan discovery inputs. Exercise the shared scanners against source classes and both final ZIP runtimes, including every newly compiled internal class.

### Scoped .NET machine and registration-source evidence
- Read the audited physical 32-bit YunClient source twice without loading target assemblies, importing registration or reading CRM credentials; retain source presence separately from authorization acceptance.
- Add a bounded independent WMIC text/environment reader for the reviewed machine-override branch. A WMI CPU row cannot substitute for this protocol; unknown encoding, resolution and command context stay unverified.
- Clarify local-record identity mismatch versus the IIS runtime context and other accepting paths; retain native/global uncertainty and remove implementation identifiers from user-facing reasons.
- Cover registry framing/type/privacy/change boundaries and override acceptance/fallback/product/counter checks. The user corrected the second reported application to DS0105; both DS0101 and DS0105 pass the shared audited local predicate on fresh copies.

## 1.2.70 - 2026-11-02

### Audited local conditions and concrete diagnostics
- Add the user-provided fresh inactive YT00123 installation as an independent read-only baseline. Select all reviewed builds sharing an anchor, retain detailed inapplicability reasons, and report missing effective local records without inventing a native-invalid or trusted-Patch verdict.
- Extend Java coverage to nine J1 local-first applications and the XMT any-product-mode entry, using independent current-machine identity, expiry, unlimited counters and actual product selection, bound to exact audited code and startup inputs.
- Add local-condition evidence independently of the overall authorization verdict: missing record, machine mismatch, expired, quota exhausted, product mismatch, unsupported protocol and unavailable machine identity. Never treat a local failure as proof that network/HASP fallback rejects.
- Add a separate complete-entry rejection result for the narrowly audited DS28 product rejection branch; it does not fabricate a target-native verification result.
- Audit the remaining .NET legacy/dual-registration variants, expose specific local findings, and show wrapped reasons directly in the GUI. Increase the bounded per-directory budget to 30 seconds for complete double hashing.
- Validate source behavior, every shipped class and both final ZIP runtimes. The local 26-copy oracle plus the fresh YT00123 baseline cover 27 applications: 18 accepted entries and 9 scoped diagnostics, with no claim of original/Patch provenance.

## 1.2.69 - 2026-10-30

### Current authorization conditions
- Add an independent acceptance dimension. Audited current authorization conditions, native-valid evidence and confirmed-Patch evidence share a green color while retaining distinct labels and sources.
- Add a positive-only .NET local predicate bound to exact website/registration/dependency builds, machine identity, current mode, expiry and unlimited counters. Unknown, finite-counter and unsupported override/network/HASP cases stay unverified.
- Add a Java DS24 static gate proof bound to complete class/JAR and startup/interceptor configuration sets. It proves installed authorization-gate semantics, not original/Patch provenance.
- Move authorization status and full diagnostic reasons next to the application column; accepted targets are deselected by default.

### Validation and audit incident
- Test both final ZIP runtimes, independent positive/unknown/damage/change boundaries, and all 26 sample-input copies with an explicit per-application oracle.
- An auxiliary audit script accidentally overwrote DS2406 WEB-INF/web.xml with a receipt. It was disclosed and restored byte-for-byte, including the original modification timestamp, from the independently hashed pre-audit copy. The script is disabled and private-output boundaries were added. The production scanners do not use that script.

## 1.2.68 - 2026-10-30

### Read-only evidence and safety
- Add current-file SHA-256 and Java/class / .NET PE/CLI metadata evidence, explicit safety scopes, and per-result unverified reasons in GUI and JSONL scans.
- Use a static-only Java plan for batch scans and passive previews; prevent the legacy RegStr fallback from initializing target classes during discovery. A synthetic side-effect fixture and positive control cover this boundary.
- Document 16 Java and 10 .NET real-application audits. Observed unsafe-component hashes only explain why native verification is rejected; they do not establish original/Patch provenance or license validity.

### Distribution verification
- Package every freshly compiled main/nested class automatically and verify each class against its SHA-256 inventory.
- Exercise both final portable and update ZIP runtimes, including 26 independent real sample-input copies locally. No native-valid, native-invalid, or confirmed-Patch result is claimed for those samples.

### Limits
- The production reviewed original/Patch registry remains empty. Existing native checks have write/network/HASP paths; the restricted Java-copy experiment produced no usable native verdict. Gray means unverified, not unlicensed.

## 1.2.58 - 2026-10-17

### Reliability
- Short-circuit DS01xx detection before parsing modern .NET assemblies, avoiding expensive work on the Swing event thread.
- Show DS01xx unsupported native write-back state before entering the one-click execution state.
- Bound native helper execution to 180 seconds, drain output concurrently and return [NATIVE_TIMEOUT] when stuck.
- Add Java smoke tests for the timeout, legacy detection and GUI preflight.

### Scope
- This release makes diagnosis and execution more reliable. It does not bypass license checks or add legacy .NET automatic authorization.
- Read-only DS0101.zip validation confirms SoftVersionID=DS0101 and both uppercase/lowercase registration DLLs; Windows/IIS end-to-end validation remains outstanding.

## 1.2.57 - 2026-10-17

### Fixed
- Hardened self-update with a journal of newly created files/directories, rollback of overwritten files, post-rollback content verification, and retained recovery backups if restoration fails.
- Updated installer failure-injection regression exercises a partial copy and checks original version/runtime, user files, and removal of new entries.
- Removed the optional existing-code import UI and dedicated coordinator in the preceding verified mainline change; one-click and batch recovery paths remain.

### Refactored
- Retired six version-specific one-off migration scripts, a dead legacy GUI product-family stub, and the unused backup-cleanup GUI injection layer. The active backup scan/execute API remains.
- Unified strict directory recognition between AppDetector and the one-click coordinator while preserving structural-ancestor search behavior.
- Unified GUI and one-click persistent logging under a shared synchronized writer.
- Added stable component identifiers for the recommended-operation card, application directory and runtime log panel, with legacy title lookup kept as fallback.
- Reused the same obsolete-entrypoint cleanup routine in the launcher and updater.
- Refreshed the simplified README.txt and bumped stable version metadata.

### Verification
- Java 8 source compilation and smoke tests, synthetic update failure injection, backup cleanup self-test, Windows .NET integration workflows, native launcher packaging and SHA-256 distribution checks.
- Real vendor-licensed write-back or production IIS sample behavior is not newly claimed as verified by this refactor.

## 1.2.56 - 2026-10-16

### Fixed
- DS0101 / DS01xx legacy .NET one-click failures now report `[DOTNET_LEGACY]` instead of `UNKNOWN`.
- Do not claim that DS01xx has only the lowercase DLL when `ITMC.Regedit.dll` is also present; protocol classification remains based on actual target generation.
- Recommended batch recovery no longer treats mere network isolation (`--block-net`) as successful authorization restoration for legacy .NET applications. Legacy targets are flagged as not eligible for automatic write-back, without modifying files.
- Legacy scan and GUI preflight explicitly show that automatic write-back is unsupported; existing explicit advanced operations remain unchanged.

### Regression
- Synthetic DS0101 with both registration assemblies: legacy classification, named failure stage, unchanged config and DLL directory, and failed batch result.
- Real DS0101 sample examined out of tree (not committed); no Windows/IIS native registration success has been claimed. Vendor-provided valid authorization and Windows runtime validation are still required to enable legacy automatic write-back.

## 1.2.55 - 2026-10-03

### Added
- DS2406 request-only 流程新增第二阶段“已有注册码导入”：申请号生成后保留在主界面，用户可复制；已有注册码必须由用户通过合法授权渠道取得并手动粘贴。
- 新增 `applyExistingJavaAuthorization(...)`：只调用目标 `RegisterMain.doRegistry(requestCode, authorizationCode)`，不会生成注册码。
- 导入成功后在新的 JVM 中重跑目标启动构造器、`checkReInfo()` 与 `getRegInfo()`；持久化 RegStr 必须包含当前 `SoftVersionID=DS2406` 才算成功。
- 导入失败或 fresh verify 不通过时自动恢复写入前 Java 授权文件状态；原先不存在的根 `config.xml` 会被删除，原有文件按快照恢复。

### Changed
- Java request-only 成功弹窗会把申请号自动填入主界面“申请号”栏，并聚焦“已有注册码”输入框。
- 主界面新增“复制申请号”和“导入已有注册码并验证”；导入成功单独显示 `PASS: doRegistry() + fresh checkReInfo()/getRegInfo()`。
- `doRegistry` 反射调用抽成可回归的 `invokeExistingAuthorization()`，目标返回 `false` 时保持 fail-closed。

### Verification
- 本地使用完整 DS2406 + 真实 `ITMCReg-1.0.2.jar`：`newRegistry()` 正常生成申请号；明显无效测试注册码被目标 `doRegistry()` 拒绝，且根 `config.xml` 仍不存在。
- 本地 Java 8 兼容 harness 验证：粘贴值仅去除传输空白、申请号/注册码原样传给目标、RegStr 必须包含 DS2406、失败回滚会删除新建文件并恢复旧文件。
- CI 增加两阶段导入、native doRegistry、fresh mode verify 与 rollback 源码防回退检查。

## 1.2.54 - 2026-10-03

### Fixed
- 根据完整 DS2406 真实目录和 `ITMCReg-1.0.2.jar` 本地执行结果，修正 v1.2.53 对“未初始化本地授权”的过度阻止：根 `config.xml` 不存在并不妨碍目标 `RegisterMain.newRegistry()` 生成本机申请号。
- DS24 / DS2406 干净安装现在增加 **request-only** 状态：当父产品、当前模式、目标字节码、运行注册ID和目标注册 JAR 均已证明，但根 `config.xml` 尚不存在时，允许调用目标自己的 `newRegistry()`。
- request-only 流程只返回申请号，明确不生成注册码、不调用 `doRegistry()`、不创建/修改 `config.xml`，也不宣称 `checkReInfo()` 已通过。
- GUI 将 request-only 结果显示为“已生成本地注册申请号 / 未写入授权”，并展示申请号；批量模式将其标记为“申请号已生成 / 未写入”，不会误报为 RegisterMain 校验通过。

### Verification
- 使用用户提供的完整 DS2406 包直接运行真实 `new RegisterMain("DS24", root).newRegistry()`：成功返回申请号。
- 本地在调用前后检查根 `config.xml` 均不存在，确认目标 `newRegistry()` 为零写入申请号流程。
- 新增 `nativeRequestReady`、`invokeNativeRequest()`、request-only Result/UI/批量回归和 CI 防回退检查。
- 仍保持 fail-closed：模式 ID 不会被合成为 RegStr；没有合法注册码时不会执行授权写回。

## 1.2.53 - 2026-10-03

### Fixed
- 根据完整 DS2406 部署目录确认：根 `config.xml` 在干净安装状态下可以不存在，不能把“文件缺失”误报为路径错误或未知异常。
- DS24/DS2406 计划现在区分三种只读状态：`UNINITIALIZED_LOCAL_LICENSE`、`CONFIG_PRESENT_NO_REGSTR`、`REGSTR_AVAILABLE`。
- 当目标目录已经证明 `DS24 -> DS2406`，但根 `config.xml` 尚未生成时，GUI 明确显示“未初始化本地授权状态”，并提示先通过目标原生注册流程导入已有合法授权后重新检测。
- 当根 `config.xml` 已存在但仍读不到 RegStr 时，单独提示“现有本地授权可能不完整或不可读”，不再与干净安装混为一类。
- Java 计划前置阻止现在带 `[JAVA_PLAN]` 阶段标记，一键失败弹窗不再显示 `UNKNOWN`。

### Verification
- 使用用户提供的完整 DS2406 目录（6301 个文件）核对：唯一业务配置为 `data/config.xml`，根目录初始不存在 `config.xml` / `Register.xml`。
- 本地 Java 8 兼容 lifecycle harness 9/9 通过：DS24 父产品、DS2406 当前模式、目标字节码证据、未初始化/配置存在无 RegStr/RegStr 可用三态和 `JAVA_PLAN` 错误分类均通过。
- 保持 v1.2.52 的 fail-closed 约束：不会把模式 ID 合成为新的 RegStr，也不会在缺少现有授权证据时继续自动写入。

## 1.2.52 - 2026-10-03

### Fixed
- 修复 DS2406 真实部署中 `data/config.xml` 采用父产品 `SoftVersionID=DS24`、并通过多个 `<System id="DS24xx">` 枚举具体模式时，工具没有区分“父产品/当前模式证据”和“已有 RegStr”的问题。
- 新增 DS24 具体模式诊断链：要求 `systemConfig.yml` 当前 `VersionID`、`data/config.xml` 的 DS24 家族枚举、`IXmlUtil -> IStatic._SYS_CODE` 与 `SystemSetListener -> RegStr.contains(...)` 同时一致，才确认当前具体模式。
- 该证据仅用于诊断和执行资格判断；不会把 `DS2406` 模式 ID 自动当成已有 `RegStr`。没有现有授权 RegStr 时改为明确 BLOCKED，避免旧版“READY 后 PROBE 为空”的假阳性。
- Java target-native `probe` 新增 `PROBE_CALL` / `PROBE_EVIDENCE`，当 `getRegInfo().getRegStr()` 为空时输出 `RESULT: NO_REGSTR`，不再用通用 `RESULT: OK` 混淆“调用成功”和“授权证据存在”。

### Verification
- 使用真实 DS2406 恢复字节码验证 `systemConfig.yml -> IXmlUtil -> IStatic._SYS_CODE -> SystemSetListener -> RegStr.contains` 启动链。
- 新增 DS24 父产品 + DS2406 子模式正向回归，以及 VersionID 不匹配、运行产品不匹配、家族枚举缺失时的 fail-closed 回归。
- CI 增加 DS24 模式证据不得升级为合成 RegStr、空 RegStr probe 必须显式标记的源码防回退检查。

## 1.2.51 - 2026-09-14

### Fixed
- 修复 YX030308 / YX0303xx 真实站点“LicenseRecover 显示 OK，但 ASP.NET 页面仍要求使用申请/本地注册”的假阳性。
- 根因是目标 `Web.config productName=YX03` 只是宽泛应用组，而受保护 `ITMC.Web.dll` 的真实注册运行族为 `YX0303`；旧版用 `YX03` 写入和自验，真实站点却用 `YX0303` 解密。
- 现代 `YXdddddd` 模式现在优先采用目标 `ITMC.Web.dll` 证明的 `YXdddd` 运行族，同时保留 `YX0102 -> YS01` 等直接产品语义与 `YX030107 -> YX0302` 等目标程序集例外。

### Verification
- 使用用户提供的 YX030308 核心组件和 FOAP/VBPD MethodBody 恢复数据核对 `PubBase.ProName`、注册页 `RegeditMain` 构造链、`CheckReg` 及 `ITMC.Regedit.dll` 本地密钥派生。
- 修复后对真实 DLL 的正式构建检测结果为 `SoftVersionID=YX030308`, `Product=YX0303`，且 RegStr 含当前 `YX030308` 模式。
- 新增 YX030308 宽泛 `Web.config=YX03`、YX030107/YX0302 以及 YX0102/YS01 正反回归。

## 1.2.50 - 2026-09-13

### Fixed
- 修复 `BKSM4` 在旧版中“扫描/恢复显示成功，但 Tomcat 启动仍因注册信息不匹配失败”的问题。
- 根因是目标 `Global.<clinit>` 中先构造了一条未加入 `registerProductBeans` 的陈旧 `QT04 / QT0435 / BKSM4` Bean，随后才加入真实的 `PT02 / QT0445 / BKSM4` Bean；旧解析器在 `setProductNums` 后过早返回了陈旧映射。
- `Global.registerProductBeans` 解析现在要求同一 Bean 的 `productMain/productMainNum/productNums` 被目标字节码实际执行 `registerProductBeans.add(bean)` 后才接受，不再把仅赋值但未提交的临时 Bean 当作可执行注册数据。
- 不为 BKSM4 硬编码 `PT02` 白名单；运行产品和 RegStr 继续来自目标目录自身字节码证据，并保持 fail-closed。

### Real-sample verification
- 使用用户提供的真实 `BKSM4.zip` 恢复并核对目标 `Global.class`，确认 Tomcat 实际注册映射为 `AppMode=BKSM4`, `RuntimeProductID=PT02`, `RegStr=QT0445`。
- 本地将修复后的解析器接入完整 `LicenseRecoverModernGUIJavaPlan.inspect`，真实样本得到 `AuthorizationFamily=PT02`, `RuntimeProductID=PT02`, `RegStr=QT0445`, `automaticRecoveryReady=true`。
- 新增正向回归：忽略未提交的 `QT04/QT0435/BKSM4` Bean，选择实际 add 的 `PT02/QT0445/BKSM4` Bean。
- 新增反向回归：若匹配 BKSM4 的 Bean 从未加入 `registerProductBeans`，解析必须返回空并保持 fail-closed。
- 完整 Verify source、Java 8 回归、DS50109/YX030506 回归、备份安全检查、原生 EXE 构建和发行包组装全部通过后发布。

## 1.2.49 - 2026-09-13

### Fixed
- 修复另一种真实部署的 `DS50109` 结构仍可能显示“待确认”的问题：根 `systemConfig.yml` 的应用模式为 `DS50109`，而 `WEB-INF/classes/config.xml` 的 RegisterMain 产品实际为 `DS501`。
- 将 DS501 的应用模式、授权族/运行产品与 RegStr 分离：应用模式保持 `DS50109`，目标原生注册链使用 `DS501`，RegStr 必须包含具体模式 `DS50109`。
- 保持 fail-closed：只有目标 `SystemInfo`、`RegisterContant`、`RegisterListener`、`RegisterService` 与 `RegisterController` 同时证明该关系时才允许自动恢复。

### Verification
- 使用用户提供的真实精简 DS50109 服务器样本核对 classes/config 与目标 class 调用链。
- 新增部署版回归：`AuthorizationFamily=DS501`, `RuntimeProductID=DS501`, `RegStr=DS50109`, `automaticRecoveryReady=true`。
- 删除目标本地 `DS501 -> doRegistry` 证据后，同一夹具必须回到 BLOCKED，避免按版本前缀猜测。
- 完整 Verify source、Java 8 回归、备份安全检查与原生 EXE 打包通过后发布。

## 1.2.47 - 2026-09-13

### Fixed
- 使用用户提供的真实 `DS50109(3).zip` 与 `YX030506.zip` 在本地直接运行正式构建逻辑，二者均可得到 `automaticRecoveryReady=true`；因此截图中“v1.2.46 但运行校验ID仍为空”被确认不是样本识别规则本身，而是安装目录可能出现 `VERSION.txt` 已更新、运行 Overlay 仍旧的组件不一致状态。
- 新增 `LicenseRecoverRuntime.jar` 作为过渡安全运行层，Windows 原生入口、兼容 BAT 与所有二级 JVM 均优先加载它，`LicenseRecoverOverlay.jar` 保持兼容回退。
- 从本版本开始，自更新安装完成前逐字节核对 Runtime/Overlay/Core/GUI/EXE 五个关键运行文件，并将 `VERSION.txt` 改为最后写入；关键文件不一致则回滚而不是留下“假升级”状态。

### Real-sample verification
- `DS50109(3).zip`: `AuthorizationFamily=DS501`, `RuntimeProductID=DS50109`, `RegStr=DS50109`, `READY`。
- `YX030506.zip`: `AuthorizationFamily=YX0305`, `RuntimeProductID=YX030506`, `RegStr=QT100101,QT100102`, `READY`，注册基目录为 `WEB-INF/classes (ProjectSourcesPath)`。
- 额外模拟 v1.2.46 旧更新器 + 陈旧 Overlay 的升级路径：旧更新器能够新增新的 Runtime jar；升级后两份真实样本仍均为 `READY`。

## 1.2.45 - 2026-09-13

### Fixed
- 修复 DS50109 / YX030506 在 v1.2.44 批量扫描中再次显示“待确认”的回归。
- classes/config.xml 只有在 SoftVersionID 与当前应用一致、并枚举当前模式及至少一个同族 sibling System id 时，才可确认 DS501 / YX0305 family。
- family 与 runtime ID 继续分离；DS501/YX0305 仍必须由目标启动/注册链证明具体运行 ID，保持 fail-closed。
- 保持 v1.2.44 的 YX030506 ProjectSourcesPath -> WEB-INF/classes 与 fresh-JVM 原生校验门禁。

### Regression
- DS50109 / YX030506 测试夹具改为真实 classes/config System 枚举，不再依赖人工独立 family token。

## 1.2.44 - 2026-09-11

- Fix YX030506-style `ProjectSourcesPath.projectPath("/")` startup chains by proving and selecting `WEB-INF/classes` as the explicit target-native RegisterMain base.
- Keep fresh-JVM verification mandatory; no successful status is emitted until target `checkReInfo`/`RegStr` validation passes.
- Correct the batch-plan configuration target display for this classpath-root generation.

## [1.2.43] - 2026-09-11

### Changed
- 将“批量删除备份”从批量页单独的“备份整理”行移动到“操作”单选组，与“一键恢复授权（推荐）”和“方式三”并列。
- 保留最近 N 份设置合并到现有“选项”行；选中备份清理时自动禁用无关的一键恢复/方式三选项，并将执行按钮改为“批量删除备份”。
- 备份清理不再要求先完成应用扫描，直接基于所选父目录执行受管理备份扫描、统计确认与安全删除。

## [1.2.42] - 2026-09-11

### Added
- “批量应用”页新增安全的批量备份清理：按所选父目录递归扫描，仅匹配 LicenseRecover 管理的 prewrite / prepatch / preoneclick 与已知旧版时间戳备份。
- 默认按每个原文件保留最近 3 份，可配置为 0-50；删除前预览数量和预计释放空间并要求二次确认。
- 扫描/删除拒绝符号链接，删除前重新校验根目录边界与受管理文件名；普通 .bak 和无关时间戳备份保持不变。

### Regression
- 新增 backup-cleanup self-test，覆盖跨代命名归组、保留策略、实际删除及无关文件保护。

## [1.2.41] - 2026-09-11

### Changed
- Java 一键恢复重构为 target-native 运行链：按目标应用自身启动字节码证明的 `RegisterMain` 构造器、路径语义和 RegStr 消费方式执行，不再把所有 Java 产品当成同一注册布局。
- 目标 `WEB-INF/classes` / `WEB-INF/lib` 改由隔离 child-first loader 加载；Virbox 注册类仅在 helper 内存中恢复，并保留原始注册 JAR CodeSource。
- 授权族、具体 Runtime ProductID 与目标启动所需 RegStr token 分离，支持 `SoftVersionID != RegStr token` 以及 Fastjson `regStr` 消费等真实变体。

### Verification
- Java `doRegistry()` 成功不再直接视为最终成功。写入后必须启动全新 JVM，按目标启动 profile 重新创建 `RegisterMain` 并完成目标校验。
- 只有 fresh-JVM 验证确认注册状态、持久化 RegStr 包含全部目标证明 token、且非空 ProName 与 Runtime ProductID 一致后才显示最终 `OK`；失败时保持非 OK 并回滚注册文件快照。

### Regression
- 回归矩阵覆盖 DS50109、DS2406、QT30103、DS2802、DS3110、YT00138、YT00129、QT40101、QT100101、YX030506、XMT0102、XMT0103 以及未知布局 fail-closed。
- 增加源码门禁，禁止 GUI 在 fresh-JVM 验证前返回最终成功，并禁止 JavaHost 在 `checkReInfo` / RegStr / ProName 验证之前输出最终 `RESULT: OK`。

## [1.2.40] - 2026-09-10

### Fixed
- .NET 双注册组件部署改为 `ITMC.Regedit.dll` 现代链优先，`itmcRegedit.dll` 仅作为兼容回退，与目标 Web 运行时顺序保持一致。
- Java 协调器、ASP.NET Host 与 Bridge 预加载统一采用同一选择顺序。
- 大写现代链完成 `DoRegistry + CheckReInfo` 后重新读取站点根 `config.xml`；实际持久化 `RegStr` 必须包含当前 `SoftVersionID`，否则以 `[MODE_VERIFY]` 失败。

### Regression
- Java smoke test 覆盖双 DLL uppercase-first、lowercase-only fallback，以及站点根现代授权的持久化 RegStr 读取。

## [1.2.39] - 2026-09-10

### Fixed

- 修复 .NET 本地注册能够成功创建/写入授权数据，但当前站点 `SoftVersionID` 未必进入最终 `RegStr`，导致应用启动后仍显示“系统不支持任何模式”的问题。现在只从目标站点自己的 `config.xml` / `bin/config.xml` 读取当前 `SoftVersionID`，验证它与检测结果一致后，将其作为 `RegStr` 首个主模式。
- 不再让已有本地 RegStr 或 `ITMC.Web.dll` 字符串扫描结果覆盖当前系统版本；两者改为兼容模式来源，与当前 `SoftVersionID` 去重合并。仍不使用目录名、全局默认列表或跨项目推断作为执行证据。
- `.NET` CLI `gencode` 改为与 GUI 一键恢复共用 `detectDotNetRegStr()`，避免不同入口生成不同的模式集合。
- 生成前新增当前 `SoftVersionID` 必须存在于最终 `RegStr` 的硬性检查；若缺失则以 `[MODE]` 失败，不再继续进入目标 `gencode / DoRegistry / CheckReInfo`。

### Regression

- 新增 YX030308 风格回归夹具：目标 `ITMC.Web.dll` 只包含 `YX030301`、`YX030321` 兼容模式而故意不包含当前 `YX030308`，测试要求最终 RegStr 精确为 `YX030308,YX030301,YX030321`。
- CI 增加统一 RegStr 解析器、当前版本包含检查和目标 DLL 兼容模式合并的源码门禁。

## [1.2.38] - 2026-09-10

### Fixed

- 根据重新恢复的大写 `ITMC.Regedit.dll` 结构，修复仅大写注册组件的 .NET 应用仍沿用旧 Modern helper 独立运行环境的问题。大写组件会直接通过 `AppDomain.CurrentDomain.BaseDirectory` 访问站点根 `config.xml` / `Register.xml`，并使用 `NewRegistry()`、`DoRegistry(string,string)`、`CheckReInfo(ref RegeditInfo)`、`RegID/getRegNo()` 等自己的 API 表面，不能按小写组件的路径假设处理。
- `.NET` 选择优先级保持不变：存在小写 `itmcRegedit.dll` 时继续小写优先；仅小写不存在时才选择大写 `ITMC.Regedit.dll`。不同点是大写链现在也由 `LicenseRecover.NET.AspNetHost.exe` 建立真实 ASP.NET Hosted AppDomain，再在站点域内派发 `LicenseRecover.NET.Modern.exe`。
- 大写链执行时强制 `HostingEnvironment.ApplicationPhysicalPath`、`HttpRuntime.AppDomainAppPath`、`AppDomain.BaseDirectory` 都指向网站根目录，同时从目标 `bin` 解析 `ITMC.Regedit.dll`；不再让大写组件把 `bin` 当成应用根目录。
- PRE-BLOCK FIRST、失败回滚、默认 Service 本地不可达端点重写、写后再次确认联网阻断以及“不修改目标注册 DLL”均保持不变。

### Regression

- 新增 Windows/.NET Framework 大写专用集成测试，构造仅含 `ITMC.Regedit.dll` 的 YX030308 风格站点，按恢复后的大写 API 表面实际执行 `gencode -> DoRegistry -> CheckReInfo`。
- 集成测试要求大写 helper 明确在真实 Hosted AppDomain 内运行，`BaseDirectory` 必须是站点根，禁止读取 `bin\config.xml`；并验证 RegID/request-code、DoRegistry、`CheckReInfo(ref RegeditInfo)` 和临时 Bridge 清理。该链已在 Windows runner 上完整通过。

## [1.2.37] - 2026-09-09

### Fixed

- 根据真实 YX030101 在 v1.2.36 的 Windows/.NET Framework 失败日志，确认人工 `AppDomain + SimpleWorkerRequest` 即使预置 `.appDomain/.appPath/.appVPath`，`HttpServerUtility.MapPath("~/Register.xml")` 仍会在 `FileIOPermission/PathDiscovery` 处拿到空物理路径；失败仍发生在 LicenseRecover 宿主层，目标 `itmcRegedit.dll` 尚未执行。
- 小写 `itmcRegedit.dll` 链改为由 `System.Web.Hosting.ApplicationManager` 创建真实 ASP.NET `HostingEnvironment`。Host 临时将受校验的 `LicenseRecover.NET.AspNetBridge.dll` 放入目标 `bin`，由 ASP.NET 自己创建站点 AppDomain，再在该域中执行 `MapPath -> getRegNo -> ParseArgs -> RunDirect`。
- Bridge 进入目标组件前强制核对 `HostingEnvironment.ApplicationPhysicalPath`、`HttpRuntime.AppDomainAppPath`、`~/Register.xml` 与 `~/config.xml` 必须全部指向目标站点；随后仍使用目标小写 DLL 自己的申请号、`DoRegistry()` 与 `CheckReInfo()`，不修改目标 DLL。
- Host 结束后关闭对应临时 HostingEnvironment 并删除临时 Bridge；若目标 `bin` 已存在同名但不同哈希文件则 fail-closed，绝不覆盖。

### Regression

- 新增真实 Windows Server / .NET Framework 集成测试，使用 YX030101 风格 `web.config`（.NET 4.5、`identity impersonate=true`）、目标 `bin`、小写 `itmcRegedit.RegeditMain.getRegNo()` 和 `~/Register.xml` / `~/config.xml`。
- Windows 集成测试已实际通过：`HostingEnvironment` 物理根、`HttpRuntime` 应用根、两项 MapPath、16 位 request-code probe 和 `RunDirect/hosted-AppDomain` 全部成功；v1.2.36 的 `FileIOPermission/PathDiscovery` 异常已在旧宿主回归中先复现后消除。

## [1.2.35] - 2026-09-09

### Fixed

- 继续修复真实 YX030101 小写 `itmcRegedit.dll` 链在 v1.2.34 中仍停留于 `GENCODE / TargetInvocationException`：目标 `getRegNo()` 首先依赖 `HttpContext.Current.Server.MapPath("~/Register.xml")`，旧三参数 `SimpleWorkerRequest` 在手工目标 AppDomain 中仍可能无法提供可用的站点物理路径映射。
- ASP.NET Host 改为在全新的目标 AppDomain 中使用显式虚拟根 `/` + 目标物理根的五参数 `SimpleWorkerRequest`，并在调用目标注册组件前强制校验 `~/Register.xml` 与 `~/config.xml` 必须精确映射到目标网站根目录。
- `gencode` 无显式申请号时新增只读 request-code probe：直接调用 helper 的 `AppReflection.GetRegNo()` 并递归拆开 `TargetInvocationException` / `TypeInitializationException`。若目标组件仍失败，日志会给出真实内部异常，不再只显示“调用的目标发生了异常”。
- 正常 `gencode -> doreg -> verify` 算法不变；不修改目标 DLL，大写 `ITMC.Regedit.dll` 回退链保持不变。

### Regression

- 二进制产物检查只验证稳定的 Host 运行时标志；`ParseArgs/RunDirect`、MapPath 自检与 request-code probe 改由源码级断言验证，避免 UTF-16 metadata 偏移变化造成二进制字符串误报。

## [1.2.34] - 2026-09-09

### Fixed

- 修复 v1.2.33 虽已从目标 `bin` 加载小写 `itmcRegedit.dll`，但目标组件仍在 LicenseRecover 自身 AppDomain 中执行，导致 `BaseDirectory` / `ConfigurationFile` 与真实站点环境不一致并在 `GENCODE` 抛出 `TargetInvocationException`。
- 小写注册链改为目标 AppDomain：`ApplicationBase=站点根目录`、`PrivateBinPath=bin`、`ConfigurationFile=目标 web.config`，并在该目标域内重新建立 `HttpContext`、预加载目标 `itmcRegedit.dll`、调用 helper `ParseArgs -> RunDirect`。
- 不复制、不修改目标 DLL，不改变申请号、离线授权码、`DoRegistry()`、`CheckReInfo()` 算法；大写 `ITMC.Regedit.dll` 回退链保持不变。

## [1.2.32] - 2026-09-09

### Fixed

- 修复 v1.2.31 在真实 YX030101 上进入 ASP.NET host 后的 `DomainRunner` 子域加载错误。原 `LicenseRecover.NET.exe` 的 `Program.Run()` 对小写 `itmcRegedit.dll` 会创建独立 AppDomain，并用 `Assembly.GetEntryAssembly()` 定位 `LicenseRecoverNet.DomainRunner`；被 ASP.NET host 反射调用时 EntryAssembly 实际是 `LicenseRecover.NET.AspNetHost.exe`，因此子域错误地从 host 程序集中查找 `DomainRunner`。
- ASP.NET host 不再调用 helper EntryPoint。它仍加载未修改的原 `LicenseRecover.NET.exe`，使用 helper 自己的私有 `ParseArgs()` 解析完全相同的命令行，然后调用公开 `RunDirect()`，让 `gencode / doreg / verify` 与目标小写注册组件在当前 ASP.NET AppDomain 内执行。
- 该设计同时避免了另一个隐患：新建子 AppDomain 不会继承父域的 `HttpContext.Current`；同域执行可让目标 `itmcRegedit.dll` 的 `Server.MapPath("~/Register.xml")` / `MapPath("~/config.xml")` 持续看到 v1.2.30/31 建立的 ASP.NET 上下文。
- 不修改目标 `itmcRegedit.dll`，不替换目标申请号、离线授权码、`DoRegistry()` 或 `CheckReInfo()` 算法；大写 `ITMC.Regedit.dll` 回退链保持不变。

### Regression

- CI 要求 ASP.NET host 明确包含 `ParseArgs` + `RunDirect` 同域派发，并禁止重新通过 `assembly.EntryPoint` 进入 helper 的 `RunInBinDomain` 路径。
- 保持小写优先、大写回退、PRE-BLOCK FIRST、失败回滚与结构化错误日志不变。

## [1.2.31] - 2026-09-09

### Fixed

- 修复 v1.2.30 在设置 ASP.NET `.appPath/.appVPath` 后又使用五参数 `SimpleWorkerRequest` 覆盖应用路径，导致真实 .NET Framework 抛出“SimpleWorkerRequest 构造函数的无效使用”。
- 改用不覆盖应用路径的三参数 `SimpleWorkerRequest`，继续让 `~/Register.xml` / `~/config.xml` 解析到目标 Web 根目录。

## [1.2.30] - 2026-09-09

### Fixed

- 修复小写 `itmcRegedit.dll` 注册链在独立 helper 进程中调用 `NewRegistry/getRegNo/DoRegistry/CheckReInfo` 时缺少 ASP.NET `HttpContext`，导致真实 YX030101 在 `GENCODE` 阶段以 `TargetInvocationException`（“调用的目标发生了异常”）失败。
- 新增 `LicenseRecover.NET.AspNetHost.exe`：只为小写 `itmcRegedit.dll` 链建立最小 `System.Web` 宿主上下文，使用目标站点物理根目录初始化 `SimpleWorkerRequest`，再在同一 AppDomain 内转交原 `LicenseRecover.NET.exe`。目标 DLL 不修改，申请号/授权码/DoRegistry/CheckReInfo 仍全部由目标注册组件执行。
- `.NET` 选择规则保持“小写优先、大写回退”：小写链改用 ASP.NET host helper；仅大写 `ITMC.Regedit.dll` 时继续使用 `LicenseRecover.NET.Modern.exe`。
- 修复一键恢复 UI 覆盖层日志只写屏幕、不写 `logs/LicenseRecoverGUI-YYYYMMDD.log` 的问题；v1.2.29 新增的“打开日志”现在能看到完整 one-click 原生日志。

### Regression

- CI 新增 ASP.NET host 源码与产物检查，要求 `SimpleWorkerRequest`、`HttpContext.Current`、目标站点物理根目录以及 helper EntryPoint 转交链都存在。
- 保持 PRE-BLOCK FIRST：防火墙规则现在绑定真正承载目标 DLL 的 `LicenseRecover.NET.AspNetHost.exe` 进程；失败仍回滚配置文件。

## [1.2.29] - 2026-09-09

### Changed

- 重做“一键恢复未完成”错误弹窗：不再把 `[GENCODE] ... output=...` 整段原生输出挤在单行 `JOptionPane` 中。
- 错误窗口现在按“应用 / 阶段 / 注册产品 / 退出码 / 摘要 / 详细信息”分层展示，详细信息支持自动换行和滚动。
- 增加“复制详情”“打开日志”“关闭”三个操作，方便直接复制诊断内容或打开当天 `logs/LicenseRecoverGUI-YYYYMMDD.log`。
- 针对 GENCODE / GENCODE_PARSE / DOREG / VERIFY / PRE_BLOCK / HELPER / CHAIN 提供简短中文摘要，同时保留完整原生输出用于排查。

### Regression

- 新增真实 Windows `GENCODE exit=1 / 产品号 YX0302 / 调用的目标发生了异常` 长消息解析测试，确保阶段、退出码、产品号和多行详情都能稳定提取。
- CI 明确禁止恢复为直接 `JOptionPane.showMessageDialog(frame, result.message, ...)` 的单行错误弹窗。

## [1.2.28] - 2026-09-09

### Fixed

- 修复 `.NET` 批量结果全绿但部分网站重启 IIS 后仍进入激活页的“错误注册链假 OK”。真实 YX030101 样本同时包含 `itmcRegedit.dll` 与 `ITMC.Regedit.dll`；v1.2.27 统一走大写链，导致大写 `DoRegistry/CheckReInfo` 自己写、自己验通过，但网站实际优先使用的小写链无法读取该授权。
- `.NET` 原生注册链改为目标文件优先级：存在小写 `itmcRegedit.dll` 时必须使用原始 `LicenseRecover.NET.exe`；只有小写文件不存在时才回退 `ITMC.Regedit.dll` + `LicenseRecover.NET.Modern.exe`。`gencode -> DoRegistry -> CheckReInfo` 三阶段始终绑定同一条链。
- 小写链不再把 Web `ProName` 当作授权加密族。根据已恢复的目标组件常量，YX030101 的应用 `ProName=YX0301` 但注册族为 `YX0302`（`itmcYX0302` / `*ITMCYX0302OK*`）；YX0102 的应用 `ProName=YS01` 但注册族为 `market`（`itmcmarket` / `*MarketOK*`）。本版从目标小写 DLL 的成对常量自动证明 registrationProduct，无法唯一证明时 fail-closed。

### Regression

- 新增 YX030101/YX0302 与 YX0102/market 注册族回归、双 DLL 时小写优先、仅大写时回退、无法证明注册族时拒绝执行。
- 保持 PRE-BLOCK FIRST、失败回滚、目录 RegStr 证据、目标原生 `CheckReInfo` 与持久日志不变。

## [1.2.27] - 2026-09-09

### Fixed

- 根据 v1.2.26 的真实 43 项回归继续修复剩余 10 个 .NET Modern 失败：其中 7 个在防联网配置预处理阶段被无关 `config.xml` 的“无 `<reg>`”结构误伤，3 个在 `gencode` 阶段仍命中 helper 内未替换完整的小写 `itmcRegedit.dll` 引用。
- `.NET Modern` 的进程级 Windows Firewall 出站规则继续作为调用目标注册组件前的强制隔离；根目录/`bin` 中不含授权 `<reg>`/`Service` 结构的普通 `config.xml` 现在只校验 XML 后跳过，不再中止原生恢复链。
- modern-only helper 构建从“固定改 3 个 token 位置”改为“严格计数并替换全部可执行 `ldstr` 引用”：`itmcRegedit` 1 处、`itmcRegedit.dll` 4 处、`itmcRegedit.RegeditMain` 6 处；数量漂移或仍残留旧可执行引用时 CI 直接失败。
- `putElement` 增加 `<reg/>` 自闭合节点兼容，避免合法但精简的授权配置无法注入本地字段。

### Regression

- 新增无授权结构 `config.xml` 跳过测试、授权 `<reg>` 识别测试和 `<reg/>` 展开写入测试。
- 保持失败回滚、PRE-BLOCK FIRST、目录证据 fail-closed、写后原生 `CheckReInfo` 验证与 GUI 持久日志不变。

## [1.2.26] - 2026-09-09

### Fixed

- 修复 .NET Modern 一键恢复公共链：旧 `LicenseRecover.NET.exe` 的 `gencode/doreg/verify` 仍反射小写 `itmcRegedit.RegeditMain`，而现代 YX0301/YX0302/YX0303/GM004 样本使用大写 `ITMC.Regedit.RegeditMain`。构建时现在从已校验原始 helper 生成独立 `LicenseRecover.NET.Modern.exe` 适配副本；旧 helper 保持不变。
- YX030308/YX030322 这类没有小写 `itmcRegedit.dll` 的目标不再从错误程序集入口失败。
- .NET Modern 批量失败现在区分 `PRE-BLOCK / gencode / gencode parse / DoRegistry / CheckReInfo` 阶段，不再统一显示 `DoRegistry + CheckReInfo: FAILED`。
- 现代 GUI 运行日志同步持久化到 `logs/LicenseRecoverGUI-YYYYMMDD.log`，便于下一轮真实机回归定位。

### Safety

- 现代 helper 仅在构建时对固定 SHA-256 的内部兼容组件做三处受校验的元数据字符串 token 适配；源 helper 二进制不修改，hash 或 IL 前置条件不一致时 CI 直接失败。
- PRE-BLOCK FIRST、目录证据 fail-closed、失败回滚与写后 `CheckReInfo` 校验保持不变。

## v1.2.12 — 修复旧版 ITMCReg 两参数 RegisterMain 路径传参

- 根据 DS2406 真实 `ITMCReg-1.0.2.jar` 核对：其 `RegisterMain(String, String)` 第二参数是 `ConfigPath`。
- 修复旧 fallback 把加密 `json` 当成配置路径的问题；这会让 `checkReInfo()` 看不到刚写入的本地授权并错误跌落到 HASP。
- 3 参数新版仍按 `(product, json, configPath)` 调用，2 参数旧版改为 `(product, configPath)`。
- 新增双代构造器回归测试，避免以后再次把二参语义写反。
- 保留 v1.2.11 的失败回滚保护：原生校验最终未通过时恢复写入前配置。

## v1.2.11 — DS2406 真实授权族与失败回滚修复

- 依据 DS2406 生产包业务代码，将启动/本地注册授权产品号从通用 `QT1001` 修正为 `DS24`。
- DS2406 `RegStr` 使用业务启动门实际要求的具体 `VersionID=DS2406`，不再写入 44 项通用列表。
- Java 原生校验捕获 `LinkageError/NoClassDefFoundError`，避免缺可选 HASP 依赖时子进程直接崩溃。
- 原生校验最终未通过时，默认自动恢复本次写入前的 lib 与 webapp 根 `config.xml` 备份。
- 新增 DS2406 回归测试，覆盖 GUI 识别、运行 ProName、本地注册族与 RegStr。

# Changelog

All notable user-visible and engineering changes are tracked here from the first stable release onward.

## [1.2.10] - 2026-09-07

### Fixed

- 根据 QT40101 真实生产样本的 RegisterListener / RegisterInterceptor 字节码，确认启动阶段在读取 RegStr 前即将 `hasRegister` 与 `authorizeFlag` 置为 true，启动授权不要求 RegStr 命中 `StoreIPAddress.json` 的 ClassPid。
- QT40101 在没有旧本地授权可动态恢复时，使用具体 VersionID `QT40101` 作为经过该样本验证的最小非空 RegStr，不再停留在“待确认”。
- 规则仅对 `QT40101 + config1.xml SoftVersionID=QT401` 精确生效，不推广到其它 QT401xx 产品。

### Safety

- 仍优先使用 v1.2.9 的旧本地授权动态 RegStr 恢复；若能恢复真实 RegStr，则真实值优先于最小回退。
- 未确认的其它 classes-config 产品仍保持自动写入阻止，不恢复 44 项通用 fallback。

## [1.2.9] - 2026-09-07

### Added

- 新增现有本地授权 RegStr 只读恢复：仅当配置明确为 `regType=1` 且存在 `regName` 时，使用应用自己的 `RegisterMain.getRegInfo()` 离线读取原 RegStr。
- GUI 扫描与 CLI 一键恢复共用同一安全探测器；多个本地配置恢复出的 RegStr 不一致时保持待确认，不猜测。

### Fixed

- 根据 QT100101 实际业务代码确认其授权门槛为 `RegStr.contains(VersionID)`，且真实 VersionID 为 `QT100101`；因此无旧本地授权时也可使用经过样本验证的最小 RegStr `QT100101`，不再长期停留在待确认。

### Safety

- 动态探测绝不对 `regType=3` 调用 `getRegInfo()`，避免进入厂商网络授权分支；探测过程也不会调用 `checkReInfo()`。
- QT40101 若存在有效旧本地 `regName`，可自动恢复原 RegStr；若没有，仍保持待确认。

## [1.2.8] - 2026-09-07

### Fixed

- 根据 QT100101 实际 Java 样本确认：应用启动与本地注册均使用具体 `QT100101` 作为 RegisterMain 产品 ID，不再错误回退为 `QT1001`。
- QT100101 在 `config.xml` 没有静态 `regInfo` 时继续保持 RegStr 未确认，不猜测 `QT100101`，也不使用 44 项通用列表。

### Changed

- 批量/单应用将 QT100101 显示为 `Java / QT1001系列 / classes-config`，授权族与运行校验ID均为 `QT100101`。
- QT100101 继续由执行资格保护层阻止推荐自动写入，直到能从有效现有授权中可靠恢复动态 RegStr。

### Tests

- 新增 QT100101 `systemConfig.yml + WEB-INF/classes/config.xml` fixture，验证启动产品ID、本地注册产品ID、动态 RegStr 与自动恢复阻止。

## [1.2.7] - 2026-09-07

### Fixed

- 根据 QT40101 实际样本确认 `QT40101 → QT401` 授权族/运行校验ID，不再显示 `QT1001`。
- QT40101 及其它没有显式 `regInfo` 的未确认 classes-config 项目不再继承 44 项通用 RegStr fallback。
- 核心 Java CLI 在 RegStr 未确认时会在任何写入前失败，避免绕过 GUI 后误写。

### Changed

- Java 授权计划新增自动恢复执行资格与原因；单应用界面直接显示“禁止自动写入”原因。
- 批量扫描将信息不足的项目标为“待确认”；推荐批量一键恢复会自动跳过这些项目。
- .NET Modern 产品号未确认时也纳入推荐批量执行保护。
- 方式三保持独立高级操作，不受 RegStr 执行资格判断影响。

### Tests

- 新增 QT40101 `systemConfig.yml + config.xml + config1.xml` fixture，验证 `QT401` 识别、动态 RegStr 和自动恢复阻止。
- 新增未知 classes-config fixture，验证不会再得到 44 项 fallback。

## [1.2.6] - 2026-09-07

### Fixed

- 根据 GM00401 实际安装样本补齐 .NET `GM004` 产品族识别；此前 detector 只覆盖 itmcIEC / YX 家族，所以只能显示 SoftVersionID。
- 只有目标 ITMC.Web.dll 同时出现具体 GM00401 与家族 GM004 时才确认 ProName=GM004。
- GM004 家族 RegStr 从 DLL 内同族具体产品项提取；当前样本为 GM00401。
- 不采用样本 Web.config 中与 GM00401 冲突的遗留 productName=YX0301。

### Tests

- 新增 GM004 / GM00401 UTF-16 程序集字符串回归 fixture。

## [1.2.5] - 2026-09-07

### Fixed

- 根据实际 DS50109 样本，将本地注册族 `DS501` 与运行校验ID `DS50109` 分离；直接授权重建使用运行期具体ID，RegStr 未显式配置时使用具体 SoftVersionID。
- 根据实际 YX030506 样本，将本地注册族 `YX0305` 与运行校验ID `YX030506` 分离；保留 classes-config 中显式 `QT100101,QT100102` RegStr。
- 修复上述 classes-config 平台此前回退为 `QT1001` ProName/通用 RegStr 的误导性识别。

### Changed

- “新式 / classes-config”改为明确的 `DS501 / classes-config`、`YX0305 / classes-config`；尚未有样本证据的 classes-config 平台显示为“通用 / classes-config”。
- 单应用授权详情和批量表增加“授权族”和“运行校验ID”两个独立字段。

## [1.2.4] - 2026-09-07

### Fixed

- 修复 GitHub Release 下载节点连接较慢时 8 秒即报 `connect timed out` 的问题；连接超时提高到 30 秒、读取超时提高到 60 秒。
- 更新包下载增加 4 次自动重试，并在下载节点支持 HTTP Range 时从已下载位置继续。
- 原生 `LicenseRecoverGUI.exe` 启动 Java 时启用 Windows 系统代理发现，避免浏览器走系统代理而 Java 更新器直连失败。

### Changed

- 下载进度总大小改为使用 GitHub Release API 返回的资产 `size`，不再依赖 CDN 的 `Content-Length`，因此进度条可从 0% 到 100% 显示真实下载字节进度。
- 下载完成后额外校验实际文件长度，再继续执行既有 SHA-256 校验。

## [1.2.2] - 2026-09-07

### Added

- Java 单个应用一键恢复区新增授权计划详情：授权代际、ProName、RegStr、实际 config.xml 目标、ITMCReg 组件与原生校验状态。
- 新增共享 `LicenseRecoverModernGUIJavaPlan`，让单个 GUI、批量 GUI 与真实 CLI 使用同一套 Java 产品/配置识别规则。
- 批量表新增 SoftVersionID、ProName、RegStr、配置目标与原生校验列，并提供独立的备份、阻断联网、只预览选项。

### Changed

- 批量默认“方式一”升级为与单个应用相同的一键恢复协调器；Java 项执行后逐行显示 `RegisterMain.checkReInfo()` 结果。
- .NET Modern 批量项使用一键写回校验；.NET Legacy 保持兼容方式一，仅阻断失效授权服务，避免改变旧代协议行为。
- 批量取消会中断并终止当前 Java 子进程，避免取消后恢复任务继续在后台运行。


## [1.2.1] - 2026-09-07

### Fixed

- 修复旧版在线更新完成后通过 `run_gui.bat` 重启时可能出现“文件名/路径语法不正确”“此时不应有 &&”等 CMD 解析错误。
- v1.2.1+ 更新器安装完成后直接重新启动 `LicenseRecoverGUI.exe`，不再依赖 BAT 作为正常重启链路。

### Added

- 在线更新新增下载进度窗口，显示百分比与已下载/总大小，并显示 SHA-256 校验阶段。
- 增加更新任务互斥，避免自动检查和手动检查重复启动下载。
- 启动后自动清理旧 `LicenseRecoverGUI-legacy.exe` 与根目录 `run*.bat` 入口。

### Changed

- `LicenseRecover-latest.zip` 只暴露一个根目录 EXE：`LicenseRecoverGUI.exe`；portable 包不再包含根目录 BAT 启动器或 legacy EXE。
- `LicenseRecover-update.zip` 仅保留一个最小 `run_gui.bat` 作为 pre-v1.2.1 updater 的过渡重启桥接文件。
- CI 新增最终发行包入口结构检查：portable 根目录必须只有一个 EXE 且没有 BAT。

## [1.2.0] - 2026-09-07

### Changed

- 将多条恢复路径整合为一键恢复架构，并扩展多代 Java/.NET 自动识别。
- 增强 XMT0107、YT00129、QT30103、YX0303、DS01xx 等已验证产品代际的配置解析与本地授权兼容。
- 继续使用轻量自更新包、内置 Corretto 8 便携运行时、原生 Windows x64 启动器与完整回归验证。

## [1.1.4] - 2026-09-07

### Added

- 新增真正的 Windows x64 `LicenseRecoverGUI.exe` 原生启动器，双击 EXE 会启动与 `run_gui.bat` 相同的 `LicenseRecoverModernGUILauncherUiPatch`。
- 原生启动器优先使用内置 `jre\bin\javaw.exe`，并支持系统 Java / `JAVA_HOME` 回退与命令行参数转发。
- CI 使用 MinGW-w64 从 `src/native/` 源码构建 EXE，并验证 Windows x64 PE / GUI subsystem、主类、JAR 与 JRE 引用。

### Changed

- 完整便携包和轻量更新包都会包含新的 `LicenseRecoverGUI.exe`。
- 原来的旧 EXE 继续以 `LicenseRecoverGUI-legacy.exe` 保留，避免破坏已有兼容回退入口。
- 原生 EXE 注入发行 ZIP 后重新计算 `SHA256SUMS.txt`，确保自更新仍执行最终包的完整性校验。

## [1.1.3] - 2026-09-07

### Changed

- Java 方式一本地授权对象现在固定写入 `RegeditInfo.UserID=fwq`，该值会被序列化并加密进 `regName`。
- 外层 `WebSerUserID` 继续作为独立兼容字段处理，不再被误认为运行时 `RegInfo.UserID`。
- 构建流程会重新编译 `LicenseRecover.class` 并同步进 `LicenseRecover.jar`，避免源码与最终发行 CLI 二进制不一致。

### Tests

- Smoke test 新增本地授权身份回归验证，确认应用到 `RegeditInfo` 后的 `UserID` 为 `fwq`。
- 构建阶段通过 `javap` 同时检查发行 `LicenseRecover.jar` 确实包含 `setUserID` 调用和 `fwq` 常量。

## [1.1.2] - 2026-09-06

### Fixed

- Long registration-request and offline-authorization-code values no longer expand the single-application panel and push action buttons off-screen.
- The legacy/full-featured GUI now constrains those long text fields so overflow stays inside the text box.

### Added

- A visible current-version label and `检查更新` button at the bottom-right of the GUI.
- Modern and legacy script launchers route through a UI patch layer while preserving the existing recovery logic and GitHub updater.

## [1.1.1] - 2026-09-06

### Fixed

- Restored the embedded Java runtime in the portable distribution so users can run the tool without installing Java separately.
- Portable builds now include Amazon Corretto 8.492.09.2 / OpenJDK 1.8.0_492-b09, Windows x64 JRE.
- The build verifies the embedded JRE before publishing.

### Added

- Fixed support Release `runtime-corretto8-8.492.09.2-win-x64` stores the embedded JRE outside the source tree.
- `LicenseRecover-latest.zip` is the portable package with embedded JRE.
- `LicenseRecover-update.zip` is a smaller application-only package for future self-updates.
- `SHA256SUMS.txt` covers both portable and slim update packages.
- The updater prefers `LicenseRecover-update.zip` and falls back to the full portable ZIP for older Releases.

## [1.1.0] - 2026-09-06

### Added

- GitHub stable Release update checks in the default modern GUI launcher.
- SHA-256 verified update download and a temporary external installer for safe Windows replacement/restart.
- `run_gui.bat --update-only` manual update check.
- ZIP path traversal protection and rollback backup support in the updater.

## [1.0.0] - 2026-09-06

### Added

- Modern Swing GUI as the default launcher while keeping the legacy GUI as a fallback.
- Unified application detection for Java / .NET layouts and DS01xx legacy-protocol selection.
- Typed batch targets and common operation-result / process-runner infrastructure.
- Mandatory prewrite / prepatch safety backups for default high-risk write paths.
- Backup verification using file length + SHA-256 content checks.
- Java 8 source compilation and smoke tests in GitHub Actions.
- Deterministic `LicenseRecoverOverlay.jar` build.
- Standard source layout under `src/main/java` and `src/test/java`.
- Shared local/CI verification pipeline in `scripts/verify.ps1`.
- `rolling-latest` verified prerelease with generated ZIP and checksum assets.
- Version-controlled stable release metadata through `VERSION.txt` and `release-notes/`.

### Changed

- `run_gui.bat` starts the modern GUI through `LicenseRecoverOverlay.jar` + `LicenseRecoverGUI.jar`.
- Default mode-three launchers route through the safe prepatch path; legacy entry points remain available.
- Batch detection no longer walks across unrelated child-directory boundaries into a parent application.
- Generated all-in-one ZIP is no longer tracked at the repository root; it is produced under `build/` and distributed through Actions / Releases.
- Production and test Java sources moved out of the repository root without changing default-package compatibility.

### Compatibility

- Java 8 remains the compile/runtime compatibility baseline for the Java toolchain.
- Windows 7 / Windows Server 2008 compatibility remains a GUI design constraint.
- Existing runtime JARs, .NET helper binaries and legacy BAT entry points remain available for compatibility.
