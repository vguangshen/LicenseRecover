import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 第二代薄 GUI：只负责界面、检测、任务编排；协议/恢复逻辑统一交给 CLI。
 * 旧 LicenseRecoverGUI 保留作为回退，不在第一阶段删除。
 */
public final class LicenseRecoverModernGUI {
    private static final long PROCESS_TIMEOUT_SECONDS = 600L;
    // Audited Java decisions re-hash the complete class/JAR sets twice. Keep a
    // finite budget without turning a complete read-only audit into a timeout.
    private static final long BATCH_SCAN_DIRECTORY_TIMEOUT_MILLIS = 30000L;
    // Bound orphaned metadata-read threads if Windows/native I/O ignores interruption.
    private static final Semaphore BATCH_SCAN_INSPECTION_PERMITS = new Semaphore(4);
    private static final AtomicInteger BATCH_SCAN_THREAD_IDS = new AtomicInteger();
    private static final Pattern GENERATED_CODE_PATTERN = Pattern.compile(
            "(?m)^\\s*离线授权码\\s*[:：]\\s*([0-9A-Fa-f]+)\\s*$");

    private JFrame frame;
    private final JTextField appRootField = new JTextField();
    private final JTextField productField = new JTextField();
    private final JTextField seqField = new JTextField();
    private final JTextField manualRegStrField = new JTextField();
    private final JCheckBox manualCodeModeCheck = new JCheckBox("手动参数生成（无需应用目录；旧版 Java 协议）", true);
    private final JTextField codeField = new JTextField();
    private final JCheckBox backupCheck = new JCheckBox("写入前备份配置", true);
    private final JCheckBox blockNetCheck = new JCheckBox("Java 方式一同时阻止联网", true);
    private final JCheckBox dryRunCheck = new JCheckBox("只预览，不写入", false);
    private final JLabel badge = new JLabel("待检测");
    private final JLabel typeValue = new JLabel("—");
    private final JLabel versionValue = new JLabel("—");
    private final JLabel rootValue = new JLabel("—");
    private final JLabel recommendationValue = new JLabel("请选择应用目录并检测");
    private final JLabel statusLabel = new JLabel("就绪");
    private final JTextArea logArea = new JTextArea();
    private final JButton detectButton = new JButton("检测环境");
    private final JButton way1Button = new JButton("执行推荐的方式一");
    private final JButton genButton = new JButton("生成离线授权码");
    private final JButton copyButton = new JButton("复制授权码");
    private final JButton scanButton = new JButton("扫描联网授权文件");
    private final JCheckBox showAdvanced = new JCheckBox("显示高级 / 危险操作");
    private JPanel advancedPanel;

