# LicenseRecover

ITMC 云实训平台离线授权恢复工具，支持 Java 与 .NET 应用。项目面向原授权服务不可用后的本地恢复场景，保留 Java 8 / Windows 7 / Windows Server 2008 兼容边界。

当前稳定版本：**v1.2.91**（修复 QT30103 实际构造产品识别，并保留 YT00127–29 的运行态证据边界）。

只读扫描仅把已审核的完整入口通过显示为绿色「授权可用」。原生校验通过和本地条件满足分别显示蓝色的入口待核状态；已确认 Patch 来源显示紫色的入口待核状态。无本地授权记录时显示白色「无本地授权（其他方式待核）」，已验证原生无效也使用白色。证据不足为灰色，完整入口拒绝为琥珀色，扫描异常为红色。批量恢复只对已审核的完整入口明确拒绝、扫描无错误且未确认 Patch 的站点默认勾选；所有入口待核站点都需用户手动选择，避免自动改写可能经其他方式授权的站点。`acceptance`、`authorization`、`codeIntegrity` 和 `localCondition` 分别保留证据范围。详见 [Java 代码证据边界](docs/JAVA_PATCH_EVIDENCE_BOUNDARIES.md)。

用户声明“新装、原版、未激活”的 YT00123 已作为初始对照审核：当时注册组件与现有 J1 相同，本地配置缺失。当前扫描始终核对本次文件与审核构建，不沿用安装历史结论。来源和运行态限制见 [YT00123 审核记录](docs/YT00123_READ_ONLY_BASELINE_AUDIT.md)。

双注册组件按证据选择路径，不能一律套用小写旧格式。YS01 与 YX0302 的共享现代本地条件可独立核对。局部通过时显示蓝色，检测原因注明兼容模块的原生初始化与后续网站门槛有待核实。v1.2.73 的 YS01 完整入口范围已纠正。见 [YS01 审计](docs/DOTNET_YS01_UPPER_AUDIT_20261107.md) 和 [YX0302 边界](docs/DOTNET_YX0302_UPPER_LOCAL_AUDIT.md)。

当前 Java 记录按完整构建和实际构造产品、产品范围、文件位置核对。已审本地优先分支还会核对设置注册与产品标志的实际调用链，符合条件才报告当前入口接受；未知的先行产品或 PaaS 分支仍待核。该范围与既有入口检测一致，不包含整站数据库健康或全部业务功能。.NET 区分相同密码族的 JSON 与固定位置记录；网络/硬件狗优先不会遮蔽可读取的本地字段，局部字段结果仍保留整体待核。见 [Java 当前记录](docs/JAVA_CURRENT_LOCAL_AUDIT_20261108.md) 与 [.NET 固定记录](docs/DOTNET_FIXED_RECORD_FIELDS_AUDIT_20261108.md)。

.NET 还按消费构建、完整依赖、当前配置模式和关系数据库的精确指纹报告父产品及前置模式；未知数据库或伴随文件不会被当成空关系。这些关系不证明父产品已经授权。现代记录先核对完整对象字段与类型；非零小写日期会覆盖大写日期，其历史时区换算未审清时保持待核。见 [模式关系证据](docs/DOTNET_MODE_RELATIONS_READ_ONLY_AUDIT.md) 与 [现代记录结构](docs/DOTNET_MODERN_RECORD_SCHEMA_AUDIT_20261109.md)。

## 下载

- **稳定版**：GitHub Releases 中最新正式 `vX.Y.Z`。
- **滚动版**：`rolling-latest`，对应最近一次通过完整 CI 的 `main` 构建。
- `LicenseRecover-latest.zip`：推荐给普通用户的完整便携版，内置 Windows x64 Java 8 JRE。
- `LicenseRecover-update.zip`：软件自更新使用的轻量包，不重复携带 JRE。
- `SHA256SUMS.txt`：同时校验上述两个 ZIP。

## 快速开始

1. 下载并解压 `LicenseRecover-latest.zip`。
2. Windows 下直接双击 **`LicenseRecoverGUI.exe`**。
3. 选择应用目录并点击“检测环境”。
4. 根据检测结果使用推荐操作。