    private final JTextField batchRootField = new JTextField();
    private static final int BATCH_COL_SELECTED = 0;
    private static final int BATCH_COL_LICENSE_STATE = 8;
    private static final int BATCH_COL_VERIFY = 9;
    private static final int BATCH_COL_STATUS = 10;
    private static final int BATCH_COL_CODE_EVIDENCE = 12;
    private static final int BATCH_COL_PEERS = 13;
    private LicenseRecoverReadOnlyModuleGrouping.Peers batchPeers;
    private final DefaultTableModel batchModel = new DefaultTableModel(
            new String[]{"执行", "应用", "类型 / 授权代际", "SoftVersionID", "授权族", "运行校验ID", "RegStr", "配置目标", "授权状态", "检测原因", "状态", "路径", "代码证据", "同系列识别"}, 0) {
        public boolean isCellEditable(int row, int column) { return column == BATCH_COL_SELECTED && (batchWorker == null || batchWorker.isDone()); }
        public Class<?> getColumnClass(int column) { return column == BATCH_COL_SELECTED ? Boolean.class : String.class; }
    };
    private final JTable batchTable = new JTable(batchModel) {
        @Override public String getToolTipText(java.awt.event.MouseEvent event) {
            int viewRow = rowAtPoint(event.getPoint());
            if (viewRow < 0) return null;
            int modelRow = convertRowIndexToModel(viewRow);
            String state = String.valueOf(getModel().getValueAt(modelRow, BATCH_COL_LICENSE_STATE));
            LicenseRecoverLicenseState.VisualStatus visual =
                    LicenseRecoverLicenseState.visualStatus(state);
            String reason = String.valueOf(getModel().getValueAt(modelRow, BATCH_COL_VERIFY));
            String meaning;
            if (visual == LicenseRecoverLicenseState.VisualStatus.VERIFIED_USABLE)
                meaning = "按当前只读证据归为授权可用";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.NATIVE_VALID_ONLY)
                meaning = "原生校验独立通过；完整网站入口待核，代码来源见代码证据列";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.LOCAL_EVIDENCE_ONLY)
                meaning = "本地授权条件有独立证据；完整网站入口待核；原生授权与代码来源见各自证据列";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.CODE_PATCHED_ONLY)
                meaning = "已审 Patch 来源确认；当前授权入口和原生激活状态待核";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.NATIVE_INVALID)
                meaning = "独立原生校验明确返回无效；完整网站入口和其他方式待核";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.NO_LOCAL_RECORD)
                meaning = "未发现本地授权记录，其他授权方式待核";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED)
                meaning = "已审核当前授权入口的完整拒绝条件，已排除该分支的接受后备；这是独立判定，没有执行厂商代码";
            else if (visual == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR)
                meaning = "扫描异常或超时；不能判断当前授权是否有效";
            else if(state.startsWith("本地")||state.startsWith("无本地"))
                meaning = "已确认当前本地分支的具体情况；联网、硬件狗或其他授权路径尚未得出最终结论";
            else meaning = "当前证据不足；未验证不代表未激活";
            String code=String.valueOf(getModel().getValueAt(modelRow,BATCH_COL_CODE_EVIDENCE));
            String tooltip=meaning+"；代码证据："+code+"；检测原因："+reason;
            if(batchPeers!=null && getModel().getValueAt(modelRow,BATCH_COL_PEERS)!=null)
                tooltip="同系列识别："+batchPeers.describe(modelRow,true)+"；"+tooltip;
            return "<html><div style='width:680px'>"+tooltip.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</div></html>";
        }
    };
    private final List<BatchTarget> batchTargets = new ArrayList<BatchTarget>();
    private final JRadioButton batchWay1 = new JRadioButton("一键恢复授权（推荐）", true);
    private final JRadioButton batchCleanup = new JRadioButton("批量删除备份");
    private final JSpinner batchCleanupKeep = new JSpinner(new SpinnerNumberModel(3, 0, 50, 1));
    private final JCheckBox batchBackupCheck = new JCheckBox("写入前备份配置", true);
    private final JCheckBox batchBlockNetCheck = new JCheckBox("同时阻止残留联网", true);
    private final JCheckBox batchDryRunCheck = new JCheckBox("只预览，不写入", false);
    private final JButton batchScanButton = new JButton("扫描子目录");
    private final JButton batchRunButton = new JButton("批量执行");
    private final JButton batchCancelButton = new JButton("取消");
    private final JProgressBar batchProgress = new JProgressBar();
    private SwingWorker<?, ?> batchWorker;

    private static final class BatchScanRow {
        final BatchTarget target;
        final Object[] cells;
        final String[] registrationModuleKey;
        final int completed;
        final int total;
        final int detected;
        final int skipped;
        final int errors;
        final String name;

        BatchScanRow(BatchTarget target, Object[] cells, String[] registrationModuleKey, int completed, int total,
                     int detected, int skipped, int errors, String name) {
            this.target = target;
            this.cells = cells;
            this.registrationModuleKey = registrationModuleKey;
            this.completed = completed;
            this.total = total;
            this.detected = detected;
            this.skipped = skipped;
            this.errors = errors;
            this.name = name;
        }
    }

    private static final class BatchScanInspection {
        final BatchTarget target;
        final Object[] cells;
        final String[] registrationModuleKey;
        final int detected, skipped, errors;
        final String diagnostic;

        BatchScanInspection(BatchTarget target, Object[] cells, String[] registrationModuleKey, int detected,
                            int skipped, int errors, String diagnostic) {
            this.target = target;
            this.cells = cells;
            this.registrationModuleKey = registrationModuleKey;
            this.detected = detected;
            this.skipped = skipped;
            this.errors = errors;
            this.diagnostic = diagnostic;
        }

        static BatchScanInspection failed(File child, String reason) {
            return new BatchScanInspection(BatchTarget.skipped(child.getName()),
                    new Object[]{child.getName(), "检测未完成", "—", "—", "—", "—", "—",
                            "检测失败", reason, "—", child.getAbsolutePath(), "代码证据待核"}, null, 0, 0, 1, reason);
        }
    }

    /**
     * A slow class/JAR/DLL metadata read must not block an entire parent-directory scan.
     * The operation is read-only. A bounded number of daemon probes may outlive a
     * timeout if a Windows filesystem call is uninterruptible; no writes are issued.
     */
    static <T> T runBoundedBatchInspection(Callable<T> inspection, long timeoutMillis) throws Exception {
        if (timeoutMillis <= 0L) throw new IllegalArgumentException("timeoutMillis");
        if (!BATCH_SCAN_INSPECTION_PERMITS.tryAcquire()) {
            throw new TimeoutException("已有 4 个超时的检测线程尚未退出，跳过深度检测");
        }
        final FutureTask<T> future = new FutureTask<T>(inspection);
        Thread worker = new Thread(() -> {
            try { future.run(); }
            finally { BATCH_SCAN_INSPECTION_PERMITS.release(); }
        }, "LicenseRecover-BatchInspect-" + BATCH_SCAN_THREAD_IDS.incrementAndGet());
        worker.setDaemon(true);
        try {
            worker.start();
        } catch (RuntimeException ex) {
            BATCH_SCAN_INSPECTION_PERMITS.release();
            throw ex;
        }
        try {
            return future.get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw ex;
        } catch (InterruptedException ex) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw ex;
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            throw new RuntimeException(cause);
        }
    }

    private AppInfo currentInfo = AppInfo.unknown(null);

    public static void main(String[] args) {
        LicenseRecoverLocalLogin.require();
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        System.setProperty("sun.java2d.dpiaware", "true");
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignore) { }
        installReadableFont();
        SwingUtilities.invokeLater(() -> new LicenseRecoverModernGUI().show());
    }

    private static void installReadableFont() {
        String family = "Dialog";
        try {
            List<String> installed = Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            for (String candidate : new String[]{"Microsoft YaHei UI", "Microsoft YaHei", "微软雅黑", "SimSun"}) {
                if (installed.contains(candidate)) { family = candidate; break; }
            }
        } catch (Exception ignore) { }
        Font font = new Font(family, Font.PLAIN, 13);
        for (Object key : new Object[]{"Button.font", "CheckBox.font", "Label.font", "RadioButton.font",
                "TextField.font", "TextArea.font", "Table.font", "TableHeader.font", "TabbedPane.font",
                "TitledBorder.font", "OptionPane.font"}) {
            UIManager.put(key, font);
        }
    }

    private void show() {
        frame = new JFrame("ITMC 离线授权恢复工具");
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(900, 680));

        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        root.add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("单个应用", buildSinglePanel());
        tabs.addTab("批量应用", buildBatchPanel());
        root.add(tabs, BorderLayout.CENTER);
        root.add(buildLogPanel(), BorderLayout.SOUTH);

        frame.setContentPane(root);
        frame.pack();
        frame.setSize(980, 760);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private JComponent buildHeader() {
        JPanel panel = new JPanel(new BorderLayout(8, 0));
        JLabel title = new JLabel("ITMC LicenseRecover");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JLabel subtitle = new JLabel("应用管理与只读诊断");
        subtitle.setForeground(new Color(0x666666));
        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(title);
        text.add(subtitle);

        badge.setOpaque(true);
        badge.setForeground(Color.WHITE);
        badge.setBackground(new Color(0x8b949e));
        badge.setBorder(new EmptyBorder(5, 12, 5, 12));
        badge.setFont(badge.getFont().deriveFont(Font.BOLD));
        panel.add(text, BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        JButton backup = new JButton("整目录备份…");
        backup.setToolTipText("选择一个或多个软件目录，逐个创建并校验副本");
        backup.addActionListener(event -> chooseBackupFolders());
        JButton open = new JButton("打开备份目录");
        open.addActionListener(event -> {
            try {
                java.nio.file.Path root = ApplicationFolderBackup.destination(toolDir().toPath());
                java.awt.Desktop.getDesktop().open(java.nio.file.Files.createDirectories(root).toFile());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, ex.getMessage(), "无法打开备份目录", JOptionPane.ERROR_MESSAGE);
            }
        });
        actions.add(backup);
        actions.add(open);
        actions.add(badge);
        panel.add(actions, BorderLayout.EAST);
        return panel;
    }

    private void chooseBackupFolders() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择软件根目录（可多选）");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setMultiSelectionEnabled(true);
        String current = appRootField.getText().trim();
        if (!current.isEmpty()) chooser.setCurrentDirectory(new File(current).getAbsoluteFile().getParentFile());
        if (chooser.showDialog(frame, "选择目录") != JFileChooser.APPROVE_OPTION) return;
        File[] folders = chooser.getSelectedFiles();
        if (folders.length == 0) return;
        File home = toolDir();
        JTextArea paths = new JTextArea(6, 48);
        paths.setEditable(false);
        for (File folder : folders) paths.append(folder.getAbsolutePath() + "\n");
        paths.setCaretPosition(0);
        Object[] review = {"将复制以下 " + folders.length + " 个目录，包括其中的配置、日志和历史文件。",
                new JScrollPane(paths), "保存到 " + new File(home, "backups"),
                "复制期间请暂停文件写入。遇到目录链接或不可读文件时，该项将失败。"};
        if (JOptionPane.showConfirmDialog(frame, review, "确认整目录备份",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        JDialog dialog = new JDialog(frame, "整目录备份", true);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JProgressBar progress = new JProgressBar(0, folders.length);
        progress.setStringPainted(true);
        progress.setString("正在准备…");
        JPanel body = new JPanel(new BorderLayout(8, 12));
        body.setBorder(new EmptyBorder(18, 22, 18, 22));
        body.add(new JLabel("正在复制文件并逐个校验 SHA-256"), BorderLayout.NORTH);
        body.add(progress, BorderLayout.CENTER);
        dialog.setContentPane(body);
        dialog.setSize(470, 135);
        dialog.setLocationRelativeTo(frame);
        new SwingWorker<Integer, Integer>() {
            protected Integer doInBackground() {
                int success = 0;
                for (int i = 0; i < folders.length; i++) {
                    publish(i);
                    File folder = folders[i];
                    try {
                        java.nio.file.Path saved = ApplicationFolderBackup.copy(folder.toPath(), home.toPath());
                        success++;
                        SwingUtilities.invokeLater(() -> appendLog("[目录备份] 已校验 " + saved + "\n"));
                    } catch (Exception ex) {
                        SwingUtilities.invokeLater(() -> appendLog("[目录备份] 失败 " + folder + "  " + ex.getMessage() + "\n"));
                    }
                }
                return success;
            }
            protected void process(java.util.List<Integer> updates) {
                int index = updates.get(updates.size() - 1);
                progress.setValue(index);
                progress.setString((index + 1) + " / " + folders.length + "    " + folders[index].getName());
            }
            protected void done() {
                dialog.dispose();
                try {
                    int ok = get();
                    JOptionPane.showMessageDialog(frame, "已备份 " + ok + " 个目录，失败 " +
                            (folders.length - ok) + " 个。详情见日志。", "整目录备份",
                            ok == folders.length ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, ex.toString(), "备份中断", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
        dialog.setVisible(true);
    }

    private JComponent buildSinglePanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(8, 4, 8, 4));

        JPanel path = new JPanel(new BorderLayout(6, 0));
        appRootField.setName("LicenseRecoverAppRoot");
        path.setBorder(BorderFactory.createTitledBorder("应用目录"));
        path.add(appRootField, BorderLayout.CENTER);
        JPanel pathButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton browse = new JButton("选择...");
        browse.addActionListener(this::browseSingle);
        detectButton.addActionListener(e -> detectCurrent());
        pathButtons.add(browse);
        pathButtons.add(detectButton);
        path.add(pathButtons, BorderLayout.EAST);
        panel.add(path);
        panel.add(Box.createVerticalStrut(8));

        panel.add(buildDetectionCard());
        panel.add(Box.createVerticalStrut(8));
        panel.add(buildRecommendedCard());
        panel.add(Box.createVerticalStrut(8));

        showAdvanced.addActionListener(e -> {
            advancedPanel.setVisible(showAdvanced.isSelected());
            frame.pack();
            frame.setSize(Math.max(frame.getWidth(), 980), Math.max(frame.getHeight(), 760));
        });
        JPanel advancedToggle = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        advancedToggle.add(showAdvanced);
        panel.add(advancedToggle);
        advancedPanel = buildAdvancedPanel();
        advancedPanel.setVisible(false);
        panel.add(advancedPanel);
        panel.add(Box.createVerticalGlue());

        return new JScrollPane(panel);
    }

    private JComponent buildDetectionCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBorder(BorderFactory.createTitledBorder("检测结果"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 6, 3, 6);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        addSummaryRow(card, c, 0, "类型", typeValue);
        addSummaryRow(card, c, 1, "SoftVersionID", versionValue);
        addSummaryRow(card, c, 2, "应用根目录", rootValue);
        addSummaryRow(card, c, 3, "建议", recommendationValue);
        return card;
    }

    private void addSummaryRow(JPanel panel, GridBagConstraints c, int row, String name, JLabel value) {
        c.gridy = row;
        c.gridx = 0;
        c.weightx = 0;
        JLabel label = new JLabel(name + ":");
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        panel.add(label, c);
        c.gridx = 1;
        c.weightx = 1;
        panel.add(value, c);
    }

    private JComponent buildRecommendedCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setName("LicenseRecoverRecommendedCard");
        card.setBorder(BorderFactory.createTitledBorder("常用操作"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 6, 5, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0; c.gridy = 0; c.weightx = 0;
        card.add(new JLabel("产品号覆盖:"), c);
        c.gridx = 1; c.weightx = 1;
        productField.setToolTipText("留空时由 CLI 自动识别；仅特殊产品需要手动填写");
        card.add(productField, c);
        c.gridx = 2; c.weightx = 0;
        way1Button.addActionListener(e -> runWay1());
        card.add(way1Button, c);

        c.gridx = 0; c.gridy = 1; c.weightx = 0;
        card.add(new JLabel("注册申请号:"), c);
        c.gridx = 1; c.weightx = 1;
        seqField.setToolTipText("ASP.NET / DS01xx 请先从应用本地注册页取得申请号");
        card.add(seqField, c);
        c.gridx = 2; c.weightx = 0;
        genButton.addActionListener(e -> generateCode());
        card.add(genButton, c);

        c.gridx = 0; c.gridy = 2; c.weightx = 0;
        card.add(new JLabel("离线授权码:"), c);
        c.gridx = 1; c.weightx = 1;
        codeField.setEditable(false);
        card.add(codeField, c);
        c.gridx = 2; c.weightx = 0;
        copyButton.setEnabled(false);
        copyButton.addActionListener(e -> copyCode());
        card.add(copyButton, c);

        c.gridx = 0; c.gridy = 3; c.gridwidth = 1; c.weightx = 0;
        card.add(new JLabel("手动 RegStr:"), c);
        c.gridx = 1; c.gridwidth = 2; c.weightx = 1;
        manualRegStrField.setToolTipText("旧版 Java 注册页的完整 RegStr；必须与目标协议一致，不填默认值");
        card.add(manualRegStrField, c);

        c.gridx = 0; c.gridy = 4; c.gridwidth = 3; c.weightx = 1;
        card.add(manualCodeModeCheck, c);

        c.gridx = 0; c.gridy = 5; c.gridwidth = 3; c.weightx = 1;
        JPanel opts = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        opts.add(backupCheck);
        opts.add(blockNetCheck);
        opts.add(dryRunCheck);
        card.add(opts, c);
        return card;
    }

    private JPanel buildAdvancedPanel() {
        JPanel card = new JPanel(new BorderLayout(6, 6));
        card.setBorder(BorderFactory.createTitledBorder("高级 / 只读诊断"));
        JLabel warning = new JLabel("仅扫描，不修改应用字节码、DLL 或授权文件。" );
        warning.setForeground(new Color(0xa15c00));
        card.add(warning, BorderLayout.NORTH);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        scanButton.addActionListener(e -> scanNet());
        buttons.add(scanButton);
        card.add(buttons, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildBatchPanel() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(8, 4, 8, 4));

        JPanel top = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.gridy = 0; c.weightx = 0;
        top.add(new JLabel("父目录:"), c);
        c.gridx = 1; c.weightx = 1;
        top.add(batchRootField, c);
        c.gridx = 2; c.weightx = 0;
        JButton browse = new JButton("选择...");
        browse.addActionListener(this::browseBatch);
        top.add(browse, c);
        c.gridx = 3;
        batchScanButton.addActionListener(e -> scanBatch());
        top.add(batchScanButton, c);

        ButtonGroup group = new ButtonGroup();
        group.add(batchWay1);
        group.add(batchCleanup);
        c.gridx = 0; c.gridy = 1; c.weightx = 0;
        top.add(new JLabel("操作:"), c);
        c.gridx = 1; c.gridwidth = 2; c.weightx = 1;
        JPanel methods = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        methods.add(batchWay1);
        methods.add(batchCleanup);
        top.add(methods, c);
        c.gridx = 3; c.gridwidth = 1; c.weightx = 0;
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        batchRunButton.addActionListener(e -> runBatch());
        batchCancelButton.setEnabled(false);
        batchCancelButton.addActionListener(e -> cancelBatch());
        actions.add(batchRunButton);
        actions.add(batchCancelButton);
        top.add(actions, c);

        c.gridx = 0; c.gridy = 2; c.gridwidth = 1; c.weightx = 0;
        top.add(new JLabel("选项:"), c);
        c.gridx = 1; c.gridwidth = 3; c.weightx = 1;
        JPanel batchOptions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        batchOptions.add(batchBackupCheck);
        batchOptions.add(batchBlockNetCheck);
        batchOptions.add(batchDryRunCheck);
        batchOptions.add(Box.createHorizontalStrut(12));
        batchOptions.add(new JLabel("清理时每个原文件保留最近"));
        batchCleanupKeep.setPreferredSize(new Dimension(58, batchCleanupKeep.getPreferredSize().height));
        batchCleanupKeep.setToolTipText("仅用于‘批量删除备份’；0 表示删除全部受管理备份");
        batchOptions.add(batchCleanupKeep);
        batchOptions.add(new JLabel("份"));
        top.add(batchOptions, c);

        batchWay1.addActionListener(e -> updateBatchOperationUi());
        batchCleanup.addActionListener(e -> updateBatchOperationUi());
        updateBatchOperationUi();
        root.add(top, BorderLayout.NORTH);

        batchTable.setFillsViewportHeight(true);
        batchTable.setRowHeight(Math.max(batchTable.getRowHeight(), 27));
        batchTable.getTableHeader().setReorderingAllowed(false);
        batchTable.setAutoCreateRowSorter(true);
        batchTable.getColumnModel().getColumn(BATCH_COL_SELECTED).setMaxWidth(65);
        batchTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        batchTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = new int[]{52, 120, 170, 105, 95, 115, 180, 200, 210, 460, 85, 320, 260, 245};
        for (int i = 0; i < widths.length; i++) batchTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        // Change only the presentation order. Inspection rows, background updates
        // and recovery selection continue to use the stable model-column indices.
        batchTable.moveColumn(batchTable.convertColumnIndexToView(BATCH_COL_LICENSE_STATE), 2);
        batchTable.moveColumn(batchTable.convertColumnIndexToView(BATCH_COL_CODE_EVIDENCE), 3);
        batchTable.moveColumn(batchTable.convertColumnIndexToView(BATCH_COL_VERIFY), 4);
        batchTable.moveColumn(batchTable.convertColumnIndexToView(BATCH_COL_PEERS), 4);
        // Color is driven by current evidence, never by historical tool operations.
        batchTable.setDefaultRenderer(String.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean selected, boolean focused, int viewRow, int viewColumn) {
                Component component = super.getTableCellRendererComponent(table, value,
                        selected, focused, viewRow, viewColumn);
                applyBatchEvidenceColors(table, component, selected, viewRow);
                return component;
            }
        });
        final TableCellRenderer checkboxRenderer = batchTable.getDefaultRenderer(Boolean.class);
        batchTable.setDefaultRenderer(Boolean.class, (table, value, selected, focused, viewRow, viewColumn) -> {
            Component component = checkboxRenderer.getTableCellRendererComponent(
                    table, value, selected, focused, viewRow, viewColumn);
            applyBatchEvidenceColors(table, component, selected, viewRow);
            return component;
        });
        JPanel results = new JPanel(new BorderLayout(0, 5));
        results.add(new JScrollPane(batchTable), BorderLayout.CENTER);
        JLabel legend = new JLabel("绿色=入口可用   蓝色=局部或原生证据   紫色=Patch 证据   白色=原生无效或无本地授权记录   琥珀=入口拒绝   灰色=未验证   红色=检测错误");
        legend.setFont(legend.getFont().deriveFont(11f));
        legend.setBorder(new EmptyBorder(3, 7, 3, 7));
        results.add(legend, BorderLayout.SOUTH);
        root.add(results, BorderLayout.CENTER);

        batchProgress.setStringPainted(true);
        batchProgress.setString("未开始");
        root.add(batchProgress, BorderLayout.SOUTH);
        return root;
    }

    /** Selection is based on current scan evidence, not prior tool execution history. */
    private static void applyBatchEvidenceColors(JTable table, Component component,
                                                  boolean selected, int viewRow) {
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object raw = table.getModel().getValueAt(modelRow, BATCH_COL_LICENSE_STATE);
        String state = raw == null ? "" : raw.toString();
        Color background;
        Color foreground;
        LicenseRecoverLicenseState.VisualStatus visual = LicenseRecoverLicenseState.visualStatus(state);
        if (visual == LicenseRecoverLicenseState.VisualStatus.VERIFIED_USABLE) {
            background = new Color(205, 239, 210);
            foreground = new Color(20, 75, 37);
        } else if (visual == LicenseRecoverLicenseState.VisualStatus.NATIVE_VALID_ONLY
                || visual == LicenseRecoverLicenseState.VisualStatus.LOCAL_EVIDENCE_ONLY) {
            background = new Color(224, 236, 250);
            foreground = new Color(30, 64, 105);
        } else if (visual == LicenseRecoverLicenseState.VisualStatus.CODE_PATCHED_ONLY) {
            background = new Color(236, 230, 247);
            foreground = new Color(75, 48, 112);
        } else if (visual == LicenseRecoverLicenseState.VisualStatus.NATIVE_INVALID
                || visual == LicenseRecoverLicenseState.VisualStatus.NO_LOCAL_RECORD) {
            background = Color.WHITE;
            foreground = Color.BLACK;
        } else if (visual == LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED) {
            background = new Color(255, 244, 214);
            foreground = new Color(117, 79, 22);
        } else if (visual == LicenseRecoverLicenseState.VisualStatus.SCAN_ERROR) {
            background = new Color(165, 45, 45);
            foreground = Color.WHITE;
        } else {
            background = new Color(241, 243, 246);
            foreground = new Color(55, 65, 81);
        }
        // Keep evidence colors visible even when selecting rows.
        component.setBackground(background);
        component.setForeground(foreground);
        if (component instanceof JComponent) ((JComponent) component).setOpaque(true);
        if (component instanceof JCheckBox) {
            JCheckBox checkbox = (JCheckBox) component;
            checkbox.setHorizontalAlignment(SwingConstants.CENTER);
            checkbox.setBorderPainted(false);
        }
    }

    private void updateBatchOperationUi() {
        boolean cleanup = batchCleanup.isSelected();
        batchBackupCheck.setEnabled(!cleanup);
        batchBlockNetCheck.setEnabled(!cleanup);
        batchDryRunCheck.setEnabled(!cleanup);
        batchCleanupKeep.setEnabled(cleanup);
        batchRunButton.setText(cleanup ? "批量删除备份" : "批量执行");
        batchRunButton.setToolTipText(cleanup
                ? "扫描所选父目录并清理 LicenseRecover 管理的历史备份"
                : null);
    }

    private JComponent buildLogPanel() {
        logArea.setName("LicenseRecoverLogArea");
        JPanel panel = new JPanel(new BorderLayout(6, 4));
        panel.setBorder(BorderFactory.createTitledBorder("运行日志"));
        logArea.setEditable(false);
        logArea.setRows(7);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        final JScrollPane logScroll = new JScrollPane(logArea);
        final JToggleButton logToggle = new JToggleButton("展开运行日志");
        logToggle.setToolTipText("按需查看完整执行日志，不影响日志记录");
        logScroll.setVisible(false);
        logToggle.addActionListener(e -> {
            boolean expanded = logToggle.isSelected();
            logScroll.setVisible(expanded);
            logToggle.setText(expanded ? "收起运行日志" : "展开运行日志");
            panel.revalidate();
            panel.repaint();
        });
        JPanel logHeader = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        logHeader.add(logToggle);
        panel.add(logHeader, BorderLayout.NORTH);
        panel.add(logScroll, BorderLayout.CENTER);
        statusLabel.setBorder(new EmptyBorder(2, 2, 0, 2));
        panel.add(statusLabel, BorderLayout.SOUTH);
        return panel;
    }

    private void browseSingle(ActionEvent event) {
        File selected = chooseDirectory(appRootField.getText());
        if (selected != null) {
            appRootField.setText(selected.getAbsolutePath());
            detectCurrent();
        }
    }

    private void browseBatch(ActionEvent event) {
        File selected = chooseDirectory(batchRootField.getText());
        if (selected != null) batchRootField.setText(selected.getAbsolutePath());
    }

    private File chooseDirectory(String current) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (current != null && !current.trim().isEmpty()) chooser.setSelectedFile(new File(current.trim()));
        return chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
    }

    private AppInfo detectCurrent() {
        String path = appRootField.getText().trim();
        currentInfo = AppDetector.detect(path.isEmpty() ? null : new File(path));
        if (!currentInfo.isDetected()) {
            badge.setText("待检测");
            badge.setBackground(new Color(0x8b949e));
            typeValue.setText("未识别");
            versionValue.setText("—");
            rootValue.setText("—");
            recommendationValue.setText("未找到 ITMC Java / .NET 授权结构");
            setStatus("未识别到有效应用", false);
            return currentInfo;
        }

        if (currentInfo.type == AppInfo.Type.DOTNET) {
            badge.setText(".NET");
            badge.setBackground(new Color(0x8250df));
            typeValue.setText(".NET / ASP.NET");
        } else {
            badge.setText("Java");
            badge.setBackground(new Color(0x0969da));
            typeValue.setText("Java Web");
        }
        versionValue.setText(empty(currentInfo.softVersionId) ? "未读取到" : currentInfo.softVersionId);
        rootValue.setText(currentInfo.appRoot == null ? "—" : currentInfo.appRoot.getAbsolutePath());
        recommendationValue.setText(recommendationFor(currentInfo));
        setStatus("检测完成", true);
        appendLog("[识别] " + typeValue.getText() + "，SoftVersionID="
                + (empty(currentInfo.softVersionId) ? "未知" : currentInfo.softVersionId) + "\n");
        return currentInfo;
    }

    private String recommendationFor(AppInfo info) {
        if (info.type == AppInfo.Type.DOTNET && info.softVersionId != null
                && info.softVersionId.toUpperCase().matches("DS01\\d{2}")) {
            return "DS01xx 旧协议：优先使用方式二，在本地注册页取得申请号后生成授权码";
        }
        if (info.type == AppInfo.Type.DOTNET) {
            return ".NET：方式一用于阻止自动联网；方式二生成离线授权码";
        }
        return "Java：优先使用方式一写入本地授权；也可用方式二走本地注册页";
    }

    private void runWay1() {
        AppInfo info = requireDetected();
        if (info == null) return;
        runAsync("方式一", () -> runWay1For(info));
    }

    private OperationResult runWay1For(AppInfo info) {
        if (info.type == AppInfo.Type.JAVA) {
            boolean preview = dryRunCheck.isSelected();
            LicenseRecoverModernGUIAutoRecovery.Result result =
                    LicenseRecoverModernGUIAutoRecovery.recover(info.appRoot, backupCheck.isSelected(),
                            blockNetCheck.isSelected(), preview, this::appendLog);
            if (!result.success) return OperationResult.failed(result.message, 1);
            return preview ? OperationResult.preview(result.message) : OperationResult.success(result.message);
        }
        File cli = cliJar();
        if (!cli.isFile()) return OperationResult.failed("未找到 LicenseRecover.jar", 1);
        List<String> cmd = new ArrayList<String>();
        cmd.add(javaExe());
        cmd.add("-Dfile.encoding=UTF-8");
        if (info.type == AppInfo.Type.DOTNET) {
            cmd.add("-jar");
            cmd.add(cli.getAbsolutePath());
            cmd.add("--block-net");
            cmd.add(info.appRoot.getAbsolutePath());
            if (dryRunCheck.isSelected()) cmd.add("--dry-run");
            if (!backupCheck.isSelected()) cmd.add("--no-backup");
        } else {
            cmd.add("-cp");
            cmd.add(info.libDir.getAbsolutePath() + File.separator + "*" + File.pathSeparator + cli.getAbsolutePath());
            cmd.add("LicenseRecover");
            cmd.add(info.appRoot.getAbsolutePath());
            String product = productField.getText().trim();
            if (!product.isEmpty()) { cmd.add("-p"); cmd.add(product); }
            if (dryRunCheck.isSelected()) cmd.add("--dry-run");
            if (!backupCheck.isSelected()) cmd.add("--no-backup");
            if (!blockNetCheck.isSelected()) cmd.add("--no-block-net");
        }
        return ProcessRunner.run(cmd, this::appendLog, PROCESS_TIMEOUT_SECONDS);
    }

    private void generateCode() {
        final boolean manual = manualCodeModeCheck.isSelected();
        final String seq = seqField.getText().trim();
        final String product = productField.getText().trim();
        final String regStr = manualRegStrField.getText().trim();
        // Manual mode must not call detectCurrent() or requireDetected().
        if (manual && (seq.isEmpty() || product.isEmpty() || regStr.isEmpty())) {
            JOptionPane.showMessageDialog(frame,
                    "手动方式二必须同时填写注册申请号、产品号覆盖和手动 RegStr。\\n"
                    + "此入口仅适用于旧版 Java 本地注册协议，不会从申请号猜测产品族或 RegStr。",
                    "缺少手动协议参数", JOptionPane.WARNING_MESSAGE);
            return;
        }
        final AppInfo info;
        if (manual) {
            info = null;
        } else {
            info = currentInfo != null && currentInfo.isDetected() ? currentInfo : detectCurrent();
            if (!info.isDetected()) return;
        }
        codeField.setText("");
        copyButton.setEnabled(false);
        runAsync(manual ? "方式二（手动）" : "方式二（目录识别）", () -> {
            File cli = cliJar();
            if (!cli.isFile()) return OperationResult.failed("未找到 LicenseRecover.jar", 1);
            List<String> cmd = new ArrayList<String>();
            cmd.add(javaExe());
            cmd.add("-Dfile.encoding=UTF-8");
            if (manual) {
                // No selected application classpath in manual mode. The bundled
                // GUI JAR supplies the legacy protocol's itmc.regedit classes.
                File protocolJar = new File(cli.getParentFile(), "LicenseRecoverGUI.jar");
                if (!protocolJar.isFile())
                    return OperationResult.failed("手动模式缺少 LicenseRecoverGUI.jar 协议运行库", 2);
                cmd.add("-cp");
                cmd.add(cli.getAbsolutePath() + File.pathSeparator + protocolJar.getAbsolutePath());
                cmd.add("LicenseRecover");
                cmd.add("--gencode-manual");
                cmd.add("--seq"); cmd.add(seq);
                cmd.add("--product"); cmd.add(product);
                cmd.add("--regstr"); cmd.add(regStr);
            } else {
                if (info.type == AppInfo.Type.JAVA) {
                    cmd.add("-cp");
                    cmd.add(info.libDir.getAbsolutePath() + File.separator + "*" + File.pathSeparator + cli.getAbsolutePath());
                    cmd.add("LicenseRecover");
                    cmd.add("--gencode");
                    cmd.add(info.appRoot.getAbsolutePath());
                } else {
                    cmd.add("-jar");
                    cmd.add(cli.getAbsolutePath());
                    cmd.add("--gencode");
                    cmd.add(info.binDir.getAbsolutePath());
                }
                if (!seq.isEmpty()) { cmd.add("--seq"); cmd.add(seq); }
                if (!product.isEmpty()) { cmd.add("--product"); cmd.add(product); }
            }

            StringBuilder capture = new StringBuilder();
            Consumer<String> sink = line -> { capture.append(line); appendLog(line); };
            OperationResult result = ProcessRunner.run(cmd, sink, PROCESS_TIMEOUT_SECONDS);
            if (result.isSuccess()) {
                Matcher matcher = GENERATED_CODE_PATTERN.matcher(capture.toString());
                String found = null;
                while (matcher.find()) found = matcher.group(1);
                if (found != null) {
                    final String code = found;
                    SwingUtilities.invokeLater(() -> {
                        codeField.setText(code);
                        codeField.setCaretPosition(0);
                        copyButton.setEnabled(true);
                    });
                } else {
                    return OperationResult.failed("程序未返回有效的离线授权码，请查看日志", 2);
                }
            }
            return result;
        });
    }

    private void copyCode() {
        String code = codeField.getText().trim();
        if (code.isEmpty()) return;
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(code), null);
            setStatus("授权码已复制", true);
        } catch (Exception ex) {
            appendLog("[错误] 复制失败: " + ex.getMessage() + "\n");
            setStatus("复制失败", false);
        }
    }

    private void scanNet() {
        AppInfo info = requireDetected();
        if (info == null) return;
        runAsync("只读扫描", () -> runNetFor(info));
    }

    private OperationResult runNetFor(AppInfo info) {
        File cli = cliJar();
        if (!cli.isFile()) return OperationResult.failed("未找到 LicenseRecover.jar", 1);
        List<String> cmd = new ArrayList<String>();
        cmd.add(javaExe());
        cmd.add("-Dfile.encoding=UTF-8");
        if (info.type == AppInfo.Type.DOTNET) {
            cmd.add("-jar");
        } else {
            cmd.add("-cp");
        }
        cmd.add(cli.getAbsolutePath());
        if (info.type != AppInfo.Type.DOTNET) cmd.add("LicenseRecover");
        cmd.add("--scan-net");
        cmd.add((info.type == AppInfo.Type.DOTNET ? info.binDir : info.appRoot).getAbsolutePath());
        cmd.add("--dry-run");
        return ProcessRunner.run(cmd, this::appendLog, PROCESS_TIMEOUT_SECONDS);
    }

    private void scanBatch() {
        scanBatch(false);
    }

    private void scanBatch(final boolean runAfterScan) {
        if (batchWorker != null && !batchWorker.isDone()) {
            setStatus("已有批量任务正在进行，请先等待或取消当前任务", false);
            return;
        }

        final File parent = new File(batchRootField.getText().trim());
        if (!parent.isDirectory()) {
            setStatus("批量父目录无效", false);
            return;
        }
        batchTargets.clear();
        batchModel.setRowCount(0);
        batchPeers=null;
        batchProgress.setIndeterminate(true);
        batchProgress.setString("正在读取子目录...");
        batchScanButton.setEnabled(false);
        batchRunButton.setEnabled(false);
        batchCancelButton.setEnabled(true);
        setStatusInfo("正在读取子目录，可随时取消");

        batchWorker = new SwingWorker<Void, BatchScanRow>() {
            private int detectedCount;
            private int skippedCount;
            private int errorCount;
            private int total;
            private String listingError;
            private boolean emptyDirectory;
            private final LicenseRecoverReadOnlyModuleGrouping.Peers peers = new LicenseRecoverReadOnlyModuleGrouping.Peers();

            protected Void doInBackground() {
                // Directory enumeration can block on Windows; keep it off the EDT.
                File[] children = parent.listFiles(File::isDirectory);
                if (isCancelled()) return null;
                if (children == null) {
                    listingError = "无法读取批量父目录，请检查目录权限或磁盘状态";
                    return null;
                }
                total = children.length;
                appendLog("[批量扫描] 已枚举 " + total + " 个子目录，开始排序。\n");
                Arrays.sort(children);
                appendLog("[批量扫描] 子目录排序完成。\n");
                if (total == 0) {
                    emptyDirectory = true;
                    return null;
                }
                SwingUtilities.invokeLater(() -> {
                    if (isCancelled()) return;
                    batchProgress.setIndeterminate(false);
                    batchProgress.setMinimum(0);
                    batchProgress.setMaximum(total);
                    batchProgress.setValue(0);
                    batchProgress.setString("准备扫描：0 / " + total);
                    setStatusInfo("正在扫描子目录：0 / " + total);
                });
                appendLog("[批量扫描] 开始扫描 " + total + " 个子目录。\n");
                for (int i = 0; i < children.length; i++) {
                    if (isCancelled()) break;
                    final File child = children[i];
                    final int current = i + 1;
                    final int completedBefore = i;
                    SwingUtilities.invokeLater(() -> {
                        if (isCancelled()) return;
                        int percent = total == 0 ? 100 : (completedBefore * 100 / total);
                        batchProgress.setValue(completedBefore);
                        batchProgress.setString("已完成 " + completedBefore + " / " + total
                                + " (" + percent + "%)，正在扫描：" + child.getName());
                        setStatusInfo("正在扫描：" + child.getName() + "（" + current + " / " + total + "）");
                    });

                    appendLog("[批量扫描] 检测 " + current + "/" + total + ": " + child.getName() + "\n");
                    BatchScanInspection inspection;
                    try {
                        inspection = runBoundedBatchInspection(
                                () -> inspectBatchDirectory(child),
                                BATCH_SCAN_DIRECTORY_TIMEOUT_MILLIS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        break;
                    } catch (TimeoutException ex) {
                        inspection = BatchScanInspection.failed(child,
                                "检测超时（" + (BATCH_SCAN_DIRECTORY_TIMEOUT_MILLIS / 1000L)
                                + " 秒），本目录未产生授权结论；其他目录继续扫描");
                    } catch (Exception ex) {
                        String msg = ex.getMessage();
                        inspection = BatchScanInspection.failed(child,
                                ex.getClass().getSimpleName()
                                + (msg == null ? "" : ": " + msg));
                    }
                    if (isCancelled()) break;
                    detectedCount += inspection.detected;
                    skippedCount += inspection.skipped;
                    errorCount += inspection.errors;
                    if (inspection.diagnostic != null) {
                        appendLog("[批量扫描] " + child.getName() + ": "
                                + inspection.diagnostic + "\n");
                    }
                    publish(new BatchScanRow(inspection.target, inspection.cells, inspection.registrationModuleKey, current, total,
                            detectedCount, skippedCount, errorCount, child.getName()));
                }
                return null;
            }

            protected void process(List<BatchScanRow> chunks) {
                for (BatchScanRow row : chunks) {
                    batchTargets.add(row.target);
                    Object[] selectableCells = new Object[row.cells.length + 1];
                    selectableCells[0] = Boolean.valueOf(row.target != null && row.target.type != BatchTarget.Type.NONE
                            && LicenseRecoverLicenseState.selectedByDefault(String.valueOf(row.cells[7])));
                    System.arraycopy(row.cells, 0, selectableCells, 1, row.cells.length);
                    batchModel.addRow(selectableCells);
                    peers.add(row.name,row.registrationModuleKey);
                    batchProgress.setMaximum(Math.max(1, row.total));
                    batchProgress.setValue(row.completed);
                    int percent = row.total == 0 ? 100 : (row.completed * 100 / row.total);
                    batchProgress.setString("扫描 " + row.completed + " / " + row.total
                            + " (" + percent + "%)；识别 " + row.detected
                            + "，未识别 " + row.skipped + "，异常 " + row.errors
                            + "；刚完成：" + row.name);
                }
            }

            protected void done() {
                boolean cancelled = isCancelled();
                Throwable scanFailure = null;
                if (!cancelled) {
                    try {
                        get(); // Surface exceptions from doInBackground instead of reporting success.
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        scanFailure = ex;
                    } catch (ExecutionException ex) {
                        scanFailure = ex.getCause() == null ? ex : ex.getCause();
                    } catch (java.util.concurrent.CancellationException ex) {
                        cancelled = true;
                    }
                }
                batchScanButton.setEnabled(true);
                // Never allow execution of an incomplete or cancelled scan.
                batchRunButton.setEnabled(true); // allow scan-before-run and cleanup workflows
                batchCancelButton.setEnabled(false);

                int processed = batchTargets.size();
                if (cancelled) {
                    batchProgress.setValue(processed);
                    batchProgress.setString("扫描已取消：已完成 " + processed + " / " + total);
                    statusLabel.setText("批量扫描已取消（已完成 " + processed + " / " + total + "）");
                    statusLabel.setForeground(new Color(0x57606a));
                    appendLog("[批量扫描] 已取消，完成 " + processed + " / " + total + " 个目录。\n");
                } else if (scanFailure != null) {
                    batchProgress.setIndeterminate(false);
                    batchProgress.setString("扫描失败：后台任务异常退出");
                    String reason = scanFailure.getClass().getSimpleName() + ": "
                            + String.valueOf(scanFailure.getMessage());
                    setStatus("批量扫描失败：" + reason, false);
                    appendLog("[批量扫描] 后台任务异常：" + reason + "\n");
                    batchTargets.clear();
                    batchModel.setRowCount(0);
                } else if (listingError != null) {
                    batchProgress.setIndeterminate(false);
                    batchProgress.setString("目录读取失败");
                    setStatus(listingError, false);
                    appendLog("[批量扫描] " + listingError + "\n");
                } else if (emptyDirectory) {
                    batchProgress.setIndeterminate(false);
                    batchProgress.setString("扫描完成：0 个目录");
                    setStatus("批量扫描完成：父目录下没有子目录", true);
                } else if (detectedCount + skippedCount + errorCount != total) {
                    batchProgress.setIndeterminate(false);
                    batchProgress.setString("扫描结果不完整，已拒绝执行");
                    setStatus("扫描结果不完整：处理 " + (detectedCount + skippedCount + errorCount)
                            + " / " + total + "，请查看日志", false);
                    appendLog("[批量扫描] 结果数量不匹配：已处理 "
                            + (detectedCount + skippedCount + errorCount) + " / " + total + "\n");
                    batchTargets.clear();
                    batchModel.setRowCount(0);
                } else {
                    batchPeers=peers;
                    for(int i=0;i<batchModel.getRowCount();i++)
                        batchModel.setValueAt(peers.describe(i,false),i,BATCH_COL_PEERS);
                    batchProgress.setValue(total);
                    batchProgress.setString("扫描完成：" + total + " 个目录；识别 " + detectedCount
                            + "，未识别 " + skippedCount + "，异常 " + errorCount);
                    setStatus(errorCount == 0 ? "批量扫描完成" : "批量扫描完成（存在检测异常）",
                            errorCount == 0);
                    appendLog("[批量扫描] 完成：" + total + " 个目录；识别 " + detectedCount
                            + "，未识别 " + skippedCount + "，异常 " + errorCount + "。\n");
                }

                if (cancelled) {
                    // Discard partial results, including rows queued by SwingWorker.process().
                    batchTargets.clear();
                    batchModel.setRowCount(0);
                }
                batchWorker = null;
                if (!cancelled && scanFailure == null && listingError == null && !emptyDirectory && runAfterScan && hasExecutableBatchTargets()) {
                    SwingUtilities.invokeLater(() -> runBatch());
                }
            }
        };
        batchWorker.execute();
    }


    /** Read-only per-application inspection. Called on an independently timed daemon. */
    private BatchScanInspection inspectBatchDirectory(File child) {
        int detectedCount = 0, skippedCount = 0, errorCount = 0;
        String diagnostic = null;
        String[] registrationModuleKey = null;
        BatchTarget target;
        Object[] cells;
                    try {
                        AppInfo info = AppDetector.detectLocal(child);
                        if (info.type == AppInfo.Type.JAVA) {
                            target = BatchTarget.javaTarget(child.getName(), info.appRoot, info.libDir);
                            LicenseRecoverModernGUIJavaPlan plan = LicenseRecoverModernGUIJavaPlan.inspectReadOnly(info.appRoot);
                            boolean ptExplicitCandidate =
                                    LicenseRecoverModernGUIAutoRecovery.ptExplicitRecoveryCandidate(plan);
                            String verifyText = !plan.detected ? "待识别"
                                    : (plan.automaticRecoveryReady ? "未执行: RegisterMain 原生校验"
                                    : (ptExplicitCandidate ? "未执行: PT 恢复，原生写回后校验"
                                    : "未执行: " + plan.recoveryReadiness));
                            String statusText = !plan.detected ? "待识别"
                                    : (plan.automaticRecoveryReady ? "待处理"
                                    : (ptExplicitCandidate ? "待处理（PT待验证）" : "待确认"));
                            LicenseRecoverLicenseState licenseState =
                                    LicenseRecoverReadOnlyPatchScanner.scanApplication(info.appRoot,
                                            LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA, plan.softVersionId);
                            LicenseRecoverReadOnlyInspection.Result inspection = LicenseRecoverReadOnlyInspection.inspect(
                                    info.appRoot, info.libDir, LicenseRecoverReadOnlyPatchScanner.Runtime.JAVA,
                                    plan.softVersionId, licenseState);
                            registrationModuleKey = LicenseRecoverReadOnlyModuleGrouping.comparisons(inspection);
                            licenseState = inspection.state;
                            verifyText = inspection.summary() + "；目标原生接口：" + verifyText;
                            if (licenseState.isScanError()) {
                                // Keep the red row and the aggregate error count consistent.
                                // A failed read-only inspection is not a verified invalid license.
                                errorCount = 1;
                                statusText = "检测失败";
                                diagnostic = "只读指纹检测失败: " + licenseState.evidence;
                                verifyText += "；" + diagnostic;
                            } else if (licenseState.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED
                                    || licenseState.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL)
                                verifyText += "；只读代码比对：" + licenseState.evidence;
                            cells = new Object[]{child.getName(),
                                    plan.detected ? "Java / " + plan.generation : "Java",
                                    valueOrDash(plan.softVersionId), valueOrDash(plan.authorizationFamily),
                                    plan.runtimeProductDisplay(), plan.regStrSummary(), plan.configTargets,
                                    licenseState.display(), verifyText, statusText, info.appRoot.getAbsolutePath(), inspection.codeEvidence.display()};
                            detectedCount = errorCount == 0 ? 1 : 0;
                        } else if (info.type == AppInfo.Type.DOTNET) {
                            target = BatchTarget.dotNetTarget(child.getName(), info.binDir);
                            LicenseRecoverModernGUIAutoRecovery.Detection d =
                                    LicenseRecoverModernGUIAutoRecovery.detect(info.binDir);
                            String kind = d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_MODERN
                                    ? ".NET Modern" : ".NET Legacy";
                            boolean ds0101Ready = LicenseRecoverModernGUIAutoRecovery.supportsLegacyFamilyRecovery(d);
                            String dotNetRegStr = ds0101Ready ? d.versionId
                                    : (d.productName == null ? null
                                    : LicenseRecoverModernGUIAutoRecovery.detectDotNetRegStr(d));
                            boolean dotNetIdentityReady = d.productName != null && !d.productName.trim().isEmpty();
                            boolean dotNetRegReady = dotNetRegStr != null && !dotNetRegStr.trim().isEmpty();
                            boolean knownDs0101DllPair = "DS0101".equalsIgnoreCase(d.versionId)
                                    && LicenseRecoverModernGUIAutoRecovery.isKnownDs0101RegistrationPair(d.runtimeDir);
                            String verify = d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_MODERN
                                    ? (dotNetIdentityReady && dotNetRegReady
                                            ? "未执行: DoRegistry + CheckReInfo"
                                            : "未执行: DLL注册证据不足")
                                    : (ds0101Ready ? "未执行: 原生离线注册 + 网站校验"
                                            : "禁止自动写回：旧版 .NET 协议");
                            String dotNetStatus = d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_LEGACY
                                    ? (ds0101Ready ? "待原生校验" : "不支持自动写回")
                                    : ((!dotNetIdentityReady || !dotNetRegReady) ? "待确认" : "待处理");
                            if (knownDs0101DllPair)
                                verify = "已识别 DS0101 双 DLL 精确 SHA-256（授权未验证）";
                            LicenseRecoverLicenseState licenseState =
                                    LicenseRecoverReadOnlyPatchScanner.scanApplication(info.appRoot,
                                            LicenseRecoverReadOnlyPatchScanner.Runtime.DOTNET, d.versionId);
                            LicenseRecoverReadOnlyInspection.Result inspection = LicenseRecoverReadOnlyInspection.inspect(
                                    info.appRoot, info.binDir, LicenseRecoverReadOnlyPatchScanner.Runtime.DOTNET,
                                    d.versionId, licenseState);
                            registrationModuleKey = LicenseRecoverReadOnlyModuleGrouping.comparisons(inspection);
                            licenseState = inspection.state;
                            verify = inspection.summary() + "；目标原生接口：" + verify;
                            if (licenseState.isScanError()) {
                                errorCount = 1;
                                dotNetStatus = "检测失败";
                                diagnostic = "只读指纹检测失败: " + licenseState.evidence;
                                verify += "；" + diagnostic;
                            } else if (licenseState.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_PATCHED
                                    || licenseState.codeIntegrity == LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL)
                                verify += "；只读代码比对：" + licenseState.evidence;
                            cells = new Object[]{child.getName(), kind,
                                    valueOrDash(d.versionId), valueOrDash(d.productName), valueOrDash(d.productName),
                                    valueOrDash(dotNetRegStr), "config.xml", licenseState.display(), verify, dotNetStatus,
                                    info.binDir.getAbsolutePath(), inspection.codeEvidence.display()};
                            detectedCount = errorCount == 0 ? 1 : 0;
                        } else {
                            target = BatchTarget.skipped(child.getName());
                            cells = new Object[]{child.getName(), "—", "—", "—", "—", "—", "—", "未知", "—",
                                    "未识别", child.getAbsolutePath(), "代码证据待核"};
                            skippedCount = 1;
                        }
                    } catch (Throwable ex) {
                        errorCount = 1;
                        target = BatchTarget.skipped(child.getName());
                        String msg = ex.getMessage();
                        String reason = ex.getClass().getSimpleName()
                                + (msg == null || msg.trim().isEmpty() ? "" : ": " + msg.trim());
                        cells = new Object[]{child.getName(), "检测异常", "—", "—", "—", "—", "—", "检测失败", reason,
                                "检测异常", child.getAbsolutePath(), "代码证据待核"};
                        diagnostic = reason;
                    }
        return new BatchScanInspection(target, cells, registrationModuleKey,
                detectedCount, skippedCount, errorCount, diagnostic);
    }

    private boolean hasExecutableBatchTargets() {
        for (int row = 0; row < batchTargets.size(); row++) {
            BatchTarget target = batchTargets.get(row);
            if (target != null && target.type != BatchTarget.Type.NONE
                    && Boolean.TRUE.equals(batchModel.getValueAt(row, BATCH_COL_SELECTED))) return true;
        }
        return false;
    }

    private void runBatch() {
        if (batchWorker != null && !batchWorker.isDone()) {
            setStatus("请等待当前批量任务完成，或先取消当前任务", false);
            return;
        }
        if (batchCleanup.isSelected()) {
            runBatchBackupCleanup();
            return;
        }
        if (batchTargets.isEmpty()) {
            scanBatch(true);
            return;
        }
        if (!hasExecutableBatchTargets()) {
            setStatus("扫描结果没有可处理的应用，请重新扫描", false);
            return;
        }
        final boolean[] selectedRows = new boolean[batchTargets.size()];
        int selectedCount = 0;
        for (int row = 0; row < selectedRows.length; row++) {
            selectedRows[row] = Boolean.TRUE.equals(batchModel.getValueAt(row, BATCH_COL_SELECTED));
            if (selectedRows[row]) selectedCount++;
        }
        if (selectedCount == 0) {
            setStatus("请至少勾选一个要执行的应用", false);
            return;
        }
        final boolean backup = batchBackupCheck.isSelected();
        final boolean blockNet = batchBlockNetCheck.isSelected();
        final boolean preview = batchDryRunCheck.isSelected();
        batchRunButton.setEnabled(false);
        batchScanButton.setEnabled(false);
        batchCancelButton.setEnabled(true);
        batchProgress.setIndeterminate(false);
        batchProgress.setMinimum(0);
        batchProgress.setMaximum(Math.max(1, batchTargets.size()));
        batchProgress.setValue(0);
        batchProgress.setString("准备批量执行：0 / " + batchTargets.size());
        batchWorker = new SwingWorker<Void, Void>() {
            protected Void doInBackground() {
                int done = 0;
                for (int row = 0; row < batchTargets.size(); row++) {
                    if (isCancelled()) break;
                    BatchTarget target = batchTargets.get(row);
                    final int currentRow = row;
                    if (!selectedRows[row] || target.type == BatchTarget.Type.NONE) {
                        if (!selectedRows[row]) appendLog("[batch] 用户取消勾选，跳过：" + target.name + "\n");
                        done++;
                        updateBatchProgress(done, "跳过 " + target.name);
                        continue;
                    }
                    {
                        final String blockReason = recommendedBatchBlockReason(target);
                        if (blockReason != null) {
                            SwingUtilities.invokeLater(() -> {
                                batchModel.setValueAt("未执行: " + blockReason, currentRow, BATCH_COL_VERIFY);
                                batchModel.setValueAt("跳过: 待确认", currentRow, BATCH_COL_STATUS);
                            });
                            appendLog("[batch] " + target.name + " 自动跳过：" + blockReason + "\n");
                            done++;
                            updateBatchProgress(done, "跳过 " + target.name);
                            continue;
                        }
                    }
                    SwingUtilities.invokeLater(() -> {
                        batchModel.setValueAt("处理中", currentRow, BATCH_COL_STATUS);
                        batchModel.setValueAt("执行中", currentRow, BATCH_COL_VERIFY);
                    });
                    AppInfo info = AppDetector.detect(target.type == BatchTarget.Type.JAVA ? target.appRoot : target.binDir);
                    appendLog("\n===== [" + target.name + "] 一键恢复 =====\n");
                    OperationResult result = runBatchRecommended(target, backup, blockNet, preview);
                    if (isCancelled()) break;
                    // The native writer's own verification and the website entry
                    // have different evidence scopes. Refresh the read-only state
                    // after each real one-click write so the batch row cannot keep
                    // showing its pre-write observation.
                    BatchScanInspection postWrite = null;
                    if (!preview && result.isSuccess()) {
                        try {
                            postWrite = runBoundedBatchInspection(
                                    () -> inspectBatchDirectory(target.type == BatchTarget.Type.JAVA
                                            ? target.appRoot : target.binDir.getParentFile()),
                                    BATCH_SCAN_DIRECTORY_TIMEOUT_MILLIS);
                        } catch (Exception ex) {
                            appendLog("[batch] " + target.name + " 写回后只读复扫未完成: "
                                    + String.valueOf(ex.getMessage()) + "\n");
                        }
                    }
                    final BatchScanInspection refreshed = postWrite;
                    final String textResult = result.isSuccess() ? (result.status == OperationResult.Status.PREVIEW ? "PREVIEW" : "OK")
                            : (result.status == OperationResult.Status.CANCELLED ? "取消" : "FAILED");
                    if (!result.isSuccess() && result.message != null && !result.message.trim().isEmpty()) {
                        appendLog("[batch] " + target.name + " " + textResult + ": " + result.message.trim() + "\n");
                    }
                    final String verify = batchVerification(target, preview, result);
                    SwingUtilities.invokeLater(() -> {
                        if (refreshed != null && refreshed.cells != null && refreshed.cells.length > 11) {
                            batchModel.setValueAt(refreshed.cells[7], currentRow, BATCH_COL_LICENSE_STATE);
                            batchModel.setValueAt(refreshed.cells[11], currentRow, BATCH_COL_CODE_EVIDENCE);
                        }
                        batchModel.setValueAt(verify, currentRow, BATCH_COL_VERIFY);
                        batchModel.setValueAt(textResult, currentRow, BATCH_COL_STATUS);
                    });
                    done++;
                    updateBatchProgress(done, target.name + " : " + textResult);
                    if (result.status == OperationResult.Status.CANCELLED) break;
                }
                return null;
            }
            protected void done() {
                batchRunButton.setEnabled(true);
                batchScanButton.setEnabled(true);
                batchCancelButton.setEnabled(false);
                batchProgress.setString(isCancelled() ? "已取消" : "批量执行完成");
                setStatus(isCancelled() ? "批量执行已取消" : "批量执行完成", !isCancelled());
                batchWorker = null;
            }
        };
        batchWorker.execute();
    }

    private void runBatchBackupCleanup() {
        final File root = new File(batchRootField.getText().trim());
        if (!root.isDirectory()) {
            setStatus("批量父目录无效", false);
            JOptionPane.showMessageDialog(frame, "请先选择有效的批量父目录。",
                    "批量删除备份", JOptionPane.WARNING_MESSAGE);
            return;
        }
        final int keep = ((Number) batchCleanupKeep.getValue()).intValue();
        batchRunButton.setEnabled(false);
        batchScanButton.setEnabled(false);
        batchCancelButton.setEnabled(false);
        batchProgress.setIndeterminate(true);
        batchProgress.setString("正在扫描受管理备份...");
        setStatusInfo("正在扫描 LicenseRecover 历史备份");
        appendLog("[备份清理] 扫描: " + root.getAbsolutePath()
                + "；每个原文件保留最近 " + keep + " 份。\n");

        batchWorker = new SwingWorker<LicenseRecoverModernGUIBackupCleanup.Plan, Void>() {
            protected LicenseRecoverModernGUIBackupCleanup.Plan doInBackground() throws Exception {
                return LicenseRecoverModernGUIBackupCleanup.scan(root, keep);
            }

            protected void done() {
                final LicenseRecoverModernGUIBackupCleanup.Plan plan;
                try {
                    plan = get();
                } catch (Exception ex) {
                    finishBatchBackupCleanup("备份扫描失败", false);
                    JOptionPane.showMessageDialog(frame, "扫描备份失败：\n" + safeBatchCleanupError(ex),
                            "批量删除备份", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                batchProgress.setIndeterminate(false);
                batchProgress.setMinimum(0);
                batchProgress.setMaximum(Math.max(1, plan.matched.size()));
                batchProgress.setValue(plan.matched.size());
                batchProgress.setString("受管理备份 " + plan.matched.size() + "；拟删除 " + plan.delete.size());

                if (plan.matched.isEmpty()) {
                    finishBatchBackupCleanup("没有找到受管理备份", true);
                    JOptionPane.showMessageDialog(frame,
                            "没有找到 LicenseRecover 管理的备份文件。\n普通 .bak 文件不会被匹配。",
                            "批量删除备份", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                if (plan.delete.isEmpty()) {
                    finishBatchBackupCleanup("当前保留策略无需删除", true);
                    JOptionPane.showMessageDialog(frame,
                            "找到 " + plan.matched.size() + " 个 LicenseRecover 备份，当前保留策略无需删除。",
                            "批量删除备份", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }

                String zero = keep == 0
                        ? "\n\n注意：当前设置为保留 0 份，将删除扫描范围内全部受管理备份。"
                        : "";
                int yes = JOptionPane.showConfirmDialog(frame,
                        "扫描目录：" + plan.root.getAbsolutePath()
                                + "\n找到受管理备份：" + plan.matched.size() + " 个"
                                + "\n保留：" + plan.keepCount + " 个"
                                + "\n准备删除：" + plan.delete.size() + " 个"
                                + "\n预计释放：" + LicenseRecoverModernGUIBackupCleanup.formatBytes(plan.deleteBytes)
                                + "\n\n只匹配 LicenseRecover 生成的备份；普通 .bak 不处理。"
                                + zero + "\n\n确定执行删除吗？",
                        "确认批量删除备份", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
                if (yes != JOptionPane.OK_OPTION) {
                    appendLog("[备份清理] 用户取消；未删除任何文件。\n");
                    finishBatchBackupCleanup("已取消，未删除任何文件", true);
                    return;
                }

                batchProgress.setIndeterminate(true);
                batchProgress.setString("正在删除历史备份...");
                setStatusInfo("正在批量删除历史备份");
                batchWorker = new SwingWorker<LicenseRecoverModernGUIBackupCleanup.DeleteResult, Void>() {
                    protected LicenseRecoverModernGUIBackupCleanup.DeleteResult doInBackground() {
                        return LicenseRecoverModernGUIBackupCleanup.execute(plan, LicenseRecoverModernGUI.this::appendLog);
                    }

                    protected void done() {
                        try {
                            LicenseRecoverModernGUIBackupCleanup.DeleteResult r = get();
                            String message = "清理完成。\n已删除：" + r.deleted + " 个"
                                    + "\n失败：" + r.failed + " 个"
                                    + "\n实际释放：" + LicenseRecoverModernGUIBackupCleanup.formatBytes(r.freedBytes);
                            finishBatchBackupCleanup(r.failed == 0 ? "备份清理完成" : "备份清理完成（存在失败）",
                                    r.failed == 0);
                            JOptionPane.showMessageDialog(frame, message, "批量删除备份",
                                    r.failed == 0 ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
                        } catch (Exception ex) {
                            finishBatchBackupCleanup("备份清理失败", false);
                            JOptionPane.showMessageDialog(frame, "清理失败：\n" + safeBatchCleanupError(ex),
                                    "批量删除备份", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                };
                batchWorker.execute();
            }
        };
        batchWorker.execute();
    }

    private void finishBatchBackupCleanup(String text, boolean success) {
        batchWorker = null;
        batchRunButton.setEnabled(true);
        batchScanButton.setEnabled(true);
        batchCancelButton.setEnabled(false);
        batchProgress.setIndeterminate(false);
        batchProgress.setValue(0);
        batchProgress.setString(text);
        setStatus(text, success);
        updateBatchOperationUi();
    }

    private static String safeBatchCleanupError(Throwable ex) {
        Throwable x = ex;
        while (x != null && x.getCause() != null) x = x.getCause();
        String s = x == null ? "未知错误" : x.getMessage();
        return s == null || s.trim().isEmpty() ? String.valueOf(x) : s;
    }

    private String recommendedBatchBlockReason(BatchTarget target) {
        if (target == null || target.type == BatchTarget.Type.NONE) return "未识别";
        if (target.type == BatchTarget.Type.JAVA) {
            LicenseRecoverModernGUIJavaPlan plan = LicenseRecoverModernGUIJavaPlan.inspect(target.appRoot);
            return LicenseRecoverModernGUIAutoRecovery.javaOneClickEligible(plan) ? null
                    : (plan.detected ? plan.recoveryReadiness : "Java 授权计划未识别");
        }
        LicenseRecoverModernGUIAutoRecovery.Detection d =
                LicenseRecoverModernGUIAutoRecovery.detect(target.binDir);
        if (d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_LEGACY
                && !LicenseRecoverModernGUIAutoRecovery.supportsLegacyFamilyRecovery(d))
            return "DS01xx 旧版 .NET 尚未确认同族注册结构；仅阻断联网不代表授权成功";
        if (d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_MODERN) {
            if (d.productName == null || d.productName.trim().isEmpty())
                return ".NET 授权产品号未确认";
            String products = LicenseRecoverModernGUIAutoRecovery.detectDotNetRegStr(d);
            if (products == null || products.trim().isEmpty())
                return ".NET RegStr 未从目标 DLL 确认";
        }
        return null;
    }

    private OperationResult runBatchRecommended(BatchTarget target, boolean backup, boolean blockNet, boolean preview) {
        File selected = target.type == BatchTarget.Type.JAVA ? target.appRoot : target.binDir;
        LicenseRecoverModernGUIAutoRecovery.Detection d = LicenseRecoverModernGUIAutoRecovery.detect(selected);
        if (d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_LEGACY
                && !LicenseRecoverModernGUIAutoRecovery.supportsLegacyFamilyRecovery(d)) {
            return legacyBatchBlocked(d);
        }
        LicenseRecoverModernGUIAutoRecovery.Result result =
                LicenseRecoverModernGUIAutoRecovery.recover(selected, backup, blockNet, preview, this::appendLog);
        if (Thread.currentThread().isInterrupted()) return OperationResult.cancelled("批量任务已取消");
        if (!result.success) return OperationResult.failed(result.message, 1);
        if (result.isRequestOnly())
            return OperationResult.preview(result.message + " 申请号=" + result.requestCode);
        return preview ? OperationResult.preview(result.message) : OperationResult.success(result.message);
    }

    /** Recommended batch recovery must not treat network blocking as a successful license restoration. */
    static OperationResult legacyBatchBlocked(LicenseRecoverModernGUIAutoRecovery.Detection detection) {
        return OperationResult.failed(
                LicenseRecoverModernGUIAutoRecovery.legacyWritebackUnavailable(detection), 2);
    }

    private String batchVerification(BatchTarget target, boolean preview, OperationResult result) {
        if (target.type == BatchTarget.Type.JAVA) {
            if (result.message != null && result.message.startsWith("[JAVA_REQUEST_ONLY]"))
                return "申请号已生成 / 未写入";
            if (preview) return "预览: 未执行写后校验";
            return result.isSuccess() ? "RegisterMain: OK" : "RegisterMain: FAILED";
        }
        LicenseRecoverModernGUIAutoRecovery.Detection d = LicenseRecoverModernGUIAutoRecovery.detect(target.binDir);
        if (d.kind == LicenseRecoverModernGUIAutoRecovery.Kind.DOTNET_LEGACY) {
            if (!LicenseRecoverModernGUIAutoRecovery.supportsLegacyFamilyRecovery(d))
                return "兼容方式一: 不适用";
            if (preview) return "DS01xx: 仅预览";
            return result.isSuccess() ? "DS01xx 原生网站校验: OK" : "DS01xx 原生网站校验: FAILED";
        }
        if (preview) return "预览: 未执行写回校验";
        if (!result.isSuccess()) {
            String reason = result.message == null ? "" : result.message;
            if (reason.startsWith("[HELPER]")) return "Helper: FAILED";
            if (reason.startsWith("[PRE_BLOCK]")) return "PRE-BLOCK: FAILED";
            if (reason.startsWith("[GENCODE]")) return "gencode: FAILED";
            if (reason.startsWith("[GENCODE_PARSE]")) return "gencode parse: FAILED";
            if (reason.startsWith("[DOREG]")) return "DoRegistry: FAILED";
            if (reason.startsWith("[VERIFY]")) return "CheckReInfo: FAILED";
            return "Native flow: FAILED";
        }
        return "DoRegistry + CheckReInfo: OK";
    }

    private void cancelBatch() {
        if (batchWorker != null && !batchWorker.isDone()) {
            batchWorker.cancel(true);
            batchCancelButton.setEnabled(false);
            batchProgress.setIndeterminate(false);
            batchProgress.setString("正在取消扫描，请稍候...");
            setStatusInfo("已请求取消批量任务");
            appendLog("[提示] 已请求取消当前批量任务。\n");
        }
    }

    private void updateBatchProgress(final int value, final String text) {
        SwingUtilities.invokeLater(() -> {
            batchProgress.setValue(value);
            batchProgress.setString(value + " / " + batchTargets.size() + "  " + text);
        });
    }

    private AppInfo requireDetected() {
        AppInfo info = currentInfo != null && currentInfo.isDetected() ? currentInfo : detectCurrent();
        if (!info.isDetected()) {
            JOptionPane.showMessageDialog(frame, "请先选择并检测有效的 ITMC 应用目录。",
                    "未检测到应用", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return info;
    }

    private void runAsync(final String name, final Callable<OperationResult> task) {
        setBusy(true);
        setStatus(name + "执行中...", true);
        appendLog("\n--- " + name + " ---\n");
        new SwingWorker<OperationResult, Void>() {
            protected OperationResult doInBackground() {
                try { return task.call(); }
                catch (Exception ex) {
                    appendLog("[错误] " + ex + "\n");
                    return OperationResult.failed(ex.getMessage(), 1);
                }
            }
            protected void done() {
                OperationResult result;
                try { result = get(); }
                catch (Exception ex) { result = OperationResult.failed(ex.getMessage(), 1); }
                setBusy(false);
                setStatus(name + (result.isSuccess() ? "完成" : "失败")
                        + (result.message.isEmpty() ? "" : "：" + result.message), result.isSuccess());
            }
        }.execute();
    }

    private void setBusy(boolean busy) {
        detectButton.setEnabled(!busy);
        way1Button.setEnabled(!busy);
        genButton.setEnabled(!busy);
        scanButton.setEnabled(!busy);
    }

    private void setStatus(String text, boolean ok) {
        statusLabel.setText(text);
        statusLabel.setForeground(ok ? new Color(0x1a7f37) : new Color(0xb42318));
    }

    private void setStatusInfo(String text) {
        statusLabel.setText(text);
        statusLabel.setForeground(new Color(0x0969da));
    }

    private void appendLog(String text) {
        if (text == null || text.isEmpty()) return;
        Runnable render = () -> {
            logArea.append(text);
            logArea.setCaretPosition(logArea.getDocument().getLength());
        };
        if (SwingUtilities.isEventDispatchThread()) render.run();
        else SwingUtilities.invokeLater(render);
        // Persistent logging can block on antivirus, slow disks or file locks.
        // Never perform it on the Swing event dispatch thread.
        if (SwingUtilities.isEventDispatchThread()) {
            Thread logWriter = new Thread(() -> appendPersistentLog(text),
                    "LicenseRecover-BatchLogWriter");
            logWriter.setDaemon(true);
            logWriter.start();
        } else {
            appendPersistentLog(text);
        }
    }

    private void appendPersistentLog(String text) {
        LicenseRecoverSharedLog.append(toolDir(), text);
    }

    private File cliJar() {
        return new File(toolDir(), "LicenseRecover.jar");
    }

    private String javaExe() {
        File exe = new File(System.getProperty("java.home"), "bin" + File.separator + "java.exe");
        if (!exe.isFile()) exe = new File(System.getProperty("java.home"), "bin" + File.separator + "java");
        return exe.getAbsolutePath();
    }

    private File toolDir() {
        try {
            File location = new File(LicenseRecoverModernGUI.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            return location.isFile() ? location.getParentFile() : location;
        } catch (Exception ex) {
            return new File(".").getAbsoluteFile();
        }
    }

    private static boolean empty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String valueOrDash(String value) {
        return empty(value) ? "—" : value;
    }
}

/** Shared persistent logging for the modern UI and one-click overlay. */
final class LicenseRecoverSharedLog {
    private static final Object LOCK = new Object();
    private static final java.util.concurrent.ExecutorService WRITER =
            java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "LicenseRecover-GUI-LogWriter");
                thread.setDaemon(true);
                return thread;
            });

    private LicenseRecoverSharedLog() { }

    static void append(File appDir, String message) {
        if (appDir == null || message == null || message.isEmpty()) return;
        WRITER.execute(() -> appendToDisk(appDir, message));
    }

    /** Only for tests or non-EDT shutdown checks; never call this on the GUI thread. */
    static void awaitPendingWrites(long timeoutMillis) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Never wait for disk logs on the Swing event thread");
        }
        WRITER.submit(() -> { }).get(timeoutMillis, TimeUnit.MILLISECONDS);
    }

    private static void appendToDisk(File appDir, String message) {
        try {
            synchronized (LOCK) {
                File logs = new File(appDir, "logs");
                Files.createDirectories(logs.toPath());
                String day = new SimpleDateFormat("yyyyMMdd").format(new Date());
                File path = new File(logs, "LicenseRecoverGUI-" + day + ".log");
                String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
                Files.write(path.toPath(), ("[" + timestamp + "] " + message).getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (IOException ex) {
            System.err.println("[日志] 无法持久化运行日志: " + ex.getMessage());
        }
    }
}