**无需另外安装 Java。** 便携版自带 `jre/`，原生 `LicenseRecoverGUI.exe` 会优先使用 `jre\bin\javaw.exe`，仅在内置 JRE 缺失时回退到系统 Java / `JAVA_HOME`。

批量扫描完成后，“同系列识别”列显示本次扫描中与当前站点匹配的其他站点数量。悬停可查看站名和匹配依据。“同模块”表示注册 JAR 或注册 DLL 组合完全相同。“类相同”表示 JAR 字节不同，但全部 class 文件的路径和内容一致，资源和清单可能不同。类比对限 4096 个类、解压后合计 32 MiB，超限时仅比对整个 JAR。“主库相同”和“兼容库相同”分别表示只有 ITMC.Regedit.dll 或 itmcRegedit.dll 相同。仅统计直接匹配，同一站点不会重复计数。

只读 CLI 的 `--scan-parent` JSON 保留 `registrationModuleKey`、`sharedModuleCount`（含本站）和 `artifactObservationStable`。组件相同不证明补丁兼容或授权有效，分组不影响批量默认勾选。

对已审正向路径且本机条件完整的构建，可从真实调用链独立判断当前授权入口。云端、硬件狗和运行中 JIT/VM 分支的实际返回仍需运行态观测；同模块识别结果不替代授权验证。

从 v1.2.1 起，完整便携包只保留一个用户可见的根目录 EXE 启动入口：`LicenseRecoverGUI.exe`。旧 `LicenseRecoverGUI-legacy.exe` 与根目录 BAT 启动器不再放入 portable ZIP。

## 内置 Java 运行时

便携版内置：

- Amazon Corretto 8.492.09.2
- OpenJDK Runtime `1.8.0_492-b09`
- Windows x64 JRE

运行时保留 `LICENSE`、`ASSEMBLY_EXCEPTION`、`THIRD_PARTY_README`，并在发行包中附带 `JRE_SOURCE_NOTICE.txt`。

为了避免把 100 MB+ JRE 文件重新提交进 Git 源码树，固定运行时单独维护在支持型 prerelease：

`runtime-corretto8-8.492.09.2-win-x64`

CI 构建正式 portable ZIP 时会下载该固定 runtime、校验 SHA-256，再将 `jre/` 打入最终包。

## 软件自动更新

软件只跟随 GitHub 最新**正式 Release**，不会自动安装 `rolling-latest`。

- 优先下载 `LicenseRecover-update.zip`；旧 Release 没有轻量包时自动回退到 `LicenseRecover-latest.zip`。
- 下载后必须通过 `SHA256SUMS.txt` 校验才会安装。
- v1.2.1 起下载过程显示实时进度、百分比与已下载/总大小（服务器提供大小时）。
- v1.2.4 起进度总大小直接取 GitHub Release 资产元数据，不再依赖下载节点是否返回 Content-Length；进度条从 0% 到 100% 对应实际收到的字节数。
- v1.2.4 起下载连接启用更长超时、4 次自动重试与 Range 断点续传，并让内置 Java 使用 Windows 系统代理设置。
- v1.2.18 起下载链升级为多线路：Java 系统代理 / HTTPS_PROXY / 直接连接，并手动安全跟随 GitHub HTTPS 重定向；Java 链全部失败后自动切换 Windows WinINet 系统网络栈，继续保留文件长度与 SHA-256 双校验。
- v1.2.47 起自更新增加 `LicenseRecoverRuntime.jar` 过渡运行层：原生入口与二级 JVM 优先加载该文件，旧 `LicenseRecoverOverlay.jar` 仅作兼容回退；更新器在关键运行文件逐字节校验通过后才最后推进 `VERSION.txt`，避免“版本号已更新但运行字节码仍是旧版”。
- v1.2.1 起新 updater 安装完成后直接重新启动 `LicenseRecoverGUI.exe`，不再通过 `cmd.exe` + BAT 完成重启。
- 为兼容 v1.1.x/v1.2.0 已安装客户端，轻量更新包暂时保留一个最小 `run_gui.bat` 过渡文件；旧 updater 用它完成最后一次 BAT 式重启后，新程序会清理旧入口。
- 因为旧客户端在下载 v1.2.1 时仍运行旧 updater 代码，所以“第一次从旧版升级到 v1.2.1”的下载本身不会凭空出现新进度条；升级成功后，后续更新都会使用新进度 UI。
- 更新器拒绝 ZIP 路径穿越，并在覆盖前保留回滚备份。

仓库为 Public，未登录 GitHub 的客户端也可以直接使用公共 Releases API 检查和下载更新。

## 批量备份整理

v1.2.43 起，备份清理由单独的“备份整理”栏合并进“操作”单选项。当前与“一键恢复授权”并列为“批量删除备份”。保留份数仍在同一“选项”行配置，选择该操作后普通写入/联网/预览选项自动禁用；执行时无需先扫描应用，直接对父目录下 LicenseRecover 自身生成的 `prewrite` / `prepatch` / `preoneclick` 和已知旧版时间戳备份进行安全扫描与确认删除。

## 当前界面与唯一启动入口

**`LicenseRecoverGUI.exe`** 是普通用户唯一需要打开的入口。它会：

- 启动现代 Overlay GUI；
- 显示当前版本和右下角“检查更新”；
- 优先使用内置 JRE；
- 继续加载 Java / .NET 恢复逻辑以及一键恢复功能。

`LicenseRecover.NET/LicenseRecover.NET.exe` 属于内部 .NET 兼容辅助组件，不是用户启动入口。

## 支持范围

### Java 应用

v1.2.41 起，Java 一键恢复改为按目标应用真实启动链执行：目标 `GetRegisterCode` / `RegisterMain.doRegistry()` 完成写入后，必须在全新 JVM 中按启动代码证明的构造器与路径重新执行目标校验，并核对持久化 `RegStr`/`ProName`。只有 fresh-JVM 验证全部通过才显示最终 **OK**；任何阶段失败都会保持失败状态并回滚注册文件快照。当前回归矩阵覆盖 DS50109、DS2406、QT30103、DS2802、DS3110、YT00138、YT00129、QT40101、XMT0102、XMT0103 等不同 ABI、路径与 RegStr 消费方式。

支持包含 `WEB-INF` / `WEB-INF/lib` 的 ITMC Java 应用，能够识别标准布局和已知的嵌套 `WEB-INF/WEB-INF` 布局，并覆盖当前已验证的 YT、XMT、QT30xxx、DS28xx 等产品代际。

从 v1.2.2 起，单个应用的一键恢复区会直接显示 **授权代际、SoftVersionID 对应的 ProName、实际 RegStr、将写入的 config.xml 位置、授权组件以及 RegisterMain 原生校验结果**。批量页使用同一套识别模型，扫描后会逐项展开这些信息，并让批量“一键恢复授权”走与单个应用相同的恢复/校验链路。

v1.2.5 根据实际 DS50109 / YX030506 样本，把 classes-config 平台拆成 **授权族、运行校验ID、RegStr** 三层：DS501xx 的本地注册族为 `DS501`、运行校验使用具体 SoftVersionID；YX0305xx 的本地注册族为 `YX0305`、运行校验同样使用具体 SoftVersionID，并保留 classes/config.xml 明确声明的 RegStr。尚无真实样本证据的 classes-config 产品显示为“通用 / classes-config”，不再笼统称为“新式”或把兼容回退伪装成已确认代际。

v1.2.3 修复了批量扫描在第一个 Java 项目处因 GUI classpath 耦合而提前终止的问题，并为每个子目录增加异常隔离；单个异常项目只会显示“检测异常”，不会阻断后续应用。根据 DS2802 实际样本，DS28xx 代际会使用 `ProName=DS28`，在未提供显式 `regInfo` 时把当前 `SoftVersionID`（例如 `DS2802`）作为有效 `RegStr` 产品项。

#### PT 系列 RegStr 兜底（v1.2.78）

PT 一键恢复先使用目标计划已有的 `RegStr`，没有时再读取目标原生注册组件；仍未取得非空值时，使用符合 `PT[0-9]{4,6}` 的应用根目录名作为单项 `RegStr` 兜底。例如目录 `PT0405` 对应 `RegStr=PT0405`，根 `config.xml` 不存在也会按此规则继续恢复。兜底只取当前目录代号，不汇总配置中的全部 `<System id>` 模块。

日志记录最终 `RegStr` 及其来源：目标计划、原生读取或 PT 目录兜底。写回继续使用目标的注册构造器和路径，并保留备份、新 JVM 复核及失败回滚；只有复核通过才报告恢复成功。目录兜底是显式兼容规则，实际 PT 安装的恢复和业务启动结果仍需分别验证。


### .NET 应用

**DS01xx（v1.2.59 RC4 兼容测试版）**：不再只按 DS0101 固定 DLL 哈希识别；从当前网站读取 SoftVersionID、原厂 ITMC.Web.dll 中的 itmcIEC 产品系列和本地注册 DLL 证据。对于 DS0101、DS0107 等同族候选，执行写入前必须通过只读 .NET 方法签名检查，然后复用同一套 NewRegistry/DoRegistry、原始本地授权检查、网站 CheckReInfo/CheckReg、备份与回滚。不能通过接口或最终校验时不会报告成功。**只有 DS0101 的原始 DLL 已在私有 Windows 测试与用户现场验证；真实 DS0107 尚未验证，需先备份并在测试站点使用。**

**DS01xx 只读兼容检查**：可用 `LicenseRecover.NET\LicenseRecover.NET.AspNetHost.exe legacy-probe "C:\TestSites\DS0101\bin"` 单独核对原生接口；此功能不会运行注册方法，也不会往网站 `bin` 添加桥接文件。旧协议其他未知版本继续走只读诊断。详情见 `release-notes/v1.2.59.md` 和 `docs/DS0101_FOAP_VALIDATION_2026.md`。


支持包含 `ITMC.Web.dll` 与 `ITMC.Regedit.dll` / `itmcRegedit.dll` 等组件的 ASP.NET / .NET 应用。DS01xx、YX0301/YX0302/YX0303 等已验证家族会按检测结果自动选择兼容路径。v1.2.37 起，小写 `itmcRegedit.dll` 链不再依赖人工 `AppDomain + SimpleWorkerRequest` 模拟，而由 .NET Framework `ApplicationManager` 建立真实 ASP.NET `HostingEnvironment`，确保 `~/Register.xml` / `~/config.xml`、目标 `web.config`、目标 `bin` 和 `HttpRuntime` 使用同一个站点应用域。 v1.2.38 起，仅存在大写 `ITMC.Regedit.dll` 时也进入同一真实 Hosted AppDomain，但继续使用独立 `LicenseRecover.NET.Modern.exe` 适配大写 API；这样 `AppDomain.BaseDirectory` 保持网站根目录，避免大写组件误从 `bin` 读取 `config.xml` / `Register.xml`。 v1.2.39 起，.NET `RegStr` 将目标站点 `config.xml` 的当前 `SoftVersionID` 作为首个主模式，再合并有效本地授权和目标 `ITMC.Web.dll` 证明的同族兼容模式；GUI 一键恢复与 CLI `gencode` 共用同一解析器，避免本地授权写入成功但当前系统代号未进入 `RegStr`，最终出现“系统不支持任何模式”。 v1.2.40 起，双注册组件部署改为大写 `ITMC.Regedit.dll` 现代链优先，并在现代链成功后验证站点根 `config.xml` 中实际持久化的 `RegStr` 包含当前 `SoftVersionID`。 v1.2.6 根据 GM00401 实际样本新增 GM004 家族：config.xml 为 GM00401，且 ITMC.Web.dll 同时包含 GM00401 与 GM004 时确认 ProName=GM004，并提取 RegStr=GM00401；样本 Web.config 中遗留的 productName=YX0301 不参与授权产品识别。

## 恢复方式

- **方式一**：写入或调整本地授权相关配置。Java 写入前建立 `prewrite` 备份；生成的本地 `regName` 授权对象固定写入 `UserID=fwq`，外层 `WebSerUserID` 保持独立兼容字段。
- **方式二**：根据申请号生成离线授权码，交由应用自身的本地注册页面提交。
- **只读扫描**：保留对历史代码完整性与联网授权入口的诊断。独立方式三（字节码/DLL 修改）已从新版和旧版 GUI 移除，`--remove-net` 命令被禁用。

原方式三写入入口已删除；历史 `prepatch` 备份仍可由备份整理功能识别。

## v1.2.7 QT40101 与执行资格保护

- 根据 QT40101 实际 `systemConfig.yml`、`WEB-INF/classes/config.xml`、`config1.xml` 与业务代码证据，将其识别为 `SoftVersionID=QT40101`、授权族/运行校验ID=`QT401`。
- QT40101 的配置没有静态 `regInfo`；应用启动后通过 `RegisterMain("QT401").getRegInfo().getRegStr()` 读取授权项，因此本工具不会再显示或写入旧的 44 项通用 fallback。
- Java `classes-config` 在授权族或 RegStr 未确认时通常标记为“待确认”并阻止自动写回；PT 系列显式一键恢复允许按上面的目录保底规则进入原生执行链，但必须通过写后校验才能报告成功。
- 同样保留 .NET Modern 的产品号安全门：产品号未确认时不会执行自动写回。
- 只读扫描不作为授权恢复的成功证据。

## 安全保护

- 关键写入前强制备份；
- 备份使用文件长度 + SHA-256 内容校验；
- 备份失败时终止高风险写入；
- 历史代码完整性诊断保留只读扫描；
- 子进程统一超时与结果模型；
- 自更新 ZIP 做 SHA-256 校验；
- 更新器拒绝 ZIP 路径穿越；
- 轻量更新包不会删除或覆盖现有内置 JRE；
- v1.2.1 起 portable 发行包校验“根目录只有一个 EXE，且没有 BAT 启动入口”。

## 发行包主要文件

```text
LicenseRecoverGUI.exe            # 唯一用户启动入口
LicenseRecover.jar
LicenseRecoverGUI.jar
LicenseRecoverRuntime.jar          # 更新过渡安全运行层（与 Overlay 字节一致，优先加载）
LicenseRecoverOverlay.jar
LicenseRecover.NET/              # 内部 .NET 兼容辅助组件
jre/                             # Amazon Corretto 8 Windows x64 JRE
JRE_SOURCE_NOTICE.txt
README.md
README.txt
VERSION.txt
CHANGELOG.md
RELEASE_NOTES.md
```

说明：`LicenseRecover-update.zip` 为兼容旧 updater，会暂时额外携带一个最小 `run_gui.bat` 过渡文件；完整 `LicenseRecover-latest.zip` 不含任何根目录 BAT 启动器。

## 源码结构

```text
src/main/java/   Java 生产源码
src/native/      Windows 原生 EXE 启动器源码 / 资源
src/test/java/   源码级 smoke tests
scripts/         本地 / CI 共用验证与打包脚本
release-notes/   版本化稳定 Release Notes
```

Java 类继续使用 default package，以保持与既有 JAR / overlay 的 class 名兼容。

## 本地验证

Windows：

```bat
scripts\verify.cmd
```

PowerShell 7 / Linux / macOS：

```powershell
./scripts/verify.ps1
```

正式 CI 还会执行 `scripts/package-native-launcher.ps1`；该步骤使用 MinGW-w64 构建 Windows x64 GUI PE，并对最终 portable/update ZIP 做入口结构检查后重新生成 SHA-256。

## 版本与发布模型

- `VERSION.txt` 保存当前稳定版本号。
- 对应稳定发布说明必须存在于 `release-notes/vX.Y.Z.md`。
- `main` 每次完整验证成功后更新 `rolling-latest`。
- 当对应稳定 Release 尚不存在时，验证成功的 `main` 创建固定 `vX.Y.Z` 正式 Release。
- 正式 Release 发布 portable ZIP、轻量 update ZIP 和 `SHA256SUMS.txt`。
- 根目录不跟踪生成 ZIP 或 JRE；大体积运行时由固定 runtime Release 管理。

更详细的工程说明见 `DEVELOPMENT.md`。


### v1.2.44 Java classpath-root compatibility
YX030506-style startup code that explicitly derives its registration base from `ProjectSourcesPath.projectPath("/")` is now mapped to `WEB-INF/classes`. The path is accepted only when the target class files prove the classpath provider chain, and the final success state still requires a fresh-JVM native verification.
